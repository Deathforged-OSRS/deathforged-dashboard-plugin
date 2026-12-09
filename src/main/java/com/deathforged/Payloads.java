package com.deathforged;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Locale;
import java.util.Map;

/** Builds event payloads in the shape the dashboard's integration API v1 expects (docs/INTEGRATION_API.md). */
final class Payloads
{
	private Payloads()
	{
	}

	static JsonObject xp(String skillName, int xp)
	{
		JsonObject p = new JsonObject();
		p.addProperty("skill", skillName.toLowerCase(Locale.ROOT));
		p.addProperty("xp", xp);
		return p;
	}

	static JsonObject bossKill(String boss, int killCount)
	{
		JsonObject p = new JsonObject();
		p.addProperty("boss", boss);
		p.addProperty("killCount", killCount);
		return p;
	}

	static JsonObject activity(String activity, int count)
	{
		JsonObject p = new JsonObject();
		p.addProperty("activity", activity);
		p.addProperty("count", count);
		return p;
	}

	static JsonObject collectionLog(String item)
	{
		JsonObject p = new JsonObject();
		p.addProperty("item", item);
		return p;
	}

	static JsonObject combatTask(String task, String tier)
	{
		JsonObject p = new JsonObject();
		p.addProperty("task", task);
		p.addProperty("tier", tier);
		return p;
	}

	static JsonObject lootItem(String name, int itemId, int quantity, long gePrice)
	{
		JsonObject i = new JsonObject();
		i.addProperty("name", name);
		i.addProperty("itemId", itemId);
		i.addProperty("quantity", quantity);
		i.addProperty("gePrice", gePrice);
		return i;
	}

	static JsonObject loot(String source, JsonArray items)
	{
		JsonObject p = new JsonObject();
		p.addProperty("source", source);
		p.add("items", items);
		return p;
	}

	/** quests: name → NOT_STARTED / IN_PROGRESS / FINISHED */
	static JsonObject questList(Map<String, String> quests, Integer questPoints)
	{
		JsonArray arr = new JsonArray();
		quests.forEach((name, state) ->
		{
			JsonObject o = new JsonObject();
			o.addProperty("name", name);
			o.addProperty("state", state);
			arr.add(o);
		});
		JsonObject p = new JsonObject();
		p.add("quests", arr);
		if (questPoints != null)
		{
			p.addProperty("questPoints", questPoints);
		}
		return p;
	}

	/** diaries: "Area|Tier" → complete */
	static JsonObject diaryList(Map<String, Boolean> diaries)
	{
		JsonArray arr = new JsonArray();
		diaries.forEach((key, complete) ->
		{
			String[] parts = key.split("\\|");
			JsonObject o = new JsonObject();
			o.addProperty("area", parts[0]);
			o.addProperty("tier", parts[1]);
			o.addProperty("complete", complete);
			arr.add(o);
		});
		JsonObject p = new JsonObject();
		p.add("diaries", arr);
		return p;
	}

	static JsonObject state(Boolean inCombat, Boolean loggedIn)
	{
		JsonObject p = new JsonObject();
		if (inCombat != null)
		{
			p.addProperty("inCombat", inCombat);
		}
		if (loggedIn != null)
		{
			p.addProperty("loggedIn", loggedIn);
		}
		return p;
	}
}
