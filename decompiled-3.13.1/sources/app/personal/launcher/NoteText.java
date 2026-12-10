package app.personal.launcher;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.text.Editable;
import android.text.Selection;
import android.text.Spannable;
import android.text.SpannableStringBuilder;
import android.text.style.LeadingMarginSpan;
import android.text.style.ReplacementSpan;
import java.util.ArrayList;
import java.util.Iterator;

/* loaded from: classes.dex */
final class NoteText {
    static final char BULLET = 8226;
    static final char DONE = 9745;
    static final char TODO = 9744;

    private static final class MarkerSpan extends ReplacementSpan {
        private final int accent;
        private final float box;
        private final int color;
        private final Paint p = new Paint(1);
        private final RectF r = new RectF();
        private final Path path = new Path();

        MarkerSpan(float f, int i, int i2) {
            this.box = f;
            this.color = i;
            this.accent = i2;
        }

        @Override // android.text.style.ReplacementSpan
        public void draw(Canvas canvas, CharSequence charSequence, int i, int i2, float f, int i3, int i4, int i5, Paint paint) {
            char charAt = charSequence.charAt(i);
            float textSize = paint.getTextSize();
            float ascent = i4 + ((paint.ascent() + paint.descent()) / 2.0f);
            float f2 = (this.box * 0.42f) + f;
            if (charAt == 8226) {
                this.p.setStyle(Paint.Style.FILL);
                this.p.setColor(this.color);
                canvas.drawCircle(f2, ascent, 0.115f * textSize, this.p);
                return;
            }
            float f3 = textSize * 0.74f;
            this.r.set(f2 - (f3 / 2.0f), ascent - (f3 / 2.0f), f2 + (f3 / 2.0f), (f3 / 2.0f) + ascent);
            float f4 = 0.3f * f3;
            if (charAt != 9745) {
                this.p.setStyle(Paint.Style.STROKE);
                this.p.setStrokeWidth(Math.max(1.5f, f3 * 0.09f));
                this.p.setColor(this.accent);
                canvas.drawRoundRect(this.r, f4, f4, this.p);
                return;
            }
            this.p.setStyle(Paint.Style.FILL);
            this.p.setColor(this.accent);
            canvas.drawRoundRect(this.r, f4, f4, this.p);
            this.p.setStyle(Paint.Style.STROKE);
            this.p.setStrokeWidth(0.13f * f3);
            this.p.setStrokeCap(Paint.Cap.ROUND);
            this.p.setStrokeJoin(Paint.Join.ROUND);
            this.p.setColor(-15720406);
            this.path.reset();
            this.path.moveTo(this.r.left + (0.26f * f3), (0.02f * f3) + ascent);
            this.path.lineTo(this.r.left + (0.43f * f3), (0.2f * f3) + ascent);
            this.path.lineTo(this.r.left + (0.76f * f3), ascent - (f3 * 0.2f));
            canvas.drawPath(this.path, this.p);
        }

        @Override // android.text.style.ReplacementSpan
        public int getSize(Paint paint, CharSequence charSequence, int i, int i2, Paint.FontMetricsInt fontMetricsInt) {
            return Math.round(this.box);
        }
    }

    private NoteText() {
    }

    static boolean afterEdit(Editable editable, int i, int i2, int i3) {
        if (i2 == 0 && i3 == 1 && i < editable.length()) {
            char charAt = editable.charAt(i);
            if (charAt == '\n') {
                return afterEnter(editable, i);
            }
            if (charAt == ' ') {
                return afterSpace(editable, i);
            }
        } else if (i2 == 1 && i3 == 0) {
            int lineStart = lineStart(editable, i);
            int lineEnd = lineEnd(editable, i);
            if (lineEnd - lineStart == 1 && isMarker(editable.charAt(lineStart))) {
                editable.delete(lineStart, lineEnd);
                Selection.setSelection(editable, lineStart);
                return true;
            }
            if (i == lineStart + 1 && lineEnd - lineStart >= 2 && isMarker(editable.charAt(lineStart)) && editable.charAt(lineStart + 1) != ' ') {
                editable.delete(lineStart, lineStart + 1);
                Selection.setSelection(editable, lineStart);
                return true;
            }
        }
        return false;
    }

    private static boolean afterEnter(Editable editable, int i) {
        char c = BULLET;
        int lineStart = lineStart(editable, i);
        if (!marked(editable, lineStart, i)) {
            return false;
        }
        int lineEnd = lineEnd(editable, i + 1);
        if ((i - lineStart == 2 || editable.subSequence(lineStart + 2, i).toString().trim().length() == 0) && lineEnd == i + 1) {
            editable.delete(lineStart, i + 1);
            Selection.setSelection(editable, lineStart);
            return true;
        }
        if (editable.charAt(lineStart) != 8226) {
            c = TODO;
        }
        editable.insert(i + 1, c + " ");
        Selection.setSelection(editable, i + 3);
        return true;
    }

