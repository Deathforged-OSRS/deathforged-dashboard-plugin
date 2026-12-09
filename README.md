# Deathforged Dashboard — RuneLite plugin

The plugin sends your gameplay events to **your own dashboard on this computer**. It refuses any address that isn't `127.0.0.1` or `localhost`.

The plugin is read-only. It only observes what RuneLite already exposes, and never automates input, changes the game, or touches your login.

## What it sends

| Event | How it's detected |
|---|---|
| XP | RuneLite's stat-changed event (the full list on login, then changes; at most one per skill per tick) |
| Boss, raid and minigame kill counts | The game's "Your … kill/completion count is: N" chat messages |
| Clue scrolls and Guardians of the Rift | The "You have completed N hard Treasure Trails" and "Amount of rifts you have closed" chat messages |
| Collection log slots | The "New item added to your collection log" chat message. The in-game *collection log notification* setting must be on. |
| Combat achievements | The "Congratulations, you've completed a … combat task" chat message |
| Valuable loot | RuneLite's loot event. Only drops worth at least the configured value (default 100k) are sent. |
| Quests and quest points | RuneLite's quest states, checked about once a minute and sent only when something changes. RuneLite's quest list includes miniquests, so the totals do too. |
| Achievement diaries | The game's diary completion values, checked about once a minute |
| Deaths, login and logout | RuneLite events |
| In combat (for overlays) | A hitsplat on you or dealt by you in the last ~6 seconds |

Events wait in memory while the dashboard is closed (up to 2,000) and are sent when it's back. Each event carries a unique ID, so the dashboard never counts one twice.

## Running it

RuneLite only loads development plugins in a client started **outside** the official launcher (developer mode). Your normal RuneLite is not affected.

1. Start the dashboard (`Deathforged Dashboard.bat`).
2. Double-click **`Deathforged RuneLite (dev).bat`** in the project folder. The first start downloads RuneLite and Gradle and takes a few minutes.
3. In that RuneLite window, open **Configuration → Deathforged Dashboard**. Paste the **Plugin token** from the dashboard: *Settings → RuneLite integration*.
4. Log in. Within a few seconds the game chat says *"Deathforged: connected to your dashboard."*

### Logging in with a Jagex Account

RuneLite's wiki page [Using Jagex Accounts](https://github.com/runelite/runelite/wiki/Using-Jagex-Accounts) (updated October 2026) describes the current method. You add your Jagex Account in the developer client's own Jagex sign-in panel, in the sidebar, and complete Jagex's login there. If you have an old `.runelite/credentials.properties` file from the earlier method, RuneLite recommends deleting it.

You do this sign-in yourself. The dashboard and this plugin never read or handle your login.

**Read [`docs/PLUGIN_AUDIT.md`](../docs/PLUGIN_AUDIT.md) before logging in to an account you care about.** Jagex hasn't published a statement covering privately built plugins.

### Everyday use without developer mode

The only supported way is to publish the plugin on the **RuneLite Plugin Hub**, which is reviewed by the RuneLite team. That requires a public GitHub repository for the plugin and a pull request to `runelite/plugin-hub`. It has not been done.

## Building and testing

```powershell
cd runelite-plugin
.\gradlew.bat build
```

* `ChatParserTest` covers the chat-message parsing and the local-address restriction.
* `DashboardEndToEndTest` sends one of every event type through the real sender to a running dashboard.
  * It is skipped unless `DF_E2E_URL` and `DF_E2E_TOKEN` are set, and needs an account named `Plugin Test`.
  * Use a throwaway dashboard: set `DF_DATA_DIR` to a temp folder and `DF_PORT=4311`.

Build setup follows the official template (`runelite/example-plugin`): Java 11 and the latest RuneLite release. The Gradle wrapper was generated from the official Gradle 8.10 distribution, checked against its published SHA-256.
