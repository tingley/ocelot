package com.vistatec.ocelot.plugins.azure;

/**
 * Azure Storage connection settings, stored with the plugin's settings. (Not
 * a Jackson-annotated type: annotations from the plugin's classes aren't seen
 * by Ocelot's Jackson.)
 */
public record AzureSettings(String sas, String blobEndpoint, String queueEndpoint) {

	/** Whether every value is filled in. */
	public boolean configured() {
		return notBlank(sas) && notBlank(blobEndpoint) && notBlank(queueEndpoint);
	}

	public boolean empty() {
		return sas == null && blobEndpoint == null && queueEndpoint == null;
	}

	private static boolean notBlank(String s) {
		return s != null && !s.isBlank();
	}
}
