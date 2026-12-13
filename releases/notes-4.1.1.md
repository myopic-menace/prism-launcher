Prism 4.1.1: updated app icons really show

- An app's new icon now shows as soon as the app updates. 4.0.1 dropped the old icon when Android reported the update, but a redraw in between could put the old one back, and a missed report left it for good until Prism was force stopped.
- Icons are now remembered per installed copy of each app, so an old copy's icon is never reused for the new one.
- Coming back to Home also asks Android which apps changed while Prism was in the background, and refreshes those.
- Same signing key as 3.8 onward: installs over 4.1 and keeps your layout.
