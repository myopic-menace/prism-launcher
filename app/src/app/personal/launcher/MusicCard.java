package app.personal.launcher;

import android.app.ActivityOptions;
import android.app.PendingIntent;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.net.Uri;
import android.os.SystemClock;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.InputStream;
import java.util.List;

/**
 * What's playing, with controls. It uses the notification access Prism already has for badges, but only
 * to reach the phone's media players: song, artist, picture and position. It reads no notifications.
 */
final class MusicCard extends FrameLayout {
    private final Art art;
    private final TextView title, artist, at, length;
    private final Bar bar;
    private final Key prev, next, play, small;
    private final LinearLayout lower;
    private boolean sample, allowed = true;
    private MediaController now;
    private MediaSessionManager manager;
    private String artFor = "";
    private long total;
    private boolean ticking;

    private final MediaController.Callback changes = new MediaController.Callback() {
        @Override
        public void onPlaybackStateChanged(PlaybackState s) {
            choose();
        }

        @Override
        public void onMetadataChanged(MediaMetadata m) {
            show();
        }

        @Override
        public void onSessionDestroyed() {
            choose();
        }
    };
    private final MediaSessionManager.OnActiveSessionsChangedListener sessions = new MediaSessionManager.OnActiveSessionsChangedListener() {
        @Override
        public void onActiveSessionsChanged(List<MediaController> l) {
            choose();
        }
    };
    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            ticking = false;
            position();
        }
    };

    MusicCard(Context c) {
        super(c);
        setBackground(Glass.card(c));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout top = new LinearLayout(c);
        top.setGravity(Gravity.CENTER_VERTICAL);
        art = new Art(c);
        top.addView(art, new LinearLayout.LayoutParams(Util.dp(c, 82), Util.dp(c, 82)));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        title = Ui.ellipsized(c, "", 21f, Aurora.TEXT, Fonts.jost(500), 1);
        artist = Ui.ellipsized(c, "", 16f, 0xFFD3DAEC, Fonts.jost(400), 1);
        words.addView(title, new LinearLayout.LayoutParams(-1, -2));
        words.addView(artist, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0, -2, 1f);
        wl.leftMargin = Util.dp(c, 16);
        top.addView(words, wl);
        small = new Key(c, Key.PLAY, true);
        LinearLayout.LayoutParams sl = new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 48));
        sl.leftMargin = Util.dp(c, 10);
        top.addView(small, sl);
        col.addView(top, new LinearLayout.LayoutParams(-1, -2));

        lower = new LinearLayout(c);
        lower.setOrientation(LinearLayout.VERTICAL);
        bar = new Bar(c);
        LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, Util.dp(c, 6));
        bl.topMargin = Util.dp(c, 14);
        lower.addView(bar, bl);
        FrameLayout row = new FrameLayout(c);
        at = time(c);
        length = time(c);
        // as wide as the row, so a new second is drawn without measuring all of Home again
        row.addView(at, new FrameLayout.LayoutParams(-1, -2, Gravity.START | Gravity.TOP));
        row.addView(length, new FrameLayout.LayoutParams(-2, -2, Gravity.END | Gravity.TOP));
        LinearLayout keys = new LinearLayout(c);
        keys.setGravity(Gravity.CENTER_VERTICAL);
        prev = new Key(c, Key.PREV, false);
        play = new Key(c, Key.PLAY, true);
        next = new Key(c, Key.NEXT, false);
        keys.addView(prev, new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 46)));
        LinearLayout.LayoutParams pl = new LinearLayout.LayoutParams(Util.dp(c, 58), Util.dp(c, 58));
        pl.leftMargin = pl.rightMargin = Util.dp(c, 12);
        keys.addView(play, pl);
        keys.addView(next, new LinearLayout.LayoutParams(Util.dp(c, 48), Util.dp(c, 46)));
        row.addView(keys, new FrameLayout.LayoutParams(-2, -2, Gravity.CENTER_HORIZONTAL | Gravity.TOP));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
        rl.topMargin = Util.dp(c, 7);
        lower.addView(row, rl);
        col.addView(lower, new LinearLayout.LayoutParams(-1, -2));
        addView(col, new FrameLayout.LayoutParams(-1, -1));

        OnClickListener keysTap = new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                press(v);
            }
        };
        prev.setOnClickListener(keysTap);
        play.setOnClickListener(keysTap);
        next.setOnClickListener(keysTap);
        small.setOnClickListener(keysTap);
        prev.setContentDescription("Previous");
        next.setContentDescription("Next");
        OnClickListener open = new OnClickListener() {
            @Override
            public void onClick(View v) {
                Util.tick(v);
                openPlayer();
            }
        };
        setOnClickListener(open);
        show();
    }

    private static TextView time(Context c) {
        TextView t = Ui.text(c, "", 12.5f, 0xFFC9D1E6, Fonts.jost(400));
        t.setFontFeatureSettings("tnum");
        return t;
    }

    /** For the widget picker: a made-up song. */
    void sample() {
        sample = true;
        show();
    }

    @Override
    protected void onMeasure(int w, int h) {
        // three shapes: the whole card; one row of it when it's low; closer together when it's narrow
        float dp = Util.dpf(getContext(), 1f);
        int ww = MeasureSpec.getSize(w), hh = MeasureSpec.getSize(h);
        boolean low = hh < 168 * dp, narrow = ww < 270 * dp;
        int pad = Util.dp(getContext(), Aurora.PAD_DP);
        if (getPaddingLeft() != pad) setPadding(pad, pad, pad, pad);
        int a = Math.round(low ? Math.max(40 * dp, Math.min(82 * dp, hh - 2 * pad)) : (narrow ? 58 : Math.min(82, (hh - 2 * pad) / dp - 87)) * dp);
        a = ww < 130 * dp ? Math.min(ww, hh) - 2 * pad : Math.min(a, Math.round(ww * 0.34f));
        if (art.getLayoutParams().width != a) {
            art.getLayoutParams().width = art.getLayoutParams().height = a;
            art.requestLayout();
        }
        boolean live = now != null || sample;
        set(lower, low || !live ? GONE : VISIBLE);
        // two columns: smaller keys, closer together, so all three fit
        size(prev, narrow ? 40 : 48, 46, 0);
        // with larger text the song and artist need more of the height, and the button gives it to them
        float words2 = 1.45f * (Ui.spPx(getContext(), narrow ? 17f : 21f, narrow ? 22f : 27f) + Ui.spPx(getContext(), narrow ? 14f : 16f, narrow ? 18f : 21f));
        int key = Util.clampi((int) ((hh - 2 * pad - Math.max(a, words2)) / dp) - 29, 44, narrow ? 50 : 58);
        size(play, key, key, narrow ? 2 : 12);
        size(next, narrow ? 40 : 48, 46, 0);
        View words = (View) title.getParent();
        set(words, ww < 130 * dp ? GONE : VISIBLE);
        ((LinearLayout) art.getParent()).setGravity(ww < 130 * dp ? Gravity.CENTER : Gravity.CENTER_VERTICAL);
        set(small, low && live && ww >= 200 * dp ? VISIBLE : GONE);
        set(at, narrow ? GONE : VISIBLE);
        set(length, narrow ? GONE : VISIBLE);
        title.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(getContext(), narrow || low ? 17f : 21f, narrow || low ? 22f : 27f));
        artist.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, Ui.spPx(getContext(), narrow || low ? 14f : 16f, narrow || low ? 18f : 21f));
        int lines = live ? 1 : 3;
        if (artist.getMaxLines() != lines) {
            artist.setSingleLine(lines == 1);
            artist.setMaxLines(lines);
        }
        super.onMeasure(w, h);
    }

    private static void size(View v, int w, int h, int side) {
        LinearLayout.LayoutParams p = (LinearLayout.LayoutParams) v.getLayoutParams();
        int ww = Util.dp(v.getContext(), w);
        if (p.width == ww) return;
        p.width = ww;
        p.height = Util.dp(v.getContext(), h);
        p.leftMargin = p.rightMargin = Util.dp(v.getContext(), side);
        v.requestLayout();
    }

    private static void set(View v, int vis) {
        if (v.getVisibility() != vis) v.setVisibility(vis);
    }

    // ------------------------------------------------------------------ sessions

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        Glass.follow(this);
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        Glass.unfollow(this);
    }

    /** Listens only while Home is on screen; asks again each time, as access may have just been given. */
    @Override
    public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (sample) return;
        if (visible) {
            allowed = Badges.hasAccess(getContext());
            if (allowed && manager == null) {
                try {
                    MediaSessionManager m = (MediaSessionManager) getContext().getSystemService(Context.MEDIA_SESSION_SERVICE);
                    m.addOnActiveSessionsChangedListener(sessions, listener(), LauncherApp.I.main);
                    manager = m;
                } catch (Exception e) { // the access was taken back a moment ago
                    allowed = false;
                }
            }
            choose();
        } else {
            if (manager != null) manager.removeOnActiveSessionsChangedListener(sessions);
            manager = null;
            if (now != null) now.unregisterCallback(changes);
            removeCallbacks(tick);
            ticking = false;
            now = null;
        }
    }

    private ComponentName listener() {
        return new ComponentName(getContext(), BadgeService.class);
    }

    /** The player that's playing, else the one already shown, else the most recent. */
    private void choose() {
        if (sample) return;
        MediaController pick = null;
        if (manager != null) {
            try {
                List<MediaController> l = manager.getActiveSessions(listener());
                for (MediaController m : l) if (pick == null && playing(m.getPlaybackState())) pick = m;
                if (pick == null && now != null) {
                    for (MediaController m : l) if (m.getSessionToken().equals(now.getSessionToken())) pick = m;
                }
                for (MediaController m : l) if (pick == null && m.getMetadata() != null) pick = m;
            } catch (Exception e) {
                allowed = false;
            }
        }
        boolean same = now != null && pick != null && now.getSessionToken().equals(pick.getSessionToken());
        if (!same) {
            if (now != null) now.unregisterCallback(changes);
            boolean was = now != null;
            now = pick;
            if (now != null) now.registerCallback(changes, LauncherApp.I.main);
            if (was != (now != null)) requestLayout();
        }
        show();
    }

    private static boolean playing(PlaybackState s) {
        return s != null && s.isActive();
    }

    private void show() {
        if (sample) {
            title.setText("Paper Lanterns");
            artist.setText("The Night Ferry");
            total = 214000;
            play.kind(Key.PAUSE);
            small.kind(Key.PAUSE);
            at.setText(clock(83000));
            length.setText(clock(total));
            bar.set(83f / 214f);
            return;
        }
        MediaMetadata m = now == null ? null : now.getMetadata();
        if (now == null) {
            title.setText(allowed ? "Nothing playing" : "Music");
            artist.setText(allowed ? "Tap to open your music" : "Tap to let Prism see what’s playing");
            setContentDescription(title.getText() + ". " + artist.getText());
            artFor = "";
            art.set(null);
            requestLayout();
            return;
        }
        String t = str(m, MediaMetadata.METADATA_KEY_TITLE, MediaMetadata.METADATA_KEY_DISPLAY_TITLE);
        String a = str(m, MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, MediaMetadata.METADATA_KEY_ALBUM);
        if (t.length() == 0) t = appName();
        else if (a.length() == 0) a = appName();
        if (!TextUtils.equals(title.getText(), t)) title.setText(t);
        if (!TextUtils.equals(artist.getText(), a)) artist.setText(a);
        setContentDescription("Playing " + t + (a.length() > 0 ? ", " + a : "") + ". Open the player");
        total = m == null ? 0 : m.getLong(MediaMetadata.METADATA_KEY_DURATION);
        PlaybackState s = now.getPlaybackState();
        boolean on = playing(s);
        int k = on ? Key.PAUSE : Key.PLAY;
        play.kind(k);
        small.kind(k);
        long can = s == null ? 0 : s.getActions();
        prev.able((can & PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0);
        next.able((can & PlaybackState.ACTION_SKIP_TO_NEXT) != 0);
        picture(m, t + "|" + a);
        position();
    }

    private static String str(MediaMetadata m, String... keys) {
        if (m != null) for (String k : keys) {
            CharSequence v = m.getText(k);
            if (v != null && v.toString().trim().length() > 0) return v.toString().trim();
        }
        return "";
    }

    private String appName() {
        try {
            android.content.pm.PackageManager pm = getContext().getPackageManager();
            return String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(now.getPackageName(), 0)));
        } catch (Exception e) {
            return "Playing";
        }
    }

    private void picture(MediaMetadata m, final String what) {
        Bitmap b = null;
        if (m != null) {
            b = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
            if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (b == null) b = m.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON);
        }
        final String key = what + (b == null ? "" : "|" + b.getGenerationId());
        if (key.equals(artFor)) return;
        artFor = key;
        art.set(b);
        if (b != null || m == null) return;
        // some players give the picture's address instead; only ones on the phone are opened, never the web
        final String uri = str(m, MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI);
        if (!uri.startsWith("content://")) return;
        LauncherApp.I.io.execute(new Runnable() {
            @Override
            public void run() {
                Bitmap got = null;
                try {
                    InputStream in = getContext().getContentResolver().openInputStream(Uri.parse(uri));
                    try {
                        BitmapFactory.Options o = new BitmapFactory.Options();
                        got = BitmapFactory.decodeStream(in, null, o);
                    } finally {
                        if (in != null) in.close();
                    }
                    if (got != null && Math.max(got.getWidth(), got.getHeight()) > 512) {
                        float k = 512f / Math.max(got.getWidth(), got.getHeight());
                        got = Bitmap.createScaledBitmap(got, Math.max(1, Math.round(got.getWidth() * k)), Math.max(1, Math.round(got.getHeight() * k)), true);
                    }
                } catch (Throwable e) { // not shared with us, or gone: the plain tile stays
                    got = null;
                }
                final Bitmap g = got;
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        if (g != null && key.equals(artFor)) art.set(g);
                    }
                });
            }
        });
    }

    /** Time and bar, then again in a second while it plays and can be seen. */
    private void position() {
        if (now == null) return;
        PlaybackState s = now.getPlaybackState();
        long p = s == null ? 0 : s.getPosition();
        boolean on = s != null && s.getState() == PlaybackState.STATE_PLAYING;
        if (on && s.getLastPositionUpdateTime() > 0) p += (long) ((SystemClock.elapsedRealtime() - s.getLastPositionUpdateTime()) * s.getPlaybackSpeed());
        if (total > 0) p = Math.min(p, total);
        p = Math.max(0, p);
        if (getGlobalVisibleRect(new android.graphics.Rect())) {
            say(at, clock(p));
            say(length, total > 0 ? clock(total) : "Live"); // a stream has no length
            bar.set(total > 0 ? p / (float) total : -1f);
        }
        if (on && !ticking && isShown()) {
            ticking = true;
            postDelayed(tick, 1000 - p % 1000 + 5);
        }
    }

    private static void say(TextView t, String s) {
        if (!TextUtils.equals(t.getText(), s)) t.setText(s);
    }

    static String clock(long ms) {
        long s = ms / 1000, h = s / 3600;
        String t = (s / 60 % 60) + (s % 60 < 10 ? ":0" : ":") + s % 60;
        return h == 0 ? t : h + (s / 60 % 60 < 10 ? ":0" : ":") + t;
    }

    // ------------------------------------------------------------------ touch

    private void press(View v) {
        if (now == null) return;
        try {
            MediaController.TransportControls t = now.getTransportControls();
            if (v == prev) t.skipToPrevious();
            else if (v == next) t.skipToNext();
            else if (playing(now.getPlaybackState())) t.pause();
            else t.play();
        } catch (Exception ignored) {
        }
    }

    private void openPlayer() {
        HomeActivity a = HomeActivity.I;
        if (a == null) return;
        if (!allowed) {
            Badges.askAccess(a);
            return;
        }
        if (now == null) {
            Intent i = Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            try {
                a.startActivity(i);
            } catch (Exception e) {
                Util.toast(a, "No music app found");
            }
            return;
        }
        PendingIntent p = now.getSessionActivity();
        try {
            if (p != null) {
                ActivityOptions o = ActivityOptions.makeBasic();
                o.setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED);
                p.send(a, 0, null, null, null, null, o.toBundle());
                return;
            }
        } catch (Exception ignored) {
        }
        Intent i = a.getPackageManager().getLaunchIntentForPackage(now.getPackageName());
        if (i != null) a.startSafely(i);
    }

    // ------------------------------------------------------------------ parts

    /** The album picture, or a two-tone note when there is none. */
    private static final class Art extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private Bitmap b;

        Art(Context c) {
            super(c);
        }

        void set(Bitmap picture) {
            b = picture;
            if (b != null && b.getConfig() == Bitmap.Config.HARDWARE && !isHardwareAccelerated()) b = b.copy(Bitmap.Config.ARGB_8888, false);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            float r = w * 17f / 82f;
            p.setShader(null);
            if (b == null || b.isRecycled()) {
                p.setColor(0x1FD6E2FF);
                c.drawRoundRect(0, 0, w, h, r, r, p);
                c.save();
                float k = w * 0.62f / TwoTone.GRID;
                c.translate(w * 0.19f, h * 0.19f);
                c.scale(k, k);
                TwoTone.draw(c, TwoTone.MUSIC);
                c.restore();
                return;
            }
            float k = Math.max(w / (float) b.getWidth(), h / (float) b.getHeight());
            Matrix m = new Matrix();
            m.setScale(k, k);
            m.postTranslate((w - b.getWidth() * k) / 2f, (h - b.getHeight() * k) / 2f);
            BitmapShader s = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            s.setLocalMatrix(m);
            p.setColor(0xFF000000);
            p.setShader(s);
            c.drawRoundRect(0, 0, w, h, r, r, p);
        }
    }

    private static final class Bar extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private float at;

        Bar(Context c) {
            super(c);
        }

        /** 0 to 1, or less than 0 for a stream. */
        void set(float v) {
            if (v == at) return;
            at = v;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            Aurora.bar(getContext(), c, p, new RectF(0, 0, getWidth(), getHeight()), Math.max(0, at) * getWidth(), Aurora.thick(0, getWidth()));
        }
    }

    /** A player button; the main one is a gradient disc. */
    static final class Key extends View {
        static final int PLAY = 0, PAUSE = 1, PREV = 2, NEXT = 3;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final boolean disc;
        private int kind;

        Key(Context c, int kind, boolean disc) {
            super(c);
            this.disc = disc;
            this.kind = -1;
            kind(kind);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeCap(Paint.Cap.ROUND);
            Ui.pressable(this);
        }

        void kind(int k) {
            if (k == kind) return;
            kind = k;
            if (k <= PAUSE) setContentDescription(k == PLAY ? "Play" : "Pause");
            invalidate();
        }

        void able(boolean yes) {
            setEnabled(yes);
            setAlpha(yes ? 1f : 0.35f);
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
            float u = disc ? w / 58f : Util.dpf(getContext(), 1f);
            p.setStyle(Paint.Style.FILL_AND_STROKE);
            p.setStrokeWidth(2f * u);
            if (disc) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFF000000);
                p.setShader(Aurora.thick(0, w));
                c.drawCircle(cx, cy, w / 2f, p);
                p.setShader(null);
                p.setStyle(Paint.Style.FILL_AND_STROKE);
            }
            p.setColor(disc ? Aurora.INK : Aurora.TEXT);
            path.reset();
            if (kind == PAUSE) {
                path.addRoundRect(cx - 8 * u, cy - 9 * u, cx - 3 * u, cy + 9 * u, u, u, Path.Direction.CW);
                path.addRoundRect(cx + 3 * u, cy - 9 * u, cx + 8 * u, cy + 9 * u, u, u, Path.Direction.CW);
            } else if (kind == PLAY) {
                path.moveTo(cx - 6 * u, cy - 9.5f * u);
                path.lineTo(cx + 10 * u, cy);
                path.lineTo(cx - 6 * u, cy + 9.5f * u);
                path.close();
            } else {
                if (kind == PREV) c.scale(-1f, 1f, cx, cy);
                path.moveTo(cx - 8 * u, cy - 7.5f * u);
                path.lineTo(cx + 4 * u, cy);
                path.lineTo(cx - 8 * u, cy + 7.5f * u);
                path.close();
                path.addRect(cx + 7.5f * u, cy - 7.5f * u, cx + 8.5f * u, cy + 7.5f * u, Path.Direction.CW);
            }
            c.drawPath(path, p);
        }
    }
}
