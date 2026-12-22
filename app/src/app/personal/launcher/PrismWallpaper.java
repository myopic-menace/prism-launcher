package app.personal.launcher;

import android.app.KeyguardManager;
import android.app.WallpaperColors;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.service.wallpaper.WallpaperService;
import android.view.Choreographer;
import android.view.Surface;
import android.view.SurfaceHolder;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * Prism's live wallpaper: one of the four {@link Scenes}. It plays once on unlock (u from 0 to 1 in
 * 1.5s), then holds still and draws nothing at all until the next lock, a new scene or a new size.
 * With {@link LockClock} on, the lock screen's picture has the time in it, redrawn each minute it's seen.
 */
public class PrismWallpaper extends WallpaperService {
    /** Every wallpaper on screen (and the preview in the phone's own picker). Main thread. */
    private static final List<Scene> live = new ArrayList<Scene>();

    /** Another scene was chosen: each wallpaper fades over to it. */
    static void sceneChanged() {
        for (Scene s : live) s.show(Scenes.current());
    }

    /** The lock screen clock was switched on or off. */
    static void clockChanged() {
        for (Scene s : live) s.clock();
    }

    /** Home has come to the front. That is the earliest sure sign of an unlock, and doesn't depend on a broadcast. */
    static void homeShown() {
        for (Scene s : live) s.unlockIfOpen();
    }

    @Override
    public Engine onCreateEngine() {
        return new Scene();
    }

    private final class Scene extends Engine {
        private final HandlerThread thread = new HandlerThread("wallpaper", android.os.Process.THREAD_PRIORITY_DISPLAY);
        private Handler gl;
        private Painter painter;
        private BroadcastReceiver power;
        /** Listens for the next minute, only while the lock screen with the clock is in sight. */
        private BroadcastReceiver minute;
        /** Showing (or on the way to) the finished picture, rather than the locked one. */
        private boolean home;
        private int scene;

        @Override
        public void onCreate(SurfaceHolder holder) {
            super.onCreate(holder);
            setTouchEventsEnabled(false);
            setOffsetNotificationsEnabled(false); // the glass on Home is lined up with a still picture
            thread.start();
            gl = new Handler(thread.getLooper());
            painter = new Painter(PrismWallpaper.this, gl);
            scene = Scenes.current();
            home = !isPreview() && !locked();
            painter.start(scene, home ? 1f : 0f);
            if (!isPreview()) {
                power = new BroadcastReceiver() {
                    @Override
                    public void onReceive(Context c, Intent i) {
                        if (Intent.ACTION_USER_PRESENT.equals(i.getAction())) unlock();
                        else lock();
                    }
                };
                IntentFilter f = new IntentFilter(Intent.ACTION_USER_PRESENT);
                f.addAction(Intent.ACTION_SCREEN_OFF);
                // USER_PRESENT comes from SystemUI, which isn't the system user, so a receiver that isn't
                // exported never gets it. Only the system may send either of these, so exporting is safe.
                registerReceiver(power, f, Context.RECEIVER_EXPORTED);
            }
            live.add(this);
        }

        private boolean locked() {
            KeyguardManager k = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            return k != null && k.isKeyguardLocked();
        }

        void unlockIfOpen() {
            if (!home && !locked()) unlock();
        }

        private void unlock() {
            if (home) return;
            home = true;
            listen(false);
            painter.play();
        }

        private void lock() {
            // the news that the screen went off can come late, after it's on and unlocked again
            android.os.PowerManager p = (android.os.PowerManager) getSystemService(Context.POWER_SERVICE);
            if (p != null && p.isInteractive() && !locked()) return;
            home = false;
            painter.hold(0f);
            clock();
        }

        /** Puts the time on the locked picture, or takes it off. */
        private void clock() {
            if (home) return; // on Home it has faded away by itself
            if (isVisible() && !isPreview() && !locked()) { // unlocked without a word
                unlock();
                return;
            }
            KeyguardManager k = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            // as the screen goes off the phone may not be locked yet, but by the time it's seen it is
            boolean on = !isPreview() && LockClock.on() && (locked() || (!isVisible() && k != null && k.isKeyguardSecure()));
            painter.clock(on ? CutGlass.now(PrismWallpaper.this) : null);
            listen(on && isVisible());
        }

