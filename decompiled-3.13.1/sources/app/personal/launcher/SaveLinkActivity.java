package app.personal.launcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.text.Html;
import android.widget.Toast;
import app.personal.launcher.ArticleExtractor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/* loaded from: classes.dex */
public class SaveLinkActivity extends Activity {
    private static final Pattern URL = Pattern.compile("https?://[^\\s<>\"']+", 2);

    @Override // android.app.Activity
    protected void onCreate(Bundle bundle) {
        final String str = null;
        super.onCreate(bundle);
        Intent intent = getIntent();
        CharSequence charSequenceExtra = intent == null ? null : intent.getCharSequenceExtra("android.intent.extra.TEXT");
        CharSequence charSequenceExtra2 = intent == null ? null : intent.getCharSequenceExtra("android.intent.extra.SUBJECT");
        String valueOf = charSequenceExtra == null ? null : String.valueOf(charSequenceExtra);
        String valueOf2 = charSequenceExtra2 == null ? null : String.valueOf(charSequenceExtra2);
        if (valueOf != null) {
            Matcher matcher = URL.matcher(valueOf);
            if (matcher.find()) {
                str = matcher.group().replaceAll("[).,;!?]+$", "");
            }
        }
        if (str == null) {
            if (valueOf == null || valueOf.trim().length() <= 0) {
                Toast.makeText(this, "There’s nothing to save in what you shared", 0).show();
            } else {
                String target = Notes.target();
                Notes.add(target, valueOf);
                Notes.flush();
                Toast.makeText(this, Notes.addedTo(target), 0).show();
            }
            finish();
            return;
        }
        if (valueOf2 == null || valueOf2.trim().length() == 0) {
            valueOf2 = valueOf.replace(str, "").trim();
            if (valueOf2.length() <= 0 || valueOf2.length() >= 200) {
                valueOf2 = Util.host(str);
            }
        }
        final String trim = valueOf2.trim();
        Toast.makeText(this, "Saved to Prism", 0).show();
        finish();
        LauncherApp.I.net.execute(new Runnable() { // from class: app.personal.launcher.SaveLinkActivity.1
            @Override // java.lang.Runnable
            public void run() {
                long saveLink = LauncherApp.I.feedDb.saveLink(str, trim);
                if (saveLink <= 0) {
                    return;
                }
                try {
                    ArticleExtractor.Extracted extract = ArticleExtractor.extract(str);
                    String trim2 = extract.html == null ? null : Html.fromHtml(extract.html, 63).toString().replaceAll("\\s+", " ").trim();
                    LauncherApp.I.feedDb.fillLink(saveLink, extract.title, trim2 != null ? trim2.length() > 280 ? trim2.substring(0, 277) + "…" : trim2 : null, extract.html, extract.image, extract.byline);
                } catch (Exception e) {
                }
            }
        });
    }
}
