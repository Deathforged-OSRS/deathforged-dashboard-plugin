package com.deathforged;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;
import net.runelite.client.config.ConfigSection;

@ConfigGroup(DeathforgedConfig.GROUP)
public interface DeathforgedConfig extends Config
{
	String GROUP = "deathforgeddashboard";

	@ConfigSection(name = "Connection", description = "Where your dashboard runs", position = 0)
	String connection = "connection";

	@ConfigSection(name = "What to send", description = "Choose which events are sent", position = 1)
	String events = "events";

	@ConfigItem(
		keyName = "dashboardUrl",
		name = "Dashboard address",
		description = "Your local dashboard. Only addresses on this computer (127.0.0.1 / localhost) are accepted.",
		warning = "This plugin sends your character name, XP, kill counts, valuable loot, quests, diaries, "
			+ "combat achievements, collection log slots, deaths and in-combat status to the dashboard at this address. "
			+ "Only addresses on this computer are accepted. Continue?",
		section = connection,
		position = 0
	)
	default String dashboardUrl()
	{
		return "http://127.0.0.1:4310";
	}

	@ConfigItem(
		keyName = "token",
		name = "Plugin token",
		description = "Copy from the dashboard: Settings → RuneLite integration → Plugin token",
		warning = "Setting the token lets this plugin send your character name, XP, kill counts, valuable loot, quests, "
			+ "diaries, combat achievements, collection log slots, deaths and in-combat status to your dashboard "
			+ "on this computer. Nothing is sent anywhere else. Continue?",
		secret = true,
		section = connection,
		position = 1
	)
	default String token()
	{
		return "";
	}

	@ConfigItem(keyName = "sendXp", name = "XP", description = "Skill XP changes", section = events, position = 0)
	default boolean sendXp()
	{
		return true;
	}

	@ConfigItem(keyName = "sendKills", name = "Kill counts & activities", description = "Boss/raid kill counts, clue scrolls, Guardians of the Rift", section = events, position = 1)
	default boolean sendKills()
	{
		return true;
	}

	@ConfigItem(keyName = "sendLoot", name = "Valuable loot", description = "Loot worth at least the value below", section = events, position = 2)
	default boolean sendLoot()
	{
		return true;
	}

	@ConfigItem(keyName = "minLootValue", name = "Minimum loot value (gp)", description = "Smaller drops are not sent", section = events, position = 3)
	default int minLootValue()
	{
		return 100_000;
	}

	@ConfigItem(keyName = "sendProgress", name = "Quests, diaries, combat achievements, collection log", description = "Account progress", section = events, position = 4)
	default boolean sendProgress()
	{
		return true;
	}

	@ConfigItem(keyName = "sendDeaths", name = "Deaths", description = "Your deaths", section = events, position = 5)
	default boolean sendDeaths()
	{
		return true;
	}

	@ConfigItem(keyName = "sendState", name = "Combat state (for overlays)", description = "Whether you are in combat, so a stream overlay can hide during fights", section = events, position = 6)
	default boolean sendState()
	{
		return true;
	}

	@ConfigItem(keyName = "chatNotices", name = "Connection notices in chat", description = "Show a game-chat message when the dashboard connects or can't be reached", position = 2)
	default boolean chatNotices()
	{
		return true;
	}
}
