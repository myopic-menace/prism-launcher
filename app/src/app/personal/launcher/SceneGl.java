package app.personal.launcher;

import android.content.Context;
import android.opengl.EGL14;
import android.opengl.EGLConfig;
import android.opengl.EGLContext;
import android.opengl.EGLDisplay;
import android.opengl.EGLExt;
import android.opengl.EGLSurface;
import android.opengl.GLES30;
import android.view.Surface;

/** The OpenGL ES 3.0 side of {@link PrismWallpaper}: one context on one surface, used from one thread. */
final class SceneGl {
    private static final String VERTEX = "#version 300 es\n"
            + "void main(){vec2 v=vec2(gl_VertexID==1?3.:-1.,gl_VertexID==2?3.:-1.);gl_Position=vec4(v,0.,1.);}";
    private static final String MIX = "#version 300 es\nprecision mediump float;\n"
            + "uniform sampler2D A,B;uniform float k;out vec4 o;\n"
            + "void main(){ivec2 p=ivec2(gl_FragCoord.xy);o=mix(texelFetch(A,p,0),texelFetch(B,p,0),k);}";

    /** A picture laid over the scene, its corners at box (left, top, right, bottom in the screen's own -1 to 1). */
    private static final String OVER_VERTEX = "#version 300 es\nuniform vec4 box;out vec2 p;\n"
            + "void main(){p=vec2(gl_VertexID&1,gl_VertexID>>1);gl_Position=vec4(mix(box.xy,box.zw,p),0.,1.);}";
    private static final String OVER = "#version 300 es\nprecision mediump float;\n"
            + "uniform sampler2D A;uniform float k;in vec2 p;out vec4 o;void main(){o=texture(A,p)*k;}";

    private final Context ctx;
    private EGLDisplay display = EGL14.EGL_NO_DISPLAY;
    private EGLContext context = EGL14.EGL_NO_CONTEXT;
    private EGLSurface out = EGL14.EGL_NO_SURFACE;
    private final int[] programs = new int[Scenes.NAMES.length];
    private int mix, over;
    private final int[] clock = new int[1];
    private android.graphics.Bitmap clockOf;
    /** Two pictures to draw into besides the screen, and their sizes. */
    private final int[] tex = new int[2], fbo = new int[2], tw = new int[2], th = new int[2];

    SceneGl(Context c) {
        ctx = c;
    }

