package com.deathforged;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.inject.Provides;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.ChatMessageType;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ItemComposition;
import net.runelite.api.Player;
import net.runelite.api.Quest;
import net.runelite.api.QuestState;
import net.runelite.api.Skill;
import net.runelite.api.events.ActorDeath;
import net.runelite.api.events.ChatMessage;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.HitsplatApplied;
import net.runelite.api.events.StatChanged;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.game.ItemManager;
import net.runelite.client.game.ItemStack;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.loottracker.LootReceived;
import net.runelite.client.util.Text;
import okhttp3.OkHttpClient;

/**
 * Reports gameplay events to the user's own local Deathforged dashboard.
 * Read-only: it observes events the client already exposes and never automates input or changes the game.
 */
@Slf4j
@PluginDescriptor(
	name = "Deathforged Dashboard",
	description = "Sends XP, kills, drops, quests, diaries and combat achievements to your local Deathforged dashboard",
	tags = {"progress", "tracker", "dashboard", "xp"}
)
public class DeathforgedPlugin extends Plugin
{
	/** Ticks after the last hitsplat involving you before you count as out of combat (~6 s). */
	private static final int COMBAT_TIMEOUT_TICKS = 10;
	/** Re-check quest and diary state about once a minute. */
	private static final int PROGRESS_CHECK_TICKS = 100;

	@Inject
	private Client client;

	@Inject
	private ClientThread clientThread;

	@Inject
	private DeathforgedConfig config;

	@Inject
	private ItemManager itemManager;

	@Inject
	private OkHttpClient okHttpClient;

	@Inject
	private Gson gson;

	@Inject
	private ScheduledExecutorService executor;

	private EventSender sender;
	private ScheduledFuture<?> flushTask;

	private final Map<Skill, Integer> pendingXp = new EnumMap<>(Skill.class);
	private final Map<String, String> lastQuests = new HashMap<>();
	private final Map<String, Boolean> lastDiaries = new HashMap<>();
	private Integer lastQuestPoints;
	private int lastCombatTick = Integer.MIN_VALUE / 2;
	private Boolean sentInCombat;
	private boolean sessionOpen;
	private int ticksSinceLogin;
	private GameState lastState = GameState.UNKNOWN;

