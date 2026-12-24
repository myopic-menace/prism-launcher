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
        public String lower;
    }

    private static volatile List<Doc> docs = new ArrayList<Doc>();
    private static volatile long builtAt;
    private static volatile boolean building;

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

    public static void ensureFresh(Context c) {
        if (roots().isEmpty()) {
            docs = new ArrayList<Doc>();
            return;
        }
        if (System.currentTimeMillis() - builtAt > 10 * 60 * 1000L) rebuild(c);
    }

    private static volatile boolean again;

    public static void rebuild(final Context c) {
        if (building) {
            // folders changed mid-crawl: crawl again when this one finishes
            again = true;
            return;
        }
        building = true;
        final Context app = c.getApplicationContext();
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                do {
                    again = false;
                    List<Doc> out = new ArrayList<Doc>();
                    for (String r : roots()) {
                        try {
                            crawl(app.getContentResolver(), Uri.parse(r), out);
                        } catch (Exception ignored) { // this folder is gone; the others still count
                        }
                    }
                    docs = out;
                    builtAt = System.currentTimeMillis();
                } while (again);
                building = false;
                if (again) rebuild(app); // asked for just as this one ended
            }
        });
    }

    private static void crawl(ContentResolver cr, Uri tree, List<Doc> out) {
        List<String> queue = new ArrayList<String>();
        List<Integer> depth = new ArrayList<Integer>();
        queue.add(DocumentsContract.getTreeDocumentId(tree));
        depth.add(0);
        String[] proj = {DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE, DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE};
        int head = 0;
        while (head < queue.size() && out.size() < 40000) {
            String id = queue.get(head);
            int d = depth.get(head);
            head++;
            Cursor c = null;
            try {
                c = cr.query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, id), proj, null, null, null);
                while (c != null && c.moveToNext()) {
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
                    doc.uri = DocumentsContract.buildDocumentUriUsingTree(tree, cid);
                    doc.modified = c.getLong(3);
                    doc.size = c.getLong(4);
                    out.add(doc);
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.close();
            }
        }
    }

    public static List<Doc> search(String q, int limit) {
        String ql = q.toLowerCase(Locale.ROOT);
        List<Doc> starts = new ArrayList<Doc>(), contains = new ArrayList<Doc>();
        for (Doc d : docs) {
            if (d.lower.startsWith(ql)) starts.add(d);
            else if (d.lower.contains(ql)) contains.add(d);
            if (starts.size() >= limit * 3 && contains.size() >= limit * 3) break;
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
