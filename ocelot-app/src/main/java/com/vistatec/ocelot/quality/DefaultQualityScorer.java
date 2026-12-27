package com.vistatec.ocelot.quality;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalDouble;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIErrorCategory;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQISeverity;

/**
 * A penalty-per-word scorer in the style of MQM:
 * <ul>
 * <li>An issue's penalty is its severity's score in the grid times its error
 * category's weight. If every weight is 0, as in the default grid, the
 * categories count equally (weight 1).</li>
 * <li>The score is {@code 100 * (1 - penalty / wordCount)}: 100 with no
 * issues, and lower as penalty points per word rise.</li>
 * <li>The document meets the grid's threshold when the score is at or above
 * it.</li>
 * </ul>
 * An issue is matched to the grid by its type (the category name) and its
 * severity name, ignoring case. Disabled issues don't count. Issues that don't
 * match the grid aren't scored, but are counted.
 */
public class DefaultQualityScorer implements QualityScorer {

	@Override
	public QualityScore score(LQIGridConfiguration grid, int wordCount, Collection<LanguageQualityIssue> issues) {
		List<LQIErrorCategory> gridCategories = grid.getErrorCategories() != null ? grid.getErrorCategories()
				: List.of();
		boolean unweighted = gridCategories.stream().allMatch(c -> c.getWeight() == 0);
		Map<String, LQIErrorCategory> categoriesByName = new LinkedHashMap<>();
		for (LQIErrorCategory c : gridCategories) {
			categoriesByName.putIfAbsent(key(c.getName()), c);
		}
		Map<String, Double> severityScores = new LinkedHashMap<>();
		if (grid.getSeverities() != null) {
			for (LQISeverity s : grid.getSeverities()) {
				severityScores.putIfAbsent(key(s.getName()), s.getScore());
			}
		}

		Map<LQIErrorCategory, double[]> totals = new LinkedHashMap<>(); // {issues, penalty}
		double penalty = 0;
		int unscored = 0;
		for (LanguageQualityIssue issue : issues) {
			if (!issue.isEnabled()) {
				continue;
			}
			LQIErrorCategory category = categoriesByName.get(key(issue.getType()));
			Double severity = severityScores.get(key(issue.getSeverityName()));
			if (category == null || severity == null) {
				unscored++;
				continue;
			}
			double p = severity * (unweighted ? 1 : category.getWeight());
			penalty += p;
			double[] t = totals.computeIfAbsent(category, c -> new double[2]);
			t[0]++;
			t[1] += p;
		}

		List<QualityScore.Category> breakdown = new ArrayList<>();
		for (LQIErrorCategory c : gridCategories) {
			double[] t = totals.get(c);
			if (t != null) {
				breakdown.add(new QualityScore.Category(c.getName(), (int) t[0], t[1]));
			}
		}
		OptionalDouble score = wordCount > 0 ? OptionalDouble.of(100 * (1 - penalty / wordCount))
				: OptionalDouble.empty();
		double threshold = grid.getThreshold() != null ? grid.getThreshold() : 0;
		return new QualityScore(grid.getName(), wordCount, penalty, score, threshold, breakdown, unscored);
	}

	private static String key(String name) {
		return name == null ? null : name.trim().toLowerCase(Locale.ROOT);
	}
}
