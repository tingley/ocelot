package com.vistatec.ocelot.plugin.api;

import java.net.URI;
import java.util.Optional;

/**
 * An ITS 2.0 Localization Quality Issue.
 *
 * @param id stable id for the issue within the document. Null for an issue a
 *            plugin is creating; Ocelot assigns one.
 * @param type ITS issue type, e.g. "terminology", "mistranslation"
 * @param comment free-text description
 * @param severity 0 to 100
 * @param severityName name of the severity level in the active LQI grid, if
 *            any, e.g. "major"
 * @param profileReference ITS locQualityIssueProfileRef
 * @param enabled false if the issue has been switched off (ITS
 *            locQualityIssueEnabled)
 */
public record IssueInfo(String id, String type, String comment, double severity,
		Optional<String> severityName, Optional<URI> profileReference, boolean enabled) {
}
