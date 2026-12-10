package app.personal.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * "Save to Prism" in other apps' share menus. Saves the link straight away (it shows up under
 * Saved in the feed), then reads the page in the background so it opens in the reader.
 * Shared text with no link is added to the quick note instead.
 */
public class SaveLinkActivity extends Activity {
    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"']+", Pattern.CASE_INSENSITIVE);

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Intent i = getIntent();
        CharSequence ct = i == null ? null : i.getCharSequenceExtra(Intent.EXTRA_TEXT);
        CharSequence cs = i == null ? null : i.getCharSequenceExtra(Intent.EXTRA_SUBJECT);
        String text = ct == null ? null : String.valueOf(ct);
        String subject = cs == null ? null : String.valueOf(cs);
        String url = null;
        if (text != null) {
            Matcher m = URL.matcher(text);
            if (m.find()) url = m.group().replaceAll("[).,;!?]+$", "");
        }
        if (url == null) {
            if (text == null || text.trim().length() == 0) {
                Toast.makeText(this, "There’s nothing to save in what you shared", Toast.LENGTH_SHORT).show();
            } else {
                // plain text with no link goes into the quick note
                String target = Notes.target();
                Notes.add(target, text);
                Notes.flush();
                Toast.makeText(this, Notes.addedTo(target), Toast.LENGTH_SHORT).show();
            }
            finish();
            return;
        }
        String title = subject;
        if (title == null || title.trim().length() == 0) {
            // some apps share "Title https://…" as one string
            String rest = text.replace(url, "").trim();
            title = rest.length() > 0 && rest.length() < 200 ? rest : Util.host(url);
        }
        final String link = url;
        final String t = title.trim();
        Toast.makeText(this, "Saved to Prism", Toast.LENGTH_SHORT).show();
        finish();
        LauncherApp.I.net.execute(new Runnable() {
            @Override
            public void run() {
                final long id = LauncherApp.I.feedDb.saveLink(link, t);
                if (id <= 0) return;
                try {
                        ArticleExtractor.Extracted x = ArticleExtractor.extract(link);
                        String plain = x.html == null ? null : android.text.Html.fromHtml(x.html, android.text.Html.FROM_HTML_MODE_COMPACT)
                                .toString().replaceAll("\\s+", " ").trim();
                        String summary = plain == null ? null : (plain.length() > 280 ? plain.substring(0, 277) + "…" : plain);
                        LauncherApp.I.feedDb.fillLink(id, x.title, summary, x.html, x.image, x.byline);
                } catch (Exception ignored) {
                    // the link stays saved; the reader offers to open it in the browser
                }
            }
        });
    }
}
