package app.personal.launcher;

import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Name index of user-chosen folders (granted through the system picker, no broad storage access). */
public final class FileIndex {
    private FileIndex() {}

    public static final class Doc {
        public String name, mime;
        public Uri uri;
        public long modified, size;
        public String lower, root;
    }

    private static volatile List<Doc> docs = new ArrayList<Doc>();
    private static final java.util.Map<String, Long> rootTimes = new java.util.HashMap<>(); // guarded by diskLock
    private static final java.util.Set<String> dirty = java.util.Collections.synchronizedSet(new java.util.HashSet<String>());
    private static final java.util.Map<String, android.database.ContentObserver> observers = new java.util.HashMap<>(); // scanner only
    private static volatile java.lang.ref.WeakReference<Runnable> listener = new java.lang.ref.WeakReference<Runnable>(null);
    static void listen(Runnable r) { listener = new java.lang.ref.WeakReference<Runnable>(r); }
    private static void changed() { LauncherApp.I.main.post(new Runnable() { public void run() { Runnable r = listener.get(); if (r != null) r.run(); } }); }
    private static void observe(Context c, List<String> roots) {
        java.util.Iterator<java.util.Map.Entry<String, android.database.ContentObserver>> it = observers.entrySet().iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<String, android.database.ContentObserver> e = it.next();
            if (!roots.contains(e.getKey())) { try { c.getContentResolver().unregisterContentObserver(e.getValue()); } catch (Exception ignored) {} dirty.remove(e.getKey()); it.remove(); }
        }
        for (final String root : roots) if (!observers.containsKey(root)) {
            android.database.ContentObserver o = new android.database.ContentObserver(null) { @Override public void onChange(boolean self) { dirty.add(root); } };
            try {
                Uri u = Uri.parse(root); String id = DocumentsContract.getTreeDocumentId(u);
                c.getContentResolver().registerContentObserver(DocumentsContract.buildDocumentUriUsingTree(u, id), true, o);
                c.getContentResolver().registerContentObserver(DocumentsContract.buildChildDocumentsUriUsingTree(u, id), true, o);
                observers.put(root, o);
            } catch (Exception ignored) { try { c.getContentResolver().unregisterContentObserver(o); } catch (Exception ignored2) {} }
        }
    }
    private static volatile boolean building;
    private static volatile boolean loaded;
    private static final Object diskLock = new Object();
    private static final java.util.concurrent.ExecutorService scanner = java.util.concurrent.Executors.newSingleThreadExecutor(LauncherApp.backgroundThreads("file-index"));
    private static long age(Context c) {
        android.os.PowerManager pm = (android.os.PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return (pm != null && (pm.isPowerSaveMode() || (android.os.Build.VERSION.SDK_INT >= 29 && pm.getCurrentThermalStatus() >= android.os.PowerManager.THERMAL_STATUS_MODERATE)) ? 6 : 1) * 3600000L;
    }
    private static android.util.AtomicFile cache(Context c) {
        return new android.util.AtomicFile(new java.io.File(c.getCacheDir(), "file-index-v2.json"));
    }
    private static List<String> permitted(Context c) {
        List<String> out = roots();
        java.util.Set<String> held = new java.util.HashSet<String>();
        for (android.content.UriPermission p : c.getContentResolver().getPersistedUriPermissions()) if (p.isReadPermission()) held.add(p.getUri().toString());
        out.retainAll(held); return out;
    }
    private static void loadCache(Context c) {
        if (loaded) return;
        synchronized (diskLock) {
            if (loaded) return;
            try {
                org.json.JSONObject o = new org.json.JSONObject(new String(cache(c).readFully(), java.nio.charset.StandardCharsets.UTF_8));
                List<String> allowed = permitted(c);
                org.json.JSONObject times = o.getJSONObject("times");
                java.util.Map<String, Long> savedTimes = new java.util.HashMap<>();
                for (String root : allowed) if (times.has(root)) savedTimes.put(root, times.optLong(root));
                org.json.JSONArray a = o.getJSONArray("docs");
                List<Doc> out = new ArrayList<Doc>();
                for (int i = 0; i < a.length(); i++) {
                    org.json.JSONArray v = a.getJSONArray(i); Doc d = new Doc();
                    d.name = v.getString(0); d.lower = d.name.toLowerCase(Locale.ROOT); d.mime = v.getString(1); d.uri = Uri.parse(v.getString(2)); d.modified = v.getLong(3); d.size = v.getLong(4); d.root = v.getString(5); if (allowed.contains(d.root)) out.add(d);
                }
                docs = out; rootTimes.clear(); rootTimes.putAll(savedTimes);
            } catch (Exception ignored) {} finally { loaded = true; }
        }
    }
    private static void saveCache(Context c, java.util.Map<String, Long> times, List<Doc> list) {
        android.util.AtomicFile file = cache(c); java.io.FileOutputStream out = null;
        try {
            org.json.JSONArray a = new org.json.JSONArray();
            for (Doc d : list) a.put(new org.json.JSONArray().put(d.name).put(d.mime == null ? "application/octet-stream" : d.mime).put(d.uri.toString()).put(d.modified).put(d.size).put(d.root));
            org.json.JSONObject o = new org.json.JSONObject().put("times", new org.json.JSONObject(times)).put("docs", a);
            out = file.startWrite(); out.write(o.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8)); file.finishWrite(out);
        } catch (Exception e) { if (out != null) file.failWrite(out); }
    }

    public static List<String> roots() {
        String s = LauncherApp.I.prefs.getString("file_roots", "");
        List<String> out = new ArrayList<String>();
        for (String p : s.split("\n")) if (p.length() > 0) out.add(p);
        return out;
    }

    private static void saveRoots(List<String> l) {
        StringBuilder sb = new StringBuilder();
        for (String r : l) sb.append(r).append('\n');
        LauncherApp.I.prefs.putString("file_roots", sb.toString());
    }

    public static void addRoot(Context c, Uri tree) {
        try {
            c.getContentResolver().takePersistableUriPermission(tree, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        List<String> r = roots();
        if (!r.contains(tree.toString())) r.add(tree.toString());
        saveRoots(r);
        rebuild(c);
    }

    public static void removeRoot(Context c, String tree) {
        List<String> r = roots();
        r.remove(tree);
        saveRoots(r);
        List<Doc> kept = new ArrayList<Doc>(); for (Doc d : docs) if (!tree.equals(d.root)) kept.add(d); docs = kept;
        try {
            c.getContentResolver().releasePersistableUriPermission(Uri.parse(tree), Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (Exception ignored) {
        }
        rebuild(c);
    }

    public static String label(String tree) {
        try {
            String id = DocumentsContract.getTreeDocumentId(Uri.parse(tree));
            int i = id.indexOf(':');
            String path = i >= 0 ? id.substring(i + 1) : id;
            return path.length() == 0 ? "Internal storage" : path;
        } catch (Exception e) {
            return tree;
        }
    }

    public static void ensureFresh(Context c) { schedule(c, false); }
    public static void rebuild(Context c) { schedule(c, true); }
    private static volatile boolean again, forceAgain;
    private static synchronized void schedule(final Context c, boolean force) {
        if (building) { if (force) { again = true; forceAgain = true; } return; }
        building = true;
        final Context app = c.getApplicationContext();
        final boolean initialForce = force;
        scanner.execute(new Runnable() { public void run() {
            boolean forced = initialForce, finished = false;
            try {
                loadCache(app);
                for (;;) {
                    again = false;
                    List<String> current = permitted(app);
                    observe(app, current);
                    List<Doc> old = docs, out = new ArrayList<Doc>();
                    java.util.Map<String, Long> times;
                    synchronized (diskLock) { times = new java.util.HashMap<>(rootTimes); }
                    boolean rootsChanged = times.keySet().retainAll(current);
                    long now = System.currentTimeMillis();
                    boolean touched = false;
                    for (String root : current) {
                        long last = times.containsKey(root) ? times.get(root) : 0;
                        boolean due = forced || last <= 0 || now < last || now - last >= age(app) || (dirty.contains(root) && now - last >= 30000L);
                        if (due && out.size() < 40000) {
                            dirty.remove(root);
                            List<Doc> fresh = new ArrayList<Doc>();
                            boolean ok = crawl(app.getContentResolver(), Uri.parse(root), fresh, 40000 - out.size());
                            if (ok && !again) { out.addAll(fresh); times.put(root, now); touched = true; continue; }
                            dirty.add(root);
                        }
                        for (Doc d : old) if (root.equals(d.root) && out.size() < 40000) out.add(d);
                        if (again) break;
                    }
                    List<String> latest = permitted(app);
                    boolean changedSet = rootsChanged || touched || out.size() != old.size();
                    synchronized (FileIndex.class) {
                        if (again || !current.equals(latest)) { forced |= forceAgain; forceAgain = false; continue; }
                        docs = out;
                        synchronized (diskLock) { rootTimes.clear(); rootTimes.putAll(times); }
                    }
                    if (changedSet) { saveCache(app, times, out); changed(); }
                    synchronized (FileIndex.class) {
                        if (again) { forced |= forceAgain; forceAgain = false; continue; }
                        building = false; forceAgain = false; finished = true; return;
                    }
                }
            } catch (Exception ignored) {} finally { if (!finished) synchronized (FileIndex.class) { building = false; } }
        } });
    }

    private static boolean crawl(ContentResolver cr, Uri tree, List<Doc> out, int limit) {
        List<String> queue = new ArrayList<String>();
        List<Integer> depth = new ArrayList<Integer>();
        queue.add(DocumentsContract.getTreeDocumentId(tree));
        depth.add(0);
        String[] proj = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE};
        int head = 0;
        while (head < queue.size() && out.size() < limit && !again) {
            String id = queue.get(head);
            int d = depth.get(head);
            head++;
            Cursor c = null;
            try {
                c = cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, id), proj, null, null, null);
                if (c == null) return false;
                while (out.size() < limit && !again && c.moveToNext()) {
                    String cid = c.getString(0), name = c.getString(1), mime = c.getString(2);
                    if (name == null) continue;
                    if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                        if (d < 8 && !name.startsWith(".")) {
                            queue.add(cid);
                            depth.add(d + 1);
                        }
                        continue;
                    }
                    if (name.startsWith(".")) continue;
                    Doc doc = new Doc();
                    doc.name = name;
                    doc.lower = name.toLowerCase(Locale.ROOT);
                    doc.mime = mime;
                    doc.uri = DocumentsContract.buildDocumentUriUsingTree(tree, cid); doc.root = tree.toString();
                    doc.modified = c.getLong(3);
                    doc.size = c.getLong(4);
                    out.add(doc);
                }
            } catch (Exception ignored) { return false;
            } finally {
                if (c != null) c.close();
            }
        }
        return !again;
    }

    public static List<Doc> search(String q, int limit) {
        Context ctx = LauncherApp.I;
        loadCache(ctx);
        java.util.Set<String> allowed = new java.util.HashSet<>(permitted(ctx));
        String ql = q.toLowerCase(Locale.ROOT);
        List<Doc> starts = new ArrayList<Doc>(), contains = new ArrayList<Doc>();
        for (Doc d : docs) {
            if (!allowed.contains(d.root)) continue;
            if (d.lower.startsWith(ql)) starts.add(d);
            else if (d.lower.contains(ql)) contains.add(d);

        }
        java.util.Comparator<Doc> byDate = new java.util.Comparator<Doc>() {
            @Override
            public int compare(Doc a, Doc b) {
                return a.modified < b.modified ? 1 : (a.modified > b.modified ? -1 : 0);
            }
        };
        java.util.Collections.sort(starts, byDate);
        java.util.Collections.sort(contains, byDate);
        starts.addAll(contains);
        return starts.size() > limit ? new ArrayList<Doc>(starts.subList(0, limit)) : starts;
    }

    public static String readable(long bytes) {
        if (bytes <= 0) return "";
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return (bytes / 1024) + " KB";
        if (bytes < 1024L * 1024 * 1024) return String.format(Locale.US, "%.1f MB", bytes / 1048576.0);
        return String.format(Locale.US, "%.1f GB", bytes / 1073741824.0);
    }
}
