package app.personal.launcher;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.database.sqlite.SQLiteStatement;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/* loaded from: classes.dex */
public final class FeedDb extends SQLiteOpenHelper {
    public static final String ALL = "all";
    private static final String ARTICLE_LIST_COLS = "a.id, a.feed_id, a.guid, a.link, a.title, a.author, a.published, a.summary, a.image, a.is_read, a.saved, a.saved_at, a.fetched_at, f.title AS feed_title, f.url AS feed_url";
    static final int MAX_CONTENT = 300000;
    public static final String SAVED = "saved";
    static final String SAVED_LINKS = "prism:saved";
    public static final String UNREAD = "unread";
    public static final String UNREAD_KEPT = "unread_kept";
    private static final Set<Long> kept = Collections.synchronizedSet(new HashSet());
    private final List<Listener> listeners;
    private final Runnable notifier;

    public interface Listener {
        void onFeedDataChanged();
    }

    public FeedDb(Context context) {
        super(context.getApplicationContext(), "feeds.db", (SQLiteDatabase.CursorFactory) null, 2);
        this.listeners = new CopyOnWriteArrayList();
        this.notifier = new Runnable() { // from class: app.personal.launcher.FeedDb.1
            @Override // java.lang.Runnable
            public void run() {
                Iterator it = FeedDb.this.listeners.iterator();
                while (it.hasNext()) {
                    ((Listener) it.next()).onFeedDataChanged();
                }
            }
        };
        setWriteAheadLoggingEnabled(true);
    }

    private static Article articleFrom(Cursor cursor, boolean z) {
        Article article = new Article();
        article.id = cursor.getLong(cursor.getColumnIndexOrThrow("id"));
        article.feedId = cursor.getLong(cursor.getColumnIndexOrThrow("feed_id"));
        article.guid = cursor.getString(cursor.getColumnIndexOrThrow("guid"));
        article.link = cursor.getString(cursor.getColumnIndexOrThrow("link"));
        article.title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
        article.author = cursor.getString(cursor.getColumnIndexOrThrow("author"));
        article.published = cursor.getLong(cursor.getColumnIndexOrThrow("published"));
        article.summary = cursor.getString(cursor.getColumnIndexOrThrow("summary"));
        article.image = cursor.getString(cursor.getColumnIndexOrThrow("image"));
        article.read = cursor.getInt(cursor.getColumnIndexOrThrow("is_read")) != 0;
        article.saved = cursor.getInt(cursor.getColumnIndexOrThrow(SAVED)) != 0;
        article.feedTitle = cursor.getString(cursor.getColumnIndexOrThrow("feed_title"));
        if (article.feedTitle == null || article.feedTitle.length() == 0) {
            article.feedTitle = Util.host(cursor.getString(cursor.getColumnIndexOrThrow("feed_url")));
        }
        if (z) {
            article.content = cursor.getString(cursor.getColumnIndexOrThrow("content"));
        }
        return article;
    }

    private static void bind(SQLiteStatement sQLiteStatement, int i, String str) {
        if (str == null) {
            sQLiteStatement.bindNull(i);
        } else {
            sQLiteStatement.bindString(i, str);
        }
    }

    static String cap(String str) {
        return (str == null || str.length() <= MAX_CONTENT) ? str : str.substring(0, MAX_CONTENT);
    }

    public static boolean clearKept() {
        boolean z = !kept.isEmpty();
        kept.clear();
        return z;
    }

    private static Feed feedFrom(Cursor cursor) {
        Feed feed = new Feed();
        feed.id = cursor.getLong(cursor.getColumnIndexOrThrow("id"));
        feed.url = cursor.getString(cursor.getColumnIndexOrThrow("url"));
        feed.title = cursor.getString(cursor.getColumnIndexOrThrow("title"));
        feed.siteUrl = cursor.getString(cursor.getColumnIndexOrThrow("site_url"));
        feed.category = cursor.getString(cursor.getColumnIndexOrThrow("category"));
        feed.notify = cursor.getInt(cursor.getColumnIndexOrThrow("notify")) != 0;
        feed.etag = cursor.getString(cursor.getColumnIndexOrThrow("etag"));
        feed.lastModified = cursor.getString(cursor.getColumnIndexOrThrow("last_modified"));
        feed.lastFetch = cursor.getLong(cursor.getColumnIndexOrThrow("last_fetch"));
        feed.error = cursor.getString(cursor.getColumnIndexOrThrow("error"));
        feed.iconUrl = cursor.getString(cursor.getColumnIndexOrThrow("icon_url"));
        return feed;
    }

