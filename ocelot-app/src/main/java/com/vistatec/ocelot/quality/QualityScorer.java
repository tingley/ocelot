package com.vistatec.ocelot.quality;

import java.util.Collection;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;

/**
 * Computes a quality score from a document's issues. Ocelot has one built in
 * ({@link DefaultQualityScorer}); this is the seam for others, such as a
 * scorer supplied by a plugin.
 */
public interface QualityScorer {

	/**
	 * @param grid the active LQI grid configuration
	 * @param wordCount the words in the source text
	 * @param issues the document's issues, disabled ones included
	 */
	QualityScore score(LQIGridConfiguration grid, int wordCount, Collection<LanguageQualityIssue> issues);
}
