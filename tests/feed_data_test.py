"""
Data-integrity tests for the feed store (FeedDb.java), run on a computer with Python's sqlite3.

FeedDb runs on Android's SQLite, so these tests replay the same SQL that FeedDb sends, step for
step, in a model of it. Each test runs twice: against the 4.5 behaviour (fixed=False), where it
shows the bug, and against 4.5.1 (fixed=True), where the bug is gone. Keep the SQL here in step
with FeedDb.java when either changes.

    python3 -I tests/feed_data_test.py
"""
import sqlite3
import sys

DAY = 24 * 3600 * 1000
RETENTION_DAYS = 45


class FeedDbModel:
    def __init__(self, fixed):
        self.fixed = fixed
        self.db = sqlite3.connect(":memory:")
        self.db.execute("PRAGMA foreign_keys=ON")
        self.db.execute("CREATE TABLE feeds (id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL UNIQUE,"
                        " title TEXT, muted INTEGER NOT NULL DEFAULT 0)")
        self.db.execute("CREATE TABLE articles (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                        " feed_id INTEGER NOT NULL, guid TEXT NOT NULL, link TEXT, title TEXT, author TEXT,"
                        " published INTEGER NOT NULL, summary TEXT, content TEXT, image TEXT,"
                        " is_read INTEGER NOT NULL DEFAULT 0, saved INTEGER NOT NULL DEFAULT 0,"
                        " saved_at INTEGER NOT NULL DEFAULT 0, fetched_at INTEGER NOT NULL,"
                        " UNIQUE(feed_id, guid), FOREIGN KEY(feed_id) REFERENCES feeds(id) ON DELETE CASCADE)")
        if fixed:
            # FeedDb.seenTable (DB v4)
            self.db.execute("CREATE TABLE IF NOT EXISTS seen (feed_id INTEGER NOT NULL, guid TEXT NOT NULL,"
                            " seen_at INTEGER NOT NULL, PRIMARY KEY(feed_id, guid),"
                            " FOREIGN KEY(feed_id) REFERENCES feeds(id) ON DELETE CASCADE)")
        self.muted_words = []

    def add_feed(self, url):
        return self.db.execute("INSERT INTO feeds(url) VALUES (?)", (url,)).lastrowid

    def saved_links_id(self):
        r = self.db.execute("SELECT id FROM feeds WHERE url='prism:saved'").fetchone()
        return r[0] if r else self.add_feed("prism:saved")

    # FeedDb.insertArticles
    def insert(self, feed_id, items, now):
        added = []
        cutoff = now - RETENTION_DAYS * DAY
        for a in items:
            pub = a.get("published", 0)
            if self.fixed and pub > now + FUTURE_SLACK:
                pub = now
            if cutoff > 0 and pub > 0 and pub < cutoff:
                continue
            if self.fixed:
                if self.db.execute("UPDATE seen SET seen_at=? WHERE feed_id=? AND guid=?",
                                   (now, feed_id, a["guid"])).rowcount > 0:
                    continue
                if a.get("link") and pub > 0 and self.db.execute(
                        "SELECT 1 FROM articles WHERE feed_id=? AND link=? AND COALESCE(title,'')=COALESCE(?,'')"
                        " AND published=? AND guid<>? LIMIT 1",
                        (feed_id, a["link"], a.get("title"), pub, a["guid"])).fetchone():
                    self.db.execute("INSERT OR REPLACE INTO seen(feed_id, guid, seen_at) VALUES (?,?,?)",
                                    (feed_id, a["guid"], now))
                    continue
            cur = self.db.execute(
                "INSERT OR IGNORE INTO articles(feed_id, guid, link, title, published, fetched_at)"
                " VALUES (?,?,?,?,?,?)",
                (feed_id, a["guid"], a.get("link"), a.get("title"), pub if pub > 0 else now, now))
            if cur.rowcount > 0:
                added.append(cur.lastrowid)
        return added

    # FeedDb.trim
    def trim(self, now):
        cutoff = now - RETENTION_DAYS * DAY
        old = "saved=0 AND published > 0 AND published < %d" % cutoff
        over = ("id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY feed_id ORDER BY published DESC, id DESC)"
                " AS rn FROM articles WHERE saved=0) WHERE rn > 300)")
        if self.fixed:
            self.db.execute("INSERT OR REPLACE INTO seen(feed_id, guid, seen_at) SELECT feed_id, guid, %d FROM articles WHERE %s" % (now, old))
            self.db.execute("INSERT OR REPLACE INTO seen(feed_id, guid, seen_at) SELECT feed_id, guid, %d FROM articles WHERE %s" % (now, over))
        self.db.execute("DELETE FROM articles WHERE " + old)
        self.db.execute("DELETE FROM articles WHERE " + over)
        if self.fixed:
            self.db.execute("DELETE FROM seen WHERE seen_at < ?", (now - SEEN_KEEP_DAYS * DAY,))

    # FeedDb.deleteFeed
    def delete_feed(self, fid):
        keep = self.saved_links_id()
        if self.fixed and keep == fid:
            return  # the saved links are Prism's own list, not a subscription
        self.db.execute("UPDATE OR IGNORE articles SET feed_id=%d WHERE feed_id=%d AND saved=1" % (keep, fid))
        if self.fixed:
            # a saved article whose guid is already in the list keeps a guid of its own instead of being dropped
            self.db.execute("UPDATE articles SET feed_id=%d, guid=guid || '#' || id WHERE feed_id=%d AND saved=1" % (keep, fid))
        self.db.execute("DELETE FROM feeds WHERE id=?", (fid,))

    # FeedDb.unreadCounts (Feed Settings) vs FeedDb.countArticles(UNREAD, feedId) (the feed's own chip)
    def unread_counts(self):
        sql = "SELECT feed_id, COUNT(*) FROM articles WHERE is_read=0"
        args = []
        if self.fixed:
            for w in self.muted_words:
                sql += " AND NOT (LOWER(COALESCE(title,'')) LIKE ? ESCAPE '\\' OR LOWER(COALESCE(summary,'')) LIKE ? ESCAPE '\\')"
                args += ["%" + w + "%"] * 2
        return dict(self.db.execute(sql + " GROUP BY feed_id", args).fetchall())

    def chip_unread(self, fid):
        sql = "SELECT COUNT(*) FROM articles a WHERE a.is_read=0 AND a.feed_id=?"
        args = [fid]
        for w in self.muted_words:
            sql += " AND NOT (LOWER(COALESCE(a.title,'')) LIKE ? ESCAPE '\\' OR LOWER(COALESCE(a.summary,'')) LIKE ? ESCAPE '\\')"
            args += ["%" + w + "%"] * 2
        return self.db.execute(sql, args).fetchone()[0]

    def newest_first(self):
        return [r[0] for r in self.db.execute("SELECT guid FROM articles ORDER BY published DESC, id DESC")]

    def count(self, where="1=1", args=()):
        return self.db.execute("SELECT COUNT(*) FROM articles WHERE " + where, args).fetchone()[0]


