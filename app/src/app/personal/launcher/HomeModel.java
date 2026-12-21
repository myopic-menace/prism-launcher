package app.personal.launcher;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.provider.AlarmClock;
import android.provider.MediaStore;
import android.provider.Settings;

import org.json.JSONArray;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Home screen layout: pages of a fixed grid plus a dock. Persisted as JSON. */
public final class HomeModel {
    /** The columns a layout was made for when none were recorded: the only dock size before 5.2.2. */
    private static final int DEFAULT_COLS = 4;

    /** Columns on Home; the dock has as many slots. */
    public static int cols() {
        return LauncherApp.I.prefs.homeCols();
    }

    public static int rows() {
        return LauncherApp.I.prefs.homeRows();
    }

    public final List<HomeItem> items = new ArrayList<HomeItem>();
    private boolean seeded;

    public static HomeModel load(Prefs p) {
        frozen = false;
        HomeModel m = new HomeModel();
        String j = p.homeJson();
        if (j != null) {
            JSONArray a = null;
            try {
                a = new JSONArray(j);
            } catch (Exception e) {
                // unreadable: keep a copy rather than letting the next save erase it
                p.putString("home_json_bad", j);
            }
            if (a != null) {
                for (int i = 0; i < a.length(); i++) {
                    try {
                        m.items.add(HomeItem.fromJson(a.getJSONObject(i)));
                    } catch (Exception e) {
                        // skip just this item
                    }
                }
            }
        }
        m.seeded = p.getBool("home_seeded", false);
        return m;
    }

    /** Bumped on every saved change, so an Undo can tell the layout moved on since. */
    public int revision;

    /** Saves without counting as a layout change (e.g. which card a stack shows). */
    public void saveQuiet() {
        int r = revision;
        save();
        revision = r;
    }

    /** Set while a backup is being restored; the activity is recreated afterwards. */
    static volatile boolean frozen;

    public void save() {
        revision++;
        if (frozen) return;
        try {
            JSONArray a = new JSONArray();
            for (HomeItem i : items) a.put(i.toJson());
            LauncherApp.I.prefs.setHomeJson(a.toString());
        } catch (Exception ignored) {
        }
    }

