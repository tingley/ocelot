package com.vistatec.ocelot.plugin.api;

import java.time.Duration;

import javax.swing.JComponent;

/**
 * Tracks time spent on the document. Ocelot writes {@link #elapsed()} into the
 * file on save. Replaces {@code TimerPlugin}. Start, stop and reset are no
 * longer called by Ocelot: also implement {@link DocumentListener} to react to
 * open and save.
 */
public interface WorkTimer extends OcelotExtension {

	/** The user did something (typed, navigated); for idle detection. */
	void userActivity();

	/** Time spent on the open document so far. */
	Duration elapsed();

	/** Shown in the main window's status area. */
	JComponent widget();
}
