package com.vistatec.ocelot.plugin.api;

/**
 * A failure the user should see. Ocelot shows {@link #getMessage()} in a dialog.
 * Replaces {@code OcelotApp.ErrorAlertException}, {@code ReportException} and the
 * plugin-specific exceptions in {@code plugins.exception}.
 */
public class PluginException extends Exception {
	private static final long serialVersionUID = 1L;

	public enum Severity {
		/** Something the user can fix (wrong ID, missing setting). */
		WARNING,
		/** The operation failed. */
		ERROR
	}

	private final Severity severity;

	public PluginException(String userMessage) {
		this(Severity.ERROR, userMessage, null);
	}

	public PluginException(Severity severity, String userMessage, Throwable cause) {
		super(userMessage, cause);
		this.severity = severity;
	}

	public Severity getSeverity() {
		return severity;
	}
}
