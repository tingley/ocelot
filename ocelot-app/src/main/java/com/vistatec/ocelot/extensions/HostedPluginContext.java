package com.vistatec.ocelot.extensions;

import java.awt.Window;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;

import com.vistatec.ocelot.config.UserProvenance;
import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.PluginContext;
import com.vistatec.ocelot.plugin.api.PluginSettings;
import com.vistatec.ocelot.plugin.api.QualityGrid;
import com.vistatec.ocelot.plugin.api.UserInfo;

/** One plugin's view of Ocelot. Shared by all of the plugin's extensions. */
class HostedPluginContext implements PluginContext {
	private final ExtensionHost host;
	private final String pluginId;
	private final String pluginName;
	private final Path dataDirectory;
	private final JsonPluginSettings settings;

	HostedPluginContext(ExtensionHost host, String pluginId, String pluginName, Path dataDirectory) {
		this.host = host;
		this.pluginId = pluginId;
		this.pluginName = pluginName;
		this.dataDirectory = dataDirectory;
		this.settings = new JsonPluginSettings(dataDirectory.resolve("settings.json"));
	}

	@Override
	public Optional<DocumentAccess> document() {
		return Optional.ofNullable(host.openDocument(pluginId));
	}

	@Override
	public PluginSettings settings() {
		return settings;
	}

	@Override
	public UserInfo user() {
		UserProvenance p = host.userProvenance();
		if (p == null) {
			return new UserInfo(null, null, null);
		}
		return new UserInfo(p.getRevPerson(), p.getRevOrg(), p.getLangCode());
	}

	@Override
	public Optional<QualityGrid> qualityGrid() {
		return host.qualityGrid();
	}

	@Override
	public Path dataDirectory() {
		try {
			return Files.createDirectories(dataDirectory);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	@Override
	public Window mainWindow() {
		return host.mainWindow();
	}

	@Override
	public <T> CompletableFuture<T> runInBackground(String description, Callable<T> task) {
		CompletableFuture<T> future = host.background().submit(description, task);
		future.whenComplete((result, failure) -> {
			if (failure != null) {
				host.failures().report(pluginName, failure);
			}
		});
		return future;
	}
}
