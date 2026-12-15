package app.personal.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

public final class FeedDb extends SQLiteOpenHelper {
    public interface Listener {
        void onFeedDataChanged();
    }

    public static final String ALL = "all", UNREAD = "unread", SAVED = "saved";
    /** Unread, plus articles read while you are looking at the feed (so they don't vanish under you). */
    public static final String UNREAD_KEPT = "unread_kept";

    private static final java.util.Set<Long> kept = java.util.Collections.synchronizedSet(new java.util.HashSet<Long>());

    public static void keepVisible(long id) {
        kept.add(id);
    }

    /** @return true if anything was being kept. */
    public static boolean clearKept() {
        boolean any = !kept.isEmpty();
        kept.clear();
        return any;
    }

    /** Ids of unread articles in a scope (for undoing Mark All as Read). */
    public long[] unreadIds(long feedId, String category) {
        String sql = "SELECT a.id FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.is_read=0";
        String[] args = null;
        if (feedId > 0) {
            sql += " AND a.feed_id=?";
            args = new String[]{String.valueOf(feedId)};
        } else if (category != null) {
            sql += " AND f.category=?";
            args = new String[]{category};
        } else {
            sql += " AND f.muted=0"; // muted feeds aren't part of All, so All's Mark All as Read leaves them
        }
        Cursor c = getReadableDatabase().rawQuery(sql, args);
        try {
            long[] out = new long[c.getCount()];
            int i = 0;
            while (c.moveToNext()) out[i++] = c.getLong(0);
            return out;
        } finally {
            c.close();
        }
    }

    /** Marks exactly these articles read (so a sync landing meanwhile isn't swept up). */
    public void markRead(long[] ids) {
        setReadFlag(ids, true);
        changed();
    }

    public void setUnread(long[] ids) {
        setReadFlag(ids, false);
        changed();
    }

