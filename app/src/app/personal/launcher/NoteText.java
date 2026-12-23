package app.personal.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.Editable;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.LeadingMarginSpan;
import android.text.style.ReplacementSpan;

/**
 * Lists inside a Quick Note. A note stays plain text: a line that starts with a marker character
 * and a space is a list item ("• " a bullet, "☐ " an open task, "☑ " a task being completed).
 * Markers are drawn as real bullets and checkboxes, wrapped lines hang under the item's text,
 * and Enter keeps a list going.
 */
final class NoteText {
    private NoteText() {}

    static final char BULLET = '•', TODO = '☐', DONE = '☑';

    static boolean isMarker(char c) {
        return c == BULLET || c == TODO || c == DONE;
    }

    static int lineStart(CharSequence s, int pos) {
        int i = Math.min(pos, s.length());
        while (i > 0 && s.charAt(i - 1) != '\n') i--;
        return i;
    }

    static int lineEnd(CharSequence s, int pos) {
        int i = Math.max(0, pos);
        while (i < s.length() && s.charAt(i) != '\n') i++;
        return i;
    }

    static boolean marked(CharSequence s, int ls, int le) {
        return le - ls >= 2 && isMarker(s.charAt(ls)) && s.charAt(ls + 1) == ' ';
    }

    // ------------------------------------------------------------------ plain text rules

    /** Turns typed "- ", "* " and "[ ] " prefixes (older notes, pasted text) into real markers. */
    static String normalize(String text) {
        if (text.indexOf('\n') < 0 && !hasTypedPrefix(text)) return text;
        StringBuilder out = new StringBuilder(text.length());
        int i = 0, n = text.length();
        while (i <= n) {
            int e = text.indexOf('\n', i);
            if (e < 0) e = n;
            String line = text.substring(i, e);
            out.append(normalizeLine(line));
            if (e < n) out.append('\n');
            i = e + 1;
        }
        return out.toString();
    }

    private static boolean hasTypedPrefix(String line) {
        return !normalizeLine(line).equals(line);
    }

    private static String normalizeLine(String line) {
        if (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("– ")) return BULLET + " " + line.substring(2);
        if (line.startsWith("[] ")) return TODO + " " + line.substring(3);
        if (line.startsWith("[ ] ")) return TODO + " " + line.substring(4);
        if (line.startsWith("[x] ") || line.startsWith("[X] ")) return DONE + " " + line.substring(4);
        return line;
    }

    /** Drops completed ("☑") items. */
    static String sweepDone(String text) {
        if (text.indexOf(DONE) < 0) return text;
        StringBuilder out = new StringBuilder(text.length());
        int i = 0, n = text.length();
        boolean first = true;
        while (i <= n) {
            int e = text.indexOf('\n', i);
            if (e < 0) e = n;
            if (!(marked(text, i, e) && text.charAt(i) == DONE)) {
                if (!first) out.append('\n');
                out.append(text, i, e);
                first = false;
            }
            i = e + 1;
        }
        return out.toString();
    }

    /**
     * Undo of a completed task: the note as it was, or, when it has been written in since, the note
     * as it is now with the task back at the top.
     */
    static String undone(String before, String after, String now) {
        if (now.equals(after)) return before;
        java.util.List<String> left = new java.util.ArrayList<String>(java.util.Arrays.asList(after.split("\n", -1)));
        StringBuilder back = new StringBuilder();
        for (String line : before.split("\n", -1)) {
            if (!left.remove(line) && marked(line, 0, line.length())) back.append(line).append('\n');
        }
        return now.length() == 0 && back.length() > 0 ? back.substring(0, back.length() - 1) : back + now;
    }

    /** Switches the task on the given line between open and done; null if that line isn't a task. */
    static String toggleTask(String text, int line) {
        int ls = 0;
        for (int k = 0; k < line; k++) {
            int e = text.indexOf('\n', ls);
            if (e < 0) return null;
            ls = e + 1;
        }
        int le = lineEnd(text, ls);
        if (!marked(text, ls, le)) return null;
        char m = text.charAt(ls);
        if (m == BULLET) return null;
        return text.substring(0, ls) + (m == TODO ? DONE : TODO) + text.substring(ls + 1);
    }

    /** Marker to use for a line appended after the note's last item (keeps a list going). */
    static String markerForAppend(String note) {
        int end = note.length();
        while (end > 0 && Character.isWhitespace(note.charAt(end - 1))) end--;
        if (end == 0) return "";
        int ls = lineStart(note, end);
        if (!marked(note, ls, end)) return "";
        return (note.charAt(ls) == BULLET ? BULLET : TODO) + " ";
    }

