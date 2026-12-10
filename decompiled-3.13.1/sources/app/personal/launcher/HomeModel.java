package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;

/* loaded from: classes.dex */
public final class HomeModel {
    public static final int DOCK_SLOTS = 4;
    public static final int HEADER_ROWS = 2;
    public static final Comparator<HomeItem> ORDER = new Comparator<HomeItem>() { // from class: app.personal.launcher.HomeModel.1
        @Override // java.util.Comparator
        public int compare(HomeItem homeItem, HomeItem homeItem2) {
            int i = homeItem.isDock() ? Integer.MAX_VALUE : homeItem.page;
            int i2 = homeItem2.isDock() ? Integer.MAX_VALUE : homeItem2.page;
            return i != i2 ? i < i2 ? -1 : 1 : homeItem.cy != homeItem2.cy ? homeItem.cy - homeItem2.cy : homeItem.cx - homeItem2.cx;
        }
    };
    static volatile boolean frozen;
    public final List<HomeItem> items = new ArrayList();
    public int revision;
    private boolean seeded;

    private static HomeItem asKid(HomeItem homeItem) {
        HomeItem homeItem2 = new HomeItem();
        homeItem2.type = 0;
        homeItem2.page = -2;
        homeItem2.pkg = homeItem.pkg;
        homeItem2.cls = homeItem.cls;
        homeItem2.serial = homeItem.serial;
        return homeItem2;
    }

    public static int cols() {
        return LauncherApp.I.prefs.homeCols();
    }

    private AppEntry first(AppRepo appRepo, Intent... intentArr) {
        for (Intent intent : intentArr) {
            AppEntry resolve = appRepo.resolve(intent);
            if (resolve != null) {
                return resolve;
            }
        }
        return null;
    }

    private static String identity(HomeItem homeItem) {
        if (homeItem.type == 1) {
            return "w|" + homeItem.widgetId + "|" + homeItem.provider;
        }
        if (homeItem.type == 4) {
            return "c|" + homeItem.provider;
        }
        if (homeItem.type != 3) {
            return homeItem.type == 2 ? "f|" + homeItem.page + "|" + homeItem.cx + "|" + homeItem.cy : "a|" + homeItem.pkg + "/" + homeItem.cls + "/" + homeItem.serial;
        }
        StringBuilder sb = new StringBuilder("s");
        for (HomeItem homeItem2 : homeItem.kids) {
            sb.append('|').append(homeItem2.type).append('/').append(homeItem2.widgetId).append('/').append(homeItem2.provider);
        }
        return sb.toString();
    }

    public static HomeModel load(Prefs prefs) {
        frozen = false;
        HomeModel homeModel = new HomeModel();
        String homeJson = prefs.homeJson();
        if (homeJson != null) {
            JSONArray jSONArray = null;
            try {
                jSONArray = new JSONArray(homeJson);
            } catch (Exception e) {
                prefs.putString("home_json_bad", homeJson);
            }
            if (jSONArray != null) {
                for (int i = 0; i < jSONArray.length(); i++) {
                    try {
                        homeModel.items.add(HomeItem.fromJson(jSONArray.getJSONObject(i)));
                    } catch (Exception e2) {
                    }
                }
            }
        }
        homeModel.seeded = prefs.getBool("home_seeded", false);
        return homeModel;
    }

    private static boolean overlaps(HomeItem homeItem, HomeItem homeItem2) {
        return homeItem.cx < homeItem2.cx + homeItem2.sx && homeItem2.cx < homeItem.cx + homeItem.sx && homeItem.cy < homeItem2.cy + homeItem2.sy && homeItem2.cy < homeItem.cy + homeItem.sy;
    }

    private void place(HomeItem homeItem, int i) {
        int pageCount = pageCount();
        int[] findFree = i >= 0 ? findFree(i, 1, 1, null) : null;
        if (findFree == null) {
            i = 0;
            while (i <= pageCount) {
                findFree = findFree(i, 1, 1, null);
                if (findFree != null) {
                    break;
                } else {
                    i++;
                }
            }
        }
        if (findFree == null) {
            findFree = new int[]{0, 0};
        }
        homeItem.page = i;
        homeItem.cx = findFree[0];
        homeItem.cy = findFree[1];
        this.items.add(homeItem);
    }

