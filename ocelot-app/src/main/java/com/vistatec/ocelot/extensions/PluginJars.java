package com.vistatec.ocelot.extensions;

import java.io.File;
import java.io.IOException;
import java.util.jar.JarFile;
import java.util.jar.Manifest;

/** Tells PF4J plugin jars from old-style plugin jars in the plugins folder. */
public final class PluginJars {
	private PluginJars() {
	}

	/**
	 * True if {@code file} is a jar with a PF4J descriptor: a {@code Plugin-Id}
	 * in its manifest, or a {@code plugin.properties}.
	 */
	public static boolean isPf4jPlugin(File file) {
		if (!file.isFile() || !file.getName().toLowerCase().endsWith(".jar")) {
			return false;
		}
		try (JarFile jar = new JarFile(file)) {
			Manifest manifest = jar.getManifest();
			if (manifest != null) {
				String id = manifest.getMainAttributes().getValue("Plugin-Id");
				if (id != null && !id.isBlank()) {
					return true;
				}
			}
			return jar.getEntry("plugin.properties") != null;
		} catch (IOException e) {
			return false;
		}
	}
}
