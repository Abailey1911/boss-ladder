package com.bossladder;

import com.google.gson.Gson;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.util.Filepath;

/**
 * Everything on disk lives in the plugin's data directory, under &lt;account&gt;/: state.json, and one folder
 * per attempt holding log.jsonl and the screenshots. All access goes through Filepath. Call the methods
 * off the client thread.
 */
@Slf4j
final class LadderStore
{
	static final class State
	{
		int nextAttempt = 1;
		Attempt current;
		List<Summary> history = new ArrayList<>();
	}

	static final class Summary
	{
		int number;
		long startedAt;
		long endedAt;
		String endReason;
		int bossesDone;
		int bossCount;
		String lastBoss;
		long loot;
		long total;
		int flags;
		/** Luck meter totals: loot and expected loot over bosses that have a drop table. */
		long luckLoot;
		long luckExpected;
		/** Time from the start to each rung's last kill, in ladder order. */
		List<Long> splits = new ArrayList<>();
	}

	private final Gson gson;
	private final Filepath dir;

	/** root is the plugin's data directory (Plugin.getPluginDirectory()). */
	LadderStore(Gson gson, Filepath root, long accountHash)
	{
		this(gson, root.joinSegment(Long.toString(accountHash)));
	}

	LadderStore(Gson gson, Filepath dir)
	{
		this.gson = gson;
		this.dir = dir;
	}

	Filepath dir()
	{
		return dir;
	}

	/**
	 * Reset: moves every attempt aside to a "-reset-&lt;time&gt;" folder next to this one (kept, not deleted),
	 * so the next attempt is #1 again. Returns the folder it went to, or null if there was nothing to move.
	 */
	Filepath archive(long now)
	{
		if (!dir.exists())
		{
			return null;
		}
		Filepath to = dir.getParent().joinSegment(dir.getFileName() + "-reset-" + now);
		try
		{
			dir.moveTo(to);
			return to;
		}
		catch (IOException e)
		{
			log.warn("Boss Ladder: couldn't move {} aside for the reset", dir, e);
			return null;
		}
	}

	Filepath attemptDir(int number)
	{
		return dir.joinSegment("attempt-" + number);
	}

	static byte[] read(Filepath f) throws IOException
	{
		try (InputStream in = f.openInputStream())
		{
			java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
			byte[] buf = new byte[8192];
			for (int n; (n = in.read(buf)) > 0; )
			{
				out.write(buf, 0, n);
			}
			return out.toByteArray();
		}
	}

	State load()
	{
		Filepath f = dir.joinSegment("state.json");
		if (!f.exists())
		{
			return new State();
		}
		try
		{
			State s = gson.fromJson(new String(read(f), StandardCharsets.UTF_8), State.class);
			return s != null ? s : new State();
		}
		catch (Exception e)
		{
			// Keep the unreadable file instead of saving an empty state over it.
			Filepath bad = dir.joinSegment("state.json.unreadable-" + System.currentTimeMillis());
			log.warn("Boss Ladder: couldn't read {}, kept it as {}", f, bad.getFileName(), e);
			try
			{
				f.moveTo(bad);
			}
			catch (IOException ex)
			{
				log.warn("Boss Ladder: couldn't move {} aside", f, ex);
			}
			return new State();
		}
	}

	void save(String json)
	{
		try
		{
			dir.createDirectories();
			Filepath tmp = dir.joinSegment("state.json.tmp");
			tmp.write(json.getBytes(StandardCharsets.UTF_8));
			tmp.moveTo(dir.joinSegment("state.json"), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
		}
		catch (IOException e)
		{
			log.warn("Boss Ladder: couldn't save state", e);
		}
	}

	void appendLog(int attempt, String line)
	{
		try
		{
			Filepath d = attemptDir(attempt);
			d.createDirectories();
			d.joinSegment("log.jsonl").write((line + "\n").getBytes(StandardCharsets.UTF_8),
				StandardOpenOption.CREATE, StandardOpenOption.APPEND);
		}
		catch (IOException e)
		{
			log.warn("Boss Ladder: couldn't write the log", e);
		}
	}

	void saveShot(int attempt, String name, byte[] png)
	{
		try
		{
			Filepath d = attemptDir(attempt);
			d.createDirectories();
			d.joinSegment(name).write(png);
		}
		catch (IOException e)
		{
			log.warn("Boss Ladder: couldn't save a screenshot", e);
		}
	}

	/** Screenshots the log names that are gone or whose bytes no longer match the hash logged with them. */
	List<String> shotProblems(int attempt, List<RunLog.Entry> entries)
	{
		List<String> out = new ArrayList<>();
		for (RunLog.Entry e : entries)
		{
			if (e.shot == null)
			{
				continue;
			}
			Filepath f = attemptDir(attempt).joinSegment(e.shot);
			try
			{
				if (!f.isFile())
				{
					out.add(e.shot + " is missing");
				}
				else if (!RunLog.sha256(read(f)).equals(e.shotSha))
				{
					out.add(e.shot + " was changed");
				}
			}
			catch (IOException ex)
			{
				out.add(e.shot + " can't be read");
			}
		}
		return out;
	}

	List<RunLog.Entry> readLog(int attempt)
	{
		List<RunLog.Entry> out = new ArrayList<>();
		Filepath f = attemptDir(attempt).joinSegment("log.jsonl");
		if (!f.exists())
		{
			return out;
		}
		try (BufferedReader r = f.openBufferedReader())
		{
			for (String line; (line = r.readLine()) != null; )
			{
				if (!line.isEmpty())
				{
					out.add(gson.fromJson(line, RunLog.Entry.class));
				}
			}
		}
		catch (Exception e)
		{
			log.warn("Boss Ladder: couldn't read the log", e);
		}
		return out;
	}
}
