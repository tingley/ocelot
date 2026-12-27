package com.vistatec.ocelot.quality;

import java.text.BreakIterator;
import java.util.Locale;

/** Counts words: runs between word boundaries that contain a letter. */
public final class WordCounter {

	private WordCounter() {
	}

	public static int count(String text) {
		if (text == null || text.isEmpty()) {
			return 0;
		}
		int words = 0;
		BreakIterator iterator = BreakIterator.getWordInstance(Locale.ROOT);
		iterator.setText(text);
		int start = iterator.first();
		for (int end = iterator.next(); end != BreakIterator.DONE; start = end, end = iterator.next()) {
			if (hasLetter(text, start, end)) {
				words++;
			}
		}
		return words;
	}

	private static boolean hasLetter(String text, int start, int end) {
		for (int i = start; i < end; i = text.offsetByCodePoints(i, 1)) {
			if (Character.isLetter(text.codePointAt(i))) {
				return true;
			}
		}
		return false;
	}
}
