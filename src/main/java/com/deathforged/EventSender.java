package com.deathforged;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/**
 * Queues events and posts them in batches to the local dashboard. Never blocks the client thread:
 * HTTP runs on OkHttp's own threads. Events stay queued (up to MAX_QUEUE) while the dashboard is down.
 */
@Slf4j
class EventSender
{
	static final int SCHEMA_VERSION = 1;
	private static final int MAX_QUEUE = 2000;
	private static final int MAX_BATCH = 200;
	private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

	enum Status
	{
		UNKNOWN, CONNECTED, UNREACHABLE, BAD_TOKEN, BAD_ADDRESS
	}

	private final OkHttpClient http;
	private final Gson gson;
	private final DeathforgedConfig config;
	private final Consumer<Status> onStatusChange;
	private final Deque<JsonObject> queue = new ArrayDeque<>();
	private volatile boolean inFlight;
	private volatile Status status = Status.UNKNOWN;

	EventSender(OkHttpClient http, Gson gson, DeathforgedConfig config, Consumer<Status> onStatusChange)
	{
		// Derived from RuneLite's shared client (not a new one). Redirects are refused so a reply from the
		// local address can never send events anywhere else.
		this.http = http.newBuilder().followRedirects(false).followSslRedirects(false).build();
		this.gson = gson;
		this.config = config;
		this.onStatusChange = onStatusChange;
	}

	/** Build and queue one event. Safe to call from any thread. */
	void send(String accountName, String type, JsonObject payload)
	{
		if (accountName == null || accountName.isEmpty())
		{
			return;
		}
		JsonObject e = new JsonObject();
		e.addProperty("schemaVersion", SCHEMA_VERSION);
		e.addProperty("eventId", UUID.randomUUID().toString());
		e.addProperty("accountName", accountName);
		e.addProperty("timestamp", Instant.now().toString());
		e.addProperty("type", type);
		e.add("payload", payload == null ? new JsonObject() : payload);
		synchronized (queue)
		{
			queue.addLast(e);
			while (queue.size() > MAX_QUEUE)
			{
				queue.removeFirst();
			}
		}
	}

	int queued()
	{
		synchronized (queue)
		{
			return queue.size();
		}
	}

	Status status()
	{
		return status;
	}

	/** Called on a timer. Sends at most one batch at a time; on failure the batch is put back. */
	void flush()
	{
		if (inFlight)
		{
			return;
		}
		String token = config.token().trim();
		if (token.isEmpty())
		{
			setStatus(Status.BAD_TOKEN);
			return;
		}
		HttpUrl url = localUrl(config.dashboardUrl());
		if (url == null)
		{
			setStatus(Status.BAD_ADDRESS);
			return;
		}
		List<JsonObject> batch = new ArrayList<>();
		synchronized (queue)
		{
			while (!queue.isEmpty() && batch.size() < MAX_BATCH)
			{
				batch.add(queue.removeFirst());
			}
		}
		if (batch.isEmpty())
		{
			return;
		}
		JsonObject body = new JsonObject();
		body.add("events", gson.toJsonTree(batch));
		Request req = new Request.Builder()
			.url(url)
			.header("Authorization", "Bearer " + token)
			.header("X-Client", "deathforged-runelite/0.1.0")
			.post(RequestBody.create(JSON, gson.toJson(body)))
			.build();
		inFlight = true;
		http.newCall(req).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException ex)
			{
				requeue(batch);
				inFlight = false;
				setStatus(Status.UNREACHABLE);
			}

			@Override
			public void onResponse(Call call, Response res)
			{
				try (res)
				{
					if (res.code() == 401)
					{
						requeue(batch);
						setStatus(Status.BAD_TOKEN);
					}
					else if (res.code() >= 500 || res.code() == 403 || res.isRedirect())
					{
						requeue(batch);
						setStatus(Status.UNREACHABLE);
					}
					else
					{
						// 200 (accepted/duplicate) or 400 (all rejected: retrying won't help).
						if (res.code() >= 400)
						{
							log.warn("Dashboard rejected {} event(s): HTTP {}", batch.size(), res.code());
						}
						setStatus(Status.CONNECTED);
					}
				}
				finally
				{
					inFlight = false;
				}
			}
		});
	}

	private void requeue(List<JsonObject> batch)
	{
		synchronized (queue)
		{
			for (int i = batch.size() - 1; i >= 0; i--)
			{
				queue.addFirst(batch.get(i));
			}
			while (queue.size() > MAX_QUEUE)
			{
				queue.removeLast();
			}
		}
	}

	private void setStatus(Status s)
	{
		if (status != s)
		{
			status = s;
			onStatusChange.accept(s);
		}
	}

	/** Only loopback addresses are allowed: this plugin never sends data off your computer. */
	static HttpUrl localUrl(String base)
	{
		HttpUrl parsed = HttpUrl.parse(base == null ? "" : base.trim());
		if (parsed == null)
		{
			return null;
		}
		String host = parsed.host();
		if (!host.equals("127.0.0.1") && !host.equals("localhost") && !host.equals("::1") && !host.equals("[::1]"))
		{
			return null;
		}
		return parsed.newBuilder().encodedPath("/api/v1/integration/events").query(null).build();
	}
}
