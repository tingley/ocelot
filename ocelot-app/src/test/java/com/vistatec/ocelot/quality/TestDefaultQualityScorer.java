package com.vistatec.ocelot.quality;

import static com.vistatec.ocelot.quality.Grids.grid;
import static com.vistatec.ocelot.quality.Grids.issue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.List;

import org.junit.Test;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;

public class TestDefaultQualityScorer {

	private final DefaultQualityScorer scorer = new DefaultQualityScorer();

	@Test
	public void noIssuesScores100() {
		QualityScore s = scorer.score(grid(0, "terminology", 0), 200, List.of());
		assertEquals(100, s.score().getAsDouble(), 0);
		assertEquals(0, s.penalty(), 0);
		assertTrue(s.meetsThreshold());
	}

	/** In the default grid every weight is 0: categories then count equally. */
	@Test
	public void allZeroWeightsMeanUnweighted() {
		QualityScore s = scorer.score(grid(0, "terminology", 0, "style", 0), 100,
				List.of(issue("terminology", "Major"), issue("style", "Minor"), issue("style", "Critical")));
		assertEquals(7, s.penalty(), 0);
		assertEquals(93, s.score().getAsDouble(), 1e-9);
		assertEquals(List.of(new QualityScore.Category("terminology", 1, 2), new QualityScore.Category("style", 2, 5)),
				s.categories());
	}

	@Test
	public void weightsMultiplySeverityScores() {
		QualityScore s = scorer.score(grid(95, "terminology", 3, "style", 0.5), 100,
				List.of(issue("terminology", "Major"), issue("style", "Critical")));
		// 2 * 3 + 4 * 0.5; a zero weight here would mean that category doesn't count.
		assertEquals(8, s.penalty(), 1e-9);
		assertEquals(92, s.score().getAsDouble(), 1e-9);
		assertFalse(s.meetsThreshold());
		assertEquals(95, s.threshold(), 0);
	}

	@Test
	public void unmatchedAndDisabledIssues() {
		LanguageQualityIssue disabled = issue("terminology", "Critical");
		disabled.setEnabled(false);
		LanguageQualityIssue noSeverityName = issue("terminology", null);
		noSeverityName.setSeverity(80); // ITS severity, as read from a file
		QualityScore s = scorer.score(grid(0, "terminology", 0), 50, List.of(disabled, noSeverityName,
				issue("omission", "Minor"), issue(" Terminology ", "MAJOR")));
		assertEquals(2, s.penalty(), 0); // only the last, matched ignoring case and spaces
		assertEquals(2, s.unscoredIssues());
		assertEquals(96, s.score().getAsDouble(), 1e-9);
	}

	@Test
	public void scoreCanGoNegativeAndNeedsWords() {
		List<LanguageQualityIssue> many = List.of(issue("style", "Critical"), issue("style", "Critical"));
		assertEquals(-60, scorer.score(grid(0, "style", 0), 5, many).score().getAsDouble(), 1e-9);
		QualityScore empty = scorer.score(grid(0, "style", 0), 0, many);
		assertTrue(empty.score().isEmpty());
		assertFalse(empty.meetsThreshold());
	}

	@Test
	public void missingThresholdIsZero() {
		com.vistatec.ocelot.lqi.model.LQIGridConfiguration g = grid(0, "style", 0);
		g.setThreshold(null);
		assertEquals(0, scorer.score(g, 10, List.of()).threshold(), 0);
	}
}
