package com.vistatec.ocelot.plugin.api;

import java.util.Optional;
import java.util.Set;

/**
 * Settings for one plugin, kept in Ocelot's configuration under the plugin's id.
 * Replaces the plugin-specific sections in core config (today
 * {@code OcelotRootConfig.lingoTek} and {@code .azure}). Changes are saved
 * immediately.
 */
public interface PluginSettings {

	Optional<String> get(String key);

	void put(String key, String value);

	void remove(String key);

	Set<String> keys();

	/**
	 * Reads a value stored with {@link #putObject}. {@code type} must be a
	 * plain JavaBean or record that Jackson can bind; it is loaded through the
	 * plugin's class loader.
	 */
	<T> Optional<T> getObject(String key, Class<T> type);

	void putObject(String key, Object value);
}