    private static boolean afterSpace(Editable editable, int i) {
        char c;
        int lineStart = lineStart(editable, i);
        String charSequence = editable.subSequence(lineStart, i).toString();
        if (charSequence.equals("-") || charSequence.equals("*")) {
            c = BULLET;
        } else {
            if (!charSequence.equals("[]") && !charSequence.equals("[ ]")) {
                return false;
            }
            c = TODO;
        }
        editable.replace(lineStart, i + 1, c + " ");
        Selection.setSelection(editable, lineStart + 2);
        return true;
    }

    private static float box(float f) {
        return 0.95f * f;
    }

    private static boolean emptyLine(String str) {
        String trim = str.trim();
        return trim.length() == 0 || (trim.length() == 1 && isMarker(trim.charAt(0)));
    }

    private static boolean hasTypedPrefix(String str) {
        return !normalizeLine(str).equals(str);
    }

    static float indent(float f, Paint paint) {
        return box(f) + paint.measureText(" ");
    }

    static boolean isMarker(char c) {
        return c == 8226 || c == 9744 || c == 9745;
    }

    static int lineEnd(CharSequence charSequence, int i) {
        int max = Math.max(0, i);
        while (max < charSequence.length() && charSequence.charAt(max) != '\n') {
            max++;
        }
        return max;
    }

    static int lineStart(CharSequence charSequence, int i) {
        int min = Math.min(i, charSequence.length());
        while (min > 0 && charSequence.charAt(min - 1) != '\n') {
            min--;
        }
        return min;
    }

    static boolean marked(CharSequence charSequence, int i, int i2) {
        return i2 - i >= 2 && isMarker(charSequence.charAt(i)) && charSequence.charAt(i + 1) == ' ';
    }

