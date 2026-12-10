package app.personal.launcher;

/* loaded from: classes.dex */
public final class Feed {
    public String category;
    public String error;
    public String etag;
    public String iconUrl;
    public long id;
    public long lastFetch;
    public String lastModified;
    public boolean notify;
    public String siteUrl;
    public String title;
    public int unread;
    public String url;

    public String displayTitle() {
        return (this.title == null || this.title.trim().length() <= 0) ? Util.host(this.url) : this.title.trim();
    }
}
