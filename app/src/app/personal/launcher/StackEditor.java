package app.personal.launcher;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** Edit Stack: reorder, remove and add widgets, and turn Smart Rotate on or off. */
final class StackEditor extends ListPane {
    private final HomeSurface s;
    private final HomeItem stack;
    private final LinearLayout holder;
    private static java.lang.ref.WeakReference<StackEditor> open;

    /** Refreshes an open editor after a widget was added through the system's bind flow. */
    static void refreshOpen() {
        StackEditor e = open == null ? null : open.get();
        if (e != null && e.isAttachedToWindow()) e.rebuild();
    }

    StackEditor(Context c, HomeSurface surface, HomeItem st) {
        super(c, "Smart Stack");
        s = surface;
        stack = st;
        holder = new LinearLayout(c);
        holder.setOrientation(LinearLayout.VERTICAL);
        body.addView(holder, new LinearLayout.LayoutParams(-1, -2));
        open = new java.lang.ref.WeakReference<StackEditor>(this);
        rebuild();
    }

    private String nameOf(HomeItem k) {
        String l = PrismCards.label(k);
        if (l != null) return l;
        try {
            AppWidgetProviderInfo info = HomeActivity.I.widgetManager.getAppWidgetInfo(k.widgetId);
            if (info != null) return info.loadLabel(getContext().getPackageManager());
        } catch (Exception ignored) {
        }
        return "Widget";
    }

    private int glyphOf(HomeItem k) {
        if (Notes.idOf(k.provider) != null) return Glyphs.NOTE;
        if (PrismCards.FEED.equals(k.provider)) return Glyphs.RSS;
        if (PrismCards.CLOCK.equals(k.provider)) return Glyphs.CLOCK;
        return Glyphs.WIDGETS;
    }

    private void rebuild() {
        final Context c = getContext();
        holder.removeAllViews();
        holder.addView(Rows.sectionHeader(c, pal, "In this stack"));
        Rows.Group g = new Rows.Group(c, pal);
        if (stack.kids.isEmpty()) {
            g.add(Rows.row(c, pal, 0, "Nothing here yet", "Add widgets below", false), false);
        }
        for (int i = 0; i < stack.kids.size(); i++) {
            final int idx = i;
            final HomeItem k = stack.kids.get(i);
            LinearLayout r = Rows.row(c, pal, glyphOf(k), nameOf(k), i == stack.stackIndex ? "Showing now" : null, false);
            Rows.addTrailing(r, Rows.chevron(c, pal));
            r.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    cardMenu(idx, k);
                }
            });
            g.add(r);
        }
        holder.addView(g, Rows.groupLp(c, pal));
        Rows.addFooter(holder, pal, "On Home, swipe up or down on the stack to flip through it. A widget with a list of its own, like a calendar, scrolls first; swipe along the stack’s right edge to flip past it.");

        holder.addView(Rows.sectionHeader(c, pal, "Add"));
        Rows.Group add = new Rows.Group(c, pal);
        LinearLayout w = Rows.row(c, pal, Glyphs.WIDGETS, "Add a Widget…", "Any widget from your apps", false);
        w.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                HomeActivity.I.pushPane(new WidgetPicker(getContext(), stack));
            }
        });
        add.add(w);
        LinearLayout note = Rows.row(c, pal, Glyphs.NOTE, "Quick Note", null, false);
        note.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.addCardToStack(stack, "note:" + s.freshNoteId());
                rebuild();
            }
        });
        add.add(note);
        LinearLayout feed = Rows.row(c, pal, Glyphs.RSS, "Feed Headlines", null, false);
        feed.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.addCardToStack(stack, PrismCards.FEED);
                rebuild();
            }
        });
        add.add(feed);
        LinearLayout clk = Rows.row(c, pal, Glyphs.CLOCK, "Clock", null, false);
        clk.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                s.addCardToStack(stack, PrismCards.CLOCK);
                rebuild();
            }
        });
        add.add(clk);
        holder.addView(add, Rows.groupLp(c, pal));

        Rows.Group opt = new Rows.Group(c, pal);
        opt.add(new Rows.SwitchRow(c, pal, Glyphs.REFRESH, "Smart Rotate",
                "Turns to new articles, or to a note you just added to from search", stack.smartRotate,
                new Ui.IosSwitch.Listener() {
                    @Override
                    public void onChanged(boolean on) {
                        stack.smartRotate = on;
                        s.model.saveQuiet();
                    }
                }));
        holder.addView(opt, Rows.groupLp(c, pal));
    }

    private void cardMenu(final int idx, final HomeItem k) {
        Sheet sh = new Sheet(getContext(), nameOf(k));
        if (idx > 0) {
            sh.row(Glyphs.ARROWUP, "Move Up", null, false, new Runnable() {
                @Override
                public void run() {
                    move(idx, idx - 1);
                }
            });
        }
        if (idx < stack.kids.size() - 1) {
            sh.row(Glyphs.IMPORT, "Move Down", null, false, new Runnable() {
                @Override
                public void run() {
                    move(idx, idx + 1);
                }
            });
        }
        sh.row(Glyphs.TRASH, "Remove from Stack", null, true, new Runnable() {
            @Override
            public void run() {
                remove(k);
            }
        });
        sh.show();
    }

    /** Takes a card out; its widget or note text is only let go of once Undo has passed. */
    private void remove(final HomeItem k) {
        final HomeActivity act = HomeActivity.I;
        // whatever an earlier message offered to undo is final now
        if (act.hud != null) act.hud.commit();
        final int at = stack.kids.indexOf(k);
        if (at < 0) return;
        final int was = stack.stackIndex;
        final String nid = Notes.idOf(k.provider);
        stack.kids.remove(at);
        stack.stackIndex = Util.clampi(was > at ? was - 1 : was, 0, Math.max(0, stack.kids.size() - 1));
        s.stackChanged(stack);
        rebuild();
        final Runnable letGo = new Runnable() {
            @Override
            public void run() {
                if (k.type == HomeItem.WIDGET && k.widgetId >= 0) act.deleteWidget(k.widgetId);
                if (nid != null && !s.hasNote(nid)) Notes.forget(nid);
            }
        };
        boolean written = nid != null && Notes.get(nid).trim().length() > 0;
        act.toast(written ? "Note and its text removed" : "Removed from the stack", "Undo", new Runnable() {
            @Override
            public void run() {
                if (!s.model.items.contains(stack)) {
                    letGo.run();
                    act.toast("Home has changed since, so this can’t be undone", null, null, null);
                    return;
                }
                stack.kids.add(Math.min(at, stack.kids.size()), k);
                stack.stackIndex = Util.clampi(was, 0, stack.kids.size() - 1);
                s.stackChanged(stack);
                refreshOpen();
            }
        }, letGo);
    }

    private void move(int from, int to) {
        HomeItem k = stack.kids.remove(from);
        stack.kids.add(to, k);
        if (stack.stackIndex == from) stack.stackIndex = to;
        else if (stack.stackIndex == to) stack.stackIndex = from;
        s.stackChanged(stack);
        rebuild();
    }

}