    /** The whole layout as JSON, for undo. */
    public String snapshot() {
        try {
            JSONArray a = new JSONArray();
            for (HomeItem i : items) a.put(i.toJson());
            return a.toString();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Puts back a layout taken with {@link #snapshot()}. Items still on Home keep their identity
     * (only their positions change), so their views stay put and simply animate back into place.
     */
    public void restore(String json) {
        if (json == null) return;
        try {
            JSONArray a = new JSONArray(json);
            List<HomeItem> next = new ArrayList<HomeItem>();
            List<HomeItem> pool = new ArrayList<HomeItem>(items);
            for (int i = 0; i < a.length(); i++) {
                HomeItem r = HomeItem.fromJson(a.getJSONObject(i));
                HomeItem same = null;
                String k = identity(r);
                for (HomeItem x : pool) {
                    if (k.equals(identity(x))) {
                        same = x;
                        break;
                    }
                }
                if (same != null) {
                    pool.remove(same);
                    same.page = r.page;
                    same.cx = r.cx;
                    same.cy = r.cy;
                    same.sx = r.sx;
                    same.sy = r.sy;
                    if (same.isStack()) same.stackIndex = r.stackIndex;
                    if (same.isFolder()) {
                        same.title = r.title;
                        same.kids = r.kids;
                    }
                    next.add(same);
                } else {
                    next.add(r);
                }
            }
            items.clear();
            items.addAll(next);
            save();
        } catch (Exception ignored) {
        }
    }

    private static String identity(HomeItem i) {
        if (i.type == HomeItem.WIDGET) return "w|" + i.widgetId + "|" + i.provider;
        if (i.type == HomeItem.CARD) return "c|" + i.provider;
        if (i.type == HomeItem.STACK) {
            StringBuilder sb = new StringBuilder("s");
            for (HomeItem k : i.kids) sb.append('|').append(k.type).append('/').append(k.widgetId).append('/').append(k.provider);
            return sb.toString();
        }
        // a folder is the same folder where it sits, even if an app inside it came and went
        if (i.type == HomeItem.FOLDER) return "f|" + i.page + "|" + i.cx + "|" + i.cy;
        return "a|" + i.pkg + "/" + i.cls + "/" + i.serial;
    }

    public int pageCount() {
        int max = 0;
        for (HomeItem i : items) if (i.page > max) max = i.page;
        return max + 1;
    }

    public HomeItem itemAt(int page, int cx, int cy, HomeItem ignore) {
        for (HomeItem i : items) {
            if (i == ignore || i.page != page) continue;
            if (cx >= i.cx && cx < i.cx + i.sx && cy >= i.cy && cy < i.cy + i.sy) return i;
        }
        return null;
    }

    public static final int HEADER_ROWS = 2;

    /** Rows at the top of the first Home page that belong to the clock and feed card. */
    public static int reserved(int page) {
        return page == 0 && LauncherApp.I.prefs.clockHeader() ? HEADER_ROWS : 0;
    }

    public boolean isFree(int page, int cx, int cy, int sx, int sy, HomeItem ignore) {
        int cols = cols();
        int rows = page == HomeItem.DOCK ? 1 : rows();
        if (cx < 0 || cy < 0 || cx + sx > cols || cy + sy > rows) return false;
        if (page >= 0 && cy < reserved(page)) return false;
        for (int x = cx; x < cx + sx; x++) {
            for (int y = cy; y < cy + sy; y++) {
                if (itemAt(page, x, y, ignore) != null) return false;
            }
        }
        return true;
    }

    /** First free spot on a page scanning row by row, or null. */
    public int[] findFree(int page, int sx, int sy, HomeItem ignore) {
        int cols = cols();
        int rows = page == HomeItem.DOCK ? 1 : rows();
        for (int y = 0; y + sy <= rows; y++) {
            for (int x = 0; x + sx <= cols; x++) {
                if (isFree(page, x, y, sx, sy, ignore)) return new int[]{x, y};
            }
        }
        return null;
    }

    /** The Home item that holds this app: the icon itself, or the folder it is in. */
    public HomeItem findApp(AppEntry e) {
        for (HomeItem i : items) {
            if (i.sameApp(e)) return i;
            if (i.isFolder()) {
                for (HomeItem k : i.kids) if (k.sameApp(e)) return i;
            }
        }
        return null;
    }

    // -------------------------------------------------------------- folders

    private static HomeItem asKid(HomeItem app) {
        HomeItem k = new HomeItem();
        k.type = HomeItem.APP;
        k.page = -2;
        k.pkg = app.pkg;
        k.cls = app.cls;
        k.serial = app.serial;
        return k;
    }

    /** Drops an icon onto another icon or folder. */
    public HomeItem dropIntoFolder(HomeItem dropped, HomeItem target) {
        HomeItem folder = target;
        if (!target.isFolder()) {
            folder = new HomeItem();
            folder.type = HomeItem.FOLDER;
            folder.title = "Folder";
            folder.page = target.page;
            folder.cx = target.cx;
            folder.cy = target.cy;
            folder.kids.add(asKid(target));
            items.remove(target);
            items.add(folder);
        }
        if (dropped.isFolder()) {
            folder.kids.addAll(dropped.kids);
        } else {
            folder.kids.add(asKid(dropped));
        }
        items.remove(dropped);
        compact();
        save();
        return folder;
    }

    /** Home order: pages in turn, row by row; the dock after them. */
    public static final java.util.Comparator<HomeItem> ORDER = new java.util.Comparator<HomeItem>() {
        @Override
        public int compare(HomeItem a, HomeItem b) {
            int pa = a.isDock() ? Integer.MAX_VALUE : a.page, pb = b.isDock() ? Integer.MAX_VALUE : b.page;
            if (pa != pb) return pa < pb ? -1 : 1;
            if (a.cy != b.cy) return a.cy - b.cy;
            return a.cx - b.cx;
        }
    };

    /** Free single cells on a page (or the dock), counting cells the moving items would leave. */
    public int freeCells(int page, List<HomeItem> moving) {
        int cols = cols();
        int rows = page == HomeItem.DOCK ? 1 : rows();
        int n = 0;
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                if (page >= 0 && y < reserved(page)) continue;
                HomeItem at = itemAt(page, x, y, null);
                if (at == null || moving.contains(at)) n++;
            }
        }
        return n;
    }

    /**
     * Moves icons to a page (or the dock) together, in order, filling its free cells; any that
     * don't fit go to the next page with room.
     */
    public void moveGroup(List<HomeItem> group, int page) {
        List<HomeItem> g = new ArrayList<HomeItem>(group);
        Collections.sort(g, ORDER);
        for (HomeItem it : g) items.remove(it);
        for (HomeItem it : g) {
            int p = page;
            int[] f = findFree(p, it.sx, it.sy, null);
            if (f == null) {
                int from = page == HomeItem.DOCK ? 0 : page + 1;
                for (p = from; p <= pageCount(); p++) {
                    f = findFree(p, it.sx, it.sy, null);
                    if (f != null) break;
                }
            }
            if (f == null) {
                p = pageCount();
                f = new int[]{0, reserved(p)};
            }
            it.page = p;
            it.cx = f[0];
            it.cy = f[1];
            items.add(it);
        }
        compact();
        save();
    }

    /** Puts several icons into one folder where the first of them was (or into it, if it is one). */
    public HomeItem groupIntoFolder(List<HomeItem> group) {
        List<HomeItem> g = new ArrayList<HomeItem>(group);
        Collections.sort(g, ORDER);
        HomeItem first = g.get(0);
        HomeItem folder;
        if (first.isFolder()) {
            folder = first;
        } else {
            folder = new HomeItem();
            folder.type = HomeItem.FOLDER;
            folder.title = "Folder";
            folder.page = first.page;
            folder.cx = first.cx;
            folder.cy = first.cy;
            folder.kids.add(asKid(first));
            items.remove(first);
            items.add(folder);
        }
        for (int i = 1; i < g.size(); i++) {
            HomeItem x = g.get(i);
            if (x.isFolder()) folder.kids.addAll(x.kids);
            else if (x.type == HomeItem.APP) folder.kids.add(asKid(x));
            else continue;
            items.remove(x);
        }
        compact();
        save();
        return folder;
    }

    /** Takes one app out of a folder and puts it on Home next to the folder. */
    public void removeFromFolder(HomeItem folder, HomeItem kid) {
        folder.kids.remove(kid);
        HomeItem out = new HomeItem();
        out.type = HomeItem.APP;
        out.pkg = kid.pkg;
        out.cls = kid.cls;
        out.serial = kid.serial;
        place(out, folder.page);
        normalizeFolders();
        compact();
        save();
    }

    /** Puts an item on the first free cell of a page, or the first page with room. */
    private void place(HomeItem it, int preferredPage) {
        int pages = pageCount();
        int[] f = preferredPage >= 0 ? findFree(preferredPage, 1, 1, null) : null;
        int p = preferredPage;
        if (f == null) {
            for (p = 0; p <= pages; p++) {
                f = findFree(p, 1, 1, null);
                if (f != null) break;
            }
        }
        if (f == null) f = new int[]{0, 0};
        it.page = p;
        it.cx = f[0];
        it.cy = f[1];
        items.add(it);
    }

    /** Spills a folder's apps back onto Home and removes the folder. */
    public void dissolve(HomeItem folder) {
        items.remove(folder);
        boolean first = true;
        for (HomeItem k : folder.kids) {
            HomeItem out = new HomeItem();
            out.type = HomeItem.APP;
            out.pkg = k.pkg;
            out.cls = k.cls;
            out.serial = k.serial;
            if (first && !folder.isDock() && isFree(folder.page, folder.cx, folder.cy, 1, 1, null)) {
                out.page = folder.page;
                out.cx = folder.cx;
                out.cy = folder.cy;
                items.add(out);
            } else {
                place(out, folder.page);
            }
            first = false;
        }
        compact();
        save();
    }

    /** Folders with one app become that app; empty folders disappear. */
    public void normalizeFolders() {
        for (int n = items.size() - 1; n >= 0; n--) {
            HomeItem f = items.get(n);
            if (!f.isFolder() || f.kids.size() > 1) continue;
            items.remove(f);
            if (f.kids.size() == 1) {
                HomeItem k = f.kids.get(0);
                HomeItem app = new HomeItem();
                app.type = HomeItem.APP;
                app.pkg = k.pkg;
                app.cls = k.cls;
                app.serial = k.serial;
                app.page = f.page;
                app.cx = f.cx;
                app.cy = f.cy;
                items.add(app);
            }
        }
    }

    /** Places an app on the first page with room; returns the new item. */
    public HomeItem addApp(AppEntry e) {
        int pages = pageCount();
        for (int p = 0; p <= pages; p++) {
            int[] f = findFree(p, 1, 1, null);
            if (f != null) {
                HomeItem i = HomeItem.forApp(e, p, f[0], f[1]);
                items.add(i);
                save();
                return i;
            }
        }
        return null;
    }

    /** Puts the clock widget across the top of the first page (or wherever there is room). */
    public void addClockCard() {
        HomeItem clock = HomeItem.card(PrismCards.CLOCK);
        clock.sx = cols();
        clock.sy = Math.min(HEADER_ROWS, rows());
        if (isFree(0, 0, 0, clock.sx, clock.sy, null)) {
            clock.page = 0;
            clock.cx = 0;
            clock.cy = 0;
            items.add(clock);
            save();
        } else {
            addBlock(clock);
        }
    }

    /** Places a block (stack or card) of the item's size in the first free spot. */
    public HomeItem addBlock(HomeItem i) {
        int pages = pageCount();
        for (int p = 0; p <= pages; p++) {
            int[] f = findFree(p, i.sx, i.sy, null);
            if (f != null) {
                i.page = p;
                i.cx = f[0];
                i.cy = f[1];
                items.add(i);
                save();
                return i;
            }
        }
        return null;
    }

    public HomeItem addWidget(int widgetId, String provider, int sx, int sy) {
        int pages = pageCount();
        for (int p = 0; p <= pages; p++) {
            int[] f = findFree(p, sx, sy, null);
            if (f != null) {
                HomeItem i = new HomeItem();
                i.type = HomeItem.WIDGET;
                i.page = p;
                i.cx = f[0];
                i.cy = f[1];
                i.sx = sx;
                i.sy = sy;
                i.widgetId = widgetId;
                i.provider = provider;
                items.add(i);
                save();
                return i;
            }
        }
        return null;
    }

    public void remove(HomeItem i) {
        items.remove(i);
        compact();
        save();
    }

    public void removeApp(AppEntry e) {
        for (int k = items.size() - 1; k >= 0; k--) {
            HomeItem it = items.get(k);
            if (it.sameApp(e)) items.remove(k);
            else if (it.isFolder()) {
                for (int j = it.kids.size() - 1; j >= 0; j--) if (it.kids.get(j).sameApp(e)) it.kids.remove(j);
            }
        }
        normalizeFolders();
        compact();
        save();
    }

    private static boolean overlaps(HomeItem a, HomeItem b) {
        return a.cx < b.cx + b.sx && b.cx < a.cx + a.sx && a.cy < b.cy + b.sy && b.cy < a.cy + a.sy;
    }

    /**
     * Rearranges Home when the number of columns changed: blocks that ran the full width still do,
     * and icons laid out one after another flow into the new rows. A page with gaps left between
     * its icons keeps its cells. Does nothing while the columns are the ones the layout was made for.
     */
    public void regrid() {
        int cols = cols(), old = LauncherApp.I.prefs.getInt("home_grid", DEFAULT_COLS);
        if (cols == old) return;
        LauncherApp.I.prefs.putInt("home_grid", cols);
        for (int p = pageCount() - 1; p >= 0; p--) {
            List<HomeItem> icons = new ArrayList<HomeItem>();
            int width = old;
            for (HomeItem i : items) {
                if (i.page != p) continue;
                width = Math.max(width, i.cx + i.sx);
                if (!i.isBlock()) icons.add(i);
            }
            Collections.sort(icons, ORDER);
            boolean flow = !icons.isEmpty() && unbroken(p, icons, width);
            for (HomeItem i : items) {
                if (i.page != p || !i.isBlock()) continue;
                if (i.cx == 0 && i.sx == old) i.sx = cols;
                i.sx = Math.min(i.sx, cols);
                i.cx = Math.min(i.cx, cols - i.sx);
            }
            if (flow) flow(p, icons, cols);
        }
        reflow();
    }

    /** True when no cell is empty between the first of these icons and the last, reading row by row. */
    private boolean unbroken(int page, List<HomeItem> icons, int width) {
        HomeItem a = icons.get(0), b = icons.get(icons.size() - 1);
        for (int n = a.cy * width + a.cx; n < b.cy * width + b.cx; n++) {
            if (itemAt(page, n % width, n / width, null) == null) return false;
        }
        return true;
    }

    /** Places icons in order in a page's free cells, starting where the first one is. */
    private void flow(int page, List<HomeItem> icons, int cols) {
        int rows = rows(), n = icons.get(0).cy * cols + Math.min(icons.get(0).cx, cols - 1);
        // out of the way first (below the grid, still in order); any left there go to another page
        for (int k = 0; k < icons.size(); k++) {
            icons.get(k).cx = 0;
            icons.get(k).cy = rows + k;
        }
        for (HomeItem i : icons) {
            while (n < rows * cols && !isFree(page, n % cols, n / cols, 1, 1, null)) n++;
            if (n >= rows * cols) return;
            i.cx = n % cols;
            i.cy = n / cols;
        }
    }

    /** Closes the dock up when it has fewer slots than it had; returns the icons it has no room for. */
    private List<HomeItem> fitDock() {
        List<HomeItem> dock = new ArrayList<HomeItem>();
        boolean over = false;
        for (HomeItem i : items) {
            if (!i.isDock()) continue;
            dock.add(i);
            if (i.cx >= cols()) over = true;
        }
        if (!over) return new ArrayList<HomeItem>();
        Collections.sort(dock, ORDER);
        int n = Math.min(dock.size(), cols());
        for (int k = 0; k < n; k++) dock.get(k).cx = k;
        return new ArrayList<HomeItem>(dock.subList(n, dock.size()));
    }

    /** Fits every item into the current grid; whatever no longer fits moves to the first page with room. */
    public void reflow() {
        int cols = cols(), rows = rows();
        int res = reserved(0);
        if (res > 0) {
            // slide the first page down as a block when it fits, so the layout keeps its shape
            int minCy = Integer.MAX_VALUE, maxEnd = 0;
            for (HomeItem i : items) {
                if (i.page != 0) continue;
                minCy = Math.min(minCy, i.cy);
                maxEnd = Math.max(maxEnd, i.cy + i.sy);
            }
            if (minCy < res && minCy != Integer.MAX_VALUE) {
                int shift = res - minCy;
                if (maxEnd + shift <= rows) for (HomeItem i : items) if (i.page == 0) i.cy += shift;
            }
        }
        List<HomeItem> pageItems = new ArrayList<HomeItem>();
        for (HomeItem i : items) if (!i.isDock()) pageItems.add(i);
        Collections.sort(pageItems, new Comparator<HomeItem>() {
            @Override
            public int compare(HomeItem a, HomeItem b) {
                if (a.page != b.page) return a.page - b.page;
                if (a.cy != b.cy) return a.cy - b.cy;
                return a.cx - b.cx;
            }
        });
        List<HomeItem> keep = new ArrayList<HomeItem>(), move = new ArrayList<HomeItem>();
        for (HomeItem it : pageItems) {
            it.sx = Math.min(it.sx, cols);
            it.sy = Math.min(it.sy, rows);
            boolean ok = it.cx >= 0 && it.cy >= reserved(it.page) && it.cx + it.sx <= cols && it.cy + it.sy <= rows;
            if (ok) {
                for (HomeItem k : keep) {
                    if (k.page == it.page && overlaps(k, it)) {
                        ok = false;
                        break;
                    }
                }
            }
            (ok ? keep : move).add(it);
        }
        move.addAll(fitDock());
        items.removeAll(move);
        // big things first so small ones fill the gaps
        Collections.sort(move, new Comparator<HomeItem>() {
            @Override
            public int compare(HomeItem a, HomeItem b) {
                return (b.sx * b.sy) - (a.sx * a.sy);
            }
        });
        for (HomeItem it : move) {
            int p = 0;
            int[] f = null;
            for (; p <= pageCount(); p++) {
                f = findFree(p, it.sx, it.sy, null);
                if (f != null) break;
            }
            if (f == null) f = new int[]{0, 0};
            it.page = p;
            it.cx = f[0];
            it.cy = f[1];
            items.add(it);
        }
        compact();
        save();
    }

    /** Renumbers pages so that no page except the first is empty. */
    public void compact() {
        List<Integer> used = new ArrayList<Integer>();
        for (HomeItem i : items) {
            if (i.page >= 0 && !used.contains(i.page)) used.add(i.page);
        }
        Collections.sort(used);
        for (HomeItem i : items) {
            if (i.page >= 0) i.page = used.indexOf(i.page);
        }
    }

    /** Drops apps that are no longer installed. Skipped when the app list looks broken or partial. */
    public boolean prune(AppRepo repo) {
        if (repo.all().isEmpty() || !repo.isComplete()) return false;
        boolean changed = false;
        for (int k = items.size() - 1; k >= 0; k--) {
            HomeItem i = items.get(k);
            if (i.type == HomeItem.APP && repo.find(i.pkg, null, i.serial) == null) {
                items.remove(k);
                changed = true;
            } else if (i.isFolder()) {
                for (int j = i.kids.size() - 1; j >= 0; j--) {
                    HomeItem kid = i.kids.get(j);
                    if (repo.find(kid.pkg, null, kid.serial) == null) {
                        i.kids.remove(j);
                        changed = true;
                    }
                }
            }
        }
        if (changed) {
            normalizeFolders();
            compact();
            save();
        }
        return changed;
    }

    public void reset() {
        items.clear();
        seeded = false;
        LauncherApp.I.prefs.putBool("home_seeded", false);
        save();
    }

    // -------------------------------------------------------------- first run

    private AppEntry first(AppRepo repo, Intent... intents) {
        for (Intent i : intents) {
            AppEntry e = repo.resolve(i);
            if (e != null) return e;
        }
        return null;
    }

    /** Fills the dock and first page with sensible defaults, once. */
    public void seed(Context c, AppRepo repo) {
        if (seeded || repo.all().isEmpty()) return;
        seeded = true;
        LauncherApp.I.prefs.putBool("home_seeded", true);
        if (!items.isEmpty()) {
            save();
            return;
        }
        // the clock widget first, across the top of the first page
        addClockCard();
        AppEntry[] dock = new AppEntry[]{
            first(repo, new Intent(Intent.ACTION_DIAL)),
            first(repo, new Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")),
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING)),
            first(repo, new Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")),
                    Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_BROWSER)),
            first(repo, new Intent(MediaStore.ACTION_IMAGE_CAPTURE))
        };
        int slot = 0;
        for (AppEntry e : dock) {
            if (e == null || findApp(e) != null) continue;
            if (slot >= cols()) break;
            items.add(HomeItem.forApp(e, HomeItem.DOCK, slot++, 0));
        }
        AppEntry[] page = new AppEntry[]{
            first(repo, new Intent(Settings.ACTION_SETTINGS)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CONTACTS)),
            first(repo, new Intent(AlarmClock.ACTION_SHOW_ALARMS)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALCULATOR)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MAPS)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)),
            first(repo, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES))
        };
        for (AppEntry e : page) {
            if (e == null || findApp(e) != null) continue;
            addApp(e);
        }
        save();
    }

}
