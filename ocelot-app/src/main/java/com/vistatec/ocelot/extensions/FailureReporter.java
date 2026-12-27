package com.vistatec.ocelot.extensions;

import java.awt.Window;
import java.util.Collections;
import java.util.Set;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.function.Supplier;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.MapMaker;
import com.vistatec.ocelot.plugin.api.PluginException;

/**
 * Logs plugin failures and tells the user about them. Each exception is shown
 * once, even if it reaches the host along two paths (a failed background task
 * that is also the result of a Save To).
 */
class FailureReporter {
	private static final Logger LOG = LoggerFactory.getLogger(FailureReporter.class);

	private final Supplier<Window> owner;
	private final Set<Throwable> reported = Collections.newSetFromMap(new MapMaker().weakKeys().makeMap());

	FailureReporter(Supplier<Window> owner) {
		this.owner = owner;
	}

	static Throwable unwrap(Throwable t) {
		while ((t instanceof CompletionException || t instanceof ExecutionException) && t.getCause() != null) {
			t = t.getCause();
		}
		return t;
	}

	/** Logs the failure and shows it to the user, on the event thread. */
	void report(String pluginName, Throwable failure) {
		Throwable t = unwrap(failure);
		if (!reported.add(t)) {
			return;
		}
		String message;
		int type;
		if (t instanceof PluginException) {
			PluginException pe = (PluginException) t;
			message = pe.getMessage();
			if (pe.getSeverity() == PluginException.Severity.WARNING) {
				type = JOptionPane.WARNING_MESSAGE;
				LOG.info("{}: {}", pluginName, message, pe.getCause());
			} else {
				type = JOptionPane.ERROR_MESSAGE;
				LOG.warn("{}: {}", pluginName, message, pe.getCause());
			}
		} else {
			type = JOptionPane.ERROR_MESSAGE;
			message = "The " + pluginName + " plugin failed: " + t
					+ "\nDetails are in ocelot.log.";
			LOG.error("Plugin " + pluginName + " failed", t);
		}
		if (owner == null) {
			return;
		}
		SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(owner.get(), message, pluginName, type));
	}

	/** Logs a failure without bothering the user (e.g. from a listener). */
	void log(String pluginName, String what, Throwable t) {
		LOG.error("Plugin " + pluginName + " failed in " + what, unwrap(t));
	}
}
