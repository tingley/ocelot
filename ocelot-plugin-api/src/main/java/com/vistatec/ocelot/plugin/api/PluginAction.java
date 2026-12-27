package com.vistatec.ocelot.plugin.api;

import java.util.function.BooleanSupplier;

/**
 * A command a plugin offers. Ocelot creates the menu item, so plugins don't
 * build Swing menus (the old {@code getMenuItem()} / {@code FremeMenu}).
 *
 * @param label menu text
 * @param handler what to do; runs on the event thread
 * @param enabled checked before the menu is shown
 */
public record PluginAction(String label, Handler handler, BooleanSupplier enabled) {

	public PluginAction(String label, Handler handler) {
		this(label, handler, () -> true);
	}

	@FunctionalInterface
	public interface Handler {
		void run() throws PluginException;
	}
}
