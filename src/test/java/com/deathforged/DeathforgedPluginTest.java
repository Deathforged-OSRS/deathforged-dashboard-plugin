package com.deathforged;

import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;

/** `gradlew run` entry point: starts RuneLite (developer mode) with this plugin loaded. */
public class DeathforgedPluginTest
{
	public static void main(String[] args) throws Exception
	{
		ExternalPluginManager.loadBuiltin(DeathforgedPlugin.class);
		RuneLite.main(args);
	}
}
