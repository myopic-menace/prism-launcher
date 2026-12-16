Prism 4.5.2: private space fix

- The private space shows all its apps. Right after it was unlocked, Android had only finished opening part of the space, so the drawer listed just its first few apps (about two rows) and there was nothing more to scroll to. Prism now waits for the space to finish opening and reads it again, so the rest of the apps appear on their own.
- Unlocking the private space with the drawer open scrolls the drawer so its apps are on screen, instead of leaving them under the bottom edge.
