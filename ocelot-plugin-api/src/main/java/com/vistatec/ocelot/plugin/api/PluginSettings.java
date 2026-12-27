package com.vistatec.ocelot.plugin.api;

import java.util.Optional;
import java.util.Set;

/**
 * Settings for one plugin, stored by Ocelot under the plugin's id (in
 * {@code plugin-data/<id>/settings.json} in the user's Ocelot profile). Changes
 * are saved immediately. Values are visible to anyone who can read the user's
 * files, which is also true of Ocelot's own configuration.
 */
public interface PluginSettings {

	Optional<String> get(String key);

	void put(String key, String value);

	void remove(String key);

	Set<String> keys();

	/**
	 * Reads a value stored with {@link #putObject}. {@code type} must be a
	 * plain JavaBean or record that Jackson can bind; it is loaded through the
	 * plugin's class loader. Don't use Jackson annotations on it: if the plugin
	 * bundles Jackson, they are a different class from the ones Ocelot's Jackson
	 * looks for. Methods named like getters ({@code isX()}, {@code getX()}) are
	 * saved as properties too.
	 *
	 * @return the value, or empty if there is none or it doesn't fit {@code type}
	 */
	<T> Optional<T> getObject(String key, Class<T> type);

	void putObject(String key, Object value);
}