    /** Marker for a line added at the top of the note, continuing a list that starts there. */
    static String markerForTop(String note) {
        int le = lineEnd(note, 0);
        if (le == 0 || !marked(note, 0, le)) return "";
        return (note.charAt(0) == BULLET ? BULLET : TODO) + " ";
    }

    /** A note with a line added at the top or the bottom, where it takes the place of an item left empty there. */
    static String added(String note, String line, boolean ownMarker, boolean top) {
        String cur = note.replaceAll("\\s+$", ""), marker = null;
        if (top) {
            int le = lineEnd(cur, 0);
            if (le > 0 && emptyLine(cur.substring(0, le))) {
                marker = marker(cur.substring(0, le).trim().charAt(0));
                cur = cur.substring(Math.min(cur.length(), le + 1));
            }
        } else {
            int ls = lineStart(cur, cur.length());
            if (ls < cur.length() && emptyLine(cur.substring(ls))) {
                marker = marker(cur.substring(ls).trim().charAt(0));
                cur = cur.substring(0, ls).replaceAll("\\s+$", "");
            }
        }
        if (marker == null) marker = top ? markerForTop(cur) : markerForAppend(cur);
        String t = (ownMarker ? "" : marker) + line;
        if (cur.trim().length() == 0) return t;
        return top ? t + "\n" + cur : cur + "\n" + t;
    }

    private static String marker(char m) {
        return (m == BULLET ? BULLET : TODO) + " ";
    }

    /** Drops blank (or bare-marker) lines from the start and end, e.g. an unused fresh line. */
    static String tidy(String text) {
        String[] lines = text.split("\n", -1);
        int a = 0, b = lines.length;
        while (a < b && emptyLine(lines[a])) a++;
        while (b > a && emptyLine(lines[b - 1])) b--;
        if (a == 0 && b == lines.length) return text;
        StringBuilder sb = new StringBuilder();
        for (int i = a; i < b; i++) {
            if (i > a) sb.append('\n');
            sb.append(lines[i]);
        }
        return sb.toString();
    }

    private static boolean emptyLine(String line) {
        String t = line.trim();
        return t.length() == 0 || (t.length() == 1 && isMarker(t.charAt(0)));
    }

    // ------------------------------------------------------------------ editing rules

    /**
     * Applies list behaviour to an edit that just happened. {@code start}, {@code before} and
     * {@code count} are the values the text watcher saw. Returns true if the text was changed.
     */
    static boolean afterEdit(Editable e, int start, int before, int count) {
        if (before == 0 && count == 1 && start < e.length()) {
            char ch = e.charAt(start);
            if (ch == '\n') return afterEnter(e, start);
            if (ch == ' ') return afterSpace(e, start);
        } else if (before == 1 && count == 0) {
            // deleting the space after a marker leaves a lone marker: remove it too
            int ls = lineStart(e, start), le = lineEnd(e, start);
            if (le - ls == 1 && isMarker(e.charAt(ls))) {
                e.delete(ls, le);
                Selection.setSelection(e, ls);
                return true;
            }
            // the space right after a marker was deleted ("•abc"): take the marker with it
            if (start == ls + 1 && le - ls >= 2 && isMarker(e.charAt(ls)) && e.charAt(ls + 1) != ' ') {
                e.delete(ls, ls + 1);
                Selection.setSelection(e, ls);
                return true;
            }
        }
        return false;
    }

    private static boolean afterEnter(Editable e, int nl) {
        int ls = lineStart(e, nl);
        if (!marked(e, ls, nl)) return false;
        int nextEnd = lineEnd(e, nl + 1);
        boolean emptyItem = nl - ls == 2 || e.subSequence(ls + 2, nl).toString().trim().length() == 0;
        if (emptyItem && nextEnd == nl + 1) {
            // Enter on an empty item ends the list: the marker goes and the cursor stays on that line
            e.delete(ls, nl + 1);
            Selection.setSelection(e, ls);
            return true;
        }
        char m = e.charAt(ls) == BULLET ? BULLET : TODO;
        e.insert(nl + 1, m + " ");
        Selection.setSelection(e, nl + 3);
        return true;
    }