    public static int reserved(int i) {
        return (i == 0 && LauncherApp.I.prefs.clockHeader()) ? 2 : 0;
    }

    public static int rows() {
        return LauncherApp.I.prefs.homeRows();
    }

    public HomeItem addApp(AppEntry appEntry) {
        int pageCount = pageCount();
        for (int i = 0; i <= pageCount; i++) {
            int[] findFree = findFree(i, 1, 1, null);
            if (findFree != null) {
                HomeItem forApp = HomeItem.forApp(appEntry, i, findFree[0], findFree[1]);
                this.items.add(forApp);
                save();
                return forApp;
            }
        }
        return null;
    }

    public HomeItem addBlock(HomeItem homeItem) {
        int pageCount = pageCount();
        for (int i = 0; i <= pageCount; i++) {
            int[] findFree = findFree(i, homeItem.sx, homeItem.sy, null);
            if (findFree != null) {
                homeItem.page = i;
                homeItem.cx = findFree[0];
                homeItem.cy = findFree[1];
                this.items.add(homeItem);
                save();
                return homeItem;
            }
        }
        return null;
    }

    public HomeItem addWidget(int i, String str, int i2, int i3) {
        int pageCount = pageCount();
        for (int i4 = 0; i4 <= pageCount; i4++) {
            int[] findFree = findFree(i4, i2, i3, null);
            if (findFree != null) {
                HomeItem homeItem = new HomeItem();
                homeItem.type = 1;
                homeItem.page = i4;
                homeItem.cx = findFree[0];
                homeItem.cy = findFree[1];
                homeItem.sx = i2;
                homeItem.sy = i3;
                homeItem.widgetId = i;
                homeItem.provider = str;
                this.items.add(homeItem);
                save();
                return homeItem;
            }
        }
        return null;
    }

    public void compact() {
        ArrayList arrayList = new ArrayList();
        for (HomeItem homeItem : this.items) {
            if (homeItem.page >= 0 && !arrayList.contains(Integer.valueOf(homeItem.page))) {
                arrayList.add(Integer.valueOf(homeItem.page));
            }
        }
        Collections.sort(arrayList);
        for (HomeItem homeItem2 : this.items) {
            if (homeItem2.page >= 0) {
                homeItem2.page = arrayList.indexOf(Integer.valueOf(homeItem2.page));
            }
        }
    }

    public void dissolve(HomeItem homeItem) {
        this.items.remove(homeItem);
        boolean z = true;
        for (HomeItem homeItem2 : homeItem.kids) {
            HomeItem homeItem3 = new HomeItem();
            homeItem3.type = 0;
            homeItem3.pkg = homeItem2.pkg;
            homeItem3.cls = homeItem2.cls;
            homeItem3.serial = homeItem2.serial;
            if (z && !homeItem.isDock() && isFree(homeItem.page, homeItem.cx, homeItem.cy, 1, 1, null)) {
                homeItem3.page = homeItem.page;
                homeItem3.cx = homeItem.cx;
                homeItem3.cy = homeItem.cy;
                this.items.add(homeItem3);
            } else {
                place(homeItem3, homeItem.page);
            }
            z = false;
        }
        compact();
        save();
    }

    public HomeItem dropIntoFolder(HomeItem homeItem, HomeItem homeItem2) {
        if (!homeItem2.isFolder()) {
            HomeItem homeItem3 = new HomeItem();
            homeItem3.type = 2;
            homeItem3.title = "Folder";
            homeItem3.page = homeItem2.page;
            homeItem3.cx = homeItem2.cx;
            homeItem3.cy = homeItem2.cy;
            homeItem3.kids.add(asKid(homeItem2));
            this.items.remove(homeItem2);
            this.items.add(homeItem3);
            homeItem2 = homeItem3;
        }
        if (homeItem.isFolder()) {
            homeItem2.kids.addAll(homeItem.kids);
        } else {
            homeItem2.kids.add(asKid(homeItem));
        }
        this.items.remove(homeItem);
        compact();
        save();
        return homeItem2;
    }

