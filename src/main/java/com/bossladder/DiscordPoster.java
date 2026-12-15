package com.bossladder;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.HttpUrl;
import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

/** Posts to a Discord webhook on OkHttp's threads. Only Discord webhook URLs are accepted. */
@Slf4j
final class DiscordPoster
{
	private static final MediaType PNG = MediaType.parse("image/png");

	private final OkHttpClient http;
	private final Gson gson;

	DiscordPoster(OkHttpClient http, Gson gson)
	{
		this.http = http;
		this.gson = gson;
	}

	static boolean validUrl(String url)
	{
		HttpUrl u = url == null ? null : HttpUrl.parse(url.trim());
		return u != null && "https".equals(u.scheme())
			&& (u.host().equals("discord.com") || u.host().equals("discordapp.com") || u.host().endsWith(".discord.com"))
			&& u.encodedPath().startsWith("/api/webhooks/");
	}

	void post(String url, String title, String text, int color, byte[] png)
	{
		if (!validUrl(url))
		{
			return;
		}
		JsonObject embed = new JsonObject();
		embed.addProperty("title", title);
		embed.addProperty("description", text);
		embed.addProperty("color", color);
		if (png != null)
		{
			JsonObject img = new JsonObject();
			img.addProperty("url", "attachment://shot.png");
			embed.add("image", img);
		}
		JsonArray embeds = new JsonArray();
		embeds.add(embed);
		JsonObject payload = new JsonObject();
		payload.addProperty("username", "Boss Ladder");
		payload.add("embeds", embeds);

		MultipartBody.Builder body = new MultipartBody.Builder().setType(MultipartBody.FORM)
			.addFormDataPart("payload_json", gson.toJson(payload));
		if (png != null)
		{
			body.addFormDataPart("file", "shot.png", RequestBody.create(PNG, png));
		}
		Request req = new Request.Builder().url(url.trim()).post(body.build()).build();
		http.newCall(req).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.debug("Boss Ladder: Discord post failed", e);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				if (!response.isSuccessful())
				{
					log.debug("Boss Ladder: Discord said {}", response.code());
				}
				response.close();
			}
		});
	}
}
