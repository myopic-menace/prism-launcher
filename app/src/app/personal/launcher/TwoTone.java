package app.personal.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/**
 * The Two-tone icon look (5.3): two layers of one drawing, a deep violet-blue one behind and a pale
 * one with a white edge in front. The 24 drawings below are Prism's own, on a 48 x 48 grid;
 * {@link IconDrawings} decides which app gets one. Every other app gets the same treatment from
 * its own glyph. Both gradients belong to the grid, not to each shape.
 */
final class TwoTone {
    private TwoTone() {}

    static final float GRID = 48f;

    static final int PHONE = 0, MESSAGES = 1, BROWSER = 2, CAMERA = 3, LUMEN = 4, FOLIO = 5, ENGRAM = 6, NOTES = 7,
            CALENDAR = 8, MAIL = 9, PHOTOS = 10, MAPS = 11, MUSIC = 12, CLOCK = 13, FILES = 14, SETTINGS = 15,
            WEATHER = 16, WALLET = 17, READER = 18, GAMES = 19, HEALTH = 20, CALCULATOR = 21, HOME = 22, PODCASTS = 23;
    static final String[] NAMES = {"Phone", "Messages", "Browser", "Camera", "Lumen", "Folio", "Engram", "Notes", "Calendar", "Mail", "Photos", "Maps", "Music", "Clock", "Files", "Settings", "Weather", "Wallet", "Reader", "Games", "Health", "Calculator", "Home", "Podcasts"};

