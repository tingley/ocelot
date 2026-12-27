package com.vistatec.ocelot.plugin.api;

import javax.swing.JComponent;

/**
 * A plugin's page in Ocelot's settings dialog. Ocelot provides the dialog,
 * the OK / Cancel buttons and the page title; the plugin provides the fields.
 * <p>
 * Ocelot creates a new page with {@link OcelotExtension#createSettingsPage()}
 * each time the dialog opens, so the page should show the current values from
 * {@link PluginContext#settings()} when it is created. All methods run on the
 * event thread.
 */
public interface SettingsPage {

	/** The page's contents. Called once per page. */
	JComponent component();

	/**
	 * The user pressed OK: check the input and save it to
	 * {@link PluginContext#settings()}. Throw a {@link PluginException} to keep the
	 * dialog open and show its message, e.g. for a missing required field.
	 */
	void apply() throws PluginException;

	/** The user cancelled. Unsaved input is discarded. */
	default void cancel() {
	}
}
