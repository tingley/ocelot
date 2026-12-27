package com.vistatec.ocelot.plugin.api;

/**
 * The user, as configured in Ocelot's provenance settings. Fields the user
 * hasn't set are null.
 *
 * @param person name of the person
 * @param organization the person's organization
 * @param languageCode the user's working language, BCP 47
 */
public record UserInfo(String person, String organization, String languageCode) {
}