    /** Sets is_read for these ids, a few hundred per statement, in one transaction. */
    private void setReadFlag(long[] ids, boolean read) {
        if (ids.length == 0) return;
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransactionNonExclusive();
        try {
            for (int from = 0; from < ids.length; from += 400) {
                StringBuilder sql = new StringBuilder("UPDATE articles SET is_read=").append(read ? 1 : 0).append(" WHERE id IN (");
                int to = Math.min(ids.length, from + 400);
                for (int i = from; i < to; i++) sql.append(i > from ? "," : "").append(ids[i]);
                db.execSQL(sql.append(')').toString());
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    private static final String ARTICLE_LIST_COLS =
            "a.id, a.feed_id, a.guid, a.link, a.title, a.author, a.published, a.summary, a.image,"
                    + " a.is_read, a.saved, a.saved_at, a.fetched_at, f.title AS feed_title, f.url AS feed_url";

    private final List<Listener> listeners = new CopyOnWriteArrayList<Listener>();

    public FeedDb(Context c) {
        super(c.getApplicationContext(), "feeds.db", null, 3);
        // readers (the feed list, the reader) don't wait behind a sync's writes
        setWriteAheadLoggingEnabled(true);
    }

    /** Article text is capped so a row always fits a cursor window (about 2 MB). */
    static final int MAX_CONTENT = 300000;

    static String cap(String s) {
        return s == null || s.length() <= MAX_CONTENT ? s : s.substring(0, MAX_CONTENT);
    }

    private static void indexes(SQLiteDatabase db) {
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_articles_unread ON articles(feed_id) WHERE is_read=0");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_articles_saved ON articles(saved_at DESC) WHERE saved=1");
    }

    @Override
    public void onConfigure(SQLiteDatabase db) {
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE feeds (id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL UNIQUE,"
                + " title TEXT, site_url TEXT, category TEXT, notify INTEGER NOT NULL DEFAULT 0,"
                + " etag TEXT, last_modified TEXT, last_fetch INTEGER NOT NULL DEFAULT 0, error TEXT,"
                + " icon_url TEXT, position INTEGER NOT NULL DEFAULT 0, muted INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE TABLE articles (id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + " feed_id INTEGER NOT NULL, guid TEXT NOT NULL, link TEXT, title TEXT, author TEXT,"
                + " published INTEGER NOT NULL, summary TEXT, content TEXT, image TEXT,"
                + " is_read INTEGER NOT NULL DEFAULT 0, saved INTEGER NOT NULL DEFAULT 0,"
                + " saved_at INTEGER NOT NULL DEFAULT 0, fetched_at INTEGER NOT NULL,"
                + " UNIQUE(feed_id, guid),"
                + " FOREIGN KEY(feed_id) REFERENCES feeds(id) ON DELETE CASCADE)");
        db.execSQL("CREATE INDEX idx_articles_pub ON articles(published DESC)");
        db.execSQL("CREATE INDEX idx_articles_feed ON articles(feed_id, published DESC)");
        indexes(db);
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldV, int newV) {
        if (oldV < 2) indexes(db);
        // muted: the feed stays subscribed and has its own chip, but is left out of All
        if (oldV < 3) db.execSQL("ALTER TABLE feeds ADD COLUMN muted INTEGER NOT NULL DEFAULT 0");
    }

    public void addListener(Listener l) { listeners.add(l); }
    public void removeListener(Listener l) { listeners.remove(l); }

    private final Runnable notifier = new Runnable() {
        @Override
        public void run() {
            for (Listener l : listeners) l.onFeedDataChanged();
        }
    };

    /** Tells listeners the data changed. Several changes in a row become one notification. */
    public void changed() {
        LauncherApp.I.main.removeCallbacks(notifier);
        LauncherApp.I.main.postDelayed(notifier, 40);
    }

    // ------------------------------------------------------------------ feeds

    private static Feed feedFrom(Cursor c) {
        Feed f = new Feed();
        f.id = c.getLong(c.getColumnIndexOrThrow("id"));
        f.url = c.getString(c.getColumnIndexOrThrow("url"));
        f.title = c.getString(c.getColumnIndexOrThrow("title"));
        f.siteUrl = c.getString(c.getColumnIndexOrThrow("site_url"));
        f.category = c.getString(c.getColumnIndexOrThrow("category"));
        f.notify = c.getInt(c.getColumnIndexOrThrow("notify")) != 0;
        f.etag = c.getString(c.getColumnIndexOrThrow("etag"));
        f.lastModified = c.getString(c.getColumnIndexOrThrow("last_modified"));
        f.lastFetch = c.getLong(c.getColumnIndexOrThrow("last_fetch"));
        f.error = c.getString(c.getColumnIndexOrThrow("error"));
        f.iconUrl = c.getString(c.getColumnIndexOrThrow("icon_url"));
        f.muted = c.getInt(c.getColumnIndexOrThrow("muted")) != 0;
        return f;
    }

    /** The subscriptions (not the internal saved-links list). */
    public List<Feed> feeds() {
        return feeds(false);
    }

    /** Subscriptions with their unread counts filled in (one extra scan; only the feed manager needs it). */
    public List<Feed> feedsWithUnread() {
        return feeds(true);
    }

    public boolean hasFeeds() {
        Cursor c = getReadableDatabase().rawQuery("SELECT EXISTS(SELECT 1 FROM feeds WHERE url NOT LIKE 'prism:%')", null);
        try {
            return c.moveToFirst() && c.getInt(0) != 0;
        } finally {
            c.close();
        }
    }

    public int feedCount() {
        Cursor c = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM feeds WHERE url NOT LIKE 'prism:%'", null);
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    private List<Feed> feeds(boolean withUnread) {
        SQLiteDatabase db = getReadableDatabase();
        Map<Long, Integer> unread = withUnread ? unreadCounts() : new HashMap<Long, Integer>();
        List<Feed> out = new ArrayList<Feed>();
        Cursor c = db.rawQuery("SELECT * FROM feeds WHERE url NOT LIKE 'prism:%' ORDER BY COALESCE(category,'') COLLATE NOCASE,"
                + " COALESCE(title, url) COLLATE NOCASE", null);
        try {
            while (c.moveToNext()) {
                Feed f = feedFrom(c);
                Integer n = unread.get(f.id);
                f.unread = n == null ? 0 : n;
                out.add(f);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public Feed feed(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM feeds WHERE id=?", new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? feedFrom(c) : null;
        } finally {
            c.close();
        }
    }

    public Feed feedByUrl(String url) {
        Cursor c = getReadableDatabase().rawQuery("SELECT * FROM feeds WHERE url=?", new String[]{url});
        try {
            return c.moveToFirst() ? feedFrom(c) : null;
        } finally {
            c.close();
        }
    }

    /** Internal list that holds links saved from other apps (and saved articles of removed feeds). */
    static final String SAVED_LINKS = "prism:saved";

    public synchronized long savedLinksFeedId() {
        Feed f = feedByUrl(SAVED_LINKS);
        if (f != null) return f.id;
        ContentValues v = new ContentValues();
        v.put("url", SAVED_LINKS);
        v.put("title", "Saved links");
        return getWritableDatabase().insert("feeds", null, v);
    }

    /**
     * Saves a web page shared from another app. Returns the article id (an existing one if this
     * link was saved before, which is then marked saved again).
     */
    public long saveLink(String url, String title) {
        long fid = savedLinksFeedId();
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("feed_id", fid);
        v.put("guid", url);
        v.put("link", url);
        v.put("title", title);
        v.put("published", now);
        v.put("fetched_at", now);
        v.put("saved", 1);
        v.put("saved_at", now);
        // a saved link waits under Saved; it isn't a new unread article
        v.put("is_read", 1);
        long id = db.insertWithOnConflict("articles", null, v, SQLiteDatabase.CONFLICT_IGNORE);
        if (id < 0) {
            ContentValues u = new ContentValues();
            u.put("saved", 1);
            u.put("saved_at", now);
            db.update("articles", u, "feed_id=? AND guid=?", new String[]{String.valueOf(fid), url});
            Cursor c = db.rawQuery("SELECT id FROM articles WHERE feed_id=? AND guid=?", new String[]{String.valueOf(fid), url});
            try {
                id = c.moveToFirst() ? c.getLong(0) : -1;
            } finally {
                c.close();
            }
        }
        changed();
        return id;
    }

    /** Fills in a saved link once its page has been read. */
    public void fillLink(long id, String title, String summary, String content, String image, String author) {
        ContentValues v = new ContentValues();
        if (title != null && title.length() > 0) v.put("title", title);
        if (summary != null) v.put("summary", summary);
        if (content != null) v.put("content", cap(content));
        if (image != null) v.put("image", image);
        if (author != null) v.put("author", author);
        if (v.size() == 0) return;
        getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
        changed();
    }

    /** @return id of the (new or existing) feed. */
    public long addFeed(String url, String title, String siteUrl, String category, String iconUrl) {
        Feed existing = feedByUrl(url);
        if (existing != null) return existing.id;
        ContentValues v = new ContentValues();
        v.put("url", url);
        v.put("title", title);
        v.put("site_url", siteUrl);
        v.put("category", category);
        v.put("icon_url", iconUrl);
        long id = getWritableDatabase().insert("feeds", null, v);
        changed();
        return id;
    }

    public void deleteFeed(long id) {
        long keep = savedLinksFeedId();
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransactionNonExclusive();
        try {
            // saved articles outlive the subscription: they move to the saved-links list
            if (keep > 0 && keep != id) {
                db.execSQL("UPDATE OR IGNORE articles SET feed_id=" + keep + " WHERE feed_id=" + id + " AND saved=1");
            }
            // the rest go with the feed (ON DELETE CASCADE)
            db.delete("feeds", "id=?", new String[]{String.valueOf(id)});
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        changed();
    }

    public void setNotify(long id, boolean on) {
        ContentValues v = new ContentValues();
        v.put("notify", on ? 1 : 0);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
        changed();
    }

    /** Mutes a feed: its articles leave All (and the unread counts built on it) but stay in its own chip. */
    public void setMuted(long id, boolean muted) {
        ContentValues v = new ContentValues();
        v.put("muted", muted ? 1 : 0);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
        changed();
    }

    public void renameFeed(long id, String title, String category) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("category", category);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
        changed();
    }

    public void updateFeedFetch(long id, String title, String siteUrl, String iconUrl, String etag,
                                String lastModified, String error) {
        ContentValues v = new ContentValues();
        if (title != null && title.length() > 0) v.put("title", title);
        if (siteUrl != null) v.put("site_url", siteUrl);
        if (iconUrl != null) v.put("icon_url", iconUrl);
        v.put("etag", etag);
        v.put("last_modified", lastModified);
        v.put("last_fetch", System.currentTimeMillis());
        v.put("error", error);
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
    }

    public void setFeedError(long id, String error) {
        ContentValues v = new ContentValues();
        v.put("error", error);
        v.put("last_fetch", System.currentTimeMillis());
        getWritableDatabase().update("feeds", v, "id=?", new String[]{String.valueOf(id)});
    }

    public Map<Long, Integer> unreadCounts() {
        Map<Long, Integer> m = new HashMap<Long, Integer>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT feed_id, COUNT(*) FROM articles WHERE is_read=0 GROUP BY feed_id", null);
        try {
            while (c.moveToNext()) m.put(c.getLong(0), c.getInt(1));
        } finally {
            c.close();
        }
        return m;
    }

    /** The newest real feed article's id, to tell when something new arrived. */
    public long newestArticleId() {
        Cursor c = getReadableDatabase().rawQuery("SELECT MAX(a.id) FROM articles a JOIN feeds f ON f.id=a.feed_id"
                + " WHERE f.url NOT LIKE 'prism:%' AND f.muted=0 AND a.is_read=0", null);
        try {
            return c.moveToFirst() ? c.getLong(0) : 0;
        } finally {
            c.close();
        }
    }

    /** Oldest publish time to keep, or 0 when articles are kept indefinitely. */
    static long retentionCutoff(long now) {
        int days = LauncherApp.I.prefs.feedRetentionDays();
        return days <= 0 ? 0 : now - days * 24L * 3600 * 1000;
    }

    /** Renames a category on every feed in it; a blank new name removes the category. */
    public void renameCategory(String from, String to) {
        SQLiteDatabase db = getWritableDatabase();
        ContentValues v = new ContentValues();
        if (to == null || to.trim().length() == 0) v.putNull("category");
        else v.put("category", to.trim());
        db.update("feeds", v, "category=?", new String[]{from});
        changed();
    }

    public List<String> categories() {
        List<String> out = new ArrayList<String>();
        Cursor c = getReadableDatabase().rawQuery(
                "SELECT DISTINCT category FROM feeds WHERE category IS NOT NULL AND category<>''"
                        + " ORDER BY category COLLATE NOCASE", null);
        try {
            while (c.moveToNext()) out.add(c.getString(0));
        } finally {
            c.close();
        }
        return out;
    }

    // --------------------------------------------------------------- articles

    /** Inserts new articles; returns only those that were actually new (with ids set). */
    public List<Article> insertArticles(long feedId, List<Article> items) {
        List<Article> added = new ArrayList<Article>();
        SQLiteDatabase db = getWritableDatabase();
        long now = System.currentTimeMillis();
        db.beginTransaction();
        try {
            long cutoff = retentionCutoff(now);
            List<String> muted = mutedWords();
            android.database.sqlite.SQLiteStatement refresh = null;
            for (Article a : items) {
                if (cutoff > 0 && a.published > 0 && a.published < cutoff) continue;
                if (isMuted(a, muted)) continue;
                ContentValues v = new ContentValues();
                v.put("feed_id", feedId);
                v.put("guid", a.guid);
                v.put("link", a.link);
                v.put("title", a.title);
                v.put("author", a.author);
                v.put("published", a.published > 0 ? a.published : now);
                v.put("summary", a.summary);
                v.put("content", cap(a.content));
                v.put("image", a.image);
                v.put("fetched_at", now);
                long id = db.insertWithOnConflict("articles", null, v, SQLiteDatabase.CONFLICT_IGNORE);
                if (id > 0) {
                    a.id = id;
                    a.feedId = feedId;
                    added.add(a);
                } else {
                    // refresh existing items only when the feed actually changed them (feeds often
                    // fill in later); rewriting unchanged rows every sync just wears the flash
                    if (refresh == null) refresh = db.compileStatement(
                            "UPDATE articles SET title=?1, summary=?2, content=COALESCE(?3, content), image=COALESCE(?4, image)"
                            + " WHERE feed_id=?5 AND guid=?6 AND (COALESCE(title,'') <> COALESCE(?1,'')"
                            + " OR COALESCE(summary,'') <> COALESCE(?2,'')"
                            + " OR (?4 IS NOT NULL AND COALESCE(image,'') <> ?4)"
                            + " OR (?3 IS NOT NULL AND content IS NULL))");
                    refresh.clearBindings();
                    bind(refresh, 1, a.title);
                    bind(refresh, 2, a.summary);
                    bind(refresh, 3, cap(a.content));
                    bind(refresh, 4, a.image);
                    refresh.bindLong(5, feedId);
                    bind(refresh, 6, a.guid);
                    refresh.executeUpdateDelete();
                }
            }
            if (refresh != null) refresh.close();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        return added;
    }

    private static void bind(android.database.sqlite.SQLiteStatement st, int i, String v) {
        if (v == null) st.bindNull(i);
        else st.bindString(i, v);
    }

    private static Article articleFrom(Cursor c, boolean withContent) {
        Article a = new Article();
        a.id = c.getLong(c.getColumnIndexOrThrow("id"));
        a.feedId = c.getLong(c.getColumnIndexOrThrow("feed_id"));
        a.guid = c.getString(c.getColumnIndexOrThrow("guid"));
        a.link = c.getString(c.getColumnIndexOrThrow("link"));
        a.title = c.getString(c.getColumnIndexOrThrow("title"));
        a.author = c.getString(c.getColumnIndexOrThrow("author"));
        a.published = c.getLong(c.getColumnIndexOrThrow("published"));
        a.summary = c.getString(c.getColumnIndexOrThrow("summary"));
        a.image = c.getString(c.getColumnIndexOrThrow("image"));
        a.read = c.getInt(c.getColumnIndexOrThrow("is_read")) != 0;
        a.saved = c.getInt(c.getColumnIndexOrThrow("saved")) != 0;
        a.feedTitle = c.getString(c.getColumnIndexOrThrow("feed_title"));
        if (a.feedTitle == null || a.feedTitle.length() == 0) {
            a.feedTitle = Util.host(c.getString(c.getColumnIndexOrThrow("feed_url")));
        }
        if (withContent) a.content = c.getString(c.getColumnIndexOrThrow("content"));
        return a;
    }

    /**
     * @param filter   ALL, UNREAD or SAVED
     * @param feedId   &gt;0 limits to one feed
     * @param category non-null limits to a category
     */
    public List<Article> articles(String filter, long feedId, String category, int limit) {
        return articles(filter, feedId, category, null, limit);
    }

    /** Words (one per line) that hide matching articles from the feed and from notifications. */
    public static List<String> mutedWords() {
        List<String> out = new ArrayList<String>();
        String raw = LauncherApp.I.prefs.getString("feed_mute", "");
        for (String w : raw.split("[\\n,]")) {
            w = w.trim().toLowerCase();
            if (w.length() > 0) out.add(w);
        }
        return out;
    }

    static boolean isMuted(Article a, List<String> words) {
        if (words.isEmpty()) return false;
        String hay = ((a.title == null ? "" : a.title) + " " + (a.summary == null ? "" : a.summary)).toLowerCase();
        for (String w : words) if (hay.contains(w)) return true;
        return false;
    }

    private static String like(String w) {
        return "%" + w.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    /** The FROM/WHERE part shared by the article list and its counts. */
    private static String where(String filter, long feedId, String category, String query, List<String> args) {
        StringBuilder sql = new StringBuilder(" FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE 1=1");
        if (UNREAD.equals(filter)) sql.append(" AND a.is_read=0");
        if (UNREAD_KEPT.equals(filter)) {
            StringBuilder ids = new StringBuilder();
            synchronized (kept) {
                for (Long id : kept) {
                    if (ids.length() > 0) ids.append(',');
                    ids.append(id.longValue());
                }
            }
            if (ids.length() == 0) sql.append(" AND a.is_read=0");
            else sql.append(" AND (a.is_read=0 OR a.id IN (").append(ids).append("))");
        }
        if (SAVED.equals(filter)) sql.append(" AND a.saved=1");
        if (feedId > 0) {
            sql.append(" AND a.feed_id=?");
            args.add(String.valueOf(feedId));
        }
        if (category != null) {
            sql.append(" AND f.category=?");
            args.add(category);
        }
        // All leaves muted feeds out; a search, Saved, a category or the feed's own chip still finds them
        boolean searching = query != null && query.trim().length() > 0;
        if (feedId <= 0 && category == null && !searching && !SAVED.equals(filter)) sql.append(" AND f.muted=0");
        if (query != null && query.trim().length() > 0) {
            for (String w : query.trim().split("\\s+")) {
                sql.append(" AND (a.title LIKE ? ESCAPE '\\' OR a.summary LIKE ? ESCAPE '\\' OR a.author LIKE ? ESCAPE '\\' OR f.title LIKE ? ESCAPE '\\')");
                String l = like(w);
                for (int k = 0; k < 4; k++) args.add(l);
            }
        }
        if (!SAVED.equals(filter)) {
            for (String w : mutedWords()) {
                sql.append(" AND NOT (LOWER(COALESCE(a.title,'')) LIKE ? ESCAPE '\\' OR LOWER(COALESCE(a.summary,'')) LIKE ? ESCAPE '\\')");
                String l = like(w);
                args.add(l);
                args.add(l);
            }
        }
        return sql.toString();
    }

    public List<Article> articles(String filter, long feedId, String category, String query, int limit) {
        List<String> args = new ArrayList<String>();
        String sql = "SELECT " + ARTICLE_LIST_COLS + where(filter, feedId, category, query, args)
                + (SAVED.equals(filter) ? " ORDER BY a.saved_at DESC, a.id DESC" : " ORDER BY a.published DESC, a.id DESC") + " LIMIT " + limit;
        List<Article> out = new ArrayList<Article>();
        Cursor c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
        try {
            while (c.moveToNext()) out.add(articleFrom(c, false));
        } finally {
            c.close();
        }
        return out;
    }

    /** How many articles a filter matches, counting no further than {@code cap}. */
    public int countArticles(String filter, long feedId, String category, String query, int cap) {
        List<String> args = new ArrayList<String>();
        String sql = "SELECT COUNT(*) FROM (SELECT 1" + where(filter, feedId, category, query, args) + " LIMIT " + cap + ")";
        Cursor c = getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
        try {
            return c.moveToFirst() ? c.getInt(0) : 0;
        } finally {
            c.close();
        }
    }

    public Article article(long id) {
        Cursor c = getReadableDatabase().rawQuery("SELECT " + ARTICLE_LIST_COLS + ", a.content"
                + " FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.id=?", new String[]{String.valueOf(id)});
        try {
            return c.moveToFirst() ? articleFrom(c, true) : null;
        } finally {
            c.close();
        }
    }

    public void setRead(long id, boolean read) {
        ContentValues v = new ContentValues();
        v.put("is_read", read ? 1 : 0);
        getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
        changed();
    }

    /** Marks articles read without notifying listeners (used while scrolling). */
    public void setReadQuiet(long[] ids) {
        setReadFlag(ids, true);
    }

    public void setSaved(long id, boolean saved) {
        ContentValues v = new ContentValues();
        v.put("saved", saved ? 1 : 0);
        v.put("saved_at", saved ? System.currentTimeMillis() : 0);
        getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
        changed();
    }

    public void updateContent(long id, String content) {
        ContentValues v = new ContentValues();
        v.put("content", cap(content));
        getWritableDatabase().update("articles", v, "id=?", new String[]{String.valueOf(id)});
    }

    public void markAllRead(long feedId, String category) {
        ContentValues v = new ContentValues();
        v.put("is_read", 1);
        SQLiteDatabase db = getWritableDatabase();
        if (feedId > 0) {
            db.update("articles", v, "is_read=0 AND feed_id=?", new String[]{String.valueOf(feedId)});
        } else if (category != null) {
            db.update("articles", v, "is_read=0 AND feed_id IN (SELECT id FROM feeds WHERE category=?)", new String[]{category});
        } else {
            db.update("articles", v, "is_read=0 AND feed_id IN (SELECT id FROM feeds WHERE muted=0)", null);
        }
        changed();
    }

    public org.json.JSONArray exportSaved() throws org.json.JSONException {
        org.json.JSONArray out = new org.json.JSONArray();
        Cursor c = getReadableDatabase().rawQuery("SELECT a.*, f.url AS furl FROM articles a JOIN feeds f ON f.id=a.feed_id"
                + " WHERE a.saved=1", null);
        try {
            while (c.moveToNext()) {
                org.json.JSONObject o = new org.json.JSONObject();
                o.put("feed", c.getString(c.getColumnIndexOrThrow("furl")));
                o.put("guid", c.getString(c.getColumnIndexOrThrow("guid")));
                o.put("link", c.getString(c.getColumnIndexOrThrow("link")));
                o.put("title", c.getString(c.getColumnIndexOrThrow("title")));
                o.put("author", c.getString(c.getColumnIndexOrThrow("author")));
                o.put("published", c.getLong(c.getColumnIndexOrThrow("published")));
                o.put("summary", c.getString(c.getColumnIndexOrThrow("summary")));
                o.put("content", c.getString(c.getColumnIndexOrThrow("content")));
                o.put("image", c.getString(c.getColumnIndexOrThrow("image")));
                o.put("read", c.getInt(c.getColumnIndexOrThrow("is_read")));
                o.put("savedAt", c.getLong(c.getColumnIndexOrThrow("saved_at")));
                out.put(o);
            }
        } finally {
            c.close();
        }
        return out;
    }

    public void importSaved(org.json.JSONArray arr) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String furl = o.optString("feed", "");
                Feed f = feedByUrl(furl);
                if (f == null && furl.startsWith("prism:")) f = feed(savedLinksFeedId());
                if (f == null) continue;
                ContentValues v = new ContentValues();
                v.put("feed_id", f.id);
                v.put("guid", o.optString("guid"));
                v.put("link", o.optString("link", null));
                v.put("title", o.optString("title", null));
                v.put("author", o.optString("author", null));
                v.put("published", o.optLong("published", System.currentTimeMillis()));
                v.put("summary", o.optString("summary", null));
                v.put("content", o.optString("content", null));
                v.put("image", o.optString("image", null));
                v.put("is_read", o.optInt("read", 0));
                v.put("saved", 1);
                v.put("saved_at", o.optLong("savedAt", System.currentTimeMillis()));
                v.put("fetched_at", System.currentTimeMillis());
                long id = db.insertWithOnConflict("articles", null, v, SQLiteDatabase.CONFLICT_IGNORE);
                if (id < 0) {
                    ContentValues u = new ContentValues();
                    u.put("saved", 1);
                    u.put("saved_at", v.getAsLong("saved_at"));
                    db.update("articles", u, "feed_id=? AND guid=?", new String[]{String.valueOf(f.id), o.optString("guid")});
                }
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
        changed();
    }

    /** Drop old unsaved articles. */
    public void trim() {
        SQLiteDatabase db = getWritableDatabase();
        long cutoff = retentionCutoff(System.currentTimeMillis());
        if (cutoff > 0) db.execSQL("DELETE FROM articles WHERE saved=0 AND published > 0 AND published < " + cutoff);
        // keep the newest 300 unsaved articles per feed (one pass with a window function)
        db.execSQL("DELETE FROM articles WHERE id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER"
                + " (PARTITION BY feed_id ORDER BY published DESC, id DESC) AS rn FROM articles WHERE saved=0) WHERE rn > 300)");
    }
}
