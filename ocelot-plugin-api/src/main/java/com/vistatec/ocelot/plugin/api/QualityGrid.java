package com.vistatec.ocelot.plugin.api;

import java.util.List;
import java.util.Optional;

/**
 * The active LQI grid configuration: the error categories and severities a
 * reviewer files issues with, and the numbers a quality score is computed
 * from. Issues name their category in {@link IssueInfo#type()} and their
 * severity in {@link IssueInfo#severityName()}.
 *
 * @param name the configuration's name
 * @param supplier the supplier (vendor) it is for, if one is given
 * @param threshold the pass mark it sets for a quality score
 * @param categories error categories, in grid order
 * @param severities severities, in grid order
 */
public record QualityGrid(String name, Optional<String> supplier, double threshold,
		List<Category> categories, List<Severity> severities) {

	public QualityGrid {
		categories = List.copyOf(categories);
		severities = List.copyOf(severities);
	}

	/** An error category, such as "terminology", and its weight. */
	public record Category(String name, double weight) {
	}

	/** A severity, such as "Major", and its score. */
	public record Severity(String name, double score) {
	}
}
