# Deathforged Dashboard (RuneLite plugin)

Sends your own progress to a progress dashboard running **on your own computer**: XP, kill counts, valuable drops, quests, diaries, combat achievements and more. It was made for the Deathforged progression dashboard, a local app for tracking an account and planning YouTube content around it.

The plugin is read-only:

* It only uses information RuneLite already gives every plugin.
* It never clicks, types, moves, changes menus or draws anything in the game.
* It never reads other players' chat or information about other players.
* It never touches your login.
* It only sends to addresses on your own computer (`127.0.0.1`, `localhost`, `::1`) and refuses any other address. Redirects are refused too.

## What is sent

| Data | Source |
|---|---|
| Your character name | To match the right account in the dashboard |
| Skill XP | RuneLite's stat-changed event |
| Boss, raid and minigame kill counts | Your own "Your … kill count is: N" game messages |
| Clue scroll and Guardians of the Rift totals | Your own game messages |
| Collection log slots | The game's "New item added to your collection log" message (the in-game collection log notification setting must be on) |
| Combat achievements | The game's "you've completed a … combat task" message |
| Valuable drops | RuneLite's loot event. Only drops worth at least the minimum you set (default 100k) are sent. |
| Quests, quest points and achievement diaries | Checked about once a minute and sent only when they change |
| Deaths, login and logout | RuneLite events |
| In combat or not | Whether a hitsplat hit you or came from you in the last ~6 seconds. Used to hide a stream overlay during fights. |

Each type can be switched off in the plugin's settings. RuneLite asks you to confirm before the address or token is set.

## Setup

1. Start your dashboard on this computer. Its default address is `http://127.0.0.1:4310`.
2. In RuneLite, open **Configuration → Deathforged Dashboard**.
3. Paste the plugin token from the dashboard (*Settings → RuneLite integration*).
4. Log in. The game chat shows *"Deathforged: connected to your dashboard."* You can turn these notices off.

If the dashboard is closed, up to 2,000 events wait in memory and are sent when it's back. Each event has a unique ID, so nothing is counted twice.

## Event format (for anyone writing their own receiver)

The plugin posts every 3 seconds to `POST <address>/api/v1/integration/events` with `Authorization: Bearer <token>`, `X-Client: deathforged-runelite/<version>` and this body:

```json
{ "events": [ { "schemaVersion": 1, "eventId": "<uuid>", "accountName": "<name>",
                "timestamp": "<ISO-8601>", "type": "boss_kill",
                "payload": { "boss": "Vorkath", "killCount": 51 } } ] }
```

The available types and their payloads:

| Type | Payload |
|---|---|
| `xp_change` | `{skill, xp}` |
| `boss_kill` | `{boss, killCount}` |
| `activity_complete` | `{activity, count}` |
| `collection_log` | `{item}` |
| `combat_achievement` | `{task, tier}` |
| `loot` | `{source, items[{name, itemId, quantity, gePrice}]}` |
| `quest_list` | `{quests[{name, state}], questPoints}` |
| `diary_list` | `{diaries[{area, tier, complete}]}` |
| `death`, `session_start`, `session_end` | `{}` |
| `player_state` | `{inCombat?, loggedIn?}` |

How the plugin handles the response:

* `401`: treated as a wrong token, and the events are kept.
* Network errors, `403`, `5xx` and redirects: the events are kept and sent again later.
* `200` and `400`: the batch counts as done.

## Building

See [DEVELOPMENT.md](DEVELOPMENT.md).

## Licence

BSD 2-Clause. See [LICENSE](LICENSE).
