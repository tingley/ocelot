package com.vistatec.ocelot.quality;

import java.util.List;
import java.util.OptionalDouble;

/**
 * A document's quality score under one LQI grid configuration.
 *
 * @param gridName the grid configuration the score was computed with
 * @param wordCount the words in the source text (the sample size)
 * @param penalty the issues' total penalty points
 * @param score the score out of 100, or empty when there are no words to
 *            score; it can go below 0 when the penalty exceeds the word count
 * @param threshold the grid's pass mark, on the same scale as the score
 * @param categories penalty by error category, in grid order, for categories
 *            with issues
 * @param unscoredIssues issues that couldn't be scored: their category or
 *            severity isn't in the grid (often issues read from a file)
 */
public record QualityScore(String gridName, int wordCount, double penalty, OptionalDouble score,
		double threshold, List<Category> categories, int unscoredIssues) {

	public QualityScore {
		categories = List.copyOf(categories);
	}

	/** Penalty points from one error category. */
	public record Category(String name, int issues, double penalty) {
	}

	/** Whether there is a score and it is at or above the threshold. */
	public boolean meetsThreshold() {
		return score.isPresent() && score.getAsDouble() >= threshold;
	}
}
