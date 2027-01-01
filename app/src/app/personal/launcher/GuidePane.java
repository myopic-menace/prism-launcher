package app.personal.launcher;

import android.content.Context;

/** "Getting around": what can't be seen on Home, in plain lines. */
public class GuidePane extends ListPane {
    private static final Object[][] LINES = {
        {Glyphs.LIST, "All your apps", "Swipe up on Home."},
        {Glyphs.SEARCH, "Search", "Swipe down on Home, or tap the search bar. It also sets timers, calls people and does sums."},
        {Glyphs.RSS, "Your feed", "Swipe right on Home’s first page. Tap All feeds to read one kind or one site."},
        {Glyphs.WIDGETS, "Widgets, wallpaper and settings", "Hold an empty spot on Home."},
        {Glyphs.GRID, "Move, rename or remove an app", "Hold its icon, then drag it or choose from the menu. Drop one icon on another to make a folder."},
        {Glyphs.INFO, "App Info, Hide App, Uninstall", "Hold the icon, then tap More."},
        {Glyphs.CLOCK, "Change a clock or a widget", "Hold it. Clocks have other looks, and every widget can be resized."},
        {Glyphs.SLIDERS, "What a setting does", "Hold its line in Settings."},
        {Glyphs.STACK, "Stacks", "Swipe up or down on a stack of widgets to see the next one."},
    };

    public GuidePane(Context c) {
        super(c, "Getting around");
        Rows.Group g = new Rows.Group(c, pal);
        for (Object[] l : LINES) g.add(Rows.row(c, pal, (Integer) l[0], (String) l[1], (String) l[2], false));
        addGroup(g);
    }
}
