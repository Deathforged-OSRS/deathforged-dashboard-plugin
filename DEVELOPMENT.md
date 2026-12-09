# Developing the Deathforged Dashboard plugin

The build follows the official template ([runelite/example-plugin](https://github.com/runelite/example-plugin)): Java 11, the latest RuneLite release, and Gradle 8.10. The Gradle wrapper was generated from the official Gradle 8.10 distribution, checked against its published SHA-256.

## Build and test

```powershell
.\gradlew.bat build
```

| Test | Covers |
|---|---|
| `ChatParserTest` | Parsing the game messages |
| `EventSenderTest` | Only loopback addresses are accepted, and redirects are never followed |
| `DashboardEndToEndTest` | Sends one of every event type through the real sender to a running dashboard |

`DashboardEndToEndTest` is skipped unless `DF_E2E_URL` and `DF_E2E_TOKEN` are set. It also needs an account named `Plugin Test`. Use a throwaway dashboard, never your real one.

## Running in developer mode

`.\gradlew.bat run` starts RuneLite in developer mode with this plugin loaded. RuneLite only loads plugins that aren't on the Plugin Hub in a client started outside the official launcher.

For Jagex Accounts, follow RuneLite's [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) page: sign in through the developer client's own Jagex panel. The plugin never reads or handles your login.

**Account risk:** Jagex approves RuneLite as a client, but it has not published a position on privately built plugins that RuneLite hasn't reviewed, running in developer mode. Prefer a secondary account for testing. Everyday use should be through the reviewed Plugin Hub version.

## Plugin Hub notes

The plugin follows the Plugin Hub code rules:

* Java only.
* No reflection, JNI, external processes or file access.
* Only RuneLite's shared OkHttp and Gson instances. The sender derives its own client from RuneLite's, with redirects turned off.
* No dependencies beyond `runelite-client`.

Network use is limited to the loopback address the user configures. Config warnings list the data that is sent.

Quest state comes from RuneLite's `Quest.getState`. That runs the game's read-only quest-status script.