    private List<Feed> feeds(boolean z) {
        SQLiteDatabase readableDatabase = getReadableDatabase();
        Map<Long, Integer> unreadCounts = z ? unreadCounts() : new HashMap();
        ArrayList arrayList = new ArrayList();
        Cursor rawQuery = readableDatabase.rawQuery("SELECT * FROM feeds WHERE url NOT LIKE 'prism:%' ORDER BY COALESCE(category,'') COLLATE NOCASE, COALESCE(title, url) COLLATE NOCASE", null);
        while (rawQuery.moveToNext()) {
            try {
                Feed feedFrom = feedFrom(rawQuery);
                Integer num = unreadCounts.get(Long.valueOf(feedFrom.id));
                feedFrom.unread = num == null ? 0 : num.intValue();
                arrayList.add(feedFrom);
            } finally {
                rawQuery.close();
            }
        }
        return arrayList;
    }

    private static void indexes(SQLiteDatabase sQLiteDatabase) {
        sQLiteDatabase.execSQL("CREATE INDEX IF NOT EXISTS idx_articles_unread ON articles(feed_id) WHERE is_read=0");
        sQLiteDatabase.execSQL("CREATE INDEX IF NOT EXISTS idx_articles_saved ON articles(saved_at DESC) WHERE saved=1");
    }

    static boolean isMuted(Article article, List<String> list) {
        if (list.isEmpty()) {
            return false;
        }
        String lowerCase = ((article.title == null ? "" : article.title) + " " + (article.summary == null ? "" : article.summary)).toLowerCase();
        Iterator<String> it = list.iterator();
        while (it.hasNext()) {
            if (lowerCase.contains(it.next())) {
                return true;
            }
        }
        return false;
    }

    public static void keepVisible(long j) {
        kept.add(Long.valueOf(j));
    }

    private static String like(String str) {
        return "%" + str.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }

    public static List<String> mutedWords() {
        ArrayList arrayList = new ArrayList();
        for (String str : LauncherApp.I.prefs.getString("feed_mute", "").split("[\\n,]")) {
            String lowerCase = str.trim().toLowerCase();
            if (lowerCase.length() > 0) {
                arrayList.add(lowerCase);
            }
        }
        return arrayList;
    }

    static long retentionCutoff(long j) {
        int feedRetentionDays = LauncherApp.I.prefs.feedRetentionDays();
        if (feedRetentionDays <= 0) {
            return 0L;
        }
        return j - (((feedRetentionDays * 24) * 3600) * 1000);
    }

    private void setReadFlag(long[] jArr, boolean z) {
        if (jArr.length == 0) {
            return;
        }
        SQLiteDatabase writableDatabase = getWritableDatabase();
        writableDatabase.beginTransactionNonExclusive();
        int i = 0;
        while (i < jArr.length) {
            try {
                StringBuilder append = new StringBuilder("UPDATE articles SET is_read=").append(z ? 1 : 0).append(" WHERE id IN (");
                int min = Math.min(jArr.length, i + 400);
                int i2 = i;
                while (i2 < min) {
                    append.append(i2 > i ? "," : "").append(jArr[i2]);
                    i2++;
                }
                writableDatabase.execSQL(append.append(')').toString());
                i += 400;
            } finally {
                writableDatabase.endTransaction();
            }
        }
        writableDatabase.setTransactionSuccessful();
    }

