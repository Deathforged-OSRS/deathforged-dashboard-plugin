package com.deathforged;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import org.junit.Test;

public class ChatParserTest
{
	private static void kc(String msg, String name, int count)
	{
		ChatParser.Count c = ChatParser.killCount(msg);
		assertEquals(msg, name, c == null ? null : c.getName());
		assertEquals(msg, count, c.getCount());
	}

	@Test
	public void killCounts()
	{
		kc("Your Vorkath kill count is: 51.", "Vorkath", 51);
		kc("Your Barrows chest count is: 1,121.", "Barrows chest", 1121);
		kc("Your completed Chambers of Xeric count is: 12.", "Chambers of Xeric", 12);
		kc("Your subdued Wintertodt count is: 300.", "Wintertodt", 300);
		kc("Your Gauntlet completion count is: 11.", "Gauntlet", 11);
		kc("Your completion count for Tombs of Amascut: Expert Mode is: 5.", "Tombs of Amascut: Expert Mode", 5);
		kc("Your TzTok-Jad kill count is: 3.", "TzTok-Jad", 3);
		assertNull(ChatParser.killCount("Your Hallowed Sepulchre lap count is: 4."));
		assertNull(ChatParser.killCount("Fight duration: 1:02. Personal best: 0:58."));
		assertNull(ChatParser.killCount("You have a funny feeling like you're being followed."));
	}

	@Test
	public void activities()
	{
		ChatParser.Count c = ChatParser.activity("You have completed 152 hard Treasure Trails.");
		assertEquals("Clue Scrolls (hard)", c.getName());
		assertEquals(152, c.getCount());
		c = ChatParser.activity("You have completed 1 beginner Treasure Trail.");
		assertEquals("Clue Scrolls (beginner)", c.getName());
		c = ChatParser.activity("Amount of rifts you have closed: 314.");
		assertEquals("Rifts closed", c.getName());
		assertEquals(314, c.getCount());
		assertNull(ChatParser.activity("Welcome to Old School RuneScape."));
	}

	@Test
	public void collectionLogAndCombatTasks()
	{
		assertEquals("Abyssal whip", ChatParser.collectionLogItem("New item added to your collection log: Abyssal whip"));
		assertNull(ChatParser.collectionLogItem("Your collection log is full of stuff"));
		ChatParser.CombatTask t = ChatParser.combatTask("Congratulations, you've completed a hard combat task: Whack-a-Mole (3 points).");
		assertEquals("Hard", t.getTier());
		assertEquals("Whack-a-Mole", t.getTask());
		t = ChatParser.combatTask("Congratulations, you've completed an elite combat task: Perfect Jad.");
		assertEquals("Elite", t.getTier());
		assertEquals("Perfect Jad", t.getTask());
	}

	@Test
	public void onlyLocalAddresses()
	{
		assertEquals("http://127.0.0.1:4310/api/v1/integration/events", EventSender.localUrl("http://127.0.0.1:4310").toString());
		assertEquals("http://localhost:4320/api/v1/integration/events", EventSender.localUrl("http://localhost:4320/").toString());
		assertNull(EventSender.localUrl("http://example.com:4310"));
		assertNull(EventSender.localUrl("http://192.168.1.5:4310"));
		assertNull(EventSender.localUrl("not a url"));
	}
}
