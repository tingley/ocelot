package com.vistatec.ocelot.plugins.lingotek;

/**
 * Lingotek connection settings, stored with the plugin's settings. (Not a
 * Jackson-annotated type: annotations from the plugin's classes aren't seen
 * by Ocelot's Jackson.)
 */
public record LingotekSettings(String cmsRoute, String apiKey) {

	/** Whether both values are filled in. */
	public boolean configured() {
		return notBlank(cmsRoute) && notBlank(apiKey);
	}

	private static boolean notBlank(String s) {
		return s != null && !s.isBlank();
	}
}