    public HomeItem findApp(AppEntry appEntry) {
        for (HomeItem homeItem : this.items) {
            if (homeItem.sameApp(appEntry)) {
                return homeItem;
            }
            if (homeItem.isFolder()) {
                Iterator<HomeItem> it = homeItem.kids.iterator();
                while (it.hasNext()) {
                    if (it.next().sameApp(appEntry)) {
                        return homeItem;
                    }
                }
            }
        }
        return null;
    }

    public int[] findFree(int i, int i2, int i3, HomeItem homeItem) {
        int cols = i == -1 ? 4 : cols();
        int rows = i == -1 ? 1 : rows();
        for (int i4 = 0; i4 + i3 <= rows; i4++) {
            for (int i5 = 0; i5 + i2 <= cols; i5++) {
                if (isFree(i, i5, i4, i2, i3, homeItem)) {
                    return new int[]{i5, i4};
                }
            }
        }
        return null;
    }

    public int freeCells(int i, List<HomeItem> list) {
        HomeItem itemAt;
        int cols = i == -1 ? 4 : cols();
        int rows = i == -1 ? 1 : rows();
        int i2 = 0;
        for (int i3 = 0; i3 < rows; i3++) {
            for (int i4 = 0; i4 < cols; i4++) {
                if ((i < 0 || i3 >= reserved(i)) && ((itemAt = itemAt(i, i4, i3, null)) == null || list.contains(itemAt))) {
                    i2++;
                }
            }
        }
        return i2;
    }

    public HomeItem groupIntoFolder(List<HomeItem> list) {
        HomeItem homeItem;
        ArrayList arrayList = new ArrayList(list);
        Collections.sort(arrayList, ORDER);
        HomeItem homeItem2 = (HomeItem) arrayList.get(0);
        if (homeItem2.isFolder()) {
            homeItem = homeItem2;
        } else {
            homeItem = new HomeItem();
            homeItem.type = 2;
            homeItem.title = "Folder";
            homeItem.page = homeItem2.page;
            homeItem.cx = homeItem2.cx;
            homeItem.cy = homeItem2.cy;
            homeItem.kids.add(asKid(homeItem2));
            this.items.remove(homeItem2);
            this.items.add(homeItem);
        }
        int i = 1;
        while (true) {
            int i2 = i;
            if (i2 >= arrayList.size()) {
                compact();
                save();
                return homeItem;
            }
            HomeItem homeItem3 = (HomeItem) arrayList.get(i2);
            if (homeItem3.isFolder()) {
                homeItem.kids.addAll(homeItem3.kids);
            } else if (homeItem3.type == 0) {
                homeItem.kids.add(asKid(homeItem3));
            } else {
                i = i2 + 1;
            }
            this.items.remove(homeItem3);
            i = i2 + 1;
        }
    }

    public boolean isFree(int i, int i2, int i3, int i4, int i5, HomeItem homeItem) {
        int cols = i == -1 ? 4 : cols();
        int rows = i == -1 ? 1 : rows();
        if (i2 < 0 || i3 < 0 || i2 + i4 > cols || i3 + i5 > rows) {
            return false;
        }
        if (i >= 0 && i3 < reserved(i)) {
            return false;
        }
        for (int i6 = i2; i6 < i2 + i4; i6++) {
            for (int i7 = i3; i7 < i3 + i5; i7++) {
                if (itemAt(i, i6, i7, homeItem) != null) {
                    return false;
                }
            }
        }
        return true;
    }

    public HomeItem itemAt(int i, int i2, int i3, HomeItem homeItem) {
        for (HomeItem homeItem2 : this.items) {
            if (homeItem2 != homeItem && homeItem2.page == i && i2 >= homeItem2.cx && i2 < homeItem2.cx + homeItem2.sx && i3 >= homeItem2.cy && i3 < homeItem2.cy + homeItem2.sy) {
                return homeItem2;
            }
        }
        return null;
    }

