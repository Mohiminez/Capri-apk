# Audit, 0.8.2 / الفحص

## Method
Reading the code for input that can be large or hostile (emails, glossary lines, zip files, threads, missing system parts), then a test for what can be tested without Android.

## Found and fixed
| What could happen | Fix |
|---|---|
| The privacy shield and the action log took seconds on long text with no "@", on the main thread | Emails are searched only around each "@" (timed test) |
| The translation glossary crawled on a very long line | Lines over 200 characters are skipped (timed test) |
| A small Word or companion zip could unpack into all memory | `Zips.readCapped` (test) |
| The chat history could change while a request thread read it | `CopyOnWriteArrayList` |
| The 3D screen crashed on a phone without a working WebView | It says so and closes; Help shows the WebView version |
| Watch-along asked the model about an empty private tab | Skipped when there is nothing to read |
| New settings were missing from the backup | Added to `Shard.SETTINGS` |

## Honest limits
- Nothing in 0.8.2 has been run on a phone. The interface was not seen on a real screen.
- The tests compile against hand-written stubs of the libraries, with a small JUnit of our own; the CI build with Gradle is the real check.
- The public test signing key is still in the repository (see the README, Signing). Anyone can sign an APK that installs over a build made with it. Use your own key before sharing a build.
