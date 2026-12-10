package app.personal.launcher;

import java.util.Locale;

/* loaded from: classes.dex */
public final class Categories {
    public static final int COMMUNICATION = 0;
    public static final int FINANCE = 7;
    public static final int GAMES = 3;
    public static final int INTERNET = 5;
    public static final int MEDIA = 2;
    public static final int PRODUCTIVITY = 4;
    public static final int SOCIAL = 1;
    public static final int TRAVEL = 6;
    public static final int UTILITIES = 8;
    public static final String[] NAMES = {"Communication", "Social", "Media", "Games", "Productivity", "Internet & News", "Travel & Maps", "Money & Shopping", "Utilities"};
    private static final String[][] KEYS = {new String[]{"dialer", "^phone", "contacts", "messag", "~sms", "=mms", "~mail", "signal", "whatsapp", "telegram", "=element", "threema", "discord", "=slack", "^zoom", "^meet", "=duo", "=teams", "conversations", "skype", "viber", "=session", "simplex", "=k9", "thunderbird"}, new String[]{"instagram", "facebook", "twitter", "tiktok", "reddit", "mastodon", "snapchat", "linkedin", "pinterest", "bluesky", "=threads", "tumblr", "fedilab", "tusky", "megalodon", "pixelfed", "lemmy", "=infinity", "=boost", "=sync", "wefriends", "friendica"}, new String[]{"camera", "gallery", "~photo", "~music", "spotify", "youtube", "~video", "player", "=vlc", "podcast", "~audio", "~radio", "newpipe", "netflix", "twitch", "recorder", "pocketcasts", "antennapod", "=tidal", "soundcloud", "=plex", "jellyfin", "=mpv", "^movie", "stream", "kindle", "audible"}, new String[]{"~game", "~chess", "puzzle", "minecraft", "sudoku", "solitaire", "2048", "arcade", "racing"}, new String[]{"calendar", "~notes", "=keep", "=docs", "office", "~pdf", "^todo", "^task", "=drive", "=sheets", "writer", "obsidian", "notion", "bitwarden", "authenticator", "joplin", "markor", "organizer", "reminder", "planner", "=slides", "=excel", "=word", "onenote", "evernote", "simplenote"}, new String[]{"browser", "vanadium", "=chrome", "firefox", "=brave", "duckduckgo", "~news", "reader", "=feed", "=feeds", "feeder", "feedly", "=rss", "^capy", "fennec", "bromite", "=mull", "=tor", "torproject", "=opera", "=edge", "=emmx", "wikipedia", "weather"}, new String[]{"~maps", "transit", "^uber", "=lyft", "airbnb", "booking", "travel", "flight", "=waze", "osmand", "magic earth", "=bus", "=train", "trainline", "~taxi", "~hotel", "navigation", "^gps"}, new String[]{"~bank", "~pay", "wallet", "finance", "amazon", "^shop", "=ebay", "venmo", "~coin", "invest", "^stock", "crypto", "budget", "~money", "=card", "market", "~cash"}};

    private Categories() {
    }

    public static int classify(String str, String str2, int i) {
        switch (i) {
            case 0:
                return 3;
            case 1:
            case 2:
            case 3:
                return 2;
            case 4:
                return 1;
            case 5:
                return 5;
            case 6:
                return 6;
            case 7:
                return 4;
            default:
                StringBuilder sb = new StringBuilder();
                if (str == null) {
                    str = "";
                }
                StringBuilder append = sb.append(str).append(" ");
                if (str2 == null) {
                    str2 = "";
                }
                String lowerCase = append.append(str2).toString().toLowerCase(Locale.ROOT);
                String[] split = lowerCase.split("[^\\p{L}\\p{N}]+");
                for (int i2 = 0; i2 < KEYS.length; i2++) {
                    for (int i3 = 0; i3 < KEYS[i2].length; i3++) {
                        if (matches(lowerCase, split, KEYS[i2][i3])) {
                            return i2;
                        }
                    }
                }
                return 8;
        }
    }

    private static boolean matches(String str, String[] strArr, String str2) {
        char charAt = str2.charAt(0);
        if (charAt != '=' && charAt != '^' && charAt != '~') {
            return str.contains(str2);
        }
        String substring = str2.substring(1);
        for (String str3 : strArr) {
            if (str3.equals(substring)) {
                return true;
            }
            if (charAt != '=' && str3.startsWith(substring)) {
                return true;
            }
            if (charAt == '~' && str3.endsWith(substring)) {
                return true;
            }
        }
        return false;
    }
}
