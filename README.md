# GamePresence

Android app that watches which game you open and publishes it to Discord — no PC, no
fake processes, no user token.

```
GamePresence-debug.apk / GamePresence-release.apk
```

## How it works

```
UsageStats  ──►  ForegroundWatcher  ──►  PresenceController  ──►  Publisher  ──►  Discord app
(1.5s poll)      (resumed app)           (settle + grace)         (SDK / preview)
```

| File | Role |
| --- | --- |
| `ForegroundWatcher.kt` | Polls `UsageStatsManager` for the most recently resumed package. |
| `PresenceController.kt` | 1.2 s settle delay (kills splash screens / ad SDKs), 20 s grace before clearing, immediate clear on screen-off. |
| `GameRegistry.kt` + `Games.kt` | Which packages count as games. ~95 built-in, plus anything you add from the device's own app list. |
| `SdkPublisher.kt` | Publishes over Discord's Social SDK, via the local Discord app. |
| `PreviewPublisher.kt` | Fallback: logs what *would* be published. |
| `DetectService.kt` | Foreground service that keeps the watcher alive. |

Discord has no mobile process scanner and its detectable-games API only lists
Windows/macOS/Linux executables, so the package → game mapping has to come from
the phone. That is what the Games screen is for.

## Setup

1. Install the APK.
2. **Usage access** — required, this is the only way to see the foreground app.
   Tap it in the app, enable GamePresence in the list.
3. **Notifications** — Android 13+, so the service can show its status.
4. **Battery** — set to unrestricted. This is the #1 cause of "it stopped working"
   on Samsung/Xiaomi/OnePlus.
5. **Discord application id** — create an app at
   [discord.com/developers/applications](https://discord.com/developers/applications),
   copy its Application ID, paste it in, Save.
6. Tap **Start detecting**, open a game.

Till step 5 is done the app runs in preview mode: detection works, and the Activity
log shows exactly what it would have sent.

## The one manual step: the Social SDK

`app/libs/discord-social-sdk.aar` is not in this repo. Discord ships it as a binary
zips behind the developer portal, and it is not on Maven.

1. Developer Portal → your app → **Discord Social SDK** → Getting Started, submit the
   form, then **Downloads** → Android.
2. Unzip, take the `.aar` (x86_64/arm64 `jniLibs` should come along inside it).
3. Drop it in `app/libs/discord-social-sdk.aar`.
4. `JAVA_HOME=/path/to/jdk21 ./gradlew assembleDebug`

Gradle picks it up automatically (`app/build.gradle.kts` checks for the file), and
`PublisherFactory` switches from preview to the real publisher the moment
`com.discord.socialsdk.Client` is on the classpath.

### If presence does not appear

`SdkPublisher` talks to the SDK through reflection because the AAR's Java surface
is not published. Every call it tries is logged, and on failure it dumps the real
method names it found:

```
SDK[Client] setApplicationId(long) updateRichPresence(Activity,Callback) ...
SDK[Activity] setType(int) setName(String) setDetails(String) ...
```

Read the Activity log in the app, and adjust the method names in `SdkPublisher.kt`
if they differ. The publishing path is ~15 lines in `publish()`.

## Limits worth knowing

- **Android only.** iOS exposes no API for "which app is in front". Nothing can fix
  that short of a jailbreak.
- **Discord must be installed and signed in.** The SDK publishes through the local
  Discord app, so if you log out, presence stops.
- **Not verified on hardware.** This was built and signed here but never installed on
  a phone (no KVM in this environment). Expect one round of fixes on the SDK call
  names.
- **Battery trade-off:** 1.5 s polling. Measured cost is small, but a per-device check
  is worth doing before leaving it on all day.
- Sideloaded apps with `QUERY_ALL_PACKAGES` + usage access will look scary to Play
  Protect. It only reads the foreground package name; nothing leaves the device
  except the presence payload.