        private void listen(boolean on) {
            if (on == (minute != null)) return;
            if (!on) {
                unregisterReceiver(minute);
                minute = null;
                return;
            }
            minute = new BroadcastReceiver() {
                @Override
                public void onReceive(Context c, Intent i) {
                    clock();
                }
            };
            IntentFilter f = new IntentFilter(Intent.ACTION_TIME_TICK);
            f.addAction(Intent.ACTION_TIME_CHANGED);
            f.addAction(Intent.ACTION_TIMEZONE_CHANGED);
            registerReceiver(minute, f, Context.RECEIVER_NOT_EXPORTED);
        }

        void show(int s) {
            if (s == scene) return;
            scene = s;
            painter.scene(s, isVisible());
            notifyColorsChanged();
        }

        @Override
        public void onVisibilityChanged(boolean visible) {
            super.onVisibilityChanged(visible);
            clock(); // first, so an old time is never the one that shows
            painter.visible(visible);
            // Home came up without an unlock the system told of (no lock is set, or the screen was only off)
            if (visible && !home && (isPreview() || !locked())) unlock();
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder h, int format, int w, int height) {
            super.onSurfaceChanged(h, format, w, height);
            painter.surface(h.getSurface(), w, height);
        }

        @Override
        public void onSurfaceRedrawNeeded(SurfaceHolder h) {
            super.onSurfaceRedrawNeeded(h);
            painter.redraw();
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder h) {
            painter.surfaceGone();
            super.onSurfaceDestroyed(h);
        }

        @Override
        public WallpaperColors onComputeColors() {
            return Scenes.colours(scene);
        }

        @Override
        public void onDestroy() {
            live.remove(this);
            listen(false);
            if (power != null) unregisterReceiver(power);
            painter.surfaceGone();
            painter.end();
            thread.quitSafely();
            super.onDestroy();
        }
    }

    /** Draws a scene on its own thread. Every method may be called from the main thread. */
    static final class Painter implements Choreographer.FrameCallback {
        private static final long PLAY_MS = 1500, FADE_MS = 700, CLOCK_MS = 260;
        private final Context ctx;
        private final Handler h;

        // the rest belongs to the drawing thread
        private Surface surface;
        private SceneGl gl;
        private boolean failed, shown = true, dirty, ticking;
        private int w, ht, scene, from;
        private float u;
        private long playAt, fadeAt, lastFrame;
        private int frames, slow;
        /** The time on the lock screen, and how much of it shows; null on Home. */
        private String time;
        private LockClock clock;
        private float clockOn = 1f;
        /** Moving pictures are drawn at half size, or a third on a phone that can't keep up. */
        private int shrink = 2;

        Painter(Context c, Handler h) {
            ctx = c;
            this.h = h;
        }