    private static String where(String str, long j, String str2, String str3, List<String> list) {
        StringBuilder sb = new StringBuilder(" FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE 1=1");
        if (UNREAD.equals(str)) {
            sb.append(" AND a.is_read=0");
        }
        if (UNREAD_KEPT.equals(str)) {
            StringBuilder sb2 = new StringBuilder();
            synchronized (kept) {
                for (Long l : kept) {
                    if (sb2.length() > 0) {
                        sb2.append(',');
                    }
                    sb2.append(l.longValue());
                }
            }
            if (sb2.length() == 0) {
                sb.append(" AND a.is_read=0");
            } else {
                sb.append(" AND (a.is_read=0 OR a.id IN (").append((CharSequence) sb2).append("))");
            }
        }
        if (SAVED.equals(str)) {
            sb.append(" AND a.saved=1");
        }
        if (j > 0) {
            sb.append(" AND a.feed_id=?");
            list.add(String.valueOf(j));
        }
        if (str2 != null) {
            sb.append(" AND f.category=?");
            list.add(str2);
        }
        if (str3 != null && str3.trim().length() > 0) {
            for (String str4 : str3.trim().split("\\s+")) {
                sb.append(" AND (a.title LIKE ? ESCAPE '\\' OR a.summary LIKE ? ESCAPE '\\' OR a.author LIKE ? ESCAPE '\\' OR f.title LIKE ? ESCAPE '\\')");
                String like = like(str4);
                for (int i = 0; i < 4; i++) {
                    list.add(like);
                }
            }
        }
        if (!SAVED.equals(str)) {
            for (String str5 : mutedWords()) {
                sb.append(" AND NOT (LOWER(COALESCE(a.title,'')) LIKE ? ESCAPE '\\' OR LOWER(COALESCE(a.summary,'')) LIKE ? ESCAPE '\\')");
                String like2 = like(str5);
                list.add(like2);
                list.add(like2);
            }
        }
        return sb.toString();
    }

    public long addFeed(String str, String str2, String str3, String str4, String str5) {
        Feed feedByUrl = feedByUrl(str);
        if (feedByUrl != null) {
            return feedByUrl.id;
        }
        ContentValues contentValues = new ContentValues();
        contentValues.put("url", str);
        contentValues.put("title", str2);
        contentValues.put("site_url", str3);
        contentValues.put("category", str4);
        contentValues.put("icon_url", str5);
        long insert = getWritableDatabase().insert(FeedSync.CHANNEL, null, contentValues);
        changed();
        return insert;
    }

    public void addListener(Listener listener) {
        this.listeners.add(listener);
    }

    public Article article(long j) {
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT a.id, a.feed_id, a.guid, a.link, a.title, a.author, a.published, a.summary, a.image, a.is_read, a.saved, a.saved_at, a.fetched_at, f.title AS feed_title, f.url AS feed_url, a.content FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.id=?", new String[]{String.valueOf(j)});
        try {
            return rawQuery.moveToFirst() ? articleFrom(rawQuery, true) : null;
        } finally {
            rawQuery.close();
        }
    }

    public List<Article> articles(String str, long j, String str2, int i) {
        return articles(str, j, str2, null, i);
    }

    public List<Article> articles(String str, long j, String str2, String str3, int i) {
        ArrayList arrayList = new ArrayList();
        String str4 = "SELECT a.id, a.feed_id, a.guid, a.link, a.title, a.author, a.published, a.summary, a.image, a.is_read, a.saved, a.saved_at, a.fetched_at, f.title AS feed_title, f.url AS feed_url" + where(str, j, str2, str3, arrayList) + (SAVED.equals(str) ? " ORDER BY a.saved_at DESC, a.id DESC" : " ORDER BY a.published DESC, a.id DESC") + " LIMIT " + i;
        ArrayList arrayList2 = new ArrayList();
        Cursor rawQuery = getReadableDatabase().rawQuery(str4, (String[]) arrayList.toArray(new String[0]));
        while (rawQuery.moveToNext()) {
            try {
                arrayList2.add(articleFrom(rawQuery, false));
            } finally {
                rawQuery.close();
            }
        }
        return arrayList2;
    }

    public List<String> categories() {
        ArrayList arrayList = new ArrayList();
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT DISTINCT category FROM feeds WHERE category IS NOT NULL AND category<>'' ORDER BY category COLLATE NOCASE", null);
        while (rawQuery.moveToNext()) {
            try {
                arrayList.add(rawQuery.getString(0));
            } finally {
                rawQuery.close();
            }
        }
        return arrayList;
    }

    public void changed() {
        LauncherApp.I.main.removeCallbacks(this.notifier);
        LauncherApp.I.main.postDelayed(this.notifier, 40L);
    }

