package app.personal.launcher;

public final class Feed {
    public long id;
    public String url, title, siteUrl, category, etag, lastModified, error, iconUrl;
    public boolean notify, muted;
    public long lastFetch;
    public int unread;

    public String displayTitle() {
        if (title != null && title.trim().length() > 0) return title.trim();
        return Util.host(url);
    }
}
