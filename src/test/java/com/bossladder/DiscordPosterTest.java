package com.bossladder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okio.Buffer;
import org.junit.Test;

public class DiscordPosterTest
{
	private static final String HOOK = "https://discord.com/api/webhooks/123456789/abcDEF_token";
	private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3};

	@Test
	public void onlyDiscordWebhooks()
	{
		assertTrue(DiscordPoster.validUrl(HOOK));
		assertTrue(DiscordPoster.validUrl("  https://discordapp.com/api/webhooks/1/x  "));
		assertTrue(DiscordPoster.validUrl("https://ptb.discord.com/api/webhooks/1/x"));
		assertFalse(DiscordPoster.validUrl("http://discord.com/api/webhooks/1/x"));
		assertFalse(DiscordPoster.validUrl("https://discord.com.evil.example/api/webhooks/1/x"));
		assertFalse(DiscordPoster.validUrl("https://evil.example/api/webhooks/1/x"));
		assertFalse(DiscordPoster.validUrl("https://discord.com/channels/1/2"));
		assertFalse(DiscordPoster.validUrl(""));
		assertFalse(DiscordPoster.validUrl(null));
		assertFalse(DiscordPoster.validUrl("javascript:alert(1)"));
		assertNull(DiscordPoster.request(new Gson(), "https://example.com/x", "t", "d", 1, null));
	}

	@Test
	public void embedWithScreenshot() throws Exception
	{
		Request r = DiscordPoster.request(new Gson(), HOOK, "Boss #1 Brutus", "Loot 30k", 0x2ECC71, PNG);
		assertNotNull(r);
		assertEquals("POST", r.method());
		String body = body(r);
		assertTrue(r.body().contentType().toString().startsWith("multipart/form-data"));
		assertTrue(body.contains("name=\"payload_json\""));
		assertTrue(body.contains("name=\"file\"; filename=\"shot.png\""));
		assertTrue(body.contains("Content-Type: image/png"));
		JsonObject embed = payload(body).getAsJsonArray("embeds").get(0).getAsJsonObject();
		assertEquals("Boss #1 Brutus", embed.get("title").getAsString());
		assertEquals("Loot 30k", embed.get("description").getAsString());
		assertEquals(0x2ECC71, embed.get("color").getAsInt());
		assertEquals("attachment://shot.png", embed.getAsJsonObject("image").get("url").getAsString());
		assertEquals("Boss Ladder", payload(body).get("username").getAsString());
	}

	@Test
	public void textOnlyAndCappedToDiscordLimits() throws Exception
	{
		StringBuilder longText = new StringBuilder();
		for (int i = 0; i < 5000; i++)
		{
			longText.append('x');
		}
		Request r = DiscordPoster.request(new Gson(), HOOK, longText.toString(), longText.toString(), 1, null);
		String body = body(r);
		assertFalse(body.contains("shot.png\""));
		JsonObject embed = payload(body).getAsJsonArray("embeds").get(0).getAsJsonObject();
		assertEquals(256, embed.get("title").getAsString().length());
		assertEquals(4096, embed.get("description").getAsString().length());
		assertFalse(embed.has("image"));
	}

	/** The real OkHttp client sends it, and a server reads back the same multipart form. */
	@Test
	public void sendsOverHttp() throws Exception
	{
		AtomicReference<String> got = new AtomicReference<>(), type = new AtomicReference<>();
		HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/api/webhooks/", ex ->
		{
			type.set(ex.getRequestHeaders().getFirst("Content-Type"));
			got.set(read(ex.getRequestBody()));
			ex.sendResponseHeaders(204, -1);
			ex.close();
		});
		server.start();
		try
		{
			Request r = DiscordPoster.request(new Gson(), HOOK, "Attempt #3 over", "PvM death at Vorkath\n12/63 bosses", 0x7F8C8D, PNG);
			Request local = r.newBuilder().url("http://127.0.0.1:" + server.getAddress().getPort() + "/api/webhooks/1/x").build();
			try (Response resp = new OkHttpClient().newCall(local).execute())
			{
				assertEquals(204, resp.code());
			}
			assertTrue(type.get().startsWith("multipart/form-data; boundary="));
			assertTrue(got.get().contains("PvM death at Vorkath\\n12/63 bosses"));
			assertTrue(got.get().contains("filename=\"shot.png\""));
		}
		finally
		{
			server.stop(0);
		}
	}

	private static String body(Request r) throws Exception
	{
		Buffer b = new Buffer();
		r.body().writeTo(b);
		return b.readString(StandardCharsets.UTF_8);
	}

	private static JsonObject payload(String body)
	{
		int i = body.indexOf("name=\"payload_json\"");
		int start = body.indexOf('{', i);
		int end = body.indexOf("\r\n--", start);
		return new JsonParser().parse(body.substring(start, end)).getAsJsonObject();
	}

	private static String read(InputStream in) throws java.io.IOException
	{
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buf = new byte[4096];
		int n;
		while ((n = in.read(buf)) > 0)
		{
			out.write(buf, 0, n);
		}
		return new String(out.toByteArray(), StandardCharsets.UTF_8);
	}
}
