package app.personal.launcher;

public final class Article {
    public long id, feedId;
    public String guid, link, title, author, summary, content, image, feedTitle;
    public long published;
    public boolean read, saved;
    /** One of the links you saved yourself, which belong to no subscription. */
    public boolean savedLink;
}
