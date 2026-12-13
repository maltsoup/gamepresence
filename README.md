# GamePresence

Android app that watches which game you open and publishes it to Discord — no PC,
no fake processes, no bot token, and no developer account.

## How it works

```
UsageStats  ──►  ForegroundWatcher  ──►  PresenceController  ──►  Publisher  ──►  Discord app
(1.5s poll)      (resumed app)           (settle + grace)         (SDK / preview)
```

| File | Role |
| --- | --- |
| `ForegroundWatcher.kt` | Polls `UsageStatsManager` for the most recently resumed package. |
| `PresenceController.kt` | 1.2 s settle delay (kills splash screens / ad SDKs), 20 s grace before clearing, immediate clear on screen-off. |
| `GameRegistry.kt` + `Games.kt` | Which packages count as games. ~92 built-in, plus anything you add from the device's own app list. |
| `DiscordCatalog.kt` | package → Discord **application id**, generated from Discord's own detectable-applications list. |
| `SdkPublisher.kt` | Publishes over Discord's Social SDK, via the local Discord app. |
| `PreviewPublisher.kt` | Fallback: logs what *would* be published, including the application id. |
| `DetectService.kt` | Foreground service that keeps the watcher alive. |

### Why there is no developer account

Every game Discord already tracks is a registered Discord application with an id of
its own. `DiscordCatalog` maps the packages on your phone to those ids, so presence
is published under the game's real identity — real name, real artwork. You are not
creating an app; you are reusing the one that already exists for that game.

That catalogue covers **61 of the 92** built-in titles, including Clash Royale,
Clash of Clans, Mobile Legends, Free Fire, Genshin Impact, Honkai: Star Rail, Roblox,
Minecraft, Candy Crush, Diablo Immortal, Hearthstone, PUBG-adjacent and most of the
strategy/RPG catalogue.

Games Discord does not track (`Brawl Stars`, `Wild Rift`, `Pokemon GO`, `Subway
Surfers`, `8 Ball Pool`, ...) have no id to borrow. Those rows are marked
**needs an app id** and stay in preview mode unless you paste an application id of
your own — that one id then covers every remaining game, because
`Activity.SetName()` overrides the title.

With OAuth linking (next release) the catalogue stops mattering entirely: presence
is published as you, under one application of your own, so **every** game works,
including ones absent from every list.

### Custom names

Long-press any tracked game to rename it, and adding an app from the picker asks for
a name before saving. Any text is accepted, so an app that appears in no game list
still publishes a line of your choosing.

## Setup

1. Install the APK.
2. **Usage access** — required, this is the only way to see the foreground app.
3. **Notifications** — Android 13+, so the service can show its status.
4. **Battery** — set to unrestricted. This is the #1 cause of "it stopped working"
   on Samsung/Xiaomi/OnePlus.
5. Tap **Start detecting**, open a game.

Nothing else. The application id field is optional.

If the Discord card reports that this build has no Social SDK, that is the build, not a
misconfiguration: detection is live, publishing is not. See the next section.

## The one manual step: the Social SDK

`app/libs/discord-social-sdk.aar` is not in this repo. Discord ships it as a binary
behind the developer portal, and it is not on Maven.

1. Developer Portal → any app → **Discord Social SDK** → Getting Started, submit the
   form, then **Downloads** → Android. (This is the only portal visit; the id is
   never needed.)
2. Unzip, take the `.aar`.
3. Drop it in `app/libs/discord-social-sdk.aar`.
4. `JAVA_HOME=/path/to/jdk21 ./gradlew assembleDebug`

Gradle picks it up automatically, and `PublisherFactory` switches from preview to the
real publisher the moment `com.discord.socialsdk.Client` is on the classpath.

### If presence does not appear

`SdkPublisher` talks to the SDK through reflection because the AAR's Java surface is
not published. Every call it tries is logged, and on failure it dumps the real method
names it found:

```
SDK[Client] setApplicationId(long) updateRichPresence(Activity,Callback) ...
SDK[Activity] setType(int) setName(String) setDetails(String) ...
```

Read the Activity log in the app, and adjust the method names in `SdkPublisher.kt`
if they differ. The publishing path is ~15 lines in `publish()`.

## Limits worth knowing

- **Android only.** iOS exposes no API for "which app is in front".
- **Discord must be installed and signed in.**
- **Catalogue coverage is 61/92.** Discord adds mobile titles over time; regenerate
  `DiscordCatalog.kt` from `https://discord.com/api/v9/applications/detectable` to
  pick up new ones.
- **Not verified on hardware.** Built and signed, never installed on a phone (no KVM
  here). Expect one round of fixes on the SDK call names.
- **Battery trade-off:** 1.5 s polling. Cheap, but worth measuring on your device.
- Publishing under a game's own application is the same mechanism Kizzy and
  PresencePal use. It is not approved by Discord; it has also not been actioned in
  years of use by those tools.