    public void moveGroup(List<HomeItem> list, int i) {
        int[] iArr;
        int i2;
        int i3;
        ArrayList<HomeItem> arrayList = new ArrayList(list);
        Collections.sort(arrayList, ORDER);
        Iterator it = arrayList.iterator();
        while (it.hasNext()) {
            this.items.remove((HomeItem) it.next());
        }
        for (HomeItem homeItem : arrayList) {
            int[] findFree = findFree(i, homeItem.sx, homeItem.sy, null);
            if (findFree == null) {
                i2 = i == -1 ? 0 : i + 1;
                while (true) {
                    if (i2 > pageCount()) {
                        iArr = findFree;
                        break;
                    }
                    iArr = findFree(i2, homeItem.sx, homeItem.sy, null);
                    if (iArr != null) {
                        break;
                    }
                    i2++;
                    findFree = iArr;
                }
            } else {
                iArr = findFree;
                i2 = i;
            }
            if (iArr == null) {
                i3 = pageCount();
                iArr = new int[]{0, reserved(i3)};
            } else {
                i3 = i2;
            }
            homeItem.page = i3;
            homeItem.cx = iArr[0];
            homeItem.cy = iArr[1];
            this.items.add(homeItem);
        }
        compact();
        save();
    }

    public void normalizeFolders() {
        for (int size = this.items.size() - 1; size >= 0; size--) {
            HomeItem homeItem = this.items.get(size);
            if (homeItem.isFolder() && homeItem.kids.size() <= 1) {
                this.items.remove(homeItem);
                if (homeItem.kids.size() == 1) {
                    HomeItem homeItem2 = homeItem.kids.get(0);
                    HomeItem homeItem3 = new HomeItem();
                    homeItem3.type = 0;
                    homeItem3.pkg = homeItem2.pkg;
                    homeItem3.cls = homeItem2.cls;
                    homeItem3.serial = homeItem2.serial;
                    homeItem3.page = homeItem.page;
                    homeItem3.cx = homeItem.cx;
                    homeItem3.cy = homeItem.cy;
                    this.items.add(homeItem3);
                }
            }
        }
    }

    public int pageCount() {
        int i = 0;
        Iterator<HomeItem> it = this.items.iterator();
        while (true) {
            int i2 = i;
            if (!it.hasNext()) {
                return i2 + 1;
            }
            HomeItem next = it.next();
            i = next.page > i2 ? next.page : i2;
        }
    }

    public boolean prune(AppRepo appRepo) {
        boolean z;
        boolean z2 = false;
        if (!appRepo.all().isEmpty() && appRepo.isComplete()) {
            for (int size = this.items.size() - 1; size >= 0; size--) {
                HomeItem homeItem = this.items.get(size);
                if (homeItem.type == 0 && appRepo.find(homeItem.pkg, null, homeItem.serial) == null) {
                    this.items.remove(size);
                    z2 = true;
                } else if (homeItem.isFolder()) {
                    int size2 = homeItem.kids.size() - 1;
                    while (size2 >= 0) {
                        HomeItem homeItem2 = homeItem.kids.get(size2);
                        if (appRepo.find(homeItem2.pkg, null, homeItem2.serial) == null) {
                            homeItem.kids.remove(size2);
                            z = true;
                        } else {
                            z = z2;
                        }
                        size2--;
                        z2 = z;
                    }
                }
            }
            if (z2) {
                normalizeFolders();
                compact();
                save();
            }
        }
        return z2;
    }