    private static boolean afterSpace(Editable e, int sp) {
        int ls = lineStart(e, sp);
        String pre = e.subSequence(ls, sp).toString();
        char m;
        if (pre.equals("-") || pre.equals("*")) m = BULLET;
        else if (pre.equals("[]") || pre.equals("[ ]")) m = TODO;
        else return false;
        e.replace(ls, sp + 1, m + " ");
        Selection.setSelection(e, ls + 2);
        return true;
    }

    /**
     * Makes the selected lines items of the given kind (or plain again if they all are already).
     * With no selection it applies to the whole block of lines around the cursor, so a few lines
     * typed as tasks become a checklist in one tap; on an empty line it just starts a list.
     */
    static void toggleList(Editable e, int selA, int selB, char kind) {
        int a = Math.min(selA, selB), b = Math.max(selA, selB);
        int from = lineStart(e, a), to = lineEnd(e, b);
        boolean single = a == b && lineEnd(e, a) == from;
        if (a == b && !single) {
            while (from > 0) {
                int ps = lineStart(e, from - 1);
                if (lineEnd(e, ps) == ps) break; // the line above is empty
                from = ps;
            }
            while (to < e.length()) {
                int ne = lineEnd(e, to + 1);
                if (ne == to + 1) break; // the line below is empty
                to = ne;
            }
        }
        java.util.ArrayList<Integer> starts = new java.util.ArrayList<Integer>();
        for (int p = from; p <= to; p = lineEnd(e, p) + 1) {
            if (lineEnd(e, p) > p || single) starts.add(p);
        }
        if (starts.isEmpty()) return;
        boolean allSame = true;
        for (int p : starts) {
            int le = lineEnd(e, p);
            boolean same = marked(e, p, le) && (kind == BULLET ? e.charAt(p) == BULLET : e.charAt(p) != BULLET);
            if (!same) allSame = false;
        }
        int cursor = Selection.getSelectionEnd(e);
        for (int k = starts.size() - 1; k >= 0; k--) {
            int p = starts.get(k), le = lineEnd(e, p);
            boolean has = marked(e, p, le);
            if (allSame) {
                e.delete(p, p + 2);
                if (cursor > p) cursor = Math.max(p, cursor - 2);
            } else if (has) {
                if (kind == BULLET) e.replace(p, p + 1, String.valueOf(BULLET));
                else if (e.charAt(p) == BULLET) e.replace(p, p + 1, String.valueOf(TODO));
            } else {
                e.insert(p, kind + " ");
                if (cursor >= p) cursor += 2;
            }
        }
        Selection.setSelection(e, Math.max(0, Math.min(cursor, e.length())));
    }

    // ------------------------------------------------------------------ drawing

    /** Draws the marker character as a bullet or checkbox, in a fixed-width box. */
    private static final class MarkerSpan extends ReplacementSpan {
        private final int color;
        private final float box;
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();

        /** The checkbox's size; 0 to follow the text. */
        private final float side;

        MarkerSpan(float box, int color) {
            this(box, 0, color);
        }

        MarkerSpan(float box, float side, int color) {
            this.side = side;
            this.box = box;
            this.color = color;
        }

        @Override
        public int getSize(Paint paint, CharSequence text, int start, int end, Paint.FontMetricsInt fm) {
            return Math.round(box);
        }