    boolean open(Surface s) {
        try {
            display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY);
            int[] v = new int[2];
            if (!EGL14.eglInitialize(display, v, 0, v, 1)) return false;
            int[] want = {EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8,
                    EGL14.EGL_RENDERABLE_TYPE, EGLExt.EGL_OPENGL_ES3_BIT_KHR, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT, EGL14.EGL_NONE};
            EGLConfig[] got = new EGLConfig[1];
            int[] n = new int[1];
            if (!EGL14.eglChooseConfig(display, want, 0, got, 0, 1, n, 0) || n[0] < 1) return false;
            context = EGL14.eglCreateContext(display, got[0], EGL14.EGL_NO_CONTEXT, new int[]{EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE}, 0);
            if (context == null || context == EGL14.EGL_NO_CONTEXT) return false;
            out = EGL14.eglCreateWindowSurface(display, got[0], s, new int[]{EGL14.EGL_NONE}, 0);
            if (out == null || out == EGL14.EGL_NO_SURFACE || !EGL14.eglMakeCurrent(display, out, out, context)) return false;
            GLES30.glDisable(GLES30.GL_BLEND);
            GLES30.glDisable(GLES30.GL_DEPTH_TEST);
            return true;
        } catch (Exception e) { // a surface that went away meanwhile
            return false;
        }
    }

    /** The scene's program, made the first time it's needed. */
    boolean has(int scene) {
        if (programs[scene] == 0) programs[scene] = program(VERTEX, Scenes.shader(ctx, scene));
        return programs[scene] != 0;
    }

    private static int program(String vertex, String fragment) {
        int p = GLES30.glCreateProgram();
        int[] ok = new int[1];
        int[] parts = {GLES30.GL_VERTEX_SHADER, GLES30.GL_FRAGMENT_SHADER};
        for (int i = 0; i < 2; i++) {
            int s = GLES30.glCreateShader(parts[i]);
            GLES30.glShaderSource(s, i == 0 ? vertex : fragment);
            GLES30.glCompileShader(s);
            GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0);
            if (ok[0] == 0) {
                android.util.Log.e("Prism", "wallpaper shader: " + GLES30.glGetShaderInfoLog(s));
                GLES30.glDeleteShader(s);
                GLES30.glDeleteProgram(p);
                return 0;
            }
            GLES30.glAttachShader(p, s);
            GLES30.glDeleteShader(s);
        }
        GLES30.glLinkProgram(p);
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] != 0) return p;
        GLES30.glDeleteProgram(p);
        return 0;
    }

    private void paint(int scene, float u, int w, int h) {
        int p = programs[scene];
        GLES30.glViewport(0, 0, w, h);
        GLES30.glUseProgram(p);
        GLES30.glUniform2f(GLES30.glGetUniformLocation(p, "R"), w, h);
        GLES30.glUniform1f(GLES30.glGetUniformLocation(p, "u"), u);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
    }

    /** The sharp picture, straight onto the screen. */
    void full(int scene, float u, int w, int h) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        paint(scene, u, w, h);
    }

    /** A frame of the unlock: drawn small, then stretched. */
    boolean small(int scene, float u, int w, int h, int shrink) {
        int sw = Math.max(1, w / shrink), sh = Math.max(1, h / shrink);
        if (!target(0, sw, sh)) return false;
        paint(scene, u, sw, sh);
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, fbo[0]);
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, 0);
        GLES30.glBlitFramebuffer(0, 0, sw, sh, 0, 0, w, h, GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_LINEAR);
        return true;
    }

    /** The lock screen's clock over whatever the screen already holds, k from 0 to 1 opaque. */
    void clock(LockClock c, float k, int w, int h) {
        if (over == 0) over = program(OVER_VERTEX, OVER);
        if (over == 0) return;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glViewport(0, 0, w, h);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        if (clockOf != c.picture) {
            noClock();
            GLES30.glGenTextures(1, clock, 0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, clock[0]);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
            android.opengl.GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, c.picture, 0);
            clockOf = c.picture;
        }
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, clock[0]);
        GLES30.glUseProgram(over);
        float l = 2f * c.x / w - 1, t = 1 - 2f * c.y / h;
        GLES30.glUniform4f(GLES30.glGetUniformLocation(over, "box"), l, t, l + 2f * c.picture.getWidth() / w, t - 2f * c.picture.getHeight() / h);
        GLES30.glUniform1f(GLES30.glGetUniformLocation(over, "k"), k);
        GLES30.glUniform1i(GLES30.glGetUniformLocation(over, "A"), 0);
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE_MINUS_SRC_ALPHA); // Android's pictures come with their colours already multiplied
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4);
        GLES30.glDisable(GLES30.GL_BLEND);
    }

    void noClock() {
        if (clock[0] != 0) GLES30.glDeleteTextures(1, clock, 0);
        clock[0] = 0;
        clockOf = null;
    }

    /** Draws two scenes to fade between. */
    boolean keep(int a, int b, float u, int w, int h) {
        if (!has(a) || !has(b)) return false;
        if (mix == 0) mix = program(VERTEX, MIX);
        if (mix == 0 || !target(0, w, h)) return false;
        paint(a, u, w, h);
        if (!target(1, w, h)) return false;
        paint(b, u, w, h);
        return true;
    }

    boolean mix(float k, int w, int h) {
        if (mix == 0 || tex[0] == 0 || tex[1] == 0 || tw[0] != w || th[0] != h) return false;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glViewport(0, 0, w, h);
        GLES30.glUseProgram(mix);
        for (int i = 0; i < 2; i++) {
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + i);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[i]);
            GLES30.glUniform1i(GLES30.glGetUniformLocation(mix, i == 0 ? "A" : "B"), i);
        }
        GLES30.glUniform1f(GLES30.glGetUniformLocation(mix, "k"), k);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
        return true;
    }

    /** Makes picture i the one being drawn into, at this size. */
    private boolean target(int i, int w, int h) {
        if (tex[i] == 0 || tw[i] != w || th[i] != h) {
            free(i);
            GLES30.glGenTextures(1, tex, i);
            GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex[i]);
            GLES30.glTexStorage2D(GLES30.GL_TEXTURE_2D, 1, GLES30.GL_RGBA8, w, h);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
            GLES30.glGenFramebuffers(1, fbo, i);
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[i]);
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, tex[i], 0);
            tw[i] = w;
            th[i] = h;
            if (GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) != GLES30.GL_FRAMEBUFFER_COMPLETE) {
                free(i);
                return false;
            }
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo[i]);
        return true;
    }

    private void free(int i) {
        if (tex[i] != 0) GLES30.glDeleteTextures(1, tex, i);
        if (fbo[i] != 0) GLES30.glDeleteFramebuffers(1, fbo, i);
        tex[i] = fbo[i] = tw[i] = th[i] = 0;
    }

    /** Gives back the extra pictures once nothing moves. */
    void release() {
        free(0);
        free(1);
    }

    boolean show() {
        return EGL14.eglSwapBuffers(display, out);
    }

    void close() {
        if (display == EGL14.EGL_NO_DISPLAY) return;
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT);
        if (out != null && out != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, out);
        if (context != null && context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context);
        // the display is shared with the rest of the app's drawing, so it is never terminated here
        EGL14.eglReleaseThread();
        display = EGL14.EGL_NO_DISPLAY;
        context = EGL14.EGL_NO_CONTEXT;
        out = EGL14.EGL_NO_SURFACE;
    }
}
