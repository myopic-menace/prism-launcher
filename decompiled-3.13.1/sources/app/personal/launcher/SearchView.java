package app.personal.launcher;

import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherApps;
import android.content.pm.ShortcutInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Process;
import android.provider.ContactsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import app.personal.launcher.Commands;
import app.personal.launcher.FileIndex;
import app.personal.launcher.Gfx;
import app.personal.launcher.Rows;
import app.personal.launcher.SettingsIndex;
import app.personal.launcher.Ui;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Future;
import org.json.JSONArray;

/* loaded from: classes.dex */
public class SearchView extends FrameLayout implements Ui.InsetsAware {
    private static final int FEW = 3;
    private final HomeActivity act;
    private final Runnable cascade;
    private boolean cascadeNext;
    private final Ui.IconButton clearBtn;
    private final LinearLayout content;
    private final View dim;
    private boolean enterPending;
    private final EditText field;
    private Runnable firstPerson;
    private volatile int gen;
    private boolean lastEmpty;
    private String lastRun;
    private final Pal pal;
    private boolean personDone;
    private Runnable personFallback;
    private float progress;
    private String query;
    private final LinearLayout results;
    private final Runnable runner;
    private final ScrollView scroll;
    private final Map<String, String> senderNames;
    private volatile List<ShortcutInfo> shortcuts;
    private Future<?> suggestTask;
    private final HomeSurface surface;
    private Runnable topHit;
    private final Comparator<AppEntry> usage;

    /* renamed from: app.personal.launcher.SearchView$32, reason: invalid class name */
    class AnonymousClass32 implements Runnable {
        final /* synthetic */ int val$g;
        final /* synthetic */ String val$ql;
        final /* synthetic */ LinearLayout val$secFiles;

        /* renamed from: app.personal.launcher.SearchView$32$1, reason: invalid class name */
        class AnonymousClass1 implements Runnable {
            final /* synthetic */ List val$docs;

            AnonymousClass1(List list) {
                this.val$docs = list;
            }

            @Override // java.lang.Runnable
            public void run() {
                if (AnonymousClass32.this.val$g != SearchView.this.gen) {
                    return;
                }
                SearchView.this.fillFewData(AnonymousClass32.this.val$secFiles, "Files", this.val$docs, new Maker<FileIndex.Doc>() { // from class: app.personal.launcher.SearchView.32.1.1
                    @Override // app.personal.launcher.SearchView.Maker
                    public View make(final FileIndex.Doc doc) {
                        String readable = FileIndex.readable(doc.size);
                        SearchView searchView = SearchView.this;
                        String str = doc.name;
                        if (readable.length() == 0) {
                            readable = null;
                        }
                        return searchView.resultRow(30, str, readable, new Runnable() { // from class: app.personal.launcher.SearchView.32.1.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                Intent intent = new Intent("android.intent.action.VIEW");
                                intent.setDataAndType(doc.uri, doc.mime);
                                intent.addFlags(1);
                                SearchView.this.act.startSafely(intent);
                            }
                        });
                    }
                }, true);
            }
        }

        AnonymousClass32(int i, String str, LinearLayout linearLayout) {
            this.val$g = i;
            this.val$ql = str;
            this.val$secFiles = linearLayout;
        }

