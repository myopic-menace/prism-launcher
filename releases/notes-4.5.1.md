Prism 4.5.1: feed data fixes

- Read articles no longer come back as new. An article without a date, or one far down a long feed, used to return as a new unread article after Prism tidied it away; Prism now remembers it.
- When a site changes how it labels its articles (for example after moving to https), its old articles don't all show up again as new.
- An article dated in the future (a wrong clock or time zone on the site) no longer sits at the top of the feed. It counts as arriving when Prism fetched it.
- Reading by scrolling now updates the unread counts on Home, on the Feed card and at the top of the Feed page straight away.
- The unread count in Feed Settings leaves out articles hidden by muted words, so it matches the feed.
- Unsubscribing from a feed no longer loses a saved article when another saved article has the same internal label.