FUTURE_SLACK = 10 * 60 * 1000
SEEN_KEEP_DAYS = 120
T0 = 1_765_000_000_000


def undated_item_returns_as_new(fixed):
    """An item without a date that stays in the feed comes back as a new unread article after it is trimmed."""
    m = FeedDbModel(fixed)
    f = m.add_feed("https://example.com/feed")
    page = [{"guid": "about-page", "link": "https://example.com/about", "title": "About us"}]
    m.insert(f, page, T0)
    m.db.execute("UPDATE articles SET is_read=1")
    now = T0
    resurrected = 0
    for day in range(1, 120):
        now = T0 + day * DAY
        resurrected += len(m.insert(f, page, now))
        m.trim(now)
    return resurrected > 0


def overflow_items_return_every_sync(fixed):
    """A feed that lists more than 300 items: the oldest are trimmed after each sync and re-added as new on the next."""
    m = FeedDbModel(fixed)
    f = m.add_feed("https://busy.example/feed")
    items = [{"guid": "g%d" % i, "link": "https://busy.example/%d" % i, "title": "Story %d" % i,
              "published": T0 - i * 60_000} for i in range(350)]
    m.insert(f, items, T0)
    m.trim(T0)
    again = m.insert(f, items, T0 + 3600_000)
    return len(again) > 0


