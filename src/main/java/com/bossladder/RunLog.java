package com.bossladder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;

/**
 * The attempt's log. Every line carries the hash of the line before it, so changing or deleting an old
 * line breaks every hash after it. Screenshots get their own line with the image's hash.
 */
final class RunLog
{
	static final class Entry
	{
		int seq;
		long t;
		String type;
		String text;
		String shot;
		String shotSha;
		String prev;
		String hash;
	}

	private RunLog()
	{
	}

	/** Makes the next entry and moves the attempt's chain on. */
	static Entry next(Attempt a, long now, String type, String text, String shot, String shotSha)
	{
		Entry e = new Entry();
		e.seq = ++a.logSeq;
		e.t = now;
		e.type = type;
		e.text = text;
		e.shot = shot;
		e.shotSha = shotSha;
		e.prev = a.logHash;
		e.hash = hash(e);
		a.logHash = e.hash;
		return e;
	}

	static String hash(Entry e)
	{
		return sha256((e.prev == null ? "" : e.prev) + "|" + e.seq + "|" + e.t + "|" + e.type + "|"
			+ (e.text == null ? "" : e.text) + "|" + (e.shot == null ? "" : e.shot) + "|" + (e.shotSha == null ? "" : e.shotSha));
	}

	/** -1 if the whole chain checks out, else the seq of the first line that doesn't. */
	static int verify(List<Entry> entries)
	{
		String prev = "";
		int seq = 0;
		for (Entry e : entries)
		{
			if (e.seq != seq + 1 || !prev.equals(e.prev == null ? "" : e.prev) || !hash(e).equals(e.hash))
			{
				return e.seq;
			}
			prev = e.hash;
			seq = e.seq;
		}
		return -1;
	}

	static String sha256(String s)
	{
		return sha256(s.getBytes(StandardCharsets.UTF_8));
	}

	static String sha256(byte[] b)
	{
		try
		{
			byte[] d = MessageDigest.getInstance("SHA-256").digest(b);
			StringBuilder sb = new StringBuilder();
			for (byte x : d)
			{
				sb.append(String.format("%02x", x));
			}
			return sb.toString();
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException(e);
		}
	}
}
