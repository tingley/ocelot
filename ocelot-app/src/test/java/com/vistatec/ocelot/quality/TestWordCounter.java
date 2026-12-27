package com.vistatec.ocelot.quality;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TestWordCounter {

	@Test
	public void countsRunsWithLetters() {
		assertEquals(0, WordCounter.count(null));
		assertEquals(0, WordCounter.count(""));
		assertEquals(0, WordCounter.count(" 12 - 3.5 !"));
		// Numbers alone (no letters) are not words, as in the old Quality plugin support.
		assertEquals(3, WordCounter.count("Pc element Important #1."));
		assertEquals(3, WordCounter.count("l'élément d'or est"));
		assertEquals(2, WordCounter.count("naïve café"));
	}
}