    static String markerForAppend(String str) {
        char c = BULLET;
        int length = str.length();
        while (length > 0 && Character.isWhitespace(str.charAt(length - 1))) {
            length--;
        }
        if (length == 0) {
            return "";
        }
        int lineStart = lineStart(str, length);
        if (!marked(str, lineStart, length)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (str.charAt(lineStart) != 8226) {
            c = TODO;
        }
        return sb.append(c).append(" ").toString();
    }

    static String markerForTop(String str) {
        char c = BULLET;
        int lineEnd = lineEnd(str, 0);
        if (lineEnd == 0 || !marked(str, 0, lineEnd)) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        if (str.charAt(0) != 8226) {
            c = TODO;
        }
        return sb.append(c).append(" ").toString();
    }

    static String normalize(String str) {
        if (str.indexOf(10) < 0 && !hasTypedPrefix(str)) {
            return str;
        }
        StringBuilder sb = new StringBuilder(str.length());
        int length = str.length();
        int i = 0;
        while (i <= length) {
            int indexOf = str.indexOf(10, i);
            if (indexOf < 0) {
                indexOf = length;
            }
            sb.append(normalizeLine(str.substring(i, indexOf)));
            if (indexOf < length) {
                sb.append('\n');
            }
            i = indexOf + 1;
        }
        return sb.toString();
    }

    private static String normalizeLine(String str) {
        return (str.startsWith("- ") || str.startsWith("* ") || str.startsWith("– ")) ? "• " + str.substring(2) : str.startsWith("[] ") ? "☐ " + str.substring(3) : str.startsWith("[ ] ") ? "☐ " + str.substring(4) : (str.startsWith("[x] ") || str.startsWith("[X] ")) ? "☑ " + str.substring(4) : str;
    }

    static boolean onCheckbox(float f, float f2) {
        return f >= (-f2) * 0.2f && f <= box(f2) + (0.45f * f2);
    }

    static CharSequence render(String str, Paint paint, float f, int i, int i2) {
        SpannableStringBuilder spannableStringBuilder = new SpannableStringBuilder(str);
        style(spannableStringBuilder, paint, f, i, i2);
        return spannableStringBuilder;
    }

    static void style(Spannable spannable, Paint paint, float f, int i, int i2) {
        for (MarkerSpan markerSpan : (MarkerSpan[]) spannable.getSpans(0, spannable.length(), MarkerSpan.class)) {
            spannable.removeSpan(markerSpan);
        }
        for (LeadingMarginSpan.Standard standard : (LeadingMarginSpan.Standard[]) spannable.getSpans(0, spannable.length(), LeadingMarginSpan.Standard.class)) {
            spannable.removeSpan(standard);
        }
        int round = Math.round(indent(f, paint));
        int length = spannable.length();
        int i3 = 0;
        while (i3 <= length) {
            int lineEnd = lineEnd(spannable, i3);
            if (marked(spannable, i3, lineEnd)) {
                spannable.setSpan(new MarkerSpan(box(f), i, i2), i3, i3 + 1, 33);
                spannable.setSpan(new LeadingMarginSpan.Standard(0, round), i3, Math.min(length, lineEnd + 1), 51);
            }
            i3 = lineEnd + 1;
        }
    }

    static String sweepDone(String str) {
        int indexOf;
        if (str.indexOf(9745) < 0) {
            return str;
        }
        StringBuilder sb = new StringBuilder(str.length());
        int length = str.length();
        boolean z = true;
        for (int i = 0; i <= length; i = indexOf + 1) {
            indexOf = str.indexOf(10, i);
            if (indexOf < 0) {
                indexOf = length;
            }
            if (!marked(str, i, indexOf) || str.charAt(i) != 9745) {
                if (!z) {
                    sb.append('\n');
                }
                sb.append((CharSequence) str, i, indexOf);
                z = false;
            }
        }
        return sb.toString();
    }

    static String tidy(String str) {
        String[] split = str.split("\n", -1);
        int i = 0;
        int length = split.length;
        while (i < length && emptyLine(split[i])) {
            i++;
        }
        int i2 = length;
        while (i2 > i && emptyLine(split[i2 - 1])) {
            i2--;
        }
        if (i == 0 && i2 == split.length) {
            return str;
        }
        StringBuilder sb = new StringBuilder();
        for (int i3 = i; i3 < i2; i3++) {
            if (i3 > i) {
                sb.append('\n');
            }
            sb.append(split[i3]);
        }
        return sb.toString();
    }

    static void toggleList(Editable editable, int i, int i2, char c) {
        int i3;
        int min = Math.min(i, i2);
        int max = Math.max(i, i2);
        int lineStart = lineStart(editable, min);
        int lineEnd = lineEnd(editable, max);
        boolean z = min == max && lineEnd(editable, min) == lineStart;
        if (min == max && !z) {
            int i4 = lineStart;
            while (i4 > 0) {
                int lineStart2 = lineStart(editable, i4 - 1);
                if (lineEnd(editable, lineStart2) == lineStart2) {
                    break;
                } else {
                    i4 = lineStart2;
                }
            }
            while (true) {
                if (lineEnd >= editable.length()) {
                    lineStart = i4;
                    break;
                }
                int lineEnd2 = lineEnd(editable, lineEnd + 1);
                if (lineEnd2 == lineEnd + 1) {
                    lineStart = i4;
                    break;
                }
                lineEnd = lineEnd2;
            }
        }
        ArrayList arrayList = new ArrayList();
        while (lineStart <= lineEnd) {
            if (lineEnd(editable, lineStart) > lineStart || z) {
                arrayList.add(Integer.valueOf(lineStart));
            }
            lineStart = lineEnd(editable, lineStart) + 1;
        }
        if (arrayList.isEmpty()) {
            return;
        }
        Iterator it = arrayList.iterator();
        boolean z2 = true;
        while (it.hasNext()) {
            int intValue = ((Integer) it.next()).intValue();
            z2 = !(marked(editable, intValue, lineEnd(editable, intValue)) && (c != 8226 ? editable.charAt(intValue) != 8226 : editable.charAt(intValue) == 8226)) ? false : z2;
        }
        int selectionEnd = Selection.getSelectionEnd(editable);
        int size = arrayList.size() - 1;
        while (size >= 0) {
            int intValue2 = ((Integer) arrayList.get(size)).intValue();
            boolean marked = marked(editable, intValue2, lineEnd(editable, intValue2));
            if (z2) {
                editable.delete(intValue2, intValue2 + 2);
                if (selectionEnd > intValue2) {
                    i3 = Math.max(intValue2, selectionEnd - 2);
                }
                i3 = selectionEnd;
            } else if (!marked) {
                editable.insert(intValue2, c + " ");
                if (selectionEnd >= intValue2) {
                    i3 = selectionEnd + 2;
                }
                i3 = selectionEnd;
            } else if (c == 8226) {
                editable.replace(intValue2, intValue2 + 1, String.valueOf(BULLET));
                i3 = selectionEnd;
            } else {
                if (editable.charAt(intValue2) == 8226) {
                    editable.replace(intValue2, intValue2 + 1, String.valueOf(TODO));
                    i3 = selectionEnd;
                }
                i3 = selectionEnd;
            }
            size--;
            selectionEnd = i3;
        }
        Selection.setSelection(editable, Math.max(0, Math.min(selectionEnd, editable.length())));
    }

    static String toggleTask(String str, int i) {
        char charAt;
        char c = TODO;
        int i2 = 0;
        for (int i3 = 0; i3 < i; i3++) {
            int indexOf = str.indexOf(10, i2);
            if (indexOf < 0) {
                return null;
            }
            i2 = indexOf + 1;
        }
        if (marked(str, i2, lineEnd(str, i2)) && (charAt = str.charAt(i2)) != 8226) {
            StringBuilder append = new StringBuilder().append(str.substring(0, i2));
            if (charAt == 9744) {
                c = DONE;
            }
            return append.append(c).append(str.substring(i2 + 1)).toString();
        }
        return null;
    }
}
