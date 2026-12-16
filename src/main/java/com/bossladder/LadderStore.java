package com.bossladder;

import com.google.gson.Gson;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import net.runelite.client.RuneLite;

/**
 * Everything on disk lives in .runelite/boss-ladder/&lt;account&gt;/: state.json, and one folder per
 * attempt holding log.jsonl and the screenshots. Call the write methods off the client thread.
 */
@Slf4j
final class LadderStore
{
	static final File ROOT = new File(RuneLite.RUNELITE_DIR, "boss-ladder");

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
	private final File dir;

	LadderStore(Gson gson, long accountHash)
	{
		this(gson, new File(ROOT, Long.toString(accountHash)));
	}

	LadderStore(Gson gson, File dir)
	{
		this.gson = gson;
		this.dir = dir;
	}

	File dir()
	{
		return dir;
	}

	/**
	 * Reset: moves every attempt aside to a "-reset-&lt;time&gt;" folder next to this one (kept, not deleted),
	 * so the next attempt is #1 again. Returns the folder it went to, or null if there was nothing to move.
	 */
	File archive(long now)
	{
		if (!dir.exists())
		{
			return null;
		}
		File to = new File(dir.getParentFile(), dir.getName() + "-reset-" + now);
		try
		{
			Files.move(dir.toPath(), to.toPath());
			return to;
		}
		catch (IOException e)
		{
			log.warn("Boss Ladder: couldn't move {} aside for the reset", dir, e);
			return null;
		}
	}

	File attemptDir(int number)
	{
		return new File(dir, "attempt-" + number);
	}

	State load()
	{
		File f = new File(dir, "state.json");
		if (!f.exists())
		{
			return new State();
		}
		try
		{
			State s = gson.fromJson(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8), State.class);
			return s != null ? s : new State();
		}
		catch (Exception e)
		{
			// Keep the unreadable file instead of saving an empty state over it.
			File bad = new File(dir, "state.json.unreadable-" + System.currentTimeMillis());
			log.warn("Boss Ladder: couldn't read {}, kept it as {}", f, bad.getName(), e);
			if (!f.renameTo(bad))
			{
				log.warn("Boss Ladder: couldn't move {} aside", f);
			}
			return new State();
		}
	}

	void save(String json)
	{
		try
		{
			dir.mkdirs();
			File tmp = new File(dir, "state.json.tmp");
			Files.write(tmp.toPath(), json.getBytes(StandardCharsets.UTF_8));
			Files.move(tmp.toPath(), new File(dir, "state.json").toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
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
			File d = attemptDir(attempt);
			d.mkdirs();
			Files.write(new File(d, "log.jsonl").toPath(), (line + "\n").getBytes(StandardCharsets.UTF_8),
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
			File d = attemptDir(attempt);
			d.mkdirs();
			Files.write(new File(d, name).toPath(), png);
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
			File f = new File(attemptDir(attempt), e.shot);
			try
			{
				if (!f.isFile())
				{
					out.add(e.shot + " is missing");
				}
				else if (!RunLog.sha256(Files.readAllBytes(f.toPath())).equals(e.shotSha))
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
		File f = new File(attemptDir(attempt), "log.jsonl");
		if (!f.exists())
		{
			return out;
		}
		try
		{
			for (String line : Files.readAllLines(f.toPath(), StandardCharsets.UTF_8))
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
