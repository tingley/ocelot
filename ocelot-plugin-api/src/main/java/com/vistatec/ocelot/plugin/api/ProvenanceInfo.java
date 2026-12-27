package com.vistatec.ocelot.plugin.api;

/**
 * An ITS 2.0 Provenance record. Fields that weren't set are null.
 */
public record ProvenanceInfo(String person, String organization, String tool,
		String revisionPerson, String revisionOrganization, String revisionTool,
		String provenanceReference) {
}
