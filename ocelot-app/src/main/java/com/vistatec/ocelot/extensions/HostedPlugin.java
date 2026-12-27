package com.vistatec.ocelot.extensions;

import com.vistatec.ocelot.plugins.Plugin;

/**
 * A PF4J plugin, as a row in the Plugin Manager (which lists old-style
 * {@link Plugin}s too).
 */
public final class HostedPlugin implements Plugin {
	private final ExtensionHost host;
	private final String id;

	HostedPlugin(ExtensionHost host, String id) {
		this.host = host;
		this.id = id;
	}

	public String id() {
		return id;
	}

	@Override
	public String getPluginName() {
		return host.displayName(id);
	}

	@Override
	public String getPluginVersion() {
		return host.version(id);
	}

	/** What the plugin adds, for the Plugin Manager's Type column. */
	public String describeType() {
		return host.describe(id);
	}

	public boolean isEnabled() {
		return host.isEnabled(id);
	}

	public void setEnabled(boolean enabled) {
		host.setEnabled(id, enabled);
	}
}
