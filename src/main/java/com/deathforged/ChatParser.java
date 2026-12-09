package com.deathforged;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.Value;

/**
 * Parses the game's own chat messages (tags already removed). Pure functions so they can be unit-tested.
 * Activity names use the OSRS Hiscores spelling so the dashboard can match them.
 */
final class ChatParser
{
	private ChatParser()
	{
	}

	@Value
	static class Count
	{
		String name;
		int count;
	}

	@Value
	static class CombatTask
	{
		String tier;
		String task;
	}

	// "Your Vorkath kill count is: 51."  "Your Barrows chest count is: 121."
	// "Your completed Chambers of Xeric count is: 12."  "Your subdued Wintertodt count is: 300."
	// "Your Gauntlet completion count is: 11."  "Your completion count for Tombs of Amascut: Expert Mode is: 5."
	private static final Pattern KILL_COUNT = Pattern.compile(
		"^Your (?:completion count for |subdued |completed )?(.+?) (?:kill |harvest |completion )?(?:count )?is: ([\\d,]+)\\.?$");

	// "You have completed 152 hard Treasure Trails."
	private static final Pattern CLUE = Pattern.compile(
		"^You have completed ([\\d,]+) (beginner|easy|medium|hard|elite|master) Treasure Trails?\\.?$", Pattern.CASE_INSENSITIVE);

	// "Amount of rifts you have closed: 314."
	private static final Pattern RIFTS = Pattern.compile("^Amount of rifts you have closed: ([\\d,]+)\\.?$", Pattern.CASE_INSENSITIVE);

	// "New item added to your collection log: Abyssal whip"
	private static final Pattern CLOG = Pattern.compile("^New item added to your collection log: (.+?)\\.?$");

	// "Congratulations, you've completed a hard combat task: Task Name (3 points)."
	private static final Pattern COMBAT_TASK = Pattern.compile(
		"^Congratulations, you've completed an? (easy|medium|hard|elite|master|grandmaster) combat task: (.+?)(?: \\(\\d+ points?\\))?\\.?$",
		Pattern.CASE_INSENSITIVE);

	static Count killCount(String message)
	{
		Matcher m = KILL_COUNT.matcher(message.trim());
		if (!m.matches())
		{
			return null;
		}
		String name = m.group(1).trim();
		String lower = name.toLowerCase(Locale.ROOT);
		// Not bosses: lap counts, personal-best lines and similar share the wording.
		if (lower.contains("lap") || lower.startsWith("new ") || lower.contains("personal best") || name.length() > 60)
		{
			return null;
		}
		return new Count(name, parseInt(m.group(2)));
	}

	static Count activity(String message)
	{
		String msg = message.trim();
		Matcher m = CLUE.matcher(msg);
		if (m.matches())
		{
			String tier = m.group(2).toLowerCase(Locale.ROOT);
			return new Count("Clue Scrolls (" + tier + ")", parseInt(m.group(1)));
		}
		m = RIFTS.matcher(msg);
		if (m.matches())
		{
			return new Count("Rifts closed", parseInt(m.group(1)));
		}
		return null;
	}

	static String collectionLogItem(String message)
	{
		Matcher m = CLOG.matcher(message.trim());
		return m.matches() ? m.group(1).trim() : null;
	}

	static CombatTask combatTask(String message)
	{
		Matcher m = COMBAT_TASK.matcher(message.trim());
		if (!m.matches())
		{
			return null;
		}
		String tier = m.group(1).toLowerCase(Locale.ROOT);
		return new CombatTask(Character.toUpperCase(tier.charAt(0)) + tier.substring(1), m.group(2).trim());
	}

	private static int parseInt(String s)
	{
		return Integer.parseInt(s.replace(",", ""));
	}
}
