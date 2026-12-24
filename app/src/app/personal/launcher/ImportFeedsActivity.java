package app.personal.launcher;

import android.app.Activity;
import android.content.ClipData;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/**
 * A list of feeds (OPML) opened with Prism, or shared to it, from another app. Does what
 * Import OPML in Feeds does, and shows nothing of its own but the result.
 */
public class ImportFeedsActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final List<Uri> files = files(getIntent());
        if (files.isEmpty()) {
            Toast.makeText(this, "There’s nothing to import in what you shared", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        final Context app = getApplicationContext();
        LauncherApp.I.net.execute(new Runnable() {
            @Override
            public void run() {
                int added = 0;
                String trouble = null;
                for (Uri u : files) {
                    try {
                        added += FeedManagerView.importFeeds(app, u);
                    } catch (Exception e) {
                        // one file that can't be read doesn't stop the others
                        trouble = e instanceof org.xmlpull.v1.XmlPullParserException ? "This isn’t a list of feeds"
                                : "That didn’t work: " + (e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
                    }
                }
                final String message = added == 0 && trouble != null ? trouble : FeedManagerView.imported(added);
                LauncherApp.I.main.post(new Runnable() {
                    @Override
                    public void run() {
                        Toast.makeText(app, message, Toast.LENGTH_SHORT).show();
                        finish(); // only now: the right to read the file ends with this activity
                    }
                });
                // said first: reading every new feed can take a while
                if (added > 0) FeedSync.refreshAll(app, false);
            }
        });
    }

    /** What was opened or shared. Only files handed over by another app, never a path or Prism's own. */
    static List<Uri> files(Intent i) {
        List<Uri> out = new ArrayList<Uri>();
        if (i == null) return out;
        if (Intent.ACTION_VIEW.equals(i.getAction())) add(out, i.getData());
        else {
            ClipData clip = i.getClipData();
            if (clip != null) for (int k = 0; k < clip.getItemCount(); k++) add(out, clip.getItemAt(k).getUri());
            if (out.isEmpty()) add(out, i.getParcelableExtra(Intent.EXTRA_STREAM, Uri.class));
        }
        return out;
    }

    private static void add(List<Uri> out, Uri u) {
        if (u != null && "content".equals(u.getScheme()) && !out.contains(u)) out.add(u);
    }
}