        void start(final int s, final float at) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    scene = s;
                    u = at;
                }
            });
        }

        void surface(final Surface s, final int width, final int height) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    if (surface != s) drop();
                    surface = s;
                    w = width;
                    ht = height;
                    fresh();
                }
            });
        }

        void redraw() {
            h.post(new Runnable() {
                @Override
                public void run() {
                    fresh();
                }
            });
        }

        /** The surface is about to go: waits until nothing here uses it any more. */
        void surfaceGone() {
            final CountDownLatch done = new CountDownLatch(1);
            boolean sent = h.postAtFrontOfQueue(new Runnable() {
                @Override
                public void run() {
                    drop();
                    surface = null;
                    done.countDown();
                }
            });
            if (!sent) return;
            try {
                done.await(2, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }

        void end() {
            h.post(new Runnable() {
                @Override
                public void run() {
                    stop();
                }
            });
        }

        void visible(final boolean on) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    shown = on;
                    if (on && dirty) fresh();
                }
            });
        }

        /** The time to show over the scene, or null for none. The same time again draws nothing. */
        void clock(final String t) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    if (t == null ? time == null : t.equals(time)) return;
                    if (t == null) clockGone();
                    time = t;
                    clockOn = 1f;
                    fresh();
                }
            });
        }

        /** The numerals over the frame just drawn, made when first needed or for a new time or size. */
        private void time() {
            if (time == null || clockOn <= 0) return;
            if (clock == null || !clock.time.equals(time) || clock.w != w || clock.h != ht) clock = new LockClock(ctx, time, scene, w, ht);
            if (gl != null) gl.clock(clock, clockOn, w, ht);
        }

        /** Unlocked: the clock is gone until the next lock. */
        private void clockGone() {
            time = null;
            clock = null;
            LockClock.forget();
            if (gl != null) gl.noClock();
        }

        /** The unlock: u from 0 to 1. */
        void play() {
            h.post(new Runnable() {
                @Override
                public void run() {
                    if (!Moon.motion()) {
                        u = 1f;
                        clockGone();
                        fresh();
                        return;
                    }
                    u = 0f;
                    playAt = SystemClock.uptimeMillis();
                    frames = slow = 0;
                    tick();
                }
            });
        }

        void hold(final float at) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    stop();
                    u = at;
                    fresh();
                }
            });
        }

        void scene(final int s, final boolean fade) {
            h.post(new Runnable() {
                @Override
                public void run() {
                    boolean soft = fade && playAt == 0 && time == null && gl != null && !failed && Moon.motion();
                    from = scene;
                    scene = s;
                    if (soft && gl.keep(from, scene, u, w, ht)) {
                        fadeAt = SystemClock.uptimeMillis();
                        tick();
                    } else fresh();
                }
            });
        }

        private void stop() {
            playAt = fadeAt = 0;
            ticking = false;
            Choreographer.getInstance().removeFrameCallback(this);
        }

        private void tick() {
            if (ticking) return;
            ticking = true;
            lastFrame = 0;
            Choreographer.getInstance().postFrameCallback(this);
        }

        @Override
        public void doFrame(long nanos) {
            if (!ticking) return;
            long now = SystemClock.uptimeMillis();
            if (playAt > 0) {
                float t = Math.min(1f, (now - playAt) / (float) PLAY_MS);
                u = t * t * t * (t * (6 * t - 15) + 10);
                if (time != null) {
                    // the numerals leave with the lock screen, well before Home has settled
                    clockOn = Math.max(0f, 1f - (now - playAt) / (float) CLOCK_MS);
                    if (clockOn == 0f) clockGone();
                }
                if (t >= 1f) {
                    stop();
                    fresh();
                    return;
                }
                if (lastFrame > 0 && nanos - lastFrame > 24000000L) slow++;
                if (++frames == 12 && slow > 5) shrink = 3;
                lastFrame = nanos;
                if (ready()) {
                    boolean ok = gl.small(scene, u, w, ht, shrink);
                    if (ok) time();
                    if (!ok || !gl.show()) lost();
                }
            } else if (fadeAt > 0) {
                float t = Math.min(1f, (now - fadeAt) / (float) FADE_MS);
                if (t >= 1f) {
                    stop();
                    fresh();
                    return;
                }
                if (ready() && !(gl.mix(Moon.FLOAT.getInterpolation(t), w, ht) && gl.show())) lost();
            }
            Choreographer.getInstance().postFrameCallback(this);
        }

        /** Draws the picture as it stands, sharp; or remembers to when it's next seen. */
        private void fresh() {
            if (playAt > 0 || fadeAt > 0) return; // the last frame of a move is always drawn sharp
            if (surface == null || !surface.isValid() || w <= 0) {
                dirty = true;
                return;
            }
            dirty = !shown; // off screen it may be thrown away, so it's drawn again when it shows
            if (ready()) {
                gl.full(scene, u, w, ht);
                time();
                gl.release();
                if (!gl.show()) {
                    lost();
                    if (ready()) {
                        gl.full(scene, u, w, ht);
                        time();
                        gl.show();
                    }
                }
            }
            if (failed) still();
        }

        private boolean ready() {
            if (failed || surface == null || !surface.isValid()) return false;
            if (gl == null) {
                gl = new SceneGl(ctx);
                if (!gl.open(surface)) {
                    ErrorLog.record("Wallpaper: OpenGL isn't available, showing a picture instead", new IllegalStateException());
                    drop();
                    failed = true;
                    return false;
                }
            }
            return gl.has(scene) || broken();
        }

        private boolean broken() {
            ErrorLog.record("Wallpaper: a scene didn't compile, showing a picture instead", new IllegalStateException());
            drop();
            failed = true;
            return false;
        }

        /** The graphics driver dropped the drawing: start it afresh on the next frame. */
        private void lost() {
            drop();
        }

        private void drop() {
            if (gl != null) gl.close();
            gl = null;
        }

        /** Without OpenGL: the finished picture, drawn plainly. */
        private void still() {
            Bitmap b = Scenes.still(ctx, scene);
            if (b == null || surface == null || !surface.isValid()) return;
            try {
                Canvas c = surface.lockHardwareCanvas();
                c.drawColor(0xFF000000);
                Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
                c.drawBitmap(b, null, new RectF(0, 0, w, b.getHeight() * w / (float) b.getWidth()), p);
                time();
                if (time != null && clock != null) c.drawBitmap(clock.picture, clock.x, clock.y, null);
                surface.unlockCanvasAndPost(c);
            } catch (Exception ignored) {
            }
        }
    }
}
