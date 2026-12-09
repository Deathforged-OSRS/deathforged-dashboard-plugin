package com.deathforged;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import com.google.gson.Gson;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.util.concurrent.atomic.AtomicInteger;
import okhttp3.OkHttpClient;
import org.junit.Test;

public class EventSenderTest
{
	@Test
	public void onlyLoopbackAddressesAreAccepted()
	{
		assertNull(EventSender.localUrl("http://example.com:4310"));
		assertNull(EventSender.localUrl("http://192.168.1.10:4310"));
		assertNull(EventSender.localUrl("http://127.0.0.1.evil.com:4310"));
		assertNull(EventSender.localUrl("not a url"));
		assertEquals("http://127.0.0.1:4310/api/v1/integration/events", EventSender.localUrl("http://127.0.0.1:4310/x?y=1").toString());
	}

	/** A redirect from the dashboard address must never carry events (or the token) somewhere else. */
	@Test
	public void redirectsAreNotFollowed() throws Exception
	{
		AtomicInteger elsewhere = new AtomicInteger();
		HttpServer other = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		other.createContext("/", ex ->
		{
			elsewhere.incrementAndGet();
			ex.sendResponseHeaders(200, -1);
			ex.close();
		});
		other.start();
		HttpServer redirector = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		redirector.createContext("/", ex ->
		{
			ex.getResponseHeaders().add("Location", "http://127.0.0.1:" + other.getAddress().getPort() + "/steal");
			ex.sendResponseHeaders(307, -1);
			ex.close();
		});
		redirector.start();
		try
		{
			String url = "http://127.0.0.1:" + redirector.getAddress().getPort();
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
					return "test-token";
				}
			};
			EventSender.Status[] last = {EventSender.Status.UNKNOWN};
			EventSender sender = new EventSender(new OkHttpClient(), new Gson(), config, s -> last[0] = s);
			sender.send("Tester", "death", null);
			sender.flush();
			for (int i = 0; i < 25 && last[0] == EventSender.Status.UNKNOWN; i++)
			{
				Thread.sleep(100);
			}
			assertEquals(EventSender.Status.UNREACHABLE, last[0]);
			assertEquals(0, elsewhere.get());
			assertEquals(1, sender.queued());
		}
		finally
		{
			redirector.stop(0);
			other.stop(0);
		}
	}
}
