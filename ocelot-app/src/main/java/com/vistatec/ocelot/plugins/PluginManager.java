/*
 * Copyright (C) 2013, VistaTEC or third-party contributors as indicated
 * by the @author tags or express copyright attribution statements applied by
 * the authors. All third-party contributions are distributed under license by
 * VistaTEC.
 *
 * This file is part of Ocelot.
 *
 * Ocelot is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Ocelot is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program. If not, write to:
 *
 *     Free Software Foundation, Inc.
 *     51 Franklin Street, Fifth Floor
 *     Boston, MA 02110-1301
 *     USA
 *
 * Also, see the full LGPL text here: <http://www.gnu.org/copyleft/lesser.html>
 */
package com.vistatec.ocelot.plugins;

import java.io.File;
import java.io.FileInputStream;
import java.io.FilenameFilter;
import java.io.IOException;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.AccessController;
import java.security.PrivilegedAction;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarInputStream;

import javax.swing.JFrame;
import javax.swing.JMenu;
import javax.swing.SwingUtilities;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.ListMultimap;
import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.EnrichmentViewEvent;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIEditEvent;
import com.vistatec.ocelot.events.LQIRemoveEvent;
import com.vistatec.ocelot.events.PluginAddedEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.extensions.ExtensionHost;
import com.vistatec.ocelot.extensions.HostedPlugin;
import com.vistatec.ocelot.extensions.PluginJars;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.freme.gui.EnrichmentFrame;
import com.vistatec.ocelot.segment.model.OcelotSegment;

/**
 * Detect, install, and instantiate any available plugin classes.
 * 
 * This is meant to be used by calling discover(), and then kept around to
 * provide access to instances of all the discovered plugins. The plugins
 * themselves are instantiated immediately and are treated like stateful
 * singletons.
 */
public class PluginManager implements OcelotEventQueueListener {
	private static Logger LOG = LoggerFactory.getLogger(PluginManager.class);
	private final ListMultimap<Class<?>, String> pluginImplClassNames = ArrayListMultimap.create();
	/**
	 * The old plugin types still loaded from plain jars. The ITS, Segment and
	 * Report types were removed: PF4J extensions (DocumentListener,
	 * ActionProvider) do what they did.
	 */
	private final List<Class<? extends Plugin>> pluginClasses = List.of(QualityPlugin.class);

	private OcelotEventQueue eventQueue;
	private ClassLoader classLoader;
	private File pluginDir;
	private final JsonConfigService cfgService;
	private QualityPluginManager qualityPluginManager;
	/** PF4J plugins; null when there are none to manage (tests). */
	private final ExtensionHost extensionHost;

	public PluginManager(JsonConfigService cfgService, File pluginDir,
			OcelotEventQueue eventQueue) {
		this(cfgService, pluginDir, eventQueue, null);
	}

	public PluginManager(JsonConfigService cfgService, File pluginDir,
			OcelotEventQueue eventQueue, ExtensionHost extensionHost) {
		this.extensionHost = extensionHost;
		this.eventQueue = eventQueue;
		this.cfgService = cfgService;
		this.pluginDir = pluginDir;
		qualityPluginManager = new QualityPluginManager();
	}

	public File getPluginDir() {
		return this.pluginDir;
	}

	public void setPluginDir(File pluginDir) {
		this.pluginDir = pluginDir;
	}

	public Set<Plugin> getPlugins() {
		Set<Plugin> plugins = new HashSet<Plugin>();
        plugins.addAll(getQualityPlugins());
        if (extensionHost != null) {
            plugins.addAll(extensionHost.plugins());
        }
		return plugins;
	}


	public Set<QualityPlugin> getQualityPlugins() {
		return qualityPluginManager.getPlugins().keySet();
	}
        


	/**
	 * Return if the plugin should receive data from the workbench.
	 */
	public boolean isEnabled(Plugin plugin) {
		boolean enabled = false;
		if (plugin instanceof HostedPlugin) {
			enabled = ((HostedPlugin) plugin).isEnabled();
		} else if (plugin instanceof QualityPlugin) {
			QualityPlugin qualityPlugin = (QualityPlugin) plugin;
			enabled = qualityPluginManager.getPlugins().get(qualityPlugin);
		}
		return enabled;
	}