	@Provides
	DeathforgedConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(DeathforgedConfig.class);
	}

	@Override
	protected void startUp()
	{
		sender = new EventSender(okHttpClient, gson, config, this::onConnectionStatus);
		flushTask = executor.scheduleWithFixedDelay(() -> sender.flush(), 3, 3, TimeUnit.SECONDS);
		resetSessionState();
	}

	@Override
	protected void shutDown()
	{
		if (sessionOpen)
		{
			send("session_end", new JsonObject());
			sendState(null, false);
		}
		if (flushTask != null)
		{
			flushTask.cancel(false);
		}
		sender.flush();
	}

	private void resetSessionState()
	{
		pendingXp.clear();
		lastQuests.clear();
		lastDiaries.clear();
		lastQuestPoints = null;
		sentInCombat = null;
		ticksSinceLogin = 0;
	}

	// ------------------------------------------------------------------ account / session

	private String accountName()
	{
		Player p = client.getLocalPlayer();
		return p == null ? null : p.getName();
	}

	private void send(String type, JsonObject payload)
	{
		sender.send(accountName(), type, payload);
	}

	@Subscribe
	public void onGameStateChanged(GameStateChanged e)
	{
		GameState s = e.getGameState();
		if (s == GameState.LOGIN_SCREEN && sessionOpen)
		{
			send("session_end", new JsonObject());
			sendState(false, false);
			sessionOpen = false;
		}
		if (s == GameState.LOGGED_IN && lastState == GameState.LOGGING_IN)
		{
			resetSessionState();
		}
		lastState = s;
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (client.getGameState() != GameState.LOGGED_IN || accountName() == null)
		{
			return;
		}
		ticksSinceLogin++;
		if (!sessionOpen)
		{
			sessionOpen = true;
			send("session_start", new JsonObject());
			sendState(false, true);
		}

		flushXp();

		if (config.sendState())
		{
			boolean inCombat = client.getTickCount() - lastCombatTick <= COMBAT_TIMEOUT_TICKS;
			if (!Objects.equals(sentInCombat, inCombat))
			{
				sendState(inCombat, null);
			}
		}

		// Give the client a few seconds after login before reading quest/diary state.
		if (config.sendProgress() && ticksSinceLogin % PROGRESS_CHECK_TICKS == 8)
		{
			checkQuests();
			checkDiaries();
		}
	}

	private void sendState(Boolean inCombat, Boolean loggedIn)
	{
		if (!config.sendState() && inCombat != null)
		{
			return;
		}
		if (inCombat != null)
		{
			sentInCombat = inCombat;
		}
		send("player_state", Payloads.state(inCombat, loggedIn));
	}

	// ------------------------------------------------------------------ XP

	@Subscribe
	public void onStatChanged(StatChanged e)
	{
		if (config.sendXp())
		{
			pendingXp.put(e.getSkill(), e.getXp());
		}
	}

	/** One xp_change per skill per tick at most (login fires a StatChanged for every skill). */
	private void flushXp()
	{
		for (Map.Entry<Skill, Integer> en : pendingXp.entrySet())
		{
			send("xp_change", Payloads.xp(en.getKey().getName(), en.getValue()));
		}
		pendingXp.clear();
	}

	// ------------------------------------------------------------------ combat state & deaths

	@Subscribe
	public void onHitsplatApplied(HitsplatApplied e)
	{
		Player me = client.getLocalPlayer();
		if (me != null && (e.getActor() == me || e.getHitsplat().isMine()))
		{
			lastCombatTick = client.getTickCount();
		}
	}

	@Subscribe
	public void onActorDeath(ActorDeath e)
	{
		if (config.sendDeaths() && e.getActor() == client.getLocalPlayer())
		{
			send("death", new JsonObject());
		}
	}

	// ------------------------------------------------------------------ chat-based events

	@Subscribe
	public void onChatMessage(ChatMessage e)
	{
		ChatMessageType t = e.getType();
		if (t != ChatMessageType.GAMEMESSAGE && t != ChatMessageType.SPAM)
		{
			return;
		}
		String msg = Text.removeTags(e.getMessage());

		if (config.sendKills())
		{
			ChatParser.Count kc = ChatParser.killCount(msg);
			if (kc != null)
			{
				send("boss_kill", Payloads.bossKill(kc.getName(), kc.getCount()));
				return;
			}
			ChatParser.Count act = ChatParser.activity(msg);
			if (act != null)
			{
				send("activity_complete", Payloads.activity(act.getName(), act.getCount()));
				return;
			}
		}

		if (config.sendProgress())
		{
			String item = ChatParser.collectionLogItem(msg);
			if (item != null)
			{
				send("collection_log", Payloads.collectionLog(item));
				return;
			}
			ChatParser.CombatTask task = ChatParser.combatTask(msg);
			if (task != null)
			{
				send("combat_achievement", Payloads.combatTask(task.getTask(), task.getTier()));
			}
		}
	}

	// ------------------------------------------------------------------ loot

	@Subscribe
	public void onLootReceived(LootReceived e)
	{
		if (!config.sendLoot())
		{
			return;
		}
		JsonArray items = new JsonArray();
		long total = 0;
		for (ItemStack s : e.getItems())
		{
			long price = itemManager.getItemPrice(s.getId());
			ItemComposition comp = itemManager.getItemComposition(s.getId());
			items.add(Payloads.lootItem(comp.getName(), s.getId(), s.getQuantity(), price));
			total += price * s.getQuantity();
		}
		if (items.size() == 0 || total < config.minLootValue())
		{
			return;
		}
		send("loot", Payloads.loot(e.getName(), items));
	}

	// ------------------------------------------------------------------ quests & diaries

	/** Must run on the client thread (quest state is read via client scripts). Sends only when something changed. */
	private void checkQuests()
	{
		Map<String, String> now = new LinkedHashMap<>();
		for (Quest q : Quest.values())
		{
			QuestState st = q.getState(client);
			now.put(q.getName(), st == QuestState.FINISHED ? "FINISHED" : st == QuestState.IN_PROGRESS ? "IN_PROGRESS" : "NOT_STARTED");
		}
		Integer qp = Diaries.questPoints(client);
		if (now.equals(lastQuests) && Objects.equals(qp, lastQuestPoints))
		{
			return;
		}
		lastQuests.clear();
		lastQuests.putAll(now);
		lastQuestPoints = qp;
		send("quest_list", Payloads.questList(now, qp));
	}

	private void checkDiaries()
	{
		Map<String, Boolean> now = Diaries.read(client);
		if (now.isEmpty() || now.equals(lastDiaries))
		{
			return;
		}
		lastDiaries.clear();
		lastDiaries.putAll(now);
		send("diary_list", Payloads.diaryList(now));
	}

	// ------------------------------------------------------------------ status / settings

	@Subscribe
	public void onConfigChanged(ConfigChanged e)
	{
		if (DeathforgedConfig.GROUP.equals(e.getGroup()))
		{
			executor.execute(() -> sender.flush());
		}
	}

	private void onConnectionStatus(EventSender.Status s)
	{
		if (!config.chatNotices())
		{
			return;
		}
		String text;
		switch (s)
		{
			case CONNECTED:
				text = "Deathforged: connected to your dashboard.";
				break;
			case UNREACHABLE:
				text = "Deathforged: can't reach your dashboard — is it running? Events are kept and sent when it's back.";
				break;
			case BAD_TOKEN:
				text = "Deathforged: missing or wrong plugin token — copy it from the dashboard's Settings page.";
				break;
			case BAD_ADDRESS:
				text = "Deathforged: the dashboard address must be on this computer (http://127.0.0.1:4310).";
				break;
			default:
				return;
		}
		clientThread.invokeLater(() ->
		{
			if (client.getGameState() == GameState.LOGGED_IN)
			{
				client.addChatMessage(ChatMessageType.GAMEMESSAGE, "", text, null);
			}
		});
	}
}