    public void reflow() {
        boolean z;
        int cols = cols();
        int rows = rows();
        int reserved = reserved(0);
        if (reserved > 0) {
            int i = 0;
            int i2 = Integer.MAX_VALUE;
            for (HomeItem homeItem : this.items) {
                if (homeItem.page == 0) {
                    i2 = Math.min(i2, homeItem.cy);
                    i = Math.max(i, homeItem.sy + homeItem.cy);
                }
            }
            if (i2 < reserved && i2 != Integer.MAX_VALUE) {
                int i3 = reserved - i2;
                if (i + i3 <= rows) {
                    for (HomeItem homeItem2 : this.items) {
                        if (homeItem2.page == 0) {
                            homeItem2.cy += i3;
                        }
                    }
                }
            }
        }
        ArrayList<HomeItem> arrayList = new ArrayList();
        for (HomeItem homeItem3 : this.items) {
            if (!homeItem3.isDock()) {
                arrayList.add(homeItem3);
            }
        }
        Collections.sort(arrayList, new Comparator<HomeItem>() { // from class: app.personal.launcher.HomeModel.2
            @Override // java.util.Comparator
            public int compare(HomeItem homeItem4, HomeItem homeItem5) {
                return homeItem4.page != homeItem5.page ? homeItem4.page - homeItem5.page : homeItem4.cy != homeItem5.cy ? homeItem4.cy - homeItem5.cy : homeItem4.cx - homeItem5.cx;
            }
        });
        ArrayList<HomeItem> arrayList2 = new ArrayList();
        ArrayList<HomeItem> arrayList3 = new ArrayList();
        for (HomeItem homeItem4 : arrayList) {
            homeItem4.sx = Math.min(homeItem4.sx, cols);
            homeItem4.sy = Math.min(homeItem4.sy, rows);
            boolean z2 = homeItem4.cx >= 0 && homeItem4.cy >= reserved(homeItem4.page) && homeItem4.cx + homeItem4.sx <= cols && homeItem4.cy + homeItem4.sy <= rows;
            if (z2) {
                for (HomeItem homeItem5 : arrayList2) {
                    if (homeItem5.page == homeItem4.page && overlaps(homeItem5, homeItem4)) {
                        z = false;
                        break;
                    }
                }
            }
            z = z2;
            (z ? arrayList2 : arrayList3).add(homeItem4);
        }
        this.items.removeAll(arrayList3);
        Collections.sort(arrayList3, new Comparator<HomeItem>() { // from class: app.personal.launcher.HomeModel.3
            @Override // java.util.Comparator
            public int compare(HomeItem homeItem6, HomeItem homeItem7) {
                return (homeItem7.sx * homeItem7.sy) - (homeItem6.sx * homeItem6.sy);
            }
        });
        for (HomeItem homeItem6 : arrayList3) {
            int[] iArr = null;
            int i4 = 0;
            while (i4 <= pageCount() && (iArr = findFree(i4, homeItem6.sx, homeItem6.sy, null)) == null) {
                i4++;
            }
            if (iArr == null) {
                iArr = new int[]{0, 0};
            }
            homeItem6.page = i4;
            homeItem6.cx = iArr[0];
            homeItem6.cy = iArr[1];
            this.items.add(homeItem6);
        }
        compact();
        save();
    }

    public void remove(HomeItem homeItem) {
        this.items.remove(homeItem);
        compact();
        save();
    }

    public void removeApp(AppEntry appEntry) {
        for (int size = this.items.size() - 1; size >= 0; size--) {
            HomeItem homeItem = this.items.get(size);
            if (homeItem.sameApp(appEntry)) {
                this.items.remove(size);
            } else if (homeItem.isFolder()) {
                for (int size2 = homeItem.kids.size() - 1; size2 >= 0; size2--) {
                    if (homeItem.kids.get(size2).sameApp(appEntry)) {
                        homeItem.kids.remove(size2);
                    }
                }
            }
        }
        normalizeFolders();
        compact();
        save();
    }

    public void removeFromFolder(HomeItem homeItem, HomeItem homeItem2) {
        homeItem.kids.remove(homeItem2);
        HomeItem homeItem3 = new HomeItem();
        homeItem3.type = 0;
        homeItem3.pkg = homeItem2.pkg;
        homeItem3.cls = homeItem2.cls;
        homeItem3.serial = homeItem2.serial;
        place(homeItem3, homeItem.page);
        normalizeFolders();
        compact();
        save();
    }