    /** What each drawing is made of, back to front: a layer's kind, then its path (M, L, C and Z only). */
    private static final String[][] DATA = {
        { // phone
            "back", "M19,18 C19,24.08 23.92,29 30,29 C36.08,29 41,24.08 41,18 C41,11.92 36.08,7 30,7 C23.92,7 19,11.92 19,18 Z",
            "front", "M15.2,8.5 L19.6,8.5 C20.8,8.5 21.8,9.3 22.1,10.4 L23.6,15.8 C23.9,16.8 23.5,17.9 22.7,18.5 L19.5,21 C21.2,24.3 23.7,26.8 27,28.5 L29.5,25.3 C30.1,24.5 31.2,24.1 32.2,24.4 L37.6,25.9 C38.7,26.2 39.5,27.2 39.5,28.4 L39.5,32.8 C39.5,36.1 36.8,38.8 33.5,38.5 C20.6,37.4 10.6,27.4 9.5,14.5 C9.2,11.2 11.9,8.5 15.2,8.5 Z",
        },
        { // messages
            "back", "M24,8 L34,8 C37.87,8 41,11.13 41,15 L41,20 C41,23.87 37.87,27 34,27 L24,27 C20.13,27 17,23.87 17,20 L17,15 C17,11.13 20.13,8 24,8 Z",
            "front", "M14,16 L29,16 C32.87,16 36,19.13 36,23 L36,28 C36,31.87 32.87,35 29,35 L19,35 L12.5,40.2 C11.7,40.8 10.6,40.2 10.6,39.2 L10.6,34.4 C8.29,33.12 6.89,30.64 7,28 L7,23 C7,19.13 10.13,16 14,16 Z",
        },
        { // browser
            "back", "M7,24 C7,33.39 14.61,41 24,41 C33.39,41 41,33.39 41,24 C41,14.61 33.39,7 24,7 C14.61,7 7,14.61 7,24 Z",
            "front", "M34.5,12.2 C35.4,11.8 36.2,12.7 35.8,13.5 L28.6,27.3 C28.3,27.8 27.9,28.3 27.3,28.6 L13.5,35.8 C12.7,36.2 11.8,35.4 12.2,34.5 L19.4,20.7 C19.7,20.1 20.1,19.7 20.7,19.4 L34.5,12.2 Z",
            "cut", "M21.4,24 C21.4,25.44 22.56,26.6 24,26.6 C25.44,26.6 26.6,25.44 26.6,24 C26.6,22.56 25.44,21.4 24,21.4 C22.56,21.4 21.4,22.56 21.4,24 Z",
        },
        { // camera
            "back", "M17,10 L31,10 L34,15 L38,15 C40.76,15 43,17.24 43,20 L43,34 C43,36.76 40.76,39 38,39 L10,39 C7.24,39 5,36.76 5,34 L5,20 C5,17.24 7.24,15 10,15 L14,15 L17,10 Z",
            "front", "M13.5,26 C13.5,31.8 18.2,36.5 24,36.5 C29.8,36.5 34.5,31.8 34.5,26 C34.5,20.2 29.8,15.5 24,15.5 C18.2,15.5 13.5,20.2 13.5,26 Z",
            "cut", "M19,26 C19,28.76 21.24,31 24,31 C26.76,31 29,28.76 29,26 C29,23.24 26.76,21 24,21 C21.24,21 19,23.24 19,26 Z",
        },
        { // lumen
            "line-back 5.0 0.8", "M24,7 C14.61,7 7,14.61 7,24 C7,33.39 14.61,41 24,41 C33.39,41 41,33.39 41,24",
            "front", "M15.5,24 C15.5,28.69 19.31,32.5 24,32.5 C28.69,32.5 32.5,28.69 32.5,24 C32.5,19.31 28.69,15.5 24,15.5 C19.31,15.5 15.5,19.31 15.5,24 Z",
            "line-front 5.0 1", "M31,9.5 C34.26,11.11 36.89,13.74 38.5,17",
        },
        { // folio
            "back", "M24,13 C28,9.4 33,8.4 40,8.6 C41.1,8.6 42,9.5 42,10.6 L42,32.6 C42,33.7 41.1,34.6 40,34.6 C33.5,34.4 28,35.4 24,39.5 L24,13 Z",
            "front", "M24,13 C20,9.4 15,8.4 8,8.6 C6.9,8.6 6,9.5 6,10.6 L6,32.6 C6,33.7 6.9,34.6 8,34.6 C14.5,34.4 20,35.4 24,39.5 L24,13 Z",
        },
        { // engram
            "back", "M22.3,24.5 C23.38,23.99 24.62,23.99 25.7,24.5 L41,31.7 C42,32.2 42,33.6 41,34.1 L25.7,41.2 C24.62,41.71 23.38,41.71 22.3,41.2 L7,34.1 C6,33.6 6,32.2 7,31.7 L22.3,24.5 Z",
            "mid", "M22.3,16.5 C23.38,15.99 24.62,15.99 25.7,16.5 L41,23.7 C42,24.2 42,25.6 41,26.1 L25.7,33.2 C24.62,33.71 23.38,33.71 22.3,33.2 L7,26.1 C6,25.6 6,24.2 7,23.7 L22.3,16.5 Z",
            "front", "M22.3,7.5 C23.38,6.99 24.62,6.99 25.7,7.5 L41,14.7 C42,15.2 42,16.6 41,17.1 L25.7,24.2 C24.62,24.71 23.38,24.71 22.3,24.2 L7,17.1 C6,16.6 6,15.2 7,14.7 L22.3,7.5 Z",
        },
        { // notes
            "back", "M14,7 L28,7 C31.31,7 34,9.69 34,13 L34,35 C34,38.31 31.31,41 28,41 L14,41 C10.69,41 8,38.31 8,35 L8,13 C8,9.69 10.69,7 14,7 Z",
            "line-front 2.6 0.8", "M15,16 L27,16 M15,23 L22,23",
            "front", "M35.8,16.2 C37.37,14.63 39.93,14.63 41.5,16.2 C43.07,17.77 43.07,20.33 41.5,21.9 L27.6,35.8 L20.4,37.7 C19.7,37.9 19.1,37.3 19.3,36.6 L21.2,29.4 L35.8,16.2 Z",
        },
        { // calendar
            "back", "M14,9 L34,9 C37.87,9 41,12.13 41,16 L41,34 C41,37.87 37.87,41 34,41 L14,41 C10.13,41 7,37.87 7,34 L7,16 C7,12.13 10.13,9 14,9 Z",
            "front", "M14,9 L34,9 C37.87,9 41,12.13 41,16 L41,20 L7,20 L7,16 C7,12.13 10.13,9 14,9 Z",
            "front", "M28.8,26 L32.2,26 C33.75,26 35,27.25 35,28.8 L35,32.2 C35,33.75 33.75,35 32.2,35 L28.8,35 C27.25,35 26,33.75 26,32.2 L26,28.8 C26,27.25 27.25,26 28.8,26 Z",
        },
        { // mail
            "back", "M12,11 L36,11 C39.31,11 42,13.69 42,17 L42,33 C42,36.31 39.31,39 36,39 L12,39 C8.69,39 6,36.31 6,33 L6,17 C6,13.69 8.69,11 12,11 Z",
            "front", "M11,11 L37,11 C40,11 42,13 42,16 L26.5,28.2 C25.04,29.37 22.96,29.37 21.5,28.2 L6,16 C6,13 8,11 11,11 Z",
        },
        { // photos
            "back", "M22,7 L34,7 C37.87,7 41,10.13 41,14 L41,26 C41,29.87 37.87,33 34,33 L22,33 C18.13,33 15,29.87 15,26 L15,14 C15,10.13 18.13,7 22,7 Z",
            "front", "M14,15 L26,15 C29.87,15 33,18.13 33,22 L33,34 C33,37.87 29.87,41 26,41 L14,41 C10.13,41 7,37.87 7,34 L7,22 C7,18.13 10.13,15 14,15 Z",
            "cut", "M11,36 L17.5,27.5 C17.78,27.12 18.23,26.9 18.7,26.9 C19.17,26.9 19.62,27.12 19.9,27.5 L22.9,31.5 L24.9,29.2 C25.19,28.86 25.61,28.66 26.05,28.66 C26.49,28.66 26.91,28.86 27.2,29.2 L31,34.5 C30.2,36.7 28.5,38 26,38 L15,38 C13.2,38 11.8,37.3 11,36 Z",
            "cut", "M23.1,22.5 C23.1,23.83 24.17,24.9 25.5,24.9 C26.83,24.9 27.9,23.83 27.9,22.5 C27.9,21.17 26.83,20.1 25.5,20.1 C24.17,20.1 23.1,21.17 23.1,22.5 Z",
        },
        { // maps
            "back", "M22.3,26.5 C23.38,25.99 24.62,25.99 25.7,26.5 L41,33.2 C42,33.6 42,35 41,35.4 L25.7,41.6 C24.62,42.11 23.38,42.11 22.3,41.6 L7,35.4 C6,35 6,33.6 7,33.2 L22.3,26.5 Z",
            "front", "M24,5.5 C30.9,5.5 36.5,11.1 36.5,18 C36.5,25 30,31.5 25.5,35.7 C24.66,36.49 23.34,36.49 22.5,35.7 C18,31.5 11.5,25 11.5,18 C11.5,11.1 17.1,5.5 24,5.5 Z",
            "cut", "M19.4,18 C19.4,20.54 21.46,22.6 24,22.6 C26.54,22.6 28.6,20.54 28.6,18 C28.6,15.46 26.54,13.4 24,13.4 C21.46,13.4 19.4,15.46 19.4,18 Z",
        },
        { // music
            "back", "M17,13.5 C17,12.1 18,10.9 19.4,10.6 L35.4,7.3 C37.3,6.9 39,8.3 39,10.2 L39,16.2 L17,20.5 L17,13.5 Z",
            "line-back 3.0 0.9", "M18.5,34 L18.5,15 M37.5,30 L37.5,11",
            "front", "M7.5,34 C7.5,37.59 10.41,40.5 14,40.5 C17.59,40.5 20.5,37.59 20.5,34 C20.5,30.41 17.59,27.5 14,27.5 C10.41,27.5 7.5,30.41 7.5,34 Z",
            "front", "M26.5,30 C26.5,33.59 29.41,36.5 33,36.5 C36.59,36.5 39.5,33.59 39.5,30 C39.5,26.41 36.59,23.5 33,23.5 C29.41,23.5 26.5,26.41 26.5,30 Z",
        },
        { // clock
            "back", "M6.5,24 C6.5,33.66 14.34,41.5 24,41.5 C33.66,41.5 41.5,33.66 41.5,24 C41.5,14.34 33.66,6.5 24,6.5 C14.34,6.5 6.5,14.34 6.5,24 Z",
            "line-front 4.2 1", "M24,13.5 L24,24 L31.5,29",
        },
        { // files
            "back", "M6,14 C6,11.24 8.24,9 11,9 L18.5,9 C20,9 21.4,9.7 22.3,10.9 L24.5,14 L37,14 C39.76,14 42,16.24 42,19 L42,29 L6,29 L6,14 Z",
            "front", "M10,20 L38,20 C40.7,20 42.7,22.4 42.2,25 L40.3,35.5 C39.83,37.55 38,39.01 35.9,39 L12.1,39 C10,39.01 8.17,37.55 7.7,35.5 L5.8,25 C5.3,22.4 7.3,20 10,20 Z",
        },
        { // settings
            "line-back 5.0 0.75", "M8,15 L40,15 M8,33 L40,33",
            "front", "M24,15 C24,18.87 27.13,22 31,22 C34.87,22 38,18.87 38,15 C38,11.13 34.87,8 31,8 C27.13,8 24,11.13 24,15 Z",
            "front", "M10,33 C10,36.87 13.13,40 17,40 C20.87,40 24,36.87 24,33 C24,29.13 20.87,26 17,26 C13.13,26 10,29.13 10,33 Z",
        },
        { // weather
            "back", "M20.5,17 C20.5,22.8 25.2,27.5 31,27.5 C36.8,27.5 41.5,22.8 41.5,17 C41.5,11.2 36.8,6.5 31,6.5 C25.2,6.5 20.5,11.2 20.5,17 Z",
            "front", "M15,38 C10.31,37.93 6.47,34.28 6.15,29.6 C5.84,24.93 9.17,20.79 13.8,20.1 C16.02,15.58 20.93,13.03 25.9,13.81 C30.88,14.59 34.77,18.52 35.5,23.5 C38.76,24.57 40.87,27.72 40.63,31.14 C40.4,34.56 37.87,37.38 34.5,38 L15,38 Z",
        },
        { // wallet
            "back", "M12,13 L32,6.7 C33.08,6.37 34.24,6.5 35.21,7.07 C36.18,7.64 36.87,8.6 37.1,9.7 L38,14 L38,24 L10,24 L12,13 Z",
            "front", "M12.5,15 L35.5,15 C39.09,15 42,17.91 42,21.5 L42,33.5 C42,37.09 39.09,40 35.5,40 L12.5,40 C8.91,40 6,37.09 6,33.5 L6,21.5 C6,17.91 8.91,15 12.5,15 Z",
            "cut", "M34,24 L38,24 C40.21,24 42,25.79 42,28 L42,28 C42,30.21 40.21,32 38,32 L34,32 C31.79,32 30,30.21 30,28 L30,28 C30,25.79 31.79,24 34,24 Z",
        },
        { // reader
            "line-back 5.2 0.8", "M10,9.5 C25.74,9.5 38.5,22.26 38.5,38",
            "line-front 5.2 1", "M10,21 C19.39,21 27,28.61 27,38",
            "front", "M8.7,34.5 C8.7,37.15 10.85,39.3 13.5,39.3 C16.15,39.3 18.3,37.15 18.3,34.5 C18.3,31.85 16.15,29.7 13.5,29.7 C10.85,29.7 8.7,31.85 8.7,34.5 Z",
        },
        { // games
            "back", "M15,13 L33,13 C40,13 44,20 44,30 C44,36 37.5,37 35,32.5 L33,29 L15,29 L13,32.5 C10.5,37 4,36 4,30 C4,20 8,13 15,13 Z",
            "line-front 3.4 1", "M12.5,21.5 L19.5,21.5 M16,18 L16,25",
            "front", "M29.3,18.5 C29.3,19.99 30.51,21.2 32,21.2 C33.49,21.2 34.7,19.99 34.7,18.5 C34.7,17.01 33.49,15.8 32,15.8 C30.51,15.8 29.3,17.01 29.3,18.5 Z",
            "front", "M32.3,24 C32.3,25.49 33.51,26.7 35,26.7 C36.49,26.7 37.7,25.49 37.7,24 C37.7,22.51 36.49,21.3 35,21.3 C33.51,21.3 32.3,22.51 32.3,24 Z",
        },
        { // health
            "back", "M24,41 C12,33 5.5,26.5 5.5,18.5 C5.5,12.5 10,8.5 15,8.5 C19,8.5 22,10.7 24,14 C26,10.7 29,8.5 33,8.5 C38,8.5 42.5,12.5 42.5,18.5 C42.5,26.5 36,33 24,41 Z",
            "line-front 3.3 1", "M6,24.5 L15,24.5 L19,17 L25,31 L29,24.5 L42,24.5",
        },
        { // calc
            "back", "M17,6 L31,6 C34.87,6 38,9.13 38,13 L38,35 C38,38.87 34.87,42 31,42 L17,42 C13.13,42 10,38.87 10,35 L10,13 C10,9.13 13.13,6 17,6 Z",
            "front", "M17.6,11 L30.4,11 C31.84,11 33,12.16 33,13.6 L33,16.4 C33,17.84 31.84,19 30.4,19 L17.6,19 C16.16,19 15,17.84 15,16.4 L15,13.6 C15,12.16 16.16,11 17.6,11 Z",
            "front", "M15.3,26 C15.3,27.22 16.28,28.2 17.5,28.2 C18.72,28.2 19.7,27.22 19.7,26 C19.7,24.78 18.72,23.8 17.5,23.8 C16.28,23.8 15.3,24.78 15.3,26 Z",
            "front", "M15.3,34 C15.3,35.22 16.28,36.2 17.5,36.2 C18.72,36.2 19.7,35.22 19.7,34 C19.7,32.78 18.72,31.8 17.5,31.8 C16.28,31.8 15.3,32.78 15.3,34 Z",
            "front", "M21.8,26 C21.8,27.22 22.78,28.2 24,28.2 C25.22,28.2 26.2,27.22 26.2,26 C26.2,24.78 25.22,23.8 24,23.8 C22.78,23.8 21.8,24.78 21.8,26 Z",
            "front", "M21.8,34 C21.8,35.22 22.78,36.2 24,36.2 C25.22,36.2 26.2,35.22 26.2,34 C26.2,32.78 25.22,31.8 24,31.8 C22.78,31.8 21.8,32.78 21.8,34 Z",
            "front", "M28.3,26 C28.3,27.22 29.28,28.2 30.5,28.2 C31.72,28.2 32.7,27.22 32.7,26 C32.7,24.78 31.72,23.8 30.5,23.8 C29.28,23.8 28.3,24.78 28.3,26 Z",
            "front", "M28.3,34 C28.3,35.22 29.28,36.2 30.5,36.2 C31.72,36.2 32.7,35.22 32.7,34 C32.7,32.78 31.72,31.8 30.5,31.8 C29.28,31.8 28.3,32.78 28.3,34 Z",
        },
        { // home
            "back", "M6,23.5 L22,9.3 C23.14,8.28 24.86,8.28 26,9.3 L42,23.5 L39,26.5 L24,13.5 L9,26.5 L6,23.5 Z",
            "front", "M24,16 L37,27.5 L37,36 C37,38.76 34.76,41 32,41 L16,41 C13.24,41 11,38.76 11,36 L11,27.5 L24,16 Z",
            "cut", "M20.5,41 L20.5,34 C20.5,32.07 22.07,30.5 24,30.5 C25.93,30.5 27.5,32.07 27.5,34 L27.5,41 L20.5,41 Z",
        },
        { // podcasts
            "line-back 3.6 0.85", "M12,22 C12,28.63 17.37,34 24,34 C30.63,34 36,28.63 36,22 M24,34 L24,41",
            "front", "M24,6 L24,6 C27.87,6 31,9.13 31,13 L31,23 C31,26.87 27.87,30 24,30 L24,30 C20.13,30 17,26.87 17,23 L17,13 C17,9.13 20.13,6 24,6 Z",
        },
    };