    public int countArticles(String str, long j, String str2, String str3, int i) {
        ArrayList arrayList = new ArrayList();
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM (SELECT 1" + where(str, j, str2, str3, arrayList) + " LIMIT " + i + ")", (String[]) arrayList.toArray(new String[0]));
        try {
            return rawQuery.moveToFirst() ? rawQuery.getInt(0) : 0;
        } finally {
            rawQuery.close();
        }
    }

    public void deleteFeed(long j) {
        long savedLinksFeedId = savedLinksFeedId();
        SQLiteDatabase writableDatabase = getWritableDatabase();
        writableDatabase.beginTransactionNonExclusive();
        if (savedLinksFeedId > 0 && savedLinksFeedId != j) {
            try {
                writableDatabase.execSQL("UPDATE OR IGNORE articles SET feed_id=" + savedLinksFeedId + " WHERE feed_id=" + j + " AND saved=1");
            } catch (Throwable th) {
                writableDatabase.endTransaction();
                throw th;
            }
        }
        writableDatabase.delete(FeedSync.CHANNEL, "id=?", new String[]{String.valueOf(j)});
        writableDatabase.setTransactionSuccessful();
        writableDatabase.endTransaction();
        changed();
    }

    public JSONArray exportSaved() throws JSONException {
        JSONArray jSONArray = new JSONArray();
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT a.*, f.url AS furl FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.saved=1", null);
        while (rawQuery.moveToNext()) {
            try {
                JSONObject jSONObject = new JSONObject();
                jSONObject.put("feed", rawQuery.getString(rawQuery.getColumnIndexOrThrow("furl")));
                jSONObject.put("guid", rawQuery.getString(rawQuery.getColumnIndexOrThrow("guid")));
                jSONObject.put("link", rawQuery.getString(rawQuery.getColumnIndexOrThrow("link")));
                jSONObject.put("title", rawQuery.getString(rawQuery.getColumnIndexOrThrow("title")));
                jSONObject.put("author", rawQuery.getString(rawQuery.getColumnIndexOrThrow("author")));
                jSONObject.put("published", rawQuery.getLong(rawQuery.getColumnIndexOrThrow("published")));
                jSONObject.put("summary", rawQuery.getString(rawQuery.getColumnIndexOrThrow("summary")));
                jSONObject.put("content", rawQuery.getString(rawQuery.getColumnIndexOrThrow("content")));
                jSONObject.put("image", rawQuery.getString(rawQuery.getColumnIndexOrThrow("image")));
                jSONObject.put("read", rawQuery.getInt(rawQuery.getColumnIndexOrThrow("is_read")));
                jSONObject.put("savedAt", rawQuery.getLong(rawQuery.getColumnIndexOrThrow("saved_at")));
                jSONArray.put(jSONObject);
            } finally {
                rawQuery.close();
            }
        }
        return jSONArray;
    }

    public Feed feed(long j) {
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT * FROM feeds WHERE id=?", new String[]{String.valueOf(j)});
        try {
            return rawQuery.moveToFirst() ? feedFrom(rawQuery) : null;
        } finally {
            rawQuery.close();
        }
    }

    public Feed feedByUrl(String str) {
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT * FROM feeds WHERE url=?", new String[]{str});
        try {
            return rawQuery.moveToFirst() ? feedFrom(rawQuery) : null;
        } finally {
            rawQuery.close();
        }
    }

    public int feedCount() {
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT COUNT(*) FROM feeds WHERE url NOT LIKE 'prism:%'", null);
        try {
            return rawQuery.moveToFirst() ? rawQuery.getInt(0) : 0;
        } finally {
            rawQuery.close();
        }
    }

    public List<Feed> feeds() {
        return feeds(false);
    }

    public List<Feed> feedsWithUnread() {
        return feeds(true);
    }

    public void fillLink(long j, String str, String str2, String str3, String str4, String str5) {
        ContentValues contentValues = new ContentValues();
        if (str != null && str.length() > 0) {
            contentValues.put("title", str);
        }
        if (str2 != null) {
            contentValues.put("summary", str2);
        }
        if (str3 != null) {
            contentValues.put("content", cap(str3));
        }
        if (str4 != null) {
            contentValues.put("image", str4);
        }
        if (str5 != null) {
            contentValues.put("author", str5);
        }
        if (contentValues.size() == 0) {
            return;
        }
        getWritableDatabase().update("articles", contentValues, "id=?", new String[]{String.valueOf(j)});
        changed();
    }