    public void reset() {
        this.items.clear();
        this.seeded = false;
        LauncherApp.I.prefs.putBool("home_seeded", false);
        save();
    }

    public void restore(String str) {
        HomeItem homeItem;
        if (str == null) {
            return;
        }
        try {
            JSONArray jSONArray = new JSONArray(str);
            ArrayList arrayList = new ArrayList();
            ArrayList arrayList2 = new ArrayList(this.items);
            for (int i = 0; i < jSONArray.length(); i++) {
                HomeItem fromJson = HomeItem.fromJson(jSONArray.getJSONObject(i));
                String identity = identity(fromJson);
                Iterator it = arrayList2.iterator();
                while (true) {
                    if (it.hasNext()) {
                        homeItem = (HomeItem) it.next();
                        if (identity.equals(identity(homeItem))) {
                            break;
                        }
                    } else {
                        homeItem = null;
                        break;
                    }
                }
                if (homeItem != null) {
                    arrayList2.remove(homeItem);
                    homeItem.page = fromJson.page;
                    homeItem.cx = fromJson.cx;
                    homeItem.cy = fromJson.cy;
                    homeItem.sx = fromJson.sx;
                    homeItem.sy = fromJson.sy;
                    if (homeItem.isStack()) {
                        homeItem.stackIndex = fromJson.stackIndex;
                    }
                    if (homeItem.isFolder()) {
                        homeItem.title = fromJson.title;
                        homeItem.kids = fromJson.kids;
                    }
                    arrayList.add(homeItem);
                } else {
                    arrayList.add(fromJson);
                }
            }
            this.items.clear();
            this.items.addAll(arrayList);
            save();
        } catch (Exception e) {
        }
    }

    public void save() {
        this.revision++;
        if (frozen) {
            return;
        }
        try {
            JSONArray jSONArray = new JSONArray();
            Iterator<HomeItem> it = this.items.iterator();
            while (it.hasNext()) {
                jSONArray.put(it.next().toJson());
            }
            LauncherApp.I.prefs.setHomeJson(jSONArray.toString());
        } catch (Exception e) {
        }
    }

    public void saveQuiet() {
        int i = this.revision;
        save();
        this.revision = i;
    }

    public void seed(Context context, AppRepo appRepo) {
        if (this.seeded || appRepo.all().isEmpty()) {
            return;
        }
        this.seeded = true;
        LauncherApp.I.prefs.putBool("home_seeded", true);
        if (!this.items.isEmpty()) {
            save();
            return;
        }
        int i = 0;
        for (AppEntry appEntry : new AppEntry[]{first(appRepo, new Intent("android.intent.action.DIAL")), first(appRepo, new Intent("android.intent.action.SENDTO", Uri.parse("smsto:")), Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_MESSAGING")), first(appRepo, new Intent("android.intent.action.VIEW", Uri.parse("https://example.com")), Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_BROWSER")), first(appRepo, new Intent("android.media.action.IMAGE_CAPTURE"))}) {
            if (appEntry != null && findApp(appEntry) == null) {
                if (i >= 4) {
                    break;
                }
                this.items.add(HomeItem.forApp(appEntry, -1, i, 0));
                i++;
            }
        }
        for (AppEntry appEntry2 : new AppEntry[]{first(appRepo, new Intent("android.settings.SETTINGS")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_GALLERY")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_CONTACTS")), first(appRepo, new Intent("android.intent.action.SHOW_ALARMS")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_CALCULATOR")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_CALENDAR")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_MAPS")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_MUSIC")), first(appRepo, Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_FILES"))}) {
            if (appEntry2 != null && findApp(appEntry2) == null) {
                addApp(appEntry2);
            }
        }
        save();
    }

    public String snapshot() {
        try {
            JSONArray jSONArray = new JSONArray();
            Iterator<HomeItem> it = this.items.iterator();
            while (it.hasNext()) {
                jSONArray.put(it.next().toJson());
            }
            return jSONArray.toString();
        } catch (Exception e) {
            return null;
        }
    }
}
