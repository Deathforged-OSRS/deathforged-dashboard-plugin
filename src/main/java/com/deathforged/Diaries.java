package com.deathforged;

import java.util.LinkedHashMap;
import java.util.Map;
import net.runelite.api.Client;

/**
 * Achievement diary completion, read from the game's own varbits.
 * IDs match net.runelite.api.Varbits.DIARY_* (verified 2026-12-08 against RuneLite source and the OSRS Wiki):
 * every "…_COMPLETED" varbit is 1 when complete, except Karamja Easy/Medium/Hard which are 2 (1 = started).
 */
final class Diaries
{
	private Diaries()
	{
	}

	/** Quest points (VarPlayer 101, net.runelite.api.VarPlayer.QUEST_POINTS). */
	private static final int VARP_QUEST_POINTS = 101;

	private static final String[] TIERS = {"Easy", "Medium", "Hard", "Elite"};

	// area → varbits for Easy, Medium, Hard, Elite
	private static final Object[][] AREAS = {
		{"Ardougne", new int[]{4458, 4459, 4460, 4461}},
		{"Desert", new int[]{4483, 4484, 4485, 4486}},
		{"Falador", new int[]{4462, 4463, 4464, 4465}},
		{"Fremennik", new int[]{4491, 4492, 4493, 4494}},
		{"Kandarin", new int[]{4475, 4476, 4477, 4478}},
		{"Karamja", new int[]{3578, 3599, 3611, 4566}},
		{"Kourend & Kebos", new int[]{7925, 7926, 7927, 7928}},
		{"Lumbridge & Draynor", new int[]{4495, 4496, 4497, 4498}},
		{"Morytania", new int[]{4487, 4488, 4489, 4490}},
		{"Varrock", new int[]{4479, 4480, 4481, 4482}},
		{"Western Provinces", new int[]{4471, 4472, 4473, 4474}},
		{"Wilderness", new int[]{4466, 4467, 4468, 4469}},
	};

	/** Key "Area|Tier" → complete. Must be called on the client thread. */
	static Map<String, Boolean> read(Client client)
	{
		Map<String, Boolean> out = new LinkedHashMap<>();
		for (Object[] area : AREAS)
		{
			String name = (String) area[0];
			int[] ids = (int[]) area[1];
			for (int t = 0; t < 4; t++)
			{
				int value = client.getVarbitValue(ids[t]);
				boolean karamjaOld = name.equals("Karamja") && t < 3;
				out.put(name + "|" + TIERS[t], karamjaOld ? value >= 2 : value >= 1);
			}
		}
		return out;
	}

	static Integer questPoints(Client client)
	{
		int qp = client.getVarpValue(VARP_QUEST_POINTS);
		return qp >= 0 ? qp : null;
	}
}
