package app.personal.launcher;

import android.appwidget.AppWidgetProviderInfo;
import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import app.personal.launcher.Rows;
import app.personal.launcher.Ui;
import java.lang.ref.WeakReference;

/* loaded from: classes.dex */
final class StackEditor extends ListPane {
    private static WeakReference<StackEditor> open;
    private final LinearLayout holder;
    private final HomeSurface s;
    private final HomeItem stack;

    StackEditor(Context context, HomeSurface homeSurface, HomeItem homeItem) {
        super(context, "Smart Stack");
        this.s = homeSurface;
        this.stack = homeItem;
        this.holder = new LinearLayout(context);
        this.holder.setOrientation(1);
        this.body.addView(this.holder, new LinearLayout.LayoutParams(-1, -2));
        open = new WeakReference<>(this);
        rebuild();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void cardMenu(final int i, final HomeItem homeItem) {
        Sheet sheet = new Sheet(getContext(), nameOf(homeItem));
        if (i > 0) {
            sheet.row(21, "Move Up", null, false, new Runnable() { // from class: app.personal.launcher.StackEditor.6
                @Override // java.lang.Runnable
                public void run() {
                    StackEditor.this.move(i, i - 1);
                }
            });
        }
        if (i < this.stack.kids.size() - 1) {
            sheet.row(25, "Move Down", null, false, new Runnable() { // from class: app.personal.launcher.StackEditor.7
                @Override // java.lang.Runnable
                public void run() {
                    StackEditor.this.move(i, i + 1);
                }
            });
        }
        sheet.row(12, "Remove from Stack", null, true, new Runnable() { // from class: app.personal.launcher.StackEditor.8
            @Override // java.lang.Runnable
            public void run() {
                StackEditor.this.stack.kids.remove(homeItem);
                if (homeItem.type == 1 && homeItem.widgetId >= 0) {
                    HomeActivity.I.deleteWidget(homeItem.widgetId);
                }
                String idOf = Notes.idOf(homeItem.provider);
                if (idOf != null && !StackEditor.this.s.hasNote(idOf)) {
                    Notes.set(idOf, "");
                }
                StackEditor.this.stack.stackIndex = Util.clampi(StackEditor.this.stack.stackIndex, 0, Math.max(0, StackEditor.this.stack.kids.size() - 1));
                StackEditor.this.s.stackChanged(StackEditor.this.stack);
                StackEditor.this.rebuild();
            }
        });
        sheet.show();
    }

    private int glyphOf(HomeItem homeItem) {
        if (Notes.idOf(homeItem.provider) != null) {
            return 36;
        }
        return "feed".equals(homeItem.provider) ? 16 : 27;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void move(int i, int i2) {
        this.stack.kids.add(i2, this.stack.kids.remove(i));
        if (this.stack.stackIndex == i) {
            this.stack.stackIndex = i2;
        } else if (this.stack.stackIndex == i2) {
            this.stack.stackIndex = i;
        }
        this.s.stackChanged(this.stack);
        rebuild();
    }

    private String nameOf(HomeItem homeItem) {
        String label = PrismCards.label(homeItem);
        if (label != null) {
            return label;
        }
        try {
            AppWidgetProviderInfo appWidgetInfo = HomeActivity.I.widgetManager.getAppWidgetInfo(homeItem.widgetId);
            if (appWidgetInfo != null) {
                return appWidgetInfo.loadLabel(getContext().getPackageManager());
            }
        } catch (Exception e) {
        }
        return "Widget";
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void rebuild() {
        Context context = getContext();
        this.holder.removeAllViews();
        this.holder.addView(Rows.sectionHeader(context, this.pal, "In this stack"));
        Rows.Group group = new Rows.Group(context, this.pal);
        if (this.stack.kids.isEmpty()) {
            group.add(Rows.row(context, this.pal, 0, "Nothing here yet", "Add widgets below", false), false);
        }
        final int i = 0;
        while (i < this.stack.kids.size()) {
            final HomeItem homeItem = this.stack.kids.get(i);
            LinearLayout row = Rows.row(context, this.pal, glyphOf(homeItem), nameOf(homeItem), i == this.stack.stackIndex ? "Showing now" : null, false);
            Rows.addTrailing(row, Rows.chevron(context, this.pal));
            row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.StackEditor.1
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    StackEditor.this.cardMenu(i, homeItem);
                }
            });
            group.add(row);
            i++;
        }
        this.holder.addView(group, Rows.groupLp(context));
        this.holder.addView(Rows.footer(context, this.pal, "On Home, swipe up or down on the stack to flip through it. A widget with a list of its own, like a calendar, scrolls first; swipe along the stack’s right edge to flip past it."));
        this.holder.addView(Rows.sectionHeader(context, this.pal, "Add"));
        Rows.Group group2 = new Rows.Group(context, this.pal);
        LinearLayout row2 = Rows.row(context, this.pal, 27, "Add a Widget…", "Any widget from your apps", false);
        row2.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.StackEditor.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                HomeActivity.I.pushPane(new WidgetPicker(StackEditor.this.getContext(), StackEditor.this.stack));
            }
        });
        group2.add(row2);
        LinearLayout row3 = Rows.row(context, this.pal, 36, "Quick Note", null, false);
        row3.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.StackEditor.3
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                StackEditor.this.s.addCardToStack(StackEditor.this.stack, "note:" + StackEditor.this.s.freshNoteId());
                StackEditor.this.rebuild();
            }
        });
        group2.add(row3);
        LinearLayout row4 = Rows.row(context, this.pal, 16, "Feed Headlines", null, false);
        row4.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.StackEditor.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                StackEditor.this.s.addCardToStack(StackEditor.this.stack, "feed");
                StackEditor.this.rebuild();
            }
        });
        group2.add(row4);
        this.holder.addView(group2, Rows.groupLp(context));
        this.holder.addView(Rows.pad(context, 18));
        Rows.Group group3 = new Rows.Group(context, this.pal);
        group3.add(new Rows.SwitchRow(context, this.pal, 3, "Smart Rotate", "Turns to new articles, or to a note you just added to from search", this.stack.smartRotate, new Ui.IosSwitch.Listener() { // from class: app.personal.launcher.StackEditor.5
            @Override // app.personal.launcher.Ui.IosSwitch.Listener
            public void onChanged(boolean z) {
                StackEditor.this.stack.smartRotate = z;
                StackEditor.this.s.model.saveQuiet();
            }
        }));
        this.holder.addView(group3, Rows.groupLp(context));
    }

    static void refreshOpen() {
        StackEditor stackEditor = open == null ? null : open.get();
        if (stackEditor == null || !stackEditor.isAttachedToWindow()) {
            return;
        }
        stackEditor.rebuild();
    }
}
