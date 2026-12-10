package app.personal.launcher;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/* loaded from: classes.dex */
public final class FileIndex {
    private static volatile boolean again;
    private static volatile boolean building;
    private static volatile long builtAt;
    private static volatile List<Doc> docs = new ArrayList();

    public static final class Doc {
        public String lower;
        public String mime;
        public long modified;
        public String name;
        public long size;
        public Uri uri;
    }

    private FileIndex() {
    }

    public static void addRoot(Context context, Uri uri) {
        try {
            context.getContentResolver().takePersistableUriPermission(uri, 1);
        } catch (Exception e) {
        }
        List<String> roots = roots();
        if (!roots.contains(uri.toString())) {
            roots.add(uri.toString());
        }
        saveRoots(roots);
        rebuild(context);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void crawl(ContentResolver contentResolver, Uri uri, List<Doc> list) {
        Throwable th;
        Cursor cursor;
        ArrayList arrayList = new ArrayList();
        ArrayList arrayList2 = new ArrayList();
        arrayList.add(DocumentsContract.getTreeDocumentId(uri));
        arrayList2.add(0);
        String[] strArr = {"document_id", "_display_name", "mime_type", "last_modified", "_size"};
        int i = 0;
        while (i < arrayList.size() && list.size() < 40000) {
            String str = (String) arrayList.get(i);
            int intValue = ((Integer) arrayList2.get(i)).intValue();
            int i2 = i + 1;
            Cursor cursor2 = null;
            try {
                cursor = contentResolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(uri, str), strArr, null, null, null);
                while (cursor != null) {
                    try {
                        if (!cursor.moveToNext()) {
                            break;
                        }
                        String string = cursor.getString(0);
                        String string2 = cursor.getString(1);
                        String string3 = cursor.getString(2);
                        if (string2 != null) {
                            if ("vnd.android.document/directory".equals(string3)) {
                                if (intValue < 8 && !string2.startsWith(".")) {
                                    arrayList.add(string);
                                    arrayList2.add(Integer.valueOf(intValue + 1));
                                }
                            } else if (!string2.startsWith(".")) {
                                Doc doc = new Doc();
                                doc.name = string2;
                                doc.lower = string2.toLowerCase(Locale.ROOT);
                                doc.mime = string3;
                                doc.uri = DocumentsContract.buildDocumentUriUsingTree(uri, string);
                                doc.modified = cursor.getLong(3);
                                doc.size = cursor.getLong(4);
                                list.add(doc);
                            }
                        }
                    } catch (Exception e) {
                        if (cursor != null) {
                            cursor.close();
                        }
                        i = i2;
                    } catch (Throwable th2) {
                        th = th2;
                        cursor2 = cursor;
                        if (cursor2 != null) {
                            cursor2.close();
                        }
                        throw th;
                    }
                }
                if (cursor != null) {
                    cursor.close();
                }
            } catch (Exception e2) {
                cursor = null;
            } catch (Throwable th3) {
                th = th3;
            }
            i = i2;
        }
    }

    public static void ensureFresh(Context context) {
        if (roots().isEmpty()) {
            docs = new ArrayList();
        } else if (System.currentTimeMillis() - builtAt > 600000) {
            rebuild(context);
        }
    }

    public static String label(String str) {
        try {
            String treeDocumentId = DocumentsContract.getTreeDocumentId(Uri.parse(str));
            int indexOf = treeDocumentId.indexOf(58);
            if (indexOf >= 0) {
                treeDocumentId = treeDocumentId.substring(indexOf + 1);
            }
            return treeDocumentId.length() == 0 ? "Internal storage" : treeDocumentId;
        } catch (Exception e) {
            return str;
        }
    }

    public static String readable(long j) {
        return j <= 0 ? "" : j < 1024 ? j + " B" : j < 1048576 ? (j / 1024) + " KB" : j < 1073741824 ? String.format(Locale.US, "%.1f MB", Double.valueOf(j / 1048576.0d)) : String.format(Locale.US, "%.1f GB", Double.valueOf(j / 1.073741824E9d));
    }

    public static void rebuild(Context context) {
        if (building) {
            again = true;
            return;
        }
        building = true;
        final Context applicationContext = context.getApplicationContext();
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.FileIndex.1
            @Override // java.lang.Runnable
            public void run() {
                do {
                    boolean unused = FileIndex.again = false;
                    ArrayList arrayList = new ArrayList();
                    try {
                        Iterator<String> it = FileIndex.roots().iterator();
                        while (it.hasNext()) {
                            FileIndex.crawl(applicationContext.getContentResolver(), Uri.parse(it.next()), arrayList);
                        }
                    } catch (Exception e) {
                    }
                    List unused2 = FileIndex.docs = arrayList;
                    long unused3 = FileIndex.builtAt = System.currentTimeMillis();
                } while (FileIndex.again);
                boolean unused4 = FileIndex.building = false;
            }
        });
    }

    public static void removeRoot(Context context, String str) {
        List<String> roots = roots();
        roots.remove(str);
        saveRoots(roots);
        try {
            context.getContentResolver().releasePersistableUriPermission(Uri.parse(str), 1);
        } catch (Exception e) {
        }
        rebuild(context);
    }

    public static List<String> roots() {
        String string = LauncherApp.I.prefs.getString("file_roots", "");
        ArrayList arrayList = new ArrayList();
        String[] split = string.split("\n");
        for (String str : split) {
            if (str.length() > 0) {
                arrayList.add(str);
            }
        }
        return arrayList;
    }

    private static void saveRoots(List<String> list) {
        StringBuilder sb = new StringBuilder();
        Iterator<String> it = list.iterator();
        while (it.hasNext()) {
            sb.append(it.next()).append('\n');
        }
        LauncherApp.I.prefs.putString("file_roots", sb.toString());
    }

    public static List<Doc> search(String str, int i) {
        String lowerCase = str.toLowerCase(Locale.ROOT);
        ArrayList arrayList = new ArrayList();
        ArrayList arrayList2 = new ArrayList();
        for (Doc doc : docs) {
            if (doc.lower.startsWith(lowerCase)) {
                arrayList.add(doc);
            } else if (doc.lower.contains(lowerCase)) {
                arrayList2.add(doc);
            }
            if (arrayList.size() >= i * 3 && arrayList2.size() >= i * 3) {
                break;
            }
        }
        Comparator<Doc> comparator = new Comparator<Doc>() { // from class: app.personal.launcher.FileIndex.2
            @Override // java.util.Comparator
            public int compare(Doc doc2, Doc doc3) {
                if (doc2.modified < doc3.modified) {
                    return 1;
                }
                return doc2.modified > doc3.modified ? -1 : 0;
            }
        };
        Collections.sort(arrayList, comparator);
        Collections.sort(arrayList2, comparator);
        arrayList.addAll(arrayList2);
        return arrayList.size() > i ? new ArrayList(arrayList.subList(0, i)) : arrayList;
    }
}
