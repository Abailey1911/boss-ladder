package com.bossladder;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import org.junit.Test;

/**
 * RuneLite reads settings through a generated proxy of the config interface. A setting whose type the proxy
 * can't see (a package-private enum) throws IllegalAccessError on the client thread and kills the game,
 * which is what happened with the first "Box size" setting. Calling every setting through a proxy catches it.
 */
public class BossLadderConfigTest
{
	@Test
	public void everySettingWorksThroughAProxy() throws Throwable
	{
		BossLadderConfig cfg = (BossLadderConfig) Proxy.newProxyInstance(BossLadderConfig.class.getClassLoader(),
			new Class<?>[]{BossLadderConfig.class}, (proxy, m, args) -> sample(m.getReturnType()));
		for (Method m : BossLadderConfig.class.getMethods())
		{
			if (m.getParameterCount() == 0)
			{
				m.invoke(cfg);
			}
		}
		cfg.overlaySize();
		cfg.webhookUrl();
	}

	/** A real value of the type, like RuneLite returns: a null would skip the access check that failed in game. */
	private static Object sample(Class<?> t)
	{
		if (t == boolean.class)
		{
			return false;
		}
		if (t == int.class)
		{
			return 0;
		}
		if (t == String.class)
		{
			return "";
		}
		if (t.isEnum())
		{
			return t.getEnumConstants()[0];
		}
		return null;
	}
}