    public boolean hasFeeds() {
        boolean z = false;
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT EXISTS(SELECT 1 FROM feeds WHERE url NOT LIKE 'prism:%')", null);
        try {
            if (rawQuery.moveToFirst()) {
                if (rawQuery.getInt(0) != 0) {
                    z = true;
                }
            }
            return z;
        } finally {
            rawQuery.close();
        }
    }

    public void importSaved(JSONArray jSONArray) {
        SQLiteDatabase writableDatabase = getWritableDatabase();
        writableDatabase.beginTransaction();
        for (int i = 0; i < jSONArray.length(); i++) {
            try {
                JSONObject optJSONObject = jSONArray.optJSONObject(i);
                if (optJSONObject != null) {
                    String optString = optJSONObject.optString("feed", "");
                    Feed feedByUrl = feedByUrl(optString);
                    if (feedByUrl == null && optString.startsWith("prism:")) {
                        feedByUrl = feed(savedLinksFeedId());
                    }
                    if (feedByUrl != null) {
                        ContentValues contentValues = new ContentValues();
                        contentValues.put("feed_id", Long.valueOf(feedByUrl.id));
                        contentValues.put("guid", optJSONObject.optString("guid"));
                        contentValues.put("link", optJSONObject.optString("link", null));
                        contentValues.put("title", optJSONObject.optString("title", null));
                        contentValues.put("author", optJSONObject.optString("author", null));
                        contentValues.put("published", Long.valueOf(optJSONObject.optLong("published", System.currentTimeMillis())));
                        contentValues.put("summary", optJSONObject.optString("summary", null));
                        contentValues.put("content", optJSONObject.optString("content", null));
                        contentValues.put("image", optJSONObject.optString("image", null));
                        contentValues.put("is_read", Integer.valueOf(optJSONObject.optInt("read", 0)));
                        contentValues.put(SAVED, (Integer) 1);
                        contentValues.put("saved_at", Long.valueOf(optJSONObject.optLong("savedAt", System.currentTimeMillis())));
                        contentValues.put("fetched_at", Long.valueOf(System.currentTimeMillis()));
                        if (writableDatabase.insertWithOnConflict("articles", null, contentValues, 4) < 0) {
                            ContentValues contentValues2 = new ContentValues();
                            contentValues2.put(SAVED, (Integer) 1);
                            contentValues2.put("saved_at", contentValues.getAsLong("saved_at"));
                            writableDatabase.update("articles", contentValues2, "feed_id=? AND guid=?", new String[]{String.valueOf(feedByUrl.id), optJSONObject.optString("guid")});
                        }
                    }
                }
            } catch (Throwable th) {
                writableDatabase.endTransaction();
                throw th;
            }
        }
        writableDatabase.setTransactionSuccessful();
        writableDatabase.endTransaction();
        changed();
    }

