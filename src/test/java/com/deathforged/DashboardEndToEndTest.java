package com.deathforged;

import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;
import com.google.gson.Gson;
import com.google.gson.JsonArray;
import java.util.LinkedHashMap;
import java.util.Map;
import okhttp3.OkHttpClient;
import org.junit.Test;

/**
 * Sends one of every event the plugin produces, through the real EventSender, to a running dashboard.
 * Skipped unless DF_E2E_URL and DF_E2E_TOKEN are set (and an account named DF_E2E_ACCOUNT exists there).
 * Run against a throwaway dashboard (DF_DATA_DIR pointing at a temp folder), never your real one.
 */
public class DashboardEndToEndTest
{
	@Test
	public void everyEventTypeIsAccepted() throws Exception
	{
		String url = System.getenv("DF_E2E_URL");
		String token = System.getenv("DF_E2E_TOKEN");
		String account = System.getenv().getOrDefault("DF_E2E_ACCOUNT", "Plugin Test");
		assumeTrue("set DF_E2E_URL and DF_E2E_TOKEN to run", url != null && token != null);

		DeathforgedConfig config = new DeathforgedConfig()
		{
			@Override
			public String dashboardUrl()
			{
				return url;
			}

			@Override
			public String token()
			{
				return token;
			}
		};
		EventSender.Status[] last = {EventSender.Status.UNKNOWN};
		EventSender sender = new EventSender(new OkHttpClient(), new Gson(), config, s -> last[0] = s);

		Map<String, String> quests = new LinkedHashMap<>();
		quests.put("Cook's Assistant", "IN_PROGRESS");
		quests.put("Dragon Slayer I", "FINISHED");
		Map<String, Boolean> diaries = new LinkedHashMap<>();
		diaries.put("Ardougne|Easy", true);
		diaries.put("Karamja|Hard", false);

		// Baselines
		sender.send(account, "session_start", null);
		sender.send(account, "player_state", Payloads.state(false, true));
		sender.send(account, "xp_change", Payloads.xp("Attack", 1_000));
		sender.send(account, "quest_list", Payloads.questList(quests, 10));
		sender.send(account, "diary_list", Payloads.diaryList(diaries));
		sender.send(account, "activity_complete", Payloads.activity("Clue Scrolls (hard)", 10));

		// Gameplay
		sender.send(account, "xp_change", Payloads.xp("Attack", 2_000));
		sender.send(account, "boss_kill", Payloads.bossKill("Vorkath", 51));
		sender.send(account, "activity_complete", Payloads.activity("Clue Scrolls (hard)", 11));
		sender.send(account, "collection_log", Payloads.collectionLog("Vorkath's head"));
		sender.send(account, "combat_achievement", Payloads.combatTask("Dodging the Dragon", "Hard"));
		JsonArray items = new JsonArray();
		items.add(Payloads.lootItem("Dragonbone necklace", 22111, 1, 2_000_000));
		sender.send(account, "loot", Payloads.loot("Vorkath", items));
		quests.put("Cook's Assistant", "FINISHED");
		sender.send(account, "quest_list", Payloads.questList(quests, 11));
		diaries.put("Karamja|Hard", true);
		sender.send(account, "diary_list", Payloads.diaryList(diaries));
		sender.send(account, "death", null);
		sender.send(account, "player_state", Payloads.state(true, null));

		for (int i = 0; i < 50 && (sender.queued() > 0 || last[0] == EventSender.Status.UNKNOWN); i++)
		{
			sender.flush();
			Thread.sleep(200);
		}
		Thread.sleep(500);
		assertEquals(EventSender.Status.CONNECTED, last[0]);
		assertEquals(0, sender.queued());
	}
}
