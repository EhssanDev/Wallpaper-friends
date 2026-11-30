# Wallpaper Friends

An Android app for close friends to set each other's wallpaper, with a
privacy dial per friendship: every friend starts out "requires approval"
(you tap Apply/Dismiss when they send you something), and you can flip any
one friend to "apply right away" once you trust them.

## How it works

- No sign-up, no phone numbers: the app signs you in anonymously and gives
  you a short invite code. Share it with a friend (copy or the share sheet)
  so they can add you.
- Each side of a friendship has its own trust setting, so you decide how
  *your own* wallpaper is treated, independently of what your friend chose.
- Sending a wallpaper shrinks the picture and embeds it directly in a
  Firestore document (no Storage product, no billing account, ever) and
  notifies the other side. While the app is open, this happens instantly;
  while it's closed, a background check runs roughly every 15 minutes
  (Android's own minimum for free, no-server background work).
- Backed by a free Firebase project (Firestore only, Spark/no-cost plan),
  with security rules that only let a friend you've added send you a
  wallpaper.
- The app ships with no wallpapers of its own - it only exists to pass
  pictures your friends pick from their own phones.

## Build

Standard Gradle Android project:

```
gradle assembleDebug
```

CI (`.github/workflows/build.yml`) builds a debug APK on every push.
