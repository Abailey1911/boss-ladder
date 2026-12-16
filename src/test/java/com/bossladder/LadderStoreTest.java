package com.bossladder;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import com.google.gson.Gson;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import net.runelite.client.util.Filepath;
import net.runelite.api.gameval.ItemID;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class LadderStoreTest
{
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private final Gson gson = new Gson();

	// tests may reach the real disk; the plugin only gets Filepaths from RuneLite
	private static Filepath fp(File f)
	{
		return Filepath.Unchecked.getRooted(f.toPath());
	}

	private static File file(Filepath f)
	{
		return Filepath.Unchecked.getFile(f);
	}

	@Test
	public void stateRoundTrips() throws Exception
	{
		LadderStore st = new LadderStore(gson, fp(tmp.newFolder("acct")));
		LadderStore.State s = new LadderStore.State();
		Attempt a = new Attempt();
		a.number = 3;
		a.startedAt = 1000;
		a.ladder.add("Brutus");
		a.stash.put(ItemID.COINS, 10_000_000L);
		a.prices.put(4151, 1_500_000L);
		a.ge.put(2, new long[]{385, 10, 9_000});
		a.kills.put("Brutus", 1);
		a.clues.put("hard", 1);
		Attempt.RungResult r = new Attempt.RungResult();
		r.loot = 30_000;
		r.expected = 20_000;
		a.results.add(r);
		a.flag("GAIN", "Wealth up 50k with no boss loot", 50_000, 5);
		s.current = a;
		s.nextAttempt = 4;
		st.save(gson.toJson(s));

		LadderStore.State back = st.load();
		assertEquals(4, back.nextAttempt);
		Attempt b = back.current;
		assertEquals(3, b.number);
		assertEquals(10_000_000L, (long) b.stash.get(ItemID.COINS));
		assertEquals(1_500_000L, (long) b.prices.get(4151));
		assertEquals(9_000, b.ge.get(2)[2]);
		assertEquals(1, (int) b.kills.get("Brutus"));
		assertEquals(20_000, b.results.get(0).expected);
		assertEquals(1, b.openFlags());
		assertEquals(-1, b.closingRung);
		assertTrue(b.active());
	}

	/** A state saved by the first version (no luck fields) still loads. */
	@Test
	public void olderStateLoads() throws Exception
	{
		File d = tmp.newFolder("old");
		Files.write(new File(d, "state.json").toPath(), ("{\"nextAttempt\":2,\"current\":{\"number\":1,\"startedAt\":5,\"closingRung\":-1,"
			+ "\"results\":[{\"index\":0,\"number\":\"#1\",\"title\":\"Brutus\",\"killedAt\":9,\"loot\":400,\"supplies\":10}]},"
			+ "\"history\":[{\"number\":0,\"loot\":5,\"splits\":[1,2]}]}").getBytes(StandardCharsets.UTF_8));
		LadderStore.State s = new LadderStore(gson, fp(d)).load();
		assertEquals(0, s.current.results.get(0).expected);
		assertEquals(0, s.current.luck()[1]);
		assertEquals(0, s.history.get(0).luckExpected);
		assertNotNull(s.current.flags);
	}

	@Test
	public void unreadableStateIsKeptAside() throws Exception
	{
		File d = tmp.newFolder("bad");
		Files.write(new File(d, "state.json").toPath(), "{not json".getBytes(StandardCharsets.UTF_8));
		LadderStore.State s = new LadderStore(gson, fp(d)).load();
		assertNull(s.current);
		String[] kept = d.list((dir, name) -> name.startsWith("state.json.unreadable-"));
		assertEquals(1, kept.length);
	}

	@Test
	public void logOnDiskVerifies() throws Exception
	{
		LadderStore st = new LadderStore(gson, fp(tmp.newFolder("log")));
		Attempt a = new Attempt();
		a.number = 1;
		st.appendLog(1, gson.toJson(RunLog.next(a, 1, "START", "Attempt #1 started", null, null)));
		st.appendLog(1, gson.toJson(RunLog.next(a, 2, "DROP", "Brutus: 30k", "1-drop.png", RunLog.sha256(new byte[]{1, 2}))));
		st.saveShot(1, "1-drop.png", new byte[]{1, 2});
		List<RunLog.Entry> l = st.readLog(1);
		assertEquals(2, l.size());
		assertEquals(-1, RunLog.verify(l));

		// hand-edit the file: the chain breaks on that line
		File f = new File(file(st.attemptDir(1)), "log.jsonl");
		String txt = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8).replace("Brutus: 30k", "Brutus: 3M");
		Files.write(f.toPath(), txt.getBytes(StandardCharsets.UTF_8));
		assertEquals(2, RunLog.verify(st.readLog(1)));
	}

	@Test
	public void swappedOrDeletedScreenshotsAreCaught() throws Exception
	{
		LadderStore st = new LadderStore(gson, fp(tmp.newFolder("shots")));
		Attempt a = new Attempt();
		byte[] png = {1, 2, 3};
		st.saveShot(1, "a.png", png);
		st.saveShot(1, "b.png", png);
		st.appendLog(1, gson.toJson(RunLog.next(a, 1, "SHOT", "drop", "a.png", RunLog.sha256(png))));
		st.appendLog(1, gson.toJson(RunLog.next(a, 2, "SHOT", "drop", "b.png", RunLog.sha256(png))));
		assertTrue(st.shotProblems(1, st.readLog(1)).isEmpty());
		st.saveShot(1, "a.png", new byte[]{9, 9});
		assertTrue(new File(file(st.attemptDir(1)), "b.png").delete());
		List<String> p = st.shotProblems(1, st.readLog(1));
		assertEquals(2, p.size());
		assertEquals("a.png was changed", p.get(0));
		assertEquals("b.png is missing", p.get(1));
		// the attempt knows how far its log went, so cutting the tail off shows too
		assertEquals(2, a.logSeq);
	}

	@Test
	public void resetMovesEverythingAsideAndStartsAtOne() throws Exception
	{
		File root = tmp.newFolder("root");
		LadderStore st = new LadderStore(gson, fp(root), 123L);
		LadderStore.State s = new LadderStore.State();
		s.nextAttempt = 6;
		st.save(gson.toJson(s));
		st.saveShot(5, "x.png", new byte[]{1});

		Filepath to = st.archive(42);
		assertNotNull(to);
		assertEquals("123-reset-42", to.getFileName());
		assertTrue(new File(file(to), "attempt-5/x.png").isFile());
		assertTrue(new File(file(to), "state.json").isFile());

		st.save(gson.toJson(new LadderStore.State()));
		assertEquals(1, st.load().nextAttempt);
		assertTrue(st.load().history.isEmpty());
		// nothing to move the second time round is fine too
		assertNull(new LadderStore(gson, fp(root), 999L).archive(43));
	}
}
