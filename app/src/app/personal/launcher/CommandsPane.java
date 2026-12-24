package app.personal.launcher;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;

/** What search understands, by example: tapping one types it, so it can be changed before it's run. */
public class CommandsPane extends ListPane {
    private static final String[][] EXAMPLES = {
        {"Time", "timer 10 min", "pasta timer 9 min", "wake me at 6:30", "alarm 7 weekdays", "stopwatch"},
        {"Reminders and plans", "remind me to call mom at 6", "remind me to stretch in 20 minutes", "remind me every day at 9 to take vitamins", "lunch with Sam friday 12:30", "dentist jan 9 at 2pm"},
        {"People", "call mom", "text mom on my way", "email mom"},
        {"Notes", "note buy milk", "notes"},
        {"Places", "directions to the airport", "time in tokyo", "3pm est in mst"},
        {"Sums", "12 x 4.5", "20% off 45", "tip 20% 64", "split 120 by 3", "5 ft 10 in cm", "350 f to c", "3 cups in ml"},
        {"Dates", "days until christmas", "when is thanksgiving", "3 weeks from friday", "what day is july 4"},
        {"The phone", "flashlight on", "wifi", "battery", "pause music", "next song", "app info camera", "take a photo"},
        {"Prism", "saved articles", "clock widget", "edit home", "hidden apps", "backup"},
        {"Straight to a site", "!w aurora", "!yt lo-fi", "!m coffee", "!gh prism"},
        {"Can’t decide", "flip a coin", "roll 2d6", "pick pizza or tacos", "random 1-100"},
    };

    public CommandsPane(Context c) {
        super(c, "What you can type");
        for (String[] part : EXAMPLES) {
            body.addView(Rows.sectionHeader(c, pal, part[0]));
            Rows.Group g = new Rows.Group(c, pal);
            for (int i = 1; i < part.length; i++) {
                final String q = part[i];
                LinearLayout row = Rows.row(c, pal, Glyphs.SEARCH, q, null, false);
                row.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        Util.tick(v);
                        HomeActivity a = HomeActivity.I;
                        if (a != null) a.typeInSearch(q);
                    }
                });
                g.add(row);
            }
            addGroup(g);
        }
        addFooter("Tap one to see it in search. Your own words work too: order, spelling and small words mostly don’t matter.");
    }

    static String[][] examples() {
        return EXAMPLES;
    }
}