	public void setEnabled(Plugin plugin, boolean enabled)
	        throws TransferException {
		if (plugin instanceof HostedPlugin) {
			// PF4J keeps its own enabled state.
			((HostedPlugin) plugin).setEnabled(enabled);
			return;
		}
		if (plugin instanceof QualityPlugin) {
			QualityPlugin qualityPlugin = (QualityPlugin) plugin;
			qualityPluginManager.enablePlugin(qualityPlugin, enabled);
		}
		cfgService.savePluginEnabled(plugin, enabled);
	}

	@Subscribe
	public void enrichmentViewRequest(EnrichmentViewEvent e) {
		try {
			if (e.getViewType() == EnrichmentViewEvent.STD_VIEW) {
				EnrichmentFrame enrichFrame = new EnrichmentFrame(
				        e.getVariant(), null);
				SwingUtilities.invokeLater(enrichFrame);
			}
		} catch (Exception ex) {
			ex.printStackTrace();
		}
	}

	public void notifyOpenFile(String filename, List<OcelotSegment> segments) {
		qualityPluginManager.initOpenedFileSettings(segments, filename);
	}

	/**
	 * Search the default directory for plugins. Equivalent to
	 * <code>discover(getPluginDir())</code>.
	 * 
	 * @throws IOException
	 */
	public void discover() throws IOException {
		discover(getPluginDir());
	}

	private <T extends Plugin> Map<T, Boolean> loadPlugins(Class<T> interfaceClass) {
		Collection<String> implementationClassNames = pluginImplClassNames.get(interfaceClass);
		Map<T, Boolean> map = new HashMap<>();
		for (String s : implementationClassNames) {
			try {
				@SuppressWarnings("unchecked")
				Class<T> c = (Class<T>) Class.forName(s, false, classLoader);
				T plugin = c.newInstance();
				map.put(plugin, cfgService.wasPluginEnabled(plugin));
			} catch (ClassNotFoundException e) {
				// XXX Shouldn't happen?
				System.out.println("Warning: " + e.getMessage());
			} catch (Exception e) {
				// TODO Auto-generated catch block
				e.printStackTrace();
			}
		}
		return map;
	}

	/**
	 * Search the provided directory for any JAR files containing valid plugin
	 * classes. Instantiate and configure any such classes.
	 * 
	 * @param pluginDirectory
	 * @throws IOException
	 *             if something goes wrong reading the directory
	 */
	public void discover(File pluginDirectory) throws IOException {
		if (!pluginDirectory.isDirectory()) {
			return;
		}

		// PF4J plugin jars belong to the ExtensionHost, which gives each its own
		// class loader.
		File[] jarFiles = pluginDirectory.listFiles(
				f -> new JarFilenameFilter().accept(f.getParentFile(), f.getName())
						&& !PluginJars.isPf4jPlugin(f));
		if (extensionHost != null && !pluginDirectory.getAbsoluteFile().equals(pluginDir.getAbsoluteFile())) {
			extensionHost.loadFrom(pluginDirectory);
		}

		installClassLoader(jarFiles);

		for (File f : jarFiles) {
			scanJar(f);
		}

		Map<QualityPlugin, Boolean> qualityPlugins = loadPlugins(QualityPlugin.class);
		for (Map.Entry<QualityPlugin, Boolean> e : qualityPlugins.entrySet()) {
			qualityPluginManager.getPlugins().put(e.getKey(), e.getValue());
		}
	}

	private void installClassLoader(File[] jarFiles) throws IOException {
		final List<URL> pluginJarURLs = new ArrayList<URL>();
		for (File file : jarFiles) {
			// Make sure that this is actually a real jar
			if (!isValidJar(file)) {
				continue;
			}
			// TODO - this may break when the path contains whitespace
			URL url = file.toURI().toURL();
			pluginJarURLs.add(url);
		}

		classLoader = AccessController
		        .doPrivileged(new PrivilegedAction<URLClassLoader>() {
			        public URLClassLoader run() {
				        return new URLClassLoader(pluginJarURLs
				                .toArray(new URL[pluginJarURLs.size()]), Thread
				                .currentThread().getContextClassLoader());
			        }
		        });
	}

