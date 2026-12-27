package com.vistatec.ocelot.extensions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;

import javax.swing.SwingUtilities;

import org.jmock.Expectations;
import org.jmock.Mockery;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.eventbus.EventBus;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.UserProvenance;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIConfigurationsChangedEvent;
import com.vistatec.ocelot.events.LQIRemoveEvent;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.extensions.testplugin.RecordingExtension;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIErrorCategory;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.lqi.model.LQIGridConfigurations;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.xliff.XLIFFDocument;

import net.sf.okapi.common.LocaleId;

/** Loads a real PF4J plugin jar, built here from {@link RecordingExtension}. */
public class TestExtensionHost {
	private static final String ID = "recording-plugin";

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private Mockery mockery;
	private File pluginsDir, dataDir;
	private OcelotEventQueue eventQueue;
	private ExtensionHost host;

	@Before
	public void setUp() throws Exception {
		mockery = new Mockery();
		JsonConfigService config = mockery.mock(JsonConfigService.class);
		mockery.checking(new Expectations() {
			{
				allowing(config).getUserProvenance();
				will(returnValue(new UserProvenance("Reviewer", "Org", null, "fr")));
			}
		});
		pluginsDir = tmp.newFolder("plugins");
		dataDir = tmp.newFolder("plugin-data");
		buildPluginJar(new File(pluginsDir, "recording.jar"));
		// An old-style plugin jar (no PF4J descriptor) is left alone.
		try (JarOutputStream jar = new JarOutputStream(Files.newOutputStream(pluginsDir.toPath().resolve("old.jar")))) {
			jar.putNextEntry(new JarEntry("Nothing.txt"));
		}
		eventQueue = new EventBusWrapper(new EventBus());
		host = new ExtensionHost(pluginsDir, dataDir, eventQueue, config, false);
		eventQueue.registerListener(host);
		host.start();
	}

	@After
	public void tearDown() {
		host.shutdown();
	}

	/** A plugin jar holding RecordingExtension (and its nested classes) with a PF4J manifest and index. */
	private void buildPluginJar(File jarFile) throws IOException {
		Manifest mf = new Manifest();
		Attributes a = mf.getMainAttributes();
		a.put(Attributes.Name.MANIFEST_VERSION, "1.0");
		a.putValue("Plugin-Id", ID);
		a.putValue("Plugin-Version", "1.2.0");
		a.putValue("Plugin-Description", "Recording Plugin");
		a.putValue("Plugin-Requires", ">=3.0.0");
		try (OutputStream out = Files.newOutputStream(jarFile.toPath());
				JarOutputStream jar = new JarOutputStream(out, mf)) {
			jar.putNextEntry(new JarEntry("META-INF/extensions.idx"));
			jar.write((RecordingExtension.class.getName() + "\n").getBytes(StandardCharsets.UTF_8));
			List<Class<?>> classes = new ArrayList<>();
			classes.add(RecordingExtension.class);
			for (Class<?> c : RecordingExtension.class.getDeclaredClasses()) {
				classes.add(c);
			}
			// Anonymous classes (the settings page)
			for (int i = 1; i < 10; i++) {
				try {
					classes.add(Class.forName(RecordingExtension.class.getName() + "$" + i));
				} catch (ClassNotFoundException e) {
					break;
				}
			}
			for (Class<?> c : classes) {
				String path = c.getName().replace('.', '/') + ".class";
				jar.putNextEntry(new JarEntry(path));
				try (InputStream in = c.getClassLoader().getResourceAsStream(path)) {
					in.transferTo(jar);
				}
			}
		}
	}

	private JsonNode settings() throws IOException {
		Path file = dataDir.toPath().resolve(ID).resolve("settings.json");
		return new ObjectMapper().readTree(file.toFile());
	}

	private String setting(String key) throws IOException {
		JsonNode n = settings().get(key);
		return n == null ? null : n.asText();
	}

	@Test
	public void loadsPluginInItsOwnClassLoader() throws Exception {
		List<HostedPlugin> plugins = host.plugins();
		assertEquals(1, plugins.size());
		HostedPlugin p = plugins.get(0);
		assertEquals("Recording Plugin", p.getPluginName());
		assertEquals("1.2.0", p.getPluginVersion());
		assertTrue(p.isEnabled());
		assertEquals("Open From, Document Listener, Issue Listener, Quality Grid Listener", p.describeType());

		ExtensionHost.Named<?> source = host.sources().get(0);
		assertFalse("loaded by PF4J, not the test class path",
				source.extension.getClass().getClassLoader() == RecordingExtension.class.getClassLoader());
		assertEquals("Recording source", source.label());
	}

	@Test
	public void initGetsContextAndSettingsPersist() throws Exception {
		assertEquals("true", setting("initialized"));
		assertEquals("fr", setting("language"));
		assertEquals("true", setting("sampleRoundTrip"));
		assertEquals(2, settings().get("sample").get("count").asInt());
	}

	@Test
	public void readinessFollowsSettings() throws Exception {
		ExtensionHost.Named<?> source = host.sources().get(0);
		assertFalse(host.isReady(source));
		List<ExtensionHost.Page> pages = host.createSettingsPages();
		assertEquals(1, pages.size());
		assertEquals("Recording Plugin", pages.get(0).pluginName);
		pages.get(0).page.apply();
		assertEquals("true", setting("applied"));
	}