    private static final int[] FRONT = {0xFFE6FFFB, 0xFFBAF8F0, 0xFFB4C0FF, 0xFFD9C2FA};
    private static final float[] FRONT_AT = {0f, 0.3f, 0.72f, 1f};
    private static final int[] BACK = {0xFF7C90E8, 0xFF8E84DC, 0xFFC79BE0};
    private static final float[] BACK_AT = {0f, 0.6f, 1f};
    private static final int CUT = 0xFF0A0E18;
    private static final float CUT_A = 0.80f, BACK_A = 0.72f, MID_A = 0.90f, FRONT_A = 0.93f, LINE_A = 0.75f, LINE_W = 0.8f;

    private static Shader front() {
        return new LinearGradient(6, 6, 42, 42, FRONT, FRONT_AT, Shader.TileMode.CLAMP);
    }

    private static Shader back() {
        return new LinearGradient(8, 6, 40, 42, BACK, BACK_AT, Shader.TileMode.CLAMP);
    }

    private static Paint fill(Shader sh, float alpha) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        p.setColor(0xFF000000);
        p.setShader(sh);
        p.setAlpha(Math.round(255 * alpha));
        return p;
    }

    private static Paint line(float w) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        return p;
    }

    private static Paint edge() {
        Paint p = line(LINE_W);
        p.setColor(0xFFFFFFFF);
        p.setAlpha(Math.round(255 * LINE_A));
        return p;
    }

    /** Reads a path written with absolute M, L, C and Z. */
    static Path parse(String d) {
        Path p = new Path();
        String[] t = d.replace(',', ' ').trim().split("\\s+");
        int i = 0;
        char op = 'M';
        while (i < t.length) {
            char ch = t[i].charAt(0);
            if (ch >= 'A' && ch <= 'Z') {
                op = ch;
                if (t[i].length() > 1) t[i] = t[i].substring(1);
                else i++;
                if (op == 'Z') {
                    p.close();
                    continue;
                }
            }
            if (op == 'C') {
                p.cubicTo(f(t[i]), f(t[i + 1]), f(t[i + 2]), f(t[i + 3]), f(t[i + 4]), f(t[i + 5]));
                i += 6;
            } else {
                if (op == 'M') p.moveTo(f(t[i]), f(t[i + 1]));
                else p.lineTo(f(t[i]), f(t[i + 1]));
                i += 2;
            }
        }
        return p;
    }

    private static float f(String s) {
        return Float.parseFloat(s);
    }

    /** Draws drawing {@code id} on a canvas already scaled so that the grid is 48 units wide. */
    static void draw(Canvas c, int id) {
        String[] d = DATA[id];
        for (int i = 0; i + 1 < d.length; i += 2) {
            String kind = d[i];
            Path p = parse(d[i + 1]);
            if (kind.startsWith("line-")) {
                String[] k = kind.split(" ");
                Paint s = line(f(k[1]));
                s.setColor(0xFF000000);
                s.setShader(k[0].equals("line-front") ? front() : back());
                s.setAlpha(Math.round(255 * f(k[2])));
                c.drawPath(p, s);
            } else if (kind.equals("front")) {
                c.drawPath(p, fill(front(), FRONT_A));
                c.drawPath(p, edge());
            } else if (kind.equals("cut")) {
                Paint cut = new Paint(Paint.ANTI_ALIAS_FLAG);
                cut.setColor(CUT);
                cut.setAlpha(Math.round(255 * CUT_A));
                c.drawPath(p, cut);
            } else {
                c.drawPath(p, fill(back(), kind.equals("mid") ? MID_A : BACK_A));
            }
        }
    }

    // ------------------------------------------------------------------ every other app

    /** How far the two copies of a glyph sit from its place, on the grid. */
    private static final float BACK_X = 4.5f, BACK_Y = -4f, FRONT_X = -1.5f, FRONT_Y = 1.5f;

    /** An app with no usable glyph: its first letter, drawn as two layers. */
    static void drawLetter(Canvas c, String label) {
        Paint t = new Paint(Paint.ANTI_ALIAS_FLAG);
        t.setTypeface(Ui.semibold());
        t.setTextSize(36f);
        // the first character of the trimmed label, keeping surrogate pairs (emoji, some scripts) whole
        String s = label == null ? "" : label.trim();
        String ch = s.isEmpty() ? "?" : s.substring(0, Character.charCount(s.codePointAt(0))).toUpperCase(java.util.Locale.getDefault());
        Path p = new Path();
        t.getTextPath(ch, 0, ch.length(), 0, 0, p);
        // letters built from overlapping pieces would show the overlaps as lines: make them one shape
        p.op(new Path(p), Path.Op.UNION);
        RectF r = new RectF();
        p.computeBounds(r, true);
        if (r.width() < 0.5f && r.height() < 0.5f) { // an emoji has no outline: a plain dot
            p.reset();
            p.addCircle(24, 24, 12, Path.Direction.CW);
            p.computeBounds(r, true);
        }
        float k = Math.min(1f, 29f / Math.max(r.width(), r.height()));
        Matrix m = new Matrix();
        m.setTranslate(-r.centerX(), -r.centerY());
        m.postScale(k, k);
        m.postTranslate(GRID / 2f, GRID / 2f);
        p.transform(m);
        Path b = new Path();
        p.offset(BACK_X, BACK_Y, b);
        p.offset(FRONT_X, FRONT_Y);
        c.drawPath(b, fill(back(), BACK_A));
        c.drawPath(p, fill(front(), FRONT_A));
        c.drawPath(p, edge());
    }

    /**
     * An app's own glyph as two layers. {@code shape} is its silhouette and {@code cut} (or null) what
     * stands out inside it, as alpha bitmaps covering the whole grid.
     */
    static void drawGlyph(Canvas c, Bitmap shape, Bitmap cut) {
        int w = shape.getWidth();
        float k = GRID / w;
        Matrix m = new Matrix();
        paint(c, shape, k, BACK_X, BACK_Y, fill(back(), BACK_A), m);
        paint(c, shape, k, FRONT_X, FRONT_Y, fill(front(), FRONT_A), m);
        if (cut != null) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            p.setColor(CUT);
            p.setAlpha(Math.round(255 * CUT_A));
            paint(c, cut, k, FRONT_X, FRONT_Y, p, m);
        }
        Bitmap ring = ring(shape, w / GRID * LINE_W / 2f);
        Paint e = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        e.setColor(0xFFFFFFFF);
        e.setAlpha(Math.round(255 * LINE_A));
        paint(c, ring, k, FRONT_X, FRONT_Y, e, m);
        ring.recycle();
    }

    /** Draws an alpha bitmap moved by (dx, dy) grid units, the paint's gradient staying with the grid. */
    private static void paint(Canvas c, Bitmap a, float k, float dx, float dy, Paint p, Matrix m) {
        c.save();
        c.translate(dx, dy);
        c.scale(k, k);
        Shader sh = p.getShader();
        if (sh != null) {
            m.setTranslate(-dx, -dy);
            m.postScale(1f / k, 1f / k);
            sh.setLocalMatrix(m);
            p.setShader(sh);
        }
        c.drawBitmap(a, 0, 0, p);
        c.restore();
    }

    /** A line {@code 2r} pixels wide along the edge of an alpha bitmap: what growing it gains and shrinking it loses. */
    private static Bitmap ring(Bitmap shape, float r) {
        int w = shape.getWidth(), h = shape.getHeight();
        int[] a = alpha(shape), out = new int[w * h];
        int n = 12;
        float[] ox = new float[n], oy = new float[n];
        for (int i = 0; i < n; i++) {
            ox[i] = r * (float) Math.cos(2 * Math.PI * i / n);
            oy[i] = r * (float) Math.sin(2 * Math.PI * i / n);
        }
        int pad = (int) Math.ceil(r) + 1;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = a[y * w + x];
                // well inside or well outside: nothing near changes
                if (y >= pad && y < h - pad && x >= pad && x < w - pad
                        && a[(y - pad) * w + x] == v && a[(y + pad) * w + x] == v && a[y * w + x - pad] == v && a[y * w + x + pad] == v
                        && a[(y - pad) * w + x - pad] == v && a[(y + pad) * w + x + pad] == v
                        && a[(y - pad) * w + x + pad] == v && a[(y + pad) * w + x - pad] == v) continue;
                float hi = v, lo = v;
                for (int i = 0; i < n; i++) {
                    float s = sample(a, w, h, x + ox[i], y + oy[i]);
                    if (s > hi) hi = s;
                    if (s < lo) lo = s;
                }
                out[y * w + x] = Math.round(hi - lo) << 24;
            }
        }
        Bitmap b = Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888);
        Bitmap m = b.extractAlpha();
        b.recycle();
        return m;
    }

    private static float sample(int[] a, int w, int h, float x, float y) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y);
        float fx = x - x0, fy = y - y0;
        return (at(a, w, h, x0, y0) * (1 - fx) + at(a, w, h, x0 + 1, y0) * fx) * (1 - fy)
                + (at(a, w, h, x0, y0 + 1) * (1 - fx) + at(a, w, h, x0 + 1, y0 + 1) * fx) * fy;
    }

    private static int at(int[] a, int w, int h, int x, int y) {
        return x < 0 || y < 0 || x >= w || y >= h ? 0 : a[y * w + x];
    }

    /** The alpha of every pixel, 0 to 255. */
    static int[] alpha(Bitmap b) {
        int w = b.getWidth(), h = b.getHeight();
        Bitmap src = b;
        if (b.getConfig() == Bitmap.Config.ALPHA_8) {
            src = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            new Canvas(src).drawBitmap(b, 0, 0, null);
        }
        int[] px = new int[w * h];
        src.getPixels(px, 0, w, 0, 0, w, h);
        for (int i = 0; i < px.length; i++) px[i] >>>= 24;
        if (src != b) src.recycle();
        return px;
    }

    // ------------------------------------------------------------------ tiles

    /** The drawer's tile: clear glass with a fine line, no shadow (the drawer's own backdrop is the dark behind it). */
    static Bitmap glassTile(int s, float inset, float corner) {
        Bitmap out = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas c = new Canvas(out);
        float in = s * inset, w = s - 2 * in, rad = w * corner;
        RectF r = new RectF(in, in, s - in, s - in);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(0x80090D1B);
        c.drawRoundRect(r, rad, rad, p);
        p.setColor(0xFF000000);
        p.setShader(Glass.css(145, r.left, r.top, w, w, new int[]{0x29D6E2FF, 0x0DA0AAE6}, null));
        c.drawRoundRect(r, rad, rad, p);
        p.setShader(null);
        float lw = Math.max(1f, w / 62f);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(lw);
        p.setColor(0x33E2E8FF);
        r.inset(lw / 2f, lw / 2f);
        c.drawRoundRect(r, rad - lw / 2f, rad - lw / 2f, p);
        return out;
    }
}