def future_date_pins_to_top(fixed):
    """An item dated in the future (bad clock or time zone on the server) sits above everything newer."""
    m = FeedDbModel(fixed)
    f = m.add_feed("https://example.com/feed")
    m.insert(f, [{"guid": "future", "title": "Wrong date", "published": T0 + 30 * DAY}], T0)
    m.insert(f, [{"guid": "real", "title": "Real news", "published": T0 + DAY}], T0 + DAY + 1000)
    return m.newest_first()[0] == "future"


def guid_change_duplicates(fixed):
    """A feed that changes its guid scheme (http to https) shows every article again as a new unread one."""
    m = FeedDbModel(fixed)
    f = m.add_feed("https://example.com/feed")
    a = [{"guid": "http://example.com/?p=%d" % i, "link": "https://example.com/post-%d" % i,
          "title": "Post %d" % i, "published": T0 - i * DAY} for i in range(5)]
    m.insert(f, a, T0)
    m.db.execute("UPDATE articles SET is_read=1")
    b = [dict(x, guid=x["guid"].replace("http:", "https:")) for x in a]
    return len(m.insert(f, b, T0 + 3600_000)) > 0


def same_link_new_story_still_arrives(fixed):
    """Guard: a feed whose items all share one link and title still gets each new day's item."""
    m = FeedDbModel(fixed)
    f = m.add_feed("https://comic.example/feed")
    m.insert(f, [{"guid": "c1", "link": "https://comic.example/", "title": "Today's comic", "published": T0}], T0)
    got = m.insert(f, [{"guid": "c2", "link": "https://comic.example/", "title": "Today's comic", "published": T0 + DAY}], T0 + DAY)
    return len(got) == 0  # True would be a bug: the new item was dropped


def unsubscribe_drops_saved(fixed):
    """Unsubscribing deletes a saved article when the saved list already holds one with the same guid."""
    m = FeedDbModel(fixed)
    a = m.add_feed("https://a.example/feed")
    b = m.add_feed("https://b.example/feed")
    m.insert(a, [{"guid": "1", "title": "Saved from A", "published": T0}], T0)
    m.insert(b, [{"guid": "1", "title": "Saved from B", "published": T0}], T0)
    m.db.execute("UPDATE articles SET saved=1")
    m.delete_feed(a)
    m.delete_feed(b)
    return m.count("saved=1") < 2


def saved_links_can_be_unsubscribed(fixed):
    """Unsubscribing from "Saved links", which a saved link's menu offered, deletes every link you saved (5.7.2)."""
    m = FeedDbModel(fixed)
    s = m.saved_links_id()
    m.insert(s, [{"guid": "https://a.example/1", "title": "A page", "published": T0}], T0)
    m.db.execute("UPDATE articles SET saved=1")
    m.delete_feed(s)
    return m.count("saved=1") == 0


def feed_settings_count_drifts(fixed):
    """Feed Settings counts articles hidden by muted words, so it disagrees with the feed's own chip."""
    m = FeedDbModel(fixed)
    f = m.add_feed("https://example.com/feed")
    m.insert(f, [{"guid": "1", "title": "Election night", "published": T0},
                 {"guid": "2", "title": "Gardening tips", "published": T0}], T0)
    m.muted_words = ["election"]
    return m.unread_counts().get(f, 0) != m.chip_unread(f)


TESTS = [undated_item_returns_as_new, overflow_items_return_every_sync, future_date_pins_to_top,
         guid_change_duplicates, unsubscribe_drops_saved, saved_links_can_be_unsubscribed,
         feed_settings_count_drifts]
GUARDS = [same_link_new_story_still_arrives]

if __name__ == "__main__":
    bad = 0
    for t in TESTS:
        before, after = t(False), t(True)
        ok = before and not after
        bad += not ok
        print("%s %-36s 4.5: %-8s 4.5.1: %s" % ("✓" if ok else "✗", t.__name__, "bug" if before else "no bug", "bug" if after else "fixed"))
    for g in GUARDS:
        broken = g(True)
        bad += broken
        print("%s %-36s %s" % ("✗" if broken else "✓", g.__name__, "BROKEN" if broken else "ok"))
    sys.exit(1 if bad else 0)