	void scanJar(final File file) {
		LOG.info("Scanning {}", file.getName());
		try (JarFile jarFile = new JarFile(file)) {
			Enumeration<JarEntry> e = jarFile.entries();
			while (e.hasMoreElements()) {
				JarEntry entry = e.nextElement();
				String name = entry.getName();
				// Multi-release (META-INF/versions/...) and module-info entries
				// aren't loadable by name and can't be plugins.
				if (name.endsWith(".class") && !name.startsWith("META-INF/")
				        && !name.endsWith("module-info.class")) {
					name = convertFileNameToClass(name);
					try {
						Class<?> clazz = Class
						        .forName(name, false, classLoader);
						// Skip non-instantiable classes
						if (clazz.isInterface()
						        || Modifier.isAbstract(clazz.getModifiers())) {
							continue;
						}
						for (Class<?> pluginClass : pluginClasses) {
							if (pluginClass.isAssignableFrom(clazz)) {
								// It's a plugin! Just store the name for now
								// since we will need to reinstantiate it later with
								// the real classloader (I think)
								if (pluginImplClassNames.containsEntry(pluginClass, name)) {
									LOG.warn("Warning: found multiple implementations of plugin class {}", name);
								}
								else {
									pluginImplClassNames.put(pluginClass, name);
									LOG.info("Found {}: {}", pluginClass.getSimpleName(), name);
								}
							}
						}
					} catch (ClassNotFoundException ex) {
						// XXX shouldn't happen?
						LOG.warn("Error scanning for plugins", ex);
					} catch (LinkageError ex) {
						String removedType = removedPluginType(ex);
						if (removedType != null) {
							LOG.warn("{} in {} is an {}, a plugin type Ocelot no longer supports. "
									+ "It needs porting to the plugin API (ocelot-plugin-api).",
									name, file.getName(), removedType);
							continue;
						}
						// Plugin jars bundle their dependencies, which may contain
						// classes that reference optional libraries we don't have
						// (e.g. commons-logging's servlet support). They can't be
						// plugins, so skip them rather than abort startup.
						LOG.debug("Skipping unloadable class {} in {}: {}", name, file.getName(), ex.toString());
					}
				}
			}

		} catch (IOException e) {
			// XXX Log this and continue
			LOG.warn("Error scanning for plugins", e);
		}
	}

	private static final List<String> REMOVED_PLUGIN_TYPES = List.of("ITSPlugin", "SegmentPlugin",
			"ReportPlugin", "FremePlugin");

	/**
	 * The removed plugin type a class failed to link against, if that's why it
	 * failed, or null.
	 */
	static String removedPluginType(LinkageError error) {
		String message = String.valueOf(error.getMessage());
		for (String type : REMOVED_PLUGIN_TYPES) {
			if (message.contains("com/vistatec/ocelot/plugins/" + type)
					|| message.contains("com/vistatec/ocelot/plugins/freme/" + type)) {
				return type;
			}
		}
		return null;
	}

	private boolean isValidJar(File f) throws IOException {
		JarInputStream is = new JarInputStream(new FileInputStream(f));
		boolean rv = (is.getNextEntry() != null);
		is.close();
		return rv;
	}

	// Convert file name to a java class name
	private String convertFileNameToClass(String filename) {
		String s = filename.substring(0, filename.length() - 6);
		return s.replace('/', '.');
	}

	static class JarFilenameFilter implements FilenameFilter {
		@Override
		public boolean accept(File dir, String filename) {
			if (filename == null || filename.equals("")) {
				return false;
			}
			int i = filename.lastIndexOf('.');
			if (i == -1) {
				return false;
			}
			String s = filename.substring(i);
			return s.equalsIgnoreCase(".jar");
		}
	}

	public List<JMenu> getPluginMenuList(final JFrame ocelotFrame) {

		List<JMenu> menuList = new ArrayList<JMenu>();
		if (qualityPluginManager.isQualityPluginLoaded()) {
			qualityPluginManager.setOcelotMainFrame(ocelotFrame);
			menuList.add(qualityPluginManager.getQualityPluginMenu());
		}
		return menuList;
	}

	
	@Subscribe
	public void handleLqiDeleted(LQIRemoveEvent event) {

		qualityPluginManager.removedQualityIssue(event.getLQI());
	}

	@Subscribe
	public void handleLqiAdded(LQIAdditionEvent event) {

		qualityPluginManager.addQualityIssue(event.getLQI());
	}

	@Subscribe
	public void handleLqiEdited(LQIEditEvent event) {
		qualityPluginManager.editedQualityIssue(event.getOldLQI(),
		        event.getLQI());
	}
	
	@Subscribe
	public void handleLQIConfigSelected(LQIConfigurationSelectionChangedEvent e){
		
		qualityPluginManager.loadConfiguration(e.getNewSelectedConfiguration());
	}

		
	public void pluginsAdded() {		
		eventQueue.post(new PluginAddedEvent());		
    }

}