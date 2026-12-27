package com.vistatec.ocelot.quality;

import java.util.ArrayList;
import java.util.List;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIErrorCategory;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQISeverity;

/** Grids and issues for the quality tests. */
final class Grids {

	private Grids() {
	}

	/**
	 * A grid with Minor 1 / Major 2 / Critical 4 severities (as in Ocelot's
	 * default) and the given categories, as name, weight pairs.
	 */
	static LQIGridConfiguration grid(double threshold, Object... categoriesAndWeights) {
		LQIGridConfiguration grid = new LQIGridConfiguration();
		grid.setName("Test grid");
		grid.setThreshold(threshold);
		List<LQIErrorCategory> categories = new ArrayList<>();
		for (int i = 0; i < categoriesAndWeights.length; i += 2) {
			LQIErrorCategory c = new LQIErrorCategory((String) categoriesAndWeights[i]);
			c.setWeight(((Number) categoriesAndWeights[i + 1]).doubleValue());
			categories.add(c);
		}
		grid.setErrorCategories(categories);
		grid.setSeverities(new ArrayList<>(List.of(new LQISeverity("Minor", 1), new LQISeverity("Major", 2),
				new LQISeverity("Critical", 4))));
		return grid;
	}

	static LanguageQualityIssue issue(String type, String severityName) {
		LanguageQualityIssue lqi = new LanguageQualityIssue();
		lqi.setType(type);
		lqi.setSeverityName(severityName);
		return lqi;
	}
}