        @Override // java.lang.Runnable
        public void run() {
            if (this.val$g != SearchView.this.gen) {
                return;
            }
            LauncherApp.I.main.post(new AnonymousClass1(FileIndex.search(this.val$ql, 40)));
        }
    }

    /* renamed from: app.personal.launcher.SearchView$33, reason: invalid class name */
    class AnonymousClass33 implements Runnable {
        final /* synthetic */ int val$g;
        final /* synthetic */ String val$ql;
        final /* synthetic */ LinearLayout val$secContacts;

        /* renamed from: app.personal.launcher.SearchView$33$1, reason: invalid class name */
        class AnonymousClass1 implements Runnable {
            final /* synthetic */ List val$hits;

            AnonymousClass1(List list) {
                this.val$hits = list;
            }

            @Override // java.lang.Runnable
            public void run() {
                if (AnonymousClass33.this.val$g != SearchView.this.gen) {
                    return;
                }
                SearchView.this.fillFewData(AnonymousClass33.this.val$secContacts, "Contacts", this.val$hits, new Maker<String[]>() { // from class: app.personal.launcher.SearchView.33.1.1
                    @Override // app.personal.launcher.SearchView.Maker
                    public View make(final String[] strArr) {
                        return SearchView.this.resultRow(29, strArr[2], strArr[3], new Runnable() { // from class: app.personal.launcher.SearchView.33.1.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                try {
                                    SearchView.this.act.startSafely(new Intent("android.intent.action.VIEW", ContactsContract.Contacts.getLookupUri(Long.parseLong(strArr[0]), strArr[1])));
                                } catch (Exception e) {
                                }
                            }
                        });
                    }
                }, true);
            }
        }

        AnonymousClass33(int i, String str, LinearLayout linearLayout) {
            this.val$g = i;
            this.val$ql = str;
            this.val$secContacts = linearLayout;
        }

        @Override // java.lang.Runnable
        public void run() {
            if (this.val$g != SearchView.this.gen) {
                return;
            }
            LauncherApp.I.main.post(new AnonymousClass1(SearchView.this.queryContacts(this.val$ql)));
        }
    }

    /* renamed from: app.personal.launcher.SearchView$34, reason: invalid class name */
    class AnonymousClass34 implements Runnable {
        final /* synthetic */ int val$g;
        final /* synthetic */ String val$ql;
        final /* synthetic */ LinearLayout val$secMessages;

        /* renamed from: app.personal.launcher.SearchView$34$1, reason: invalid class name */
        class AnonymousClass1 implements Runnable {
            final /* synthetic */ List val$hits;

            AnonymousClass1(List list) {
                this.val$hits = list;
            }

            @Override // java.lang.Runnable
            public void run() {
                if (AnonymousClass34.this.val$g != SearchView.this.gen) {
                    return;
                }
                SearchView.this.fillFewData(AnonymousClass34.this.val$secMessages, "Messages", this.val$hits, new Maker<String[]>() { // from class: app.personal.launcher.SearchView.34.1.1
                    @Override // app.personal.launcher.SearchView.Maker
                    public View make(final String[] strArr) {
                        return SearchView.this.resultRow(30, (strArr[3] != null ? strArr[3] : strArr[0] != null ? strArr[0] : "Draft") + "  ·  " + Util.relativeTime(Long.parseLong(strArr[2])), strArr[1], new Runnable() { // from class: app.personal.launcher.SearchView.34.1.1.1
                            @Override // java.lang.Runnable
                            public void run() {
                                if (strArr[0] != null) {
                                    SearchView.this.act.startSafely(new Intent("android.intent.action.SENDTO", Uri.fromParts("smsto", strArr[0], null)));
                                } else {
                                    SearchView.this.act.startSafely(Intent.makeMainSelectorActivity("android.intent.action.MAIN", "android.intent.category.APP_MESSAGING").addFlags(268435456));
                                }
                            }
                        });
                    }
                }, true);
            }
        }

        AnonymousClass34(int i, String str, LinearLayout linearLayout) {
            this.val$g = i;
            this.val$ql = str;
            this.val$secMessages = linearLayout;
        }

        @Override // java.lang.Runnable
        public void run() {
            if (this.val$g != SearchView.this.gen) {
                return;
            }
            LauncherApp.I.main.post(new AnonymousClass1(SearchView.this.querySms(this.val$ql, this.val$g)));
        }
    }

    /* renamed from: app.personal.launcher.SearchView$41, reason: invalid class name */
    class AnonymousClass41 implements Runnable {
        final /* synthetic */ int val$g;
        final /* synthetic */ Commands.PersonQuery val$pq;
        final /* synthetic */ LinearLayout val$sec;

        AnonymousClass41(Commands.PersonQuery personQuery, int i, LinearLayout linearLayout) {
            this.val$pq = personQuery;
            this.val$g = i;
            this.val$sec = linearLayout;
        }

        @Override // java.lang.Runnable
        public void run() {
            String str;
            String[] split = this.val$pq.name.split("\\s+");
            final List arrayList = new ArrayList();
            final String str2 = "";
            int min = this.val$pq.text ? Math.min(3, split.length) : split.length;
            while (true) {
                if (min < 1 || !arrayList.isEmpty()) {
                    break;
                }
                StringBuilder sb = new StringBuilder();
                int i = 0;
                while (i < min) {
                    sb.append(i > 0 ? " " : "").append(split[i]);
                    i++;
                }
                List queryContacts = SearchView.this.queryContacts(sb.toString().toLowerCase(Locale.ROOT));
                if (queryContacts.isEmpty()) {
                    str = str2;
                    queryContacts = arrayList;
                } else {
                    StringBuilder sb2 = new StringBuilder();
                    for (int i2 = min; i2 < split.length; i2++) {
                        sb2.append(sb2.length() > 0 ? " " : "").append(split[i2]);
                    }
                    str = sb2.toString();
                }
                if (!this.val$pq.text) {
                    str2 = str;
                    arrayList = queryContacts;
                    break;
                } else {
                    min--;
                    str2 = str;
                    arrayList = queryContacts;
                }
            }
            if (arrayList.size() > 3) {
                arrayList = arrayList.subList(0, 3);
            }
            LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.SearchView.41.1
                @Override // java.lang.Runnable
                public void run() {
                    if (AnonymousClass41.this.val$g != SearchView.this.gen) {
                        return;
                    }
                    ArrayList arrayList2 = new ArrayList();
                    for (String[] strArr : arrayList) {
                        final String str3 = strArr[3];
                        if (str3 != null) {
                            final Runnable runnable = new Runnable() { // from class: app.personal.launcher.SearchView.41.1.1
                                @Override // java.lang.Runnable
                                public void run() {
                                    if (AnonymousClass41.this.val$pq.text) {
                                        Commands.sms(str3, str2);
                                    } else {
                                        Commands.start(new Intent("android.intent.action.DIAL", Uri.parse("tel:" + Uri.encode(str3))).addFlags(268435456));
                                    }
                                }
                            };
                            if (SearchView.this.firstPerson == null) {
                                SearchView.this.firstPerson = new Runnable() { // from class: app.personal.launcher.SearchView.41.1.2
                                    @Override // java.lang.Runnable
                                    public void run() {
                                        SearchView.this.go(runnable);
                                    }
                                };
                            }
                            arrayList2.add(SearchView.this.commandRow(new Commands.Command(AnonymousClass41.this.val$pq.text ? 33 : 32, (AnonymousClass41.this.val$pq.text ? "Text " : "Call ") + strArr[2], (!AnonymousClass41.this.val$pq.text || str2.length() <= 0) ? str3 : "“" + str2 + "”  ·  " + str3, runnable)));
                        }
                    }
                    SearchView.this.fillLate(AnonymousClass41.this.val$sec, null, arrayList2);
                    SearchView.this.personDone = true;
                    if (SearchView.this.enterPending) {
                        SearchView.this.enterPending = false;
                        if (SearchView.this.firstPerson != null) {
                            SearchView.this.firstPerson.run();
                        } else if (SearchView.this.personFallback != null) {
                            SearchView.this.personFallback.run();
                        }
                    }
                }
            });
        }
    }

    interface Maker<T> {
        View make(T t);
    }

    public SearchView(Context context, HomeSurface homeSurface) {
        super(context);
        this.query = "";
        this.senderNames = new ConcurrentHashMap();
        this.runner = new Runnable() { // from class: app.personal.launcher.SearchView.1
            @Override // java.lang.Runnable
            public void run() {
                SearchView.this.run(SearchView.this.query);
            }
        };
        this.usage = new Comparator<AppEntry>() { // from class: app.personal.launcher.SearchView.19
            @Override // java.util.Comparator
            public int compare(AppEntry appEntry, AppEntry appEntry2) {
                return LauncherApp.I.apps.launchCount(appEntry2) - LauncherApp.I.apps.launchCount(appEntry);
            }
        };
        this.cascadeNext = true;
        this.lastEmpty = true;
        this.cascade = new Runnable() { // from class: app.personal.launcher.SearchView.20
            @Override // java.lang.Runnable
            public void run() {
                int i;
                float dpf = Util.dpf(SearchView.this.getContext(), 12.0f);
                DecelerateInterpolator decelerateInterpolator = new DecelerateInterpolator(2.0f);
                int i2 = 0;
                int i3 = 0;
                while (i2 < SearchView.this.results.getChildCount()) {
                    View childAt = SearchView.this.results.getChildAt(i2);
                    if ((childAt instanceof ViewGroup) && ((ViewGroup) childAt).getChildCount() == 0) {
                        i = i3;
                    } else {
                        childAt.setAlpha(0.0f);
                        childAt.setTranslationY(dpf);
                        childAt.animate().alpha(1.0f).translationY(0.0f).setStartDelay(Math.min(i3, 6) * 35).setDuration(240L).setInterpolator(decelerateInterpolator).start();
                        i = i3 + 1;
                    }
                    i2++;
                    i3 = i;
                }
            }
        };
        this.surface = homeSurface;
        this.act = HomeActivity.I;
        this.pal = this.act.pal;
        this.dim = new View(context);
        if (this.pal.night) {
            this.dim.setBackground(new Gfx.Orbs(context, -603321327, Gfx.gradA(this.pal), Gfx.gradB(this.pal)).strength(48, 42).drift());
        } else {
            this.dim.setBackgroundColor(-755697926);
        }
        addView(this.dim, new FrameLayout.LayoutParams(-1, -1));
        this.content = new LinearLayout(context);
        this.content.setOrientation(1);
        addView(this.content, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setPadding(Util.dp(context, 16.0f), Util.dp(context, 8.0f), Util.dp(context, 8.0f), Util.dp(context, 8.0f));
        FrameLayout frameLayout = new FrameLayout(context);
        frameLayout.setBackground(this.pal.night ? new GlassDrawable(352321535, 872415231, Util.dpf(context, 0.8f), Util.dpf(context, 100.0f)) : Gfx.pill(context, this.pal.field));
        this.field = new EditText(context);
        if (Fonts.regular() != null) {
            this.field.setTypeface(Fonts.regular());
        }
        this.field.setBackground(null);
        this.field.setSingleLine(true);
        this.field.setHint("Search");
        this.field.setHintTextColor(this.pal.text3);
        this.field.setTextColor(this.pal.text);
        this.field.setTextSize(17.0f);
        this.field.setPadding(Util.dp(context, 44.0f), 0, Util.dp(context, 40.0f), 0);
        this.field.setInputType(524289);
        this.field.setImeOptions(3);
        frameLayout.addView(this.field, new FrameLayout.LayoutParams(-1, Util.dp(context, 46.0f)));
        Ui.IconButton iconButton = new Ui.IconButton(context, 9, this.pal.text3, 19.0f);
        iconButton.setClickable(false);
        frameLayout.addView(iconButton, new FrameLayout.LayoutParams(Util.dp(context, 44.0f), Util.dp(context, 46.0f)));
        this.clearBtn = new Ui.IconButton(context, 2, this.pal.text3, 16.0f);
        this.clearBtn.setVisibility(8);
        frameLayout.addView(this.clearBtn, new FrameLayout.LayoutParams(Util.dp(context, 40.0f), Util.dp(context, 46.0f), 8388613));
        linearLayout.addView(frameLayout, new LinearLayout.LayoutParams(0, Util.dp(context, 46.0f), 1.0f));
        TextView text = Ui.text(context, "Cancel", 16.0f, this.pal.accent, Ui.medium());
        text.setPadding(Util.dp(context, 14.0f), Util.dp(context, 10.0f), Util.dp(context, 10.0f), Util.dp(context, 10.0f));
        text.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.2
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SearchView.this.surface.closeSearch();
            }
        });
        Rows.dim(text);
        linearLayout.addView(text);
        this.content.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        this.scroll = new ScrollView(context);
        this.scroll.setVerticalScrollBarEnabled(false);
        this.scroll.setOverScrollMode(1);
        this.scroll.setClipToPadding(false);
        this.scroll.setOnTouchListener(new View.OnTouchListener() { // from class: app.personal.launcher.SearchView.3
            @Override // android.view.View.OnTouchListener
            public boolean onTouch(View view, MotionEvent motionEvent) {
                if (motionEvent.getActionMasked() != 2 || !SearchView.this.field.hasFocus() || SearchView.this.scroll.getScrollY() <= 0) {
                    return false;
                }
                SearchView.this.hideKeyboard();
                return false;
            }
        });
        this.results = new LinearLayout(context);
        this.results.setOrientation(1);
        this.scroll.addView(this.results, new FrameLayout.LayoutParams(-1, -2));
        this.content.addView(this.scroll, new LinearLayout.LayoutParams(-1, 0, 1.0f));
        this.clearBtn.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.4
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SearchView.this.field.setText("");
            }
        });
        this.field.addTextChangedListener(new TextWatcher() { // from class: app.personal.launcher.SearchView.5
            @Override // android.text.TextWatcher
            public void afterTextChanged(Editable editable) {
                SearchView.this.query = editable.toString().trim();
                SearchView.this.clearBtn.setVisibility(editable.length() > 0 ? 0 : 8);
                LauncherApp.I.main.removeCallbacks(SearchView.this.runner);
                LauncherApp.I.main.postDelayed(SearchView.this.runner, SearchView.this.query.length() == 0 ? 0L : 90L);
            }

            @Override // android.text.TextWatcher
            public void beforeTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }

            @Override // android.text.TextWatcher
            public void onTextChanged(CharSequence charSequence, int i, int i2, int i3) {
            }
        });
        this.field.setOnEditorActionListener(new TextView.OnEditorActionListener() { // from class: app.personal.launcher.SearchView.6
            @Override // android.widget.TextView.OnEditorActionListener
            public boolean onEditorAction(TextView textView, int i, KeyEvent keyEvent) {
                if (SearchView.this.query.length() != 0) {
                    LauncherApp.I.main.removeCallbacks(SearchView.this.runner);
                    if (!SearchView.this.query.equals(SearchView.this.lastRun)) {
                        SearchView.this.run(SearchView.this.query);
                    }
                    if (SearchView.this.topHit != null) {
                        SearchView.this.topHit.run();
                    }
                }
                return true;
            }
        });
        setVisibility(4);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public AppIconView appIcon(final AppEntry appEntry) {
        final AppIconView appIconView = new AppIconView(getContext());
        appIconView.bind(appEntry, true);
        appIconView.setLabelStyle(this.pal.text, this.pal.night);
        appIconView.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.37
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SearchView.this.remember(SearchView.this.query);
                SearchView.this.hideKeyboard();
                LauncherApp.I.apps.launch(appEntry, appIconView);
                SearchView.this.surface.closeSearch();
            }
        });
        appIconView.setOnLongClickListener(new Ui.LongPress() { // from class: app.personal.launcher.SearchView.38
            @Override // android.view.View.OnLongClickListener
            public boolean onLongClick(View view) {
                Util.longPress(view);
                SearchView.this.hideKeyboard();
                SearchView.this.surface.showMenu(appIconView, SearchView.this.surface.appEntries(appEntry, appIconView, false, true));
                return true;
            }
        });
        return appIconView;
    }

    private View clipboardRow() {
        final ClipboardManager clipboardManager = (ClipboardManager) getContext().getSystemService("clipboard");
        if (clipboardManager == null || !clipboardManager.hasPrimaryClip()) {
            return null;
        }
        ClipDescription primaryClipDescription = clipboardManager.getPrimaryClipDescription();
        if (primaryClipDescription == null || !primaryClipDescription.hasMimeType("text/*")) {
            return null;
        }
        long currentTimeMillis = System.currentTimeMillis() - primaryClipDescription.getTimestamp();
        if (currentTimeMillis < 0 || currentTimeMillis > 600000) {
            return null;
        }
        return resultRowNoClose(30, "Use what you copied", "Copied " + (currentTimeMillis < 60000 ? "just now" : (currentTimeMillis / 60000) + " min ago") + " · opens a link, dials a number or searches it", new Runnable() { // from class: app.personal.launcher.SearchView.17
            @Override // java.lang.Runnable
            public void run() {
                CharSequence charSequence = null;
                try {
                    ClipData primaryClip = clipboardManager.getPrimaryClip();
                    if (primaryClip != null && primaryClip.getItemCount() > 0) {
                        charSequence = primaryClip.getItemAt(0).coerceToText(SearchView.this.getContext());
                    }
                } catch (Exception e) {
                }
                if (charSequence == null) {
                    return;
                }
                final String trim = charSequence.toString().trim();
                if (trim.isEmpty()) {
                    return;
                }
                if (!(trim.contains("@") && !trim.contains("://")) && Patterns.WEB_URL.matcher(trim).matches() && !trim.contains(" ")) {
                    if (!trim.matches("(?i)^[a-z][a-z0-9+.-]*://.*")) {
                        trim = "https://" + trim;
                    }
                    SearchView.this.go(new Runnable() { // from class: app.personal.launcher.SearchView.17.1
                        @Override // java.lang.Runnable
                        public void run() {
                            SearchView.this.act.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(trim)));
                        }
                    });
                } else {
                    if (trim.matches("^[+\\d][\\d\\s().-]{5,}$")) {
                        SearchView.this.go(new Runnable() { // from class: app.personal.launcher.SearchView.17.2
                            @Override // java.lang.Runnable
                            public void run() {
                                SearchView.this.act.startSafely(new Intent("android.intent.action.DIAL", Uri.parse("tel:" + Uri.encode(trim))));
                            }
                        });
                        return;
                    }
                    if (trim.length() > 200) {
                        trim = trim.substring(0, 200);
                    }
                    SearchView.this.field.setText(trim);
                    SearchView.this.field.setSelection(trim.length());
                }
            }
        });
    }

    /* JADX INFO: Access modifiers changed from: private */
    public View commandRow(final Commands.Command command) {
        LinearLayout row = Rows.row(getContext(), this.pal, command.glyph, command.title, command.sub, false);
        Rows.addTrailing(row, Rows.chevron(getContext(), this.pal));
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.39
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.confirm(view);
                SearchView.this.go(command.run);
            }
        });
        return row;
    }

    private String contactName(ContentResolver contentResolver, String str) {
        Cursor cursor;
        Cursor cursor2 = null;
        if (str == null || !has("android.permission.READ_CONTACTS")) {
            return null;
        }
        try {
            Cursor query = contentResolver.query(Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(str)), new String[]{"display_name"}, null, null, null);
            if (query != null) {
                try {
                    if (query.moveToFirst()) {
                        String string = query.getString(0);
                        if (query == null) {
                            return string;
                        }
                        query.close();
                        return string;
                    }
                } catch (Exception e) {
                    cursor = query;
                    if (cursor != null) {
                        cursor.close();
                    }
                    return null;
                } catch (Throwable th) {
                    th = th;
                    cursor2 = query;
                    if (cursor2 != null) {
                        cursor2.close();
                    }
                    throw th;
                }
            }
            if (query != null) {
                query.close();
            }
        } catch (Exception e2) {
            cursor = null;
        } catch (Throwable th2) {
            th = th2;
        }
        return null;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void fill(LinearLayout linearLayout, String str, List<View> list) {
        Context context = getContext();
        linearLayout.removeAllViews();
        if (list.isEmpty()) {
            return;
        }
        if (str != null) {
            linearLayout.addView(Rows.sectionHeader(context, this.pal, str));
        } else {
            linearLayout.addView(Rows.pad(context, 8));
        }
        Rows.Group group = new Rows.Group(context, this.pal);
        Iterator<View> it = list.iterator();
        while (it.hasNext()) {
            group.add(it.next());
        }
        linearLayout.addView(group, Rows.groupLp(context));
    }

    private void fillFew(final LinearLayout linearLayout, final String str, final List<View> list, boolean z) {
        if (list.size() <= 4) {
            if (z) {
                fillLate(linearLayout, str, list);
                return;
            } else {
                fill(linearLayout, str, list);
                return;
            }
        }
        ArrayList arrayList = new ArrayList(list.subList(0, 3));
        arrayList.add(seeAll(list.size(), new Runnable() { // from class: app.personal.launcher.SearchView.9
            @Override // java.lang.Runnable
            public void run() {
                SearchView.this.fill(linearLayout, str, list);
            }
        }));
        if (z) {
            fillLate(linearLayout, str, arrayList);
        } else {
            fill(linearLayout, str, arrayList);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public <T> void fillFewData(final LinearLayout linearLayout, final String str, final List<T> list, final Maker<T> maker, boolean z) {
        ArrayList arrayList = new ArrayList();
        boolean z2 = list.size() > 4;
        int size = z2 ? 3 : list.size();
        for (int i = 0; i < size; i++) {
            arrayList.add(maker.make(list.get(i)));
        }
        if (z2) {
            arrayList.add(seeAll(list.size(), new Runnable() { // from class: app.personal.launcher.SearchView.8
                @Override // java.lang.Runnable
                public void run() {
                    ArrayList arrayList2 = new ArrayList();
                    Iterator it = list.iterator();
                    while (it.hasNext()) {
                        arrayList2.add(maker.make(it.next()));
                    }
                    SearchView.this.fill(linearLayout, str, arrayList2);
                }
            }));
        }
        if (z) {
            fillLate(linearLayout, str, arrayList);
        } else {
            fill(linearLayout, str, arrayList);
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void fillLate(LinearLayout linearLayout, String str, List<View> list) {
        boolean z = linearLayout.getChildCount() > 0;
        fill(linearLayout, str, list);
        if (z || linearLayout.getChildCount() <= 0) {
            return;
        }
        linearLayout.setAlpha(0.0f);
        linearLayout.animate().alpha(1.0f).setDuration(180L).start();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void fillWeb(LinearLayout linearLayout, final String str, List<String> list) {
        ArrayList arrayList = new ArrayList();
        final Runnable runnable = new Runnable() { // from class: app.personal.launcher.SearchView.42
            @Override // java.lang.Runnable
            public void run() {
                SearchView.this.act.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(SearchEngines.searchUrl(str))));
            }
        };
        arrayList.add(resultRow(9, "Search " + SearchEngines.displayName(SearchEngines.current()) + " for “" + str + "”", null, runnable));
        for (final String str2 : list) {
            if (!str2.equalsIgnoreCase(str)) {
                arrayList.add(resultRow(9, str2, null, new Runnable() { // from class: app.personal.launcher.SearchView.43
                    @Override // java.lang.Runnable
                    public void run() {
                        SearchView.this.act.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(SearchEngines.searchUrl(str2))));
                    }
                }));
            }
        }
        fill(linearLayout, "Web", arrayList);
        if (this.topHit == null) {
            this.topHit = new Runnable() { // from class: app.personal.launcher.SearchView.44
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.go(runnable);
                }
            };
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void go(Runnable runnable) {
        remember(this.query);
        hideKeyboard();
        this.surface.closeSearch();
        if (runnable != null) {
            runnable.run();
        }
    }

    private boolean has(String str) {
        return getContext().checkSelfPermission(str) == 0;
    }

    private void loadShortcuts() {
        this.shortcuts = null;
        LauncherApp.I.io.execute(new Runnable() { // from class: app.personal.launcher.SearchView.7
            @Override // java.lang.Runnable
            public void run() {
                ArrayList arrayList = new ArrayList();
                try {
                    LauncherApps.ShortcutQuery shortcutQuery = new LauncherApps.ShortcutQuery();
                    shortcutQuery.setQueryFlags(9);
                    List<ShortcutInfo> shortcuts = LauncherApp.I.apps.launcherApps().getShortcuts(shortcutQuery, Process.myUserHandle());
                    if (shortcuts != null) {
                        for (ShortcutInfo shortcutInfo : shortcuts) {
                            if (shortcutInfo.isEnabled() && shortcutInfo.getShortLabel() != null) {
                                arrayList.add(shortcutInfo);
                            }
                        }
                    }
                } catch (Exception e) {
                }
                SearchView.this.shortcuts = arrayList;
            }
        });
    }

    private LinearLayout newSection() {
        LinearLayout linearLayout = new LinearLayout(getContext());
        linearLayout.setOrientation(1);
        this.results.addView(linearLayout, new LinearLayout.LayoutParams(-1, -2));
        return linearLayout;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void openSetting(SettingsIndex.Entry entry) {
        if (!entry.own) {
            try {
                this.act.startActivity(entry.intent());
                return;
            } catch (Exception e) {
                try {
                    this.act.startActivity(new Intent("android.settings.SETTINGS"));
                    return;
                } catch (Exception e2) {
                    Util.toast(getContext(), "Can't open settings");
                    return;
                }
            }
        }
        if (entry.title.equals("RSS feeds")) {
            this.act.openFeedManager();
            return;
        }
        if (entry.title.equals("Hidden apps")) {
            this.act.pushPane(new HiddenAppsPane(getContext()));
            return;
        }
        if (entry.title.equals("Launcher settings")) {
            this.act.openSettings();
        } else if (entry.title.equals("Icon style")) {
            this.act.openSettingsAt("Icons");
        } else {
            this.act.openSettingsAt(entry.title);
        }
    }

    private void people(LinearLayout linearLayout, Commands.PersonQuery personQuery, int i) {
        this.firstPerson = null;
        this.personDone = false;
        this.enterPending = false;
        if (has("android.permission.READ_CONTACTS")) {
            LauncherApp.I.io.execute(new AnonymousClass41(personQuery, i, linearLayout));
            return;
        }
        ArrayList arrayList = new ArrayList();
        arrayList.add(resultRowNoClose(personQuery.text ? 33 : 32, (personQuery.text ? "Text " : "Call ") + "by name", "Allow access to your contacts", new Runnable() { // from class: app.personal.launcher.SearchView.40
            @Override // java.lang.Runnable
            public void run() {
                SearchView.this.act.requestPerms(new String[]{"android.permission.READ_CONTACTS"});
            }
        }));
        fill(linearLayout, null, arrayList);
    }

    /* JADX INFO: Access modifiers changed from: private */
    public List<String[]> queryContacts(String str) {
        Throwable th;
        Cursor cursor;
        Cursor cursor2 = null;
        ArrayList arrayList = new ArrayList();
        try {
            cursor = getContext().getContentResolver().query(Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(str)).buildUpon().appendQueryParameter("limit", "80").build(), new String[]{"contact_id", "lookup", "display_name", "data1"}, null, null, "display_name COLLATE NOCASE ASC");
            try {
                HashSet hashSet = new HashSet();
                while (cursor != null) {
                    if (!cursor.moveToNext() || arrayList.size() >= 40) {
                        break;
                    }
                    String string = cursor.getString(0);
                    if (string != null && hashSet.add(string)) {
                        arrayList.add(new String[]{string, cursor.getString(1), cursor.getString(2), cursor.getString(3)});
                    }
                }
                if (cursor != null) {
                    cursor.close();
                }
            } catch (Exception e) {
                if (cursor != null) {
                    cursor.close();
                }
                return arrayList;
            } catch (Throwable th2) {
                th = th2;
                cursor2 = cursor;
                if (cursor2 == null) {
                    throw th;
                }
                cursor2.close();
                throw th;
            }
        } catch (Exception e2) {
            cursor = null;
        } catch (Throwable th3) {
            th = th3;
        }
        return arrayList;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Code restructure failed: missing block: B:31:0x00ee, code lost:
    
        if (r0.length() <= 0) goto L34;
     */
    /* JADX WARN: Code restructure failed: missing block: B:39:0x00f4, code lost:
    
        r1.close();
     */
    /*
        Code decompiled incorrectly, please refer to instructions dump.
        To view partially-correct add '--show-bad-code' argument
    */
    public java.util.List<java.lang.String[]> querySms(java.lang.String r11, int r12) {
        /*
            Method dump skipped, instructions count: 263
            To view this dump add '--comments-level debug' option
        */
        throw new UnsupportedOperationException("Method not decompiled: app.personal.launcher.SearchView.querySms(java.lang.String, int):java.util.List");
    }

    private List<String> recents() {
        String string = LauncherApp.I.prefs.getString("recent_q", "");
        ArrayList arrayList = new ArrayList();
        String[] split = string.split("\n");
        for (String str : split) {
            if (str.length() > 0) {
                arrayList.add(str);
            }
        }
        return arrayList;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void remember(String str) {
        if (str == null || str.trim().length() < 2) {
            return;
        }
        List<String> recents = recents();
        recents.remove(str);
        recents.add(0, str);
        while (recents.size() > 8) {
            recents.remove(recents.size() - 1);
        }
        StringBuilder sb = new StringBuilder();
        Iterator<String> it = recents.iterator();
        while (it.hasNext()) {
            sb.append(it.next().replace('\n', ' ')).append('\n');
        }
        LauncherApp.I.prefs.putString("recent_q", sb.toString());
    }

    /* JADX INFO: Access modifiers changed from: private */
    public View resultRow(int i, String str, String str2, final Runnable runnable) {
        LinearLayout row = Rows.row(getContext(), this.pal, i, str, str2, false);
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.11
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SearchView.this.go(runnable);
            }
        });
        return row;
    }

    private View resultRowNoClose(int i, String str, String str2, final Runnable runnable) {
        LinearLayout row = Rows.row(getContext(), this.pal, i, str, str2, false);
        row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.18
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                SearchView.this.hideKeyboard();
                runnable.run();
            }
        });
        return row;
    }

    /* JADX INFO: Access modifiers changed from: private */
    /* JADX WARN: Multi-variable type inference failed */
    /* JADX WARN: Type inference failed for: r4v1, types: [android.widget.LinearLayout] */
    public void run(final String str) {
        List<Commands.Command> arrayList;
        boolean z;
        Runnable runnable;
        this.lastRun = str;
        this.gen++;
        final int i = this.gen;
        this.results.removeAllViews();
        boolean z2 = str.length() == 0;
        if (this.cascadeNext || z2 != this.lastEmpty) {
            this.results.removeCallbacks(this.cascade);
            this.results.post(this.cascade);
        }
        this.cascadeNext = false;
        this.lastEmpty = z2;
        this.topHit = null;
        if (str.length() == 0) {
            showEmpty();
            return;
        }
        Context context = getContext();
        String lowerCase = str.toLowerCase(Locale.ROOT);
        Prefs prefs = LauncherApp.I.prefs;
        LinearLayout newSection = newSection();
        ArrayList arrayList2 = new ArrayList();
        try {
            arrayList = Commands.parse(str);
        } catch (RuntimeException e) {
            ErrorLog.record("Search answer for \"" + str + "\"", e);
            arrayList = new ArrayList();
        }
        for (final Commands.Command command : arrayList) {
            arrayList2.add(commandRow(command));
            if (this.topHit == null) {
                this.topHit = new Runnable() { // from class: app.personal.launcher.SearchView.21
                    @Override // java.lang.Runnable
                    public void run() {
                        SearchView.this.go(command.run);
                    }
                };
            }
        }
        LinearLayout newSection2 = newSection();
        Commands.PersonQuery person = Commands.person(str);
        if (person != null) {
            people(newSection2, person, i);
        }
        boolean z3 = false;
        boolean z4 = false;
        Iterator it = arrayList.iterator();
        while (true) {
            z = z4;
            if (!it.hasNext()) {
                break;
            }
            Commands.Command command2 = (Commands.Command) it.next();
            if (command2.title != null && command2.title.startsWith("= ")) {
                z3 = true;
            }
            if (command2.glyph == 8 && command2.title != null && command2.title.contains(" = ")) {
                z = true;
            }
            z4 = z;
        }
        final String eval = z3 ? null : Calc.eval(str);
        if (eval != null) {
            arrayList2.add(resultRow(7, "= " + eval, "Tap to copy", new Runnable() { // from class: app.personal.launcher.SearchView.22
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.copy(eval);
                }
            }));
            this.topHit = new Runnable() { // from class: app.personal.launcher.SearchView.23
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.copy(eval);
                }
            };
        }
        final String convert = (eval != null || z3 || z) ? null : Units.convert(str);
        if (convert != null) {
            arrayList2.add(resultRow(7, "= " + convert, "Tap to copy", new Runnable() { // from class: app.personal.launcher.SearchView.24
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.copy(convert);
                }
            }));
            this.topHit = new Runnable() { // from class: app.personal.launcher.SearchView.25
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.copy(convert);
                }
            };
        }
        if (Util.looksLikeUrl(str)) {
            final String ensureScheme = Util.ensureScheme(str);
            Runnable runnable2 = new Runnable() { // from class: app.personal.launcher.SearchView.26
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.startSafely(new Intent("android.intent.action.VIEW", Uri.parse(ensureScheme)));
                }
            };
            arrayList2.add(resultRow(11, "Open " + Util.host(ensureScheme), ensureScheme, runnable2));
            if (this.topHit == null) {
                this.topHit = runnable2;
            }
        }
        fill(newSection, null, arrayList2);
        ?? newSection3 = newSection();
        String lowerCase2 = str.toLowerCase(Locale.ROOT);
        String fold = AppEntry.fold((lowerCase2.startsWith("open ") || lowerCase2.startsWith("launch ")) ? str.substring(str.indexOf(32) + 1).trim() : str);
        ArrayList arrayList3 = new ArrayList();
        for (int i2 = 0; i2 <= 5; i2++) {
            arrayList3.add(new ArrayList());
        }
        for (AppEntry appEntry : LauncherApp.I.apps.all()) {
            int match = appEntry.match(fold);
            if (match > 0) {
                ((List) arrayList3.get(match)).add(appEntry);
            }
        }
        final ArrayList arrayList4 = new ArrayList();
        int i3 = 5;
        while (true) {
            int i4 = i3;
            if (i4 < 1) {
                break;
            }
            Collections.sort((List) arrayList3.get(i4), this.usage);
            arrayList4.addAll((Collection) arrayList3.get(i4));
            i3 = i4 - 1;
        }
        Iterator it2 = ((List) arrayList3.get(5)).iterator();
        while (true) {
            if (!it2.hasNext()) {
                runnable = null;
                break;
            }
            final AppEntry appEntry2 = (AppEntry) it2.next();
            if (appEntry2.isExact(fold)) {
                runnable = new Runnable() { // from class: app.personal.launcher.SearchView.27
                    @Override // java.lang.Runnable
                    public void run() {
                        SearchView.this.go(new Runnable() { // from class: app.personal.launcher.SearchView.27.1
                            @Override // java.lang.Runnable
                            public void run() {
                                LauncherApp.I.apps.launch(appEntry2, null);
                            }
                        });
                    }
                };
                break;
            }
        }
        if (!arrayList4.isEmpty()) {
            ArrayList arrayList5 = arrayList4.size() > 8 ? new ArrayList(arrayList4.subList(0, 8)) : arrayList4;
            newSection3.addView(Rows.sectionHeader(context, this.pal, "Apps"));
            final LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(1);
            linearLayout.setBackground(Gfx.glassCard(context, this.pal, 16.0f));
            linearLayout.setPadding(Util.dp(context, 4.0f), Util.dp(context, 6.0f), Util.dp(context, 4.0f), Util.dp(context, 6.0f));
            final Ui.FlowGrid flowGrid = new Ui.FlowGrid(context, 4, Util.dp(context, 92.0f));
            Iterator it3 = arrayList5.iterator();
            while (it3.hasNext()) {
                flowGrid.addView(appIcon((AppEntry) it3.next()));
            }
            linearLayout.addView(flowGrid, new LinearLayout.LayoutParams(-1, -2));
            if (arrayList4.size() > arrayList5.size()) {
                View seeAll = seeAll(arrayList4.size(), null);
                seeAll.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.28
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        Util.tick(view);
                        SearchView.this.hideKeyboard();
                        linearLayout.removeView(view);
                        int childCount = flowGrid.getChildCount();
                        while (true) {
                            int i5 = childCount;
                            if (i5 >= arrayList4.size()) {
                                return;
                            }
                            flowGrid.addView(SearchView.this.appIcon((AppEntry) arrayList4.get(i5)));
                            childCount = i5 + 1;
                        }
                    }
                });
                linearLayout.addView(seeAll, new LinearLayout.LayoutParams(-1, -2));
            }
            newSection3.addView(linearLayout, Rows.groupLp(context));
            if (this.topHit == null) {
                final AppEntry appEntry3 = (AppEntry) arrayList5.get(0);
                this.topHit = new Runnable() { // from class: app.personal.launcher.SearchView.29
                    @Override // java.lang.Runnable
                    public void run() {
                        SearchView.this.go(new Runnable() { // from class: app.personal.launcher.SearchView.29.1
                            @Override // java.lang.Runnable
                            public void run() {
                                LauncherApp.I.apps.launch(appEntry3, null);
                            }
                        });
                    }
                };
            }
        }
        LinearLayout newSection4 = newSection();
        ArrayList arrayList6 = new ArrayList();
        for (final SettingsIndex.Entry entry : SettingsIndex.match(lowerCase)) {
            arrayList6.add(resultRow(entry.glyph, entry.title, entry.own ? "Launcher" : "Settings", new Runnable() { // from class: app.personal.launcher.SearchView.30
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.openSetting(entry);
                }
            }));
        }
        fillFew(newSection4, "Settings", arrayList6, false);
        LinearLayout newSection5 = newSection();
        List<ShortcutInfo> list = this.shortcuts;
        if (lowerCase.length() >= 2 && list != null) {
            ArrayList arrayList7 = new ArrayList();
            for (ShortcutInfo shortcutInfo : list) {
                String lowerCase3 = String.valueOf(shortcutInfo.getShortLabel()).toLowerCase(Locale.ROOT);
                String lowerCase4 = shortcutInfo.getLongLabel() == null ? "" : String.valueOf(shortcutInfo.getLongLabel()).toLowerCase(Locale.ROOT);
                if (lowerCase3.contains(lowerCase) || lowerCase4.contains(lowerCase)) {
                    arrayList7.add(shortcutInfo);
                }
                if (arrayList7.size() >= 20) {
                    break;
                }
            }
            final HashMap hashMap = new HashMap();
            for (AppEntry appEntry4 : LauncherApp.I.apps.all()) {
                if (!hashMap.containsKey(appEntry4.pkg)) {
                    hashMap.put(appEntry4.pkg, appEntry4.label);
                }
            }
            fillFewData(newSection5, "Shortcuts", arrayList7, new Maker<ShortcutInfo>() { // from class: app.personal.launcher.SearchView.31
                @Override // app.personal.launcher.SearchView.Maker
                public View make(final ShortcutInfo shortcutInfo2) {
                    return SearchView.this.resultRow(11, String.valueOf(shortcutInfo2.getShortLabel()), hashMap.containsKey(shortcutInfo2.getPackage()) ? (String) hashMap.get(shortcutInfo2.getPackage()) : shortcutInfo2.getPackage(), new Runnable() { // from class: app.personal.launcher.SearchView.31.1
                        @Override // java.lang.Runnable
                        public void run() {
                            try {
                                LauncherApp.I.apps.launcherApps().startShortcut(shortcutInfo2, null, null);
                            } catch (Exception e2) {
                                Util.toast(SearchView.this.getContext(), "Can't open shortcut");
                            }
                        }
                    });
                }
            }, false);
        }
        LinearLayout newSection6 = newSection();
        LinearLayout newSection7 = newSection();
        LinearLayout newSection8 = newSection();
        final LinearLayout newSection9 = newSection();
        if (prefs.searchFiles()) {
            LauncherApp.I.io.execute(new AnonymousClass32(i, lowerCase, newSection8));
        }
        fillWeb(newSection9, str, new ArrayList());
        if (prefs.searchContacts() && has("android.permission.READ_CONTACTS")) {
            LauncherApp.I.io.execute(new AnonymousClass33(i, lowerCase, newSection6));
        }
        if (prefs.searchMessages() && lowerCase.length() >= 2 && has("android.permission.READ_SMS")) {
            LauncherApp.I.io.execute(new AnonymousClass34(i, lowerCase, newSection7));
        }
        if (runnable != null) {
            this.topHit = runnable;
        } else if (person != null && has("android.permission.READ_CONTACTS")) {
            final Runnable runnable3 = this.topHit;
            this.personFallback = runnable3;
            this.topHit = new Runnable() { // from class: app.personal.launcher.SearchView.35
                @Override // java.lang.Runnable
                public void run() {
                    if (SearchView.this.firstPerson != null) {
                        SearchView.this.firstPerson.run();
                    } else if (!SearchView.this.personDone) {
                        SearchView.this.enterPending = true;
                    } else if (runnable3 != null) {
                        runnable3.run();
                    }
                }
            };
        }
        final String suggestUrl = prefs.webSuggestions() ? SearchEngines.suggestUrl(str) : null;
        if (this.suggestTask != null) {
            this.suggestTask.cancel(true);
        }
        if (suggestUrl == null || str.length() < 2) {
            return;
        }
        this.suggestTask = LauncherApp.I.net.submit(new Runnable() { // from class: app.personal.launcher.SearchView.36
            @Override // java.lang.Runnable
            public void run() {
                if (i != SearchView.this.gen) {
                    return;
                }
                final ArrayList arrayList8 = new ArrayList();
                try {
                    JSONArray jSONArray = new JSONArray(FeedFetcher.text(FeedFetcher.get(suggestUrl, null, null, 200000))).getJSONArray(1);
                    for (int i5 = 0; i5 < jSONArray.length() && arrayList8.size() < 5; i5++) {
                        arrayList8.add(jSONArray.getString(i5));
                    }
                } catch (Exception e2) {
                }
                LauncherApp.I.main.post(new Runnable() { // from class: app.personal.launcher.SearchView.36.1
                    @Override // java.lang.Runnable
                    public void run() {
                        if (i != SearchView.this.gen || arrayList8.isEmpty()) {
                            return;
                        }
                        SearchView.this.fillWeb(newSection9, str, arrayList8);
                    }
                });
            }
        });
    }

    private View seeAll(int i, final Runnable runnable) {
        Context context = getContext();
        LinearLayout linearLayout = new LinearLayout(context);
        linearLayout.setOrientation(0);
        linearLayout.setGravity(16);
        linearLayout.setMinimumHeight(Util.dp(context, 46.0f));
        linearLayout.setPadding(Util.dp(context, 16.0f), 0, Util.dp(context, 12.0f), 0);
        linearLayout.addView(Ui.text(context, "See all " + i, 15.0f, this.pal.accent, Ui.medium()), new LinearLayout.LayoutParams(0, -2, 1.0f));
        Ui.IconButton iconButton = new Ui.IconButton(context, 20, this.pal.accent, 16.0f);
        iconButton.setClickable(false);
        iconButton.setRotation(90.0f);
        linearLayout.addView(iconButton, new LinearLayout.LayoutParams(Util.dp(context, 22.0f), Util.dp(context, 22.0f)));
        linearLayout.setClickable(true);
        Rows.dim(linearLayout);
        linearLayout.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.10
            @Override // android.view.View.OnClickListener
            public void onClick(View view) {
                Util.tick(view);
                SearchView.this.hideKeyboard();
                runnable.run();
            }
        });
        return linearLayout;
    }

    private void showEmpty() {
        Context context = getContext();
        final Prefs prefs = LauncherApp.I.prefs;
        View clipboardRow = clipboardRow();
        if (clipboardRow != null) {
            ArrayList arrayList = new ArrayList();
            arrayList.add(clipboardRow);
            fill(newSection(), null, arrayList);
        }
        List<String> recents = recents();
        if (!recents.isEmpty()) {
            LinearLayout newSection = newSection();
            LinearLayout linearLayout = new LinearLayout(context);
            linearLayout.setOrientation(0);
            linearLayout.setGravity(80);
            linearLayout.addView(Rows.sectionHeader(context, this.pal, "Recent"), new LinearLayout.LayoutParams(0, -2, 1.0f));
            TextView text = Ui.text(context, "Clear", 14.0f, this.pal.accent, Ui.medium());
            text.setPadding(Util.dp(context, 12.0f), Util.dp(context, 22.0f), Util.dp(context, 24.0f), Util.dp(context, 8.0f));
            text.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.12
                @Override // android.view.View.OnClickListener
                public void onClick(View view) {
                    prefs.putString("recent_q", "");
                    SearchView.this.run("");
                }
            });
            linearLayout.addView(text);
            newSection.addView(linearLayout);
            Rows.Group group = new Rows.Group(context, this.pal);
            for (final String str : recents) {
                LinearLayout row = Rows.row(context, this.pal, 9, str, null, false);
                row.setOnClickListener(new View.OnClickListener() { // from class: app.personal.launcher.SearchView.13
                    @Override // android.view.View.OnClickListener
                    public void onClick(View view) {
                        SearchView.this.field.setText(str);
                        SearchView.this.field.setSelection(str.length());
                    }
                });
                group.add(row);
            }
            newSection.addView(group, Rows.groupLp(context));
        }
        ArrayList arrayList2 = new ArrayList();
        if (prefs.searchContacts() && !has("android.permission.READ_CONTACTS")) {
            arrayList2.add(resultRowNoClose(7, "Search contacts", "Allow access to your contacts", new Runnable() { // from class: app.personal.launcher.SearchView.14
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.requestPerms(new String[]{"android.permission.READ_CONTACTS"});
                }
            }));
        }
        if (prefs.searchMessages() && !has("android.permission.READ_SMS")) {
            arrayList2.add(resultRowNoClose(7, "Search messages", "Allow access to text messages", new Runnable() { // from class: app.personal.launcher.SearchView.15
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.requestPerms(new String[]{"android.permission.READ_SMS"});
                }
            }));
        }
        if (prefs.searchFiles() && FileIndex.roots().isEmpty()) {
            arrayList2.add(resultRowNoClose(7, "Search files", "Choose folders to include", new Runnable() { // from class: app.personal.launcher.SearchView.16
                @Override // java.lang.Runnable
                public void run() {
                    SearchView.this.act.pickFolder();
                }
            }));
        }
        if (!arrayList2.isEmpty()) {
            fill(newSection(), "Get more from search", arrayList2);
        }
        TextView text2 = Ui.text(context, "Web results use " + SearchEngines.displayName(SearchEngines.current()) + ". Change this in Launcher Settings.", 12.5f, this.pal.text3, null);
        text2.setPadding(Util.dp(context, 32.0f), Util.dp(context, 18.0f), Util.dp(context, 32.0f), 0);
        this.results.addView(text2);
        this.topHit = null;
    }

    public boolean atTop() {
        return this.scroll.getScrollY() <= 0 && !this.scroll.canScrollVertically(1);
    }

    public boolean hasQuery() {
        return this.field.getText().length() > 0;
    }

    public void hideKeyboard() {
        InputMethodManager inputMethodManager = (InputMethodManager) getContext().getSystemService("input_method");
        if (inputMethodManager != null) {
            inputMethodManager.hideSoftInputFromWindow(this.field.getWindowToken(), 0);
        }
    }

    public boolean onBack() {
        if (this.field.getText().length() <= 0) {
            return false;
        }
        this.field.setText("");
        return true;
    }

    public void onClosed() {
        hideKeyboard();
        this.field.clearFocus();
        this.field.setText("");
        this.gen++;
    }

    @Override // app.personal.launcher.Ui.InsetsAware
    public void onInsets(int i, int i2, int i3, int i4, int i5) {
        this.content.setPadding(i3, i, i4, 0);
        this.scroll.setPadding(0, 0, 0, Math.max(i2, i5) + Util.dp(getContext(), 24.0f));
    }

    public void onOpened() {
        this.field.requestFocus();
        InputMethodManager inputMethodManager = (InputMethodManager) getContext().getSystemService("input_method");
        if (inputMethodManager != null) {
            inputMethodManager.showSoftInput(this.field, 1);
        }
    }

    public void onOpening() {
        this.cascadeNext = true;
        this.field.setText("");
        run("");
        this.scroll.scrollTo(0, 0);
        FileIndex.ensureFresh(getContext());
        this.senderNames.clear();
        loadShortcuts();
    }

    public void prefill(String str) {
        if (str == null) {
            return;
        }
        this.field.setText(str);
        this.field.setSelection(this.field.getText().length());
    }

    public void refresh() {
        if (this.progress > 0.5f) {
            run(this.query);
        }
    }

    void resumeAurora() {
        Gfx.resume(this.dim);
    }

    public void setProgress(float f) {
        this.progress = f;
        this.dim.setAlpha(f);
        this.content.setAlpha(Util.clamp(1.3f * f, 0.0f, 1.0f));
        this.content.setTranslationY((1.0f - f) * (-Util.dpf(getContext(), 28.0f)));
        setVisibility(f <= 0.001f ? 4 : 0);
    }
}
