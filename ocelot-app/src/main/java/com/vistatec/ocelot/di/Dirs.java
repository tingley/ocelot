package com.vistatec.ocelot.di;

/**
 * Names of the configuration folders {@link OcelotModule} binds, for
 * {@code @Named File} injection.
 */
public final class Dirs {
    /** The top configuration folder, {@code ~/.ocelot/config}, holding the profiles. */
    public static final String CONFIG = "configDir";
    /** The active profile's plugins folder. */
    public static final String PLUGINS = "pluginsDir";
    /** Where plugins keep their settings and data, one folder per plugin. */
    public static final String PLUGIN_DATA = "pluginDataDir";
    /** The active profile's translation memory folder. */
    public static final String TM = "tmDir";

    private Dirs() {
    }
}