    public List<Article> insertArticles(long j, List<Article> list) {
        SQLiteStatement sQLiteStatement;
        ArrayList arrayList = new ArrayList();
        SQLiteDatabase writableDatabase = getWritableDatabase();
        long currentTimeMillis = System.currentTimeMillis();
        writableDatabase.beginTransaction();
        try {
            long retentionCutoff = retentionCutoff(currentTimeMillis);
            List<String> mutedWords = mutedWords();
            SQLiteStatement sQLiteStatement2 = null;
            for (Article article : list) {
                if (retentionCutoff <= 0 || article.published <= 0 || article.published >= retentionCutoff) {
                    if (!isMuted(article, mutedWords)) {
                        ContentValues contentValues = new ContentValues();
                        contentValues.put("feed_id", Long.valueOf(j));
                        contentValues.put("guid", article.guid);
                        contentValues.put("link", article.link);
                        contentValues.put("title", article.title);
                        contentValues.put("author", article.author);
                        contentValues.put("published", Long.valueOf(article.published > 0 ? article.published : currentTimeMillis));
                        contentValues.put("summary", article.summary);
                        contentValues.put("content", cap(article.content));
                        contentValues.put("image", article.image);
                        contentValues.put("fetched_at", Long.valueOf(currentTimeMillis));
                        long insertWithOnConflict = writableDatabase.insertWithOnConflict("articles", null, contentValues, 4);
                        if (insertWithOnConflict > 0) {
                            article.id = insertWithOnConflict;
                            article.feedId = j;
                            arrayList.add(article);
                            sQLiteStatement = sQLiteStatement2;
                        } else {
                            if (sQLiteStatement2 == null) {
                                sQLiteStatement2 = writableDatabase.compileStatement("UPDATE articles SET title=?1, summary=?2, content=COALESCE(?3, content), image=COALESCE(?4, image) WHERE feed_id=?5 AND guid=?6 AND (COALESCE(title,'') <> COALESCE(?1,'') OR COALESCE(summary,'') <> COALESCE(?2,'') OR (?4 IS NOT NULL AND COALESCE(image,'') <> ?4) OR (?3 IS NOT NULL AND content IS NULL))");
                            }
                            sQLiteStatement2.clearBindings();
                            bind(sQLiteStatement2, 1, article.title);
                            bind(sQLiteStatement2, 2, article.summary);
                            bind(sQLiteStatement2, 3, cap(article.content));
                            bind(sQLiteStatement2, 4, article.image);
                            sQLiteStatement2.bindLong(5, j);
                            bind(sQLiteStatement2, 6, article.guid);
                            sQLiteStatement2.executeUpdateDelete();
                            sQLiteStatement = sQLiteStatement2;
                        }
                        sQLiteStatement2 = sQLiteStatement;
                    }
                }
            }
            if (sQLiteStatement2 != null) {
                sQLiteStatement2.close();
            }
            writableDatabase.setTransactionSuccessful();
            return arrayList;
        } finally {
            writableDatabase.endTransaction();
        }
    }

    public void markAllRead(long j, String str) {
        ContentValues contentValues = new ContentValues();
        contentValues.put("is_read", (Integer) 1);
        SQLiteDatabase writableDatabase = getWritableDatabase();
        if (j > 0) {
            writableDatabase.update("articles", contentValues, "is_read=0 AND feed_id=?", new String[]{String.valueOf(j)});
        } else if (str != null) {
            writableDatabase.update("articles", contentValues, "is_read=0 AND feed_id IN (SELECT id FROM feeds WHERE category=?)", new String[]{str});
        } else {
            writableDatabase.update("articles", contentValues, "is_read=0", null);
        }
        changed();
    }

    public void markRead(long[] jArr) {
        setReadFlag(jArr, true);
        changed();
    }

