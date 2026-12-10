package app.personal.launcher;

import android.content.pm.ApplicationInfo;

/** Heuristic app categorisation for the categorised drawer. */
public final class Categories {
    private Categories() {}

    public static final int COMMUNICATION = 0, SOCIAL = 1, MEDIA = 2, GAMES = 3, PRODUCTIVITY = 4,
            INTERNET = 5, TRAVEL = 6, FINANCE = 7, UTILITIES = 8;

    public static final String[] NAMES = {
        "Communication", "Social", "Media", "Games", "Productivity", "Internet & News",
        "Travel & Maps", "Money & Shopping", "Utilities"
    };

    private static final String[][] KEYS = {
        // COMMUNICATION
        {"dialer", "phone", "contacts", "messag", "sms", "mms", "mail", "signal", "whatsapp", "telegram",
            "element", "threema", "discord", "slack", "zoom", "meet", "duo", "teams", "conversations",
            "skype", "viber", "session", "simplex", "k9", "fairemail", "thunderbird", "proton"},
        // SOCIAL
        {"instagram", "facebook", "twitter", "tiktok", "reddit", "mastodon", "snapchat", "linkedin",
            "pinterest", "bluesky", "threads", "tumblr", "fedilab", "tusky", "megalodon", "pixelfed",
            "lemmy", "infinity", "boost", "sync", "wefriends", "friendica"},
        // MEDIA
        {"camera", "gallery", "photos", "photo", "music", "spotify", "youtube", "video", "player", "vlc",
            "podcast", "audio", "radio", "newpipe", "netflix", "twitch", "recorder", "pocketcasts",
            "antennapod", "tidal", "soundcloud", "plex", "jellyfin", "mpv", "movie", "stream"},
        // GAMES
        {"game", "chess", "puzzle", "minecraft", "sudoku", "solitaire", "2048", "arcade", "racing"},
        // PRODUCTIVITY
        {"calendar", "notes", "keep", "docs", "office", "pdf", "todo", "task", "drive", "sheets",
            "writer", "obsidian", "notion", "bitwarden", "authenticator", "joplin", "markor", "organizer",
            "reminder", "planner", "slides", "excel", "word", "onenote", "evernote", "simplenote"},
        // INTERNET
        {"browser", "vanadium", "chrome", "firefox", "brave", "duckduckgo", "news", "reader", "feed",
            "capy", "fennec", "bromite", "mull", "tor", "opera", "edge", "wikipedia", "weather"},
        // TRAVEL
        {"maps", "transit", "uber", "lyft", "airbnb", "booking", "travel", "flight", "waze", "osmand",
            "organic", "magic earth", "bus", "train", "metro", "taxi", "hotel", "navigation", "gps"},
        // FINANCE
        {"bank", "pay", "wallet", "finance", "amazon", "shop", "ebay", "venmo", "paypal", "coin",
            "invest", "stock", "crypto", "budget", "money", "card", "market", "store", "cash"}
    };

    public static int classify(String pkg, String label, int androidCategory) {
        String hay = (pkg + " " + label).toLowerCase();
        // Android-declared category wins when it is clear
        switch (androidCategory) {
            case ApplicationInfo.CATEGORY_GAME: return GAMES;
            case ApplicationInfo.CATEGORY_AUDIO:
            case ApplicationInfo.CATEGORY_VIDEO:
            case ApplicationInfo.CATEGORY_IMAGE: return MEDIA;
            case ApplicationInfo.CATEGORY_SOCIAL: return SOCIAL;
            case ApplicationInfo.CATEGORY_NEWS: return INTERNET;
            case ApplicationInfo.CATEGORY_MAPS: return TRAVEL;
            case ApplicationInfo.CATEGORY_PRODUCTIVITY: return PRODUCTIVITY;
            default: break;
        }
        for (int c = 0; c < KEYS.length; c++) {
            for (int i = 0; i < KEYS[c].length; i++) {
                if (hay.contains(KEYS[c][i])) return c;
            }
        }
        return UTILITIES;
    }
}