        @Override
        public void draw(Canvas c, CharSequence text, int start, int end, float x, int top, int y, int bottom, Paint paint) {
            char m = text.charAt(start);
            float ts = paint.getTextSize();
            float cy = y + (paint.ascent() + paint.descent()) / 2f;
            float cx = side > 0 ? x + side / 2f + side / 22f : x + box * 0.42f;
            if (m == BULLET) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(color);
                c.drawCircle(cx, cy, ts * 0.115f, p);
                return;
            }
            float s = side > 0 ? side : ts * 0.74f;
            r.set(cx - s / 2f, cy - s / 2f, cx + s / 2f, cy + s / 2f);
            // Duskfall checkbox: a rounded square with 7dp corners (of about 26), white 6% inside a
            // white-55% edge; done, it fills with the gradient (diagonal) and takes a dark ink tick
            float rad = side > 0 ? s * 7f / 22f : s * 0.27f;
            if (m == DONE) {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xFFFFFFFF);
                p.setShader(new android.graphics.LinearGradient(r.left, r.top, r.right, r.bottom, Aurora.colors(),
                        new float[]{0f, 0.55f, 1f}, android.graphics.Shader.TileMode.CLAMP));
                c.drawRoundRect(r, rad, rad, p);
                p.setShader(null);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(s * 0.1f);
                p.setStrokeCap(Paint.Cap.ROUND);
                p.setStrokeJoin(Paint.Join.ROUND);
                p.setColor(Aurora.INK);
                path.reset();
                path.moveTo(r.left + s * 0.26f, cy + s * 0.02f);
                path.lineTo(r.left + s * 0.43f, cy + s * 0.2f);
                path.lineTo(r.left + s * 0.76f, cy - s * 0.2f);
                c.drawPath(path, p);
            } else {
                p.setStyle(Paint.Style.FILL);
                p.setColor(0x0FFFFFFF);
                c.drawRoundRect(r, rad, rad, p);
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(Math.max(1.5f, s * 0.058f));
                p.setColor(0x8CFFFFFF);
                c.drawRoundRect(r, rad, rad, p);
            }
        }
    }

    /** Width reserved for a marker plus its space: wrapped lines are indented by this much. */
    static float indent(float textSize, Paint paint) {
        return box(textSize) + paint.measureText(" ");
    }

    private static float box(float textSize) {
        return textSize * 0.95f;
    }

    /** (Re)applies marker drawing and hanging indents to the whole text. */
    static void style(Spannable sp, Paint measure, float textSize, int color, int accent) {
        for (MarkerSpan s : sp.getSpans(0, sp.length(), MarkerSpan.class)) sp.removeSpan(s);
        for (LeadingMarginSpan.Standard s : sp.getSpans(0, sp.length(), LeadingMarginSpan.Standard.class)) sp.removeSpan(s);
        int ind = Math.round(indent(textSize, measure));
        int p = 0, n = sp.length();
        while (p <= n) {
            int le = lineEnd(sp, p);
            if (marked(sp, p, le)) {
                sp.setSpan(new MarkerSpan(box(textSize), color), p, p + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                int end = Math.min(n, le + 1);
                sp.setSpan(new LeadingMarginSpan.Standard(0, ind), p, end, Spanned.SPAN_PARAGRAPH);
            }
            p = le + 1;
        }
    }

    /** A note on its Home card: checklist rows 44dp high (with the card's 1.15 line spacing) and 22dp boxes, and a ticked row's text dimmed. */
    static CharSequence card(String text, Paint measure, float dp, float textSize, int color) {
        SpannableStringBuilder sb = new SpannableStringBuilder(text);
        int p = 0, n = sb.length();
        while (p <= n) {
            int le = lineEnd(sb, p), end = Math.min(n, le + 1);
            if (marked(sb, p, le)) {
                boolean bullet = sb.charAt(p) == BULLET;
                float box = bullet ? box(textSize) : 32f * dp - measure.measureText(" ");
                sb.setSpan(new MarkerSpan(box, bullet ? 0 : 22f * dp, color), p, p + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new LeadingMarginSpan.Standard(0, Math.round(box + measure.measureText(" "))), p, end, Spanned.SPAN_PARAGRAPH);
                if (!bullet) sb.setSpan(new RowHeight(Math.round(44f * dp / 1.15f), p, end), p, end, Spanned.SPAN_PARAGRAPH);
                if (sb.charAt(p) == DONE) sb.setSpan(new android.text.style.ForegroundColorSpan(0xFFBEC6DA), p + 1, le, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            p = le + 1;
        }
        return sb;
    }

    /** Makes a paragraph's first and last lines taller, so one line of text fills the whole height given. */
    private static final class RowHeight implements android.text.style.LineHeightSpan {
        private final int height, from, to;

        RowHeight(int height, int from, int to) {
            this.height = height;
            this.from = from;
            this.to = to;
        }

        @Override
        public void chooseHeight(CharSequence t, int start, int end, int spanstartv, int lineHeight, Paint.FontMetricsInt fm) {
            // the metrics carry over from line to line, so the room added to the first is taken off the next
            if (start <= from) {
                own = fm.descent - fm.ascent;
                up = fm.ascent;
                down = fm.descent;
            }
            int more = Math.max(0, height - own);
            fm.ascent = up - (start <= from ? more / 2 : 0);
            fm.descent = down + (end >= to ? more - more / 2 : 0);
            fm.top = fm.ascent;
            fm.bottom = fm.descent;
        }

        private int own, up, down;
    }

    /** True if x (in text-view coordinates, minus padding) falls on the checkbox of a task line. */
    static boolean onCheckbox(float xInText, float textSize) {
        return xInText >= -textSize * 0.2f && xInText <= box(textSize) + textSize * 0.45f;
    }
}