    public long newestArticleId() {
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT MAX(a.id) FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE f.url NOT LIKE 'prism:%' AND a.is_read=0", null);
        try {
            return rawQuery.moveToFirst() ? rawQuery.getLong(0) : 0L;
        } finally {
            rawQuery.close();
        }
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onConfigure(SQLiteDatabase sQLiteDatabase) {
        sQLiteDatabase.setForeignKeyConstraintsEnabled(true);
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onCreate(SQLiteDatabase sQLiteDatabase) {
        sQLiteDatabase.execSQL("CREATE TABLE feeds (id INTEGER PRIMARY KEY AUTOINCREMENT, url TEXT NOT NULL UNIQUE, title TEXT, site_url TEXT, category TEXT, notify INTEGER NOT NULL DEFAULT 0, etag TEXT, last_modified TEXT, last_fetch INTEGER NOT NULL DEFAULT 0, error TEXT, icon_url TEXT, position INTEGER NOT NULL DEFAULT 0)");
        sQLiteDatabase.execSQL("CREATE TABLE articles (id INTEGER PRIMARY KEY AUTOINCREMENT, feed_id INTEGER NOT NULL, guid TEXT NOT NULL, link TEXT, title TEXT, author TEXT, published INTEGER NOT NULL, summary TEXT, content TEXT, image TEXT, is_read INTEGER NOT NULL DEFAULT 0, saved INTEGER NOT NULL DEFAULT 0, saved_at INTEGER NOT NULL DEFAULT 0, fetched_at INTEGER NOT NULL, UNIQUE(feed_id, guid), FOREIGN KEY(feed_id) REFERENCES feeds(id) ON DELETE CASCADE)");
        sQLiteDatabase.execSQL("CREATE INDEX idx_articles_pub ON articles(published DESC)");
        sQLiteDatabase.execSQL("CREATE INDEX idx_articles_feed ON articles(feed_id, published DESC)");
        indexes(sQLiteDatabase);
    }

    @Override // android.database.sqlite.SQLiteOpenHelper
    public void onUpgrade(SQLiteDatabase sQLiteDatabase, int i, int i2) {
        if (i < 2) {
            indexes(sQLiteDatabase);
        }
    }

    public void removeListener(Listener listener) {
        this.listeners.remove(listener);
    }

    public void renameCategory(String str, String str2) {
        SQLiteDatabase writableDatabase = getWritableDatabase();
        ContentValues contentValues = new ContentValues();
        if (str2 == null || str2.trim().length() == 0) {
            contentValues.putNull("category");
        } else {
            contentValues.put("category", str2.trim());
        }
        writableDatabase.update(FeedSync.CHANNEL, contentValues, "category=?", new String[]{str});
        changed();
    }

    public void renameFeed(long j, String str, String str2) {
        ContentValues contentValues = new ContentValues();
        contentValues.put("title", str);
        contentValues.put("category", str2);
        getWritableDatabase().update(FeedSync.CHANNEL, contentValues, "id=?", new String[]{String.valueOf(j)});
        changed();
    }

    public long saveLink(String str, String str2) {
        long savedLinksFeedId = savedLinksFeedId();
        SQLiteDatabase writableDatabase = getWritableDatabase();
        long currentTimeMillis = System.currentTimeMillis();
        ContentValues contentValues = new ContentValues();
        contentValues.put("feed_id", Long.valueOf(savedLinksFeedId));
        contentValues.put("guid", str);
        contentValues.put("link", str);
        contentValues.put("title", str2);
        contentValues.put("published", Long.valueOf(currentTimeMillis));
        contentValues.put("fetched_at", Long.valueOf(currentTimeMillis));
        contentValues.put(SAVED, (Integer) 1);
        contentValues.put("saved_at", Long.valueOf(currentTimeMillis));
        contentValues.put("is_read", (Integer) 1);
        long insertWithOnConflict = writableDatabase.insertWithOnConflict("articles", null, contentValues, 4);
        if (insertWithOnConflict < 0) {
            ContentValues contentValues2 = new ContentValues();
            contentValues2.put(SAVED, (Integer) 1);
            contentValues2.put("saved_at", Long.valueOf(currentTimeMillis));
            writableDatabase.update("articles", contentValues2, "feed_id=? AND guid=?", new String[]{String.valueOf(savedLinksFeedId), str});
            Cursor rawQuery = writableDatabase.rawQuery("SELECT id FROM articles WHERE feed_id=? AND guid=?", new String[]{String.valueOf(savedLinksFeedId), str});
            try {
                insertWithOnConflict = rawQuery.moveToFirst() ? rawQuery.getLong(0) : -1L;
            } finally {
                rawQuery.close();
            }
        }
        changed();
        return insertWithOnConflict;
    }

    public synchronized long savedLinksFeedId() {
        long insert;
        Feed feedByUrl = feedByUrl(SAVED_LINKS);
        if (feedByUrl != null) {
            insert = feedByUrl.id;
        } else {
            ContentValues contentValues = new ContentValues();
            contentValues.put("url", SAVED_LINKS);
            contentValues.put("title", "Saved links");
            insert = getWritableDatabase().insert(FeedSync.CHANNEL, null, contentValues);
        }
        return insert;
    }

    public void setFeedError(long j, String str) {
        ContentValues contentValues = new ContentValues();
        contentValues.put("error", str);
        contentValues.put("last_fetch", Long.valueOf(System.currentTimeMillis()));
        getWritableDatabase().update(FeedSync.CHANNEL, contentValues, "id=?", new String[]{String.valueOf(j)});
    }

    public void setNotify(long j, boolean z) {
        ContentValues contentValues = new ContentValues();
        contentValues.put("notify", Integer.valueOf(z ? 1 : 0));
        getWritableDatabase().update(FeedSync.CHANNEL, contentValues, "id=?", new String[]{String.valueOf(j)});
        changed();
    }

    public void setRead(long j, boolean z) {
        ContentValues contentValues = new ContentValues();
        contentValues.put("is_read", Integer.valueOf(z ? 1 : 0));
        getWritableDatabase().update("articles", contentValues, "id=?", new String[]{String.valueOf(j)});
        changed();
    }

    public void setReadQuiet(long[] jArr) {
        setReadFlag(jArr, true);
    }

    public void setSaved(long j, boolean z) {
        ContentValues contentValues = new ContentValues();
        contentValues.put(SAVED, Integer.valueOf(z ? 1 : 0));
        contentValues.put("saved_at", Long.valueOf(z ? System.currentTimeMillis() : 0L));
        getWritableDatabase().update("articles", contentValues, "id=?", new String[]{String.valueOf(j)});
        changed();
    }

    public void setUnread(long[] jArr) {
        setReadFlag(jArr, false);
        changed();
    }

    public void trim() {
        SQLiteDatabase writableDatabase = getWritableDatabase();
        long retentionCutoff = retentionCutoff(System.currentTimeMillis());
        if (retentionCutoff > 0) {
            writableDatabase.execSQL("DELETE FROM articles WHERE saved=0 AND published > 0 AND published < " + retentionCutoff);
        }
        writableDatabase.execSQL("DELETE FROM articles WHERE id IN (SELECT id FROM (SELECT id, ROW_NUMBER() OVER (PARTITION BY feed_id ORDER BY published DESC, id DESC) AS rn FROM articles WHERE saved=0) WHERE rn > 300)");
    }

    public Map<Long, Integer> unreadCounts() {
        HashMap hashMap = new HashMap();
        Cursor rawQuery = getReadableDatabase().rawQuery("SELECT feed_id, COUNT(*) FROM articles WHERE is_read=0 GROUP BY feed_id", null);
        while (rawQuery.moveToNext()) {
            try {
                hashMap.put(Long.valueOf(rawQuery.getLong(0)), Integer.valueOf(rawQuery.getInt(1)));
            } finally {
                rawQuery.close();
            }
        }
        return hashMap;
    }

    public long[] unreadIds(long j, String str) {
        String str2 = "SELECT a.id FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.is_read=0";
        String[] strArr = null;
        if (j > 0) {
            str2 = "SELECT a.id FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.is_read=0 AND a.feed_id=?";
            strArr = new String[]{String.valueOf(j)};
        } else if (str != null) {
            str2 = "SELECT a.id FROM articles a JOIN feeds f ON f.id=a.feed_id WHERE a.is_read=0 AND f.category=?";
            strArr = new String[]{str};
        }
        Cursor rawQuery = getReadableDatabase().rawQuery(str2, strArr);
        try {
            long[] jArr = new long[rawQuery.getCount()];
            int i = 0;
            while (rawQuery.moveToNext()) {
                int i2 = i + 1;
                jArr[i] = rawQuery.getLong(0);
                i = i2;
            }
            return jArr;
        } finally {
            rawQuery.close();
        }
    }

    public void updateContent(long j, String str) {
        ContentValues contentValues = new ContentValues();
        contentValues.put("content", cap(str));
        getWritableDatabase().update("articles", contentValues, "id=?", new String[]{String.valueOf(j)});
    }

    public void updateFeedFetch(long j, String str, String str2, String str3, String str4, String str5, String str6) {
        ContentValues contentValues = new ContentValues();
        if (str != null && str.length() > 0) {
            contentValues.put("title", str);
        }
        if (str2 != null) {
            contentValues.put("site_url", str2);
        }
        if (str3 != null) {
            contentValues.put("icon_url", str3);
        }
        contentValues.put("etag", str4);
        contentValues.put("last_modified", str5);
        contentValues.put("last_fetch", Long.valueOf(System.currentTimeMillis()));
        contentValues.put("error", str6);
        getWritableDatabase().update(FeedSync.CHANNEL, contentValues, "id=?", new String[]{String.valueOf(j)});
    }
}
