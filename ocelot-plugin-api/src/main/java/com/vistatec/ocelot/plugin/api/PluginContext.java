package com.vistatec.ocelot.plugin.api;

import java.awt.Window;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

/**
 * What Ocelot provides to a plugin. Replaces the {@code OcelotApp},
 * {@code OcelotJsonConfigService} and {@code JFrame} arguments of the old
 * interfaces.
 */
public interface PluginContext {

	/** The open document, if there is one. */
	Optional<DocumentAccess> document();

	/** This plugin's own settings, stored in Ocelot's configuration. */
	PluginSettings settings();

	/** The user's identity, as configured in Ocelot (used for provenance). */
	UserInfo user();

	/**
	 * The active LQI grid configuration, if one could be read. See
	 * {@link QualityGridListener} for changes.
	 */
	Optional<QualityGrid> qualityGrid();

	/** A directory this plugin may write to (caches, downloaded resources). */
	Path dataDirectory();

	/** Parent window for dialogs. */
	Window mainWindow();

	/**
	 * Runs slow work off the event thread, with a progress indicator labeled
	 * {@code description}. If the task fails with a {@link PluginException},
	 * Ocelot shows its message to the user; any other failure is logged and
	 * reported as an error. The future completes on a background thread.
	 */
	<T> CompletableFuture<T> runInBackground(String description, Callable<T> task);
}