	@Test
	public void openRunsInBackgroundThenOpensOnEventThread() throws Exception {
		CompletableFuture<Path> opened = new CompletableFuture<>();
		host.open(host.sources().get(0), path -> {
			if (SwingUtilities.isEventDispatchThread()) {
				opened.complete(path);
			} else {
				opened.completeExceptionally(new AssertionError("not on the event thread"));
			}
		});
		assertEquals("fetched.xlf", opened.get(10, TimeUnit.SECONDS).toString());
	}

	@Test
	public void listenerFailureDoesNotEscapeAndIssuesAreReported() throws Exception {
		Mockery m = new Mockery();
		XLIFFDocument xliff = m.mock(XLIFFDocument.class);
		OcelotSegment seg = m.mock(OcelotSegment.class);
		m.checking(new Expectations() {
			{
				allowing(xliff).getSrcLocale();
				will(returnValue(LocaleId.ENGLISH));
				allowing(xliff).getTgtLocale();
				will(returnValue(LocaleId.FRENCH));
				allowing(xliff).getSegments();
				will(returnValue(List.of(seg)));
				allowing(seg).getSegmentNumber();
				will(returnValue(3));
			}
		});
		// RecordingExtension.documentOpened throws after recording.
		host.documentOpened(xliff, new File("doc.xlf"), "doc.xlf");
		assertEquals("doc.xlf:1", setting("opened"));
		assertEquals("en", host.documentInfo().get().sourceLanguage());

		LanguageQualityIssue lqi = new LanguageQualityIssue();
		lqi.setType("terminology");
		eventQueue.post(new LQIAdditionEvent(lqi, seg));
		String added = setting("issueAdded");
		assertTrue(added, added.startsWith("3:terminology:issue-"));
		eventQueue.post(new LQIRemoveEvent(lqi, seg));
		String id = added.substring("3:terminology:".length());
		assertEquals("same issue, same id", "3:" + id, setting("issueRemoved"));
	}

	@Test
	public void qualityGridChangesReachListeners() throws Exception {
		LQIGridConfiguration active = new LQIGridConfiguration();
		active.setName("Active");
		host.setQualityGrid(active);
		LQIGridConfiguration selected = new LQIGridConfiguration();
		selected.setName("Vendor grid");
		selected.setThreshold(98.0);
		selected.setSupplier("ACME");
		selected.setErrorCategories(List.of(new LQIErrorCategory("terminology"), new LQIErrorCategory("style")));
		eventQueue.post(new LQIConfigurationSelectionChangedEvent(selected, active));
		// The listener sees the new grid, and so does the context while it's being told.
		assertEquals("Vendor grid:98.0:2:ACME:Vendor grid", setting("gridChanged"));
	}

	@Test
	public void savedGridsReachListenersAndTheContext() throws Exception {
		LQIGridConfiguration old = new LQIGridConfiguration();
		old.setName("Old");
		host.setQualityGrid(old);
		assertEquals("Old", host.qualityGrid().get().name());

		LQIGridConfiguration edited = new LQIGridConfiguration();
		edited.setName("Edited");
		edited.setThreshold(90.0);
		LQIGridConfigurations saved = new LQIGridConfigurations();
		saved.setConfigurations(List.of(old, edited));
		saved.setActiveConfiguration(edited);
		eventQueue.post(new LQIConfigurationsChangedEvent(saved, old));
		assertEquals("Edited:90.0:0:-:Edited", setting("gridChanged"));
		assertEquals("Edited", host.qualityGrid().get().name());
	}

	@Test
	public void disableDisposesAndEnableRestarts() throws Exception {
		HostedPlugin p = host.plugins().get(0);
		p.setEnabled(false);
		assertFalse(p.isEnabled());
		assertEquals("true", setting("disposed"));
		assertTrue(host.sources().isEmpty());
		assertTrue(Files.readString(pluginsDir.toPath().resolve("disabled.txt")).contains(ID));

		p.setEnabled(true);
		assertTrue(p.isEnabled());
		assertEquals(1, host.sources().size());
	}

	@Test
	public void sourceFailureIsReportedNotThrown() throws Exception {
		// Settings were already loaded at init; restart the plugin so it rereads them.
		HostedPlugin p = host.plugins().get(0);
		p.setEnabled(false);
		Files.writeString(dataDir.toPath().resolve(ID).resolve("settings.json"), "{\"failOpen\":\"yes\"}");
		p.setEnabled(true);
		host.open(host.sources().get(0), path -> {
			throw new AssertionError("should not open");
		});
		// Nothing thrown; the failure was logged (no dialogs in non-interactive mode).
		SwingUtilities.invokeAndWait(() -> {
		});
	}

	@Test
	public void systemVersion() {
		assertEquals("3.1.0", ExtensionHost.systemVersion("3.1-SNAPSHOT"));
		assertEquals("3.1.2", ExtensionHost.systemVersion("3.1.2"));
		assertEquals("4.0.0", ExtensionHost.systemVersion("4"));
		assertEquals("0.0.0", ExtensionHost.systemVersion("dev"));
	}
}
