package com.vistatec.ocelot.extensions;

import java.awt.Window;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import org.pf4j.BasePluginRepository;
import org.pf4j.DefaultPluginManager;
import org.pf4j.ExtensionFactory;
import org.pf4j.PluginRepository;
import org.pf4j.PluginRuntimeException;
import org.pf4j.PluginState;
import org.pf4j.PluginWrapper;
import org.pf4j.SingletonExtensionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.collect.MapMaker;
import com.google.common.eventbus.Subscribe;
import com.vistatec.ocelot.Version;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.UserProvenance;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.LQIConfigurationSelectionChangedEvent;
import com.vistatec.ocelot.events.LQIConfigurationsChangedEvent;
import com.vistatec.ocelot.events.LQIEditEvent;
import com.vistatec.ocelot.events.LQIRemoveEvent;
import com.vistatec.ocelot.events.SegmentTargetEnterEvent;
import com.vistatec.ocelot.events.SegmentTargetExitEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.plugin.api.ActionProvider;
import com.vistatec.ocelot.plugin.api.DocumentInfo;
import com.vistatec.ocelot.plugin.api.DocumentListener;
import com.vistatec.ocelot.plugin.api.DocumentSink;
import com.vistatec.ocelot.plugin.api.DocumentSource;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.IssueListener;
import com.vistatec.ocelot.plugin.api.QualityGrid;
import com.vistatec.ocelot.plugin.api.QualityGridListener;
import com.vistatec.ocelot.plugin.api.OcelotExtension;
import com.vistatec.ocelot.plugin.api.PluginAction;
import com.vistatec.ocelot.plugin.api.PluginException;
import com.vistatec.ocelot.plugin.api.SegmentActionProvider;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;
import com.vistatec.ocelot.plugin.api.SettingsPage;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.xliff.XLIFFDocument;

/**
 * Loads PF4J plugins and connects their extensions to Ocelot.
 * <p>
 * Plugins are jars with a PF4J descriptor in the plugins folder (old-style
 * plugin jars there are left to {@code PluginManager}). Each started plugin
 * gets a {@link HostedPluginContext}; its extensions are created once, given
 * the context with {@code init}, and disposed when the plugin is disabled or
 * Ocelot quits. Enabled state is PF4J's ({@code disabled.txt} in the plugins
 * folder).
 * <p>
 * Every call into a plugin goes through {@link #quietly} or a user action
 * wrapper, so a failing plugin is logged (and, for user actions, reported) but
 * can't break Ocelot. Methods that touch Swing must be called on the event
 * thread.
 */
public class ExtensionHost implements OcelotEventQueueListener {
	private static final Logger LOG = LoggerFactory.getLogger(ExtensionHost.class);

	private final Path pluginsDir;
	private final Path dataRoot;
	private final OcelotEventQueue eventQueue;
	private final JsonConfigService config;
	private final org.pf4j.PluginManager pf4j;
	private final BackgroundTasks background = new BackgroundTasks();
	private final FailureReporter failures;

	/** Started plugins, in load order. */
	private final Map<String, Active> active = Collections.synchronizedMap(new LinkedHashMap<>());
	private final Map<String, HostedPlugin> rows = new LinkedHashMap<>();
	private final Map<LanguageQualityIssue, String> issueIds = new MapMaker().weakKeys().makeMap();
	private final AtomicLong nextIssueId = new AtomicLong();

	private volatile Window mainWindow;
	private volatile OpenDocument document;

	private static final class Active {
		final HostedPluginContext context;
		final List<OcelotExtension> extensions;

		Active(HostedPluginContext context, List<OcelotExtension> extensions) {
			this.context = context;
			this.extensions = extensions;
		}
	}

	/**
	 * @param pluginsDir the plugins folder
	 * @param dataRoot where each plugin gets a {@code <id>} directory for its
	 *            settings and data
	 * @param interactive false to log failures without showing dialogs (tests)
	 */
	public ExtensionHost(File pluginsDir, File dataRoot, OcelotEventQueue eventQueue, JsonConfigService config,
			boolean interactive) {
		this.pluginsDir = pluginsDir.toPath();
		this.dataRoot = dataRoot.toPath();
		this.eventQueue = eventQueue;
		this.config = config;
		this.failures = new FailureReporter(interactive ? this::mainWindow : null);
		this.pf4j = new OcelotPf4jManager(this.pluginsDir);
		this.pf4j.setSystemVersion(systemVersion(Version.PROJECT_VERSION));
	}

	/** Ocelot's version as PF4J compares it with {@code Plugin-Requires}: "3.1-SNAPSHOT" is 3.1.0. */
	static String systemVersion(String projectVersion) {
		Matcher m = Pattern.compile("^(\\d+)(?:\\.(\\d+))?(?:\\.(\\d+))?").matcher(projectVersion);
		if (!m.find()) {
			return "0.0.0"; // PF4J skips the check
		}
		return m.group(1) + "." + (m.group(2) == null ? "0" : m.group(2)) + "."
				+ (m.group(3) == null ? "0" : m.group(3));
	}

	/** PF4J, reading only jars with a PF4J descriptor and keeping one instance of each extension. */
	private static class OcelotPf4jManager extends DefaultPluginManager {
		OcelotPf4jManager(Path pluginsRoot) {
			super(pluginsRoot);
		}

		@Override
		protected PluginRepository createPluginRepository() {
			return new BasePluginRepository(getPluginsRoots(), PluginJars::isPf4jPlugin);
		}

		@Override
		protected ExtensionFactory createExtensionFactory() {
			return new SingletonExtensionFactory(this);
		}
	}

	// ---- Lifecycle

	/** Loads and starts the plugins in the plugins folder. */
	public void start() {
		if (!Files.isDirectory(pluginsDir)) {
			return;
		}
		pf4j.loadPlugins();
		pf4j.startPlugins();
		for (PluginWrapper w : pf4j.getStartedPlugins()) {
			activate(w.getPluginId());
		}
		logFailedPlugins();
	}

	/** Loads PF4J plugins from another folder (Plugin Manager &gt; Set Plugin Directory). */
	public void loadFrom(File dir) {
		File[] jars = dir.listFiles(PluginJars::isPf4jPlugin);
		if (jars == null) {
			return;
		}
		for (File jar : jars) {
			Path path = jar.toPath().toAbsolutePath();
			boolean loaded = pf4j.getPlugins().stream()
					.anyMatch(w -> w.getPluginPath().toAbsolutePath().equals(path));
			if (loaded) {
				continue;
			}
			try {
				String id = pf4j.loadPlugin(path);
				if (pf4j.startPlugin(id) == PluginState.STARTED) {
					activate(id);
				}
			} catch (PluginRuntimeException e) {
				LOG.error("Could not load plugin " + jar, e);
			}
		}
		logFailedPlugins();
	}

	private void logFailedPlugins() {
		for (PluginWrapper w : pf4j.getPlugins()) {
			if (w.getPluginState() == PluginState.FAILED) {
				LOG.error("Plugin " + w.getPluginId() + " failed to start", w.getFailedException());
			}
		}
	}

	/** Disposes every extension and stops the plugins. */
	public void shutdown() {
		for (String id : new ArrayList<>(active.keySet())) {
			deactivate(id);
		}
		pf4j.stopPlugins();
		background.shutdown();
	}

	private void activate(String id) {
		String name = displayName(id);
		HostedPluginContext context = new HostedPluginContext(this, id, name, dataRoot.resolve(safeDirName(id)));
		List<OcelotExtension> extensions = new ArrayList<>();
		List<OcelotExtension> found;
		try {
			found = pf4j.getExtensions(OcelotExtension.class, id);
		} catch (RuntimeException | LinkageError e) {
			failures.log(name, "loading extensions", e);
			return;
		}
		for (OcelotExtension ext : found) {
			try {
				ext.init(context);
				extensions.add(ext);
			} catch (PluginException | RuntimeException | LinkageError e) {
				failures.log(name, "init of " + ext.getClass().getName(), e);
			}
		}
		if (found.isEmpty()) {
			LOG.warn("Plugin " + id + " has no Ocelot extensions");
		}
		active.put(id, new Active(context, extensions));
		LOG.info("Started plugin {} {} with {}", id, version(id), describe(id));
	}

	private void deactivate(String id) {
		Active a = active.remove(id);
		if (a == null) {
			return;
		}
		for (OcelotExtension ext : a.extensions) {
			quietly(id, "dispose", () -> {
				ext.dispose();
				return null;
			}, null);
		}
	}

	static String safeDirName(String id) {
		return id.replaceAll("[^A-Za-z0-9._-]", "_");
	}

	// ---- Plugin Manager

	/** All PF4J plugins, started or not, as Plugin Manager rows. */
	public synchronized List<HostedPlugin> plugins() {
		for (PluginWrapper w : pf4j.getPlugins()) {
			rows.computeIfAbsent(w.getPluginId(), id -> new HostedPlugin(this, id));
		}
		rows.keySet().retainAll(pf4j.getPlugins().stream().map(PluginWrapper::getPluginId)
				.collect(Collectors.toSet()));
		return new ArrayList<>(rows.values());
	}

	String displayName(String id) {
		PluginWrapper w = pf4j.getPlugin(id);
		if (w != null) {
			String description = w.getDescriptor().getPluginDescription();
			if (description != null && !description.isBlank()) {
				return description;
			}
		}
		return id;
	}

	String version(String id) {
		PluginWrapper w = pf4j.getPlugin(id);
		return w == null ? "" : w.getDescriptor().getVersion();
	}

	String describe(String id) {
		PluginWrapper w = pf4j.getPlugin(id);
		if (w == null) {
			return "";
		}
		if (w.getPluginState() == PluginState.FAILED) {
			return "Failed to start (see log)";
		}
		Active a = active.get(id);
		if (a == null) {
			return "Plugin";
		}
		Set<String> kinds = new LinkedHashSet<>();
		for (OcelotExtension ext : a.extensions) {
			if (ext instanceof DocumentSource) kinds.add("Open From");
			if (ext instanceof DocumentSink) kinds.add("Save To");
			if (ext instanceof ActionProvider) kinds.add("Actions");
			if (ext instanceof SegmentActionProvider) kinds.add("Segment Actions");
			if (ext instanceof DocumentListener) kinds.add("Document Listener");
			if (ext instanceof IssueListener) kinds.add("Issue Listener");
			if (ext instanceof QualityGridListener) kinds.add("Quality Grid Listener");
		}
		return kinds.isEmpty() ? "Plugin" : String.join(", ", kinds);
	}

	public boolean isEnabled(String id) {
		PluginWrapper w = pf4j.getPlugin(id);
		return w != null && w.getPluginState() != PluginState.DISABLED;
	}

	public void setEnabled(String id, boolean enabled) {
		if (enabled) {
			pf4j.enablePlugin(id);
			if (pf4j.startPlugin(id) == PluginState.STARTED && !active.containsKey(id)) {
				activate(id);
			}
		} else {
			deactivate(id);
			pf4j.disablePlugin(id);
		}
	}

	// ---- What the UI asks for

	/** Started extensions of one type, with the name of the plugin each came from. */
	<T> List<Named<T>> extensions(Class<T> type) {
		List<Named<T>> result = new ArrayList<>();
		synchronized (active) {
			for (Map.Entry<String, Active> e : active.entrySet()) {
				for (OcelotExtension ext : e.getValue().extensions) {
					if (type.isInstance(ext)) {
						result.add(new Named<>(e.getKey(), displayName(e.getKey()), type.cast(ext)));
					}
				}
			}
		}
		return result;
	}

	/** An extension and the plugin it belongs to. */
	static final class Named<T> {
		final String pluginId;
		final String pluginName;
		final T extension;

		Named(String pluginId, String pluginName, T extension) {
			this.pluginId = pluginId;
			this.pluginName = pluginName;
			this.extension = extension;
		}

		String label() {
			OcelotExtension ext = (OcelotExtension) extension;
			try {
				String n = ext.displayName();
				return n == null || n.isBlank() ? pluginName : n;
			} catch (RuntimeException | LinkageError e) {
				return pluginName;
			}
		}
	}

	List<Named<DocumentSource>> sources() {
		return extensions(DocumentSource.class);
	}

	List<Named<DocumentSink>> sinks() {
		return extensions(DocumentSink.class);
	}

	List<Named<ActionProvider>> actionProviders() {
		return extensions(ActionProvider.class);
	}

	/** Whether a source or sink is ready; false if it throws. */
	boolean isReady(Named<?> n) {
		return quietly(n.pluginId, "isReady", () -> {
			Object ext = n.extension;
			if (ext instanceof DocumentSource) {
				return ((DocumentSource) ext).isReady();
			}
			return ext instanceof DocumentSink ? ((DocumentSink) ext).isReady() : true;
		}, false);
	}

	/**
	 * File &gt; Open From: lets the source fetch a document, then passes it to
	 * {@code opener} on the event thread.
	 */
	void open(Named<DocumentSource> source, Consumer<Path> opener) {
		CompletionStage<Optional<Path>> result;
		try {
			result = source.extension.open();
		} catch (PluginException | RuntimeException | LinkageError e) {
			failures.report(source.pluginName, e);
			return;
		}
		if (result == null) {
			return;
		}
		result.whenComplete((path, failure) -> SwingUtilities.invokeLater(() -> {
			if (failure != null) {
				failures.report(source.pluginName, failure);
			} else if (path != null && path.isPresent()) {
				opener.accept(path.get());
			}
		}));
	}

	/**
	 * File &gt; Save To: hands a saved copy to the sink, and deletes it when
	 * the sink is done with it.
	 */
	CompletionStage<?> save(Named<DocumentSink> sink, Path savedCopy, DocumentInfo info) {
		CompletionStage<?> result;
		try {
			result = sink.extension.save(savedCopy, info);
			if (result == null) {
				result = CompletableFuture.completedFuture(null);
			}
		} catch (PluginException | RuntimeException | LinkageError e) {
			result = CompletableFuture.failedFuture(e);
		}
		return result.whenComplete((ignored, failure) -> {
			try {
				Files.deleteIfExists(savedCopy);
			} catch (IOException e) {
				LOG.warn("Could not delete " + savedCopy, e);
			}
			if (failure != null) {
				failures.report(sink.pluginName, failure);
			}
		});
	}

	/** Runs a plugin action chosen by the user. */
	void run(Named<?> owner, PluginAction action) {
		try {
			action.handler().run();
		} catch (PluginException | RuntimeException | LinkageError e) {
			failures.report(owner.pluginName, e);
		}
	}

	/** Whether an action is enabled; false if it throws. */
	boolean isEnabled(Named<?> owner, PluginAction action) {
		return quietly(owner.pluginId, "action enabled check",
				() -> action.enabled() == null || action.enabled().getAsBoolean(), false);
	}

	/** The actions of one provider; empty if it throws. */
	List<PluginAction> actions(Named<ActionProvider> provider) {
		return quietly(provider.pluginId, "actions", () -> {
			List<PluginAction> a = provider.extension.actions();
			return a == null ? List.<PluginAction>of() : a;
		}, List.of());
	}

	/** Segment context menu actions from every SegmentActionProvider. */
	List<Map.Entry<Named<SegmentActionProvider>, PluginAction>> segmentActions(OcelotSegment segment,
			boolean target) {
		OpenDocument doc = document;
		if (doc == null) {
			return List.of();
		}
		SegmentSnapshot snapshot = doc.snapshot(segment);
		SegmentSnapshot.Side side = target ? SegmentSnapshot.Side.TARGET : SegmentSnapshot.Side.SOURCE;
		List<Map.Entry<Named<SegmentActionProvider>, PluginAction>> result = new ArrayList<>();
		for (Named<SegmentActionProvider> p : extensions(SegmentActionProvider.class)) {
			List<PluginAction> actions = quietly(p.pluginId, "actionsFor",
					() -> p.extension.actionsFor(snapshot, side), null);
			if (actions != null) {
				for (PluginAction a : actions) {
					result.add(Map.entry(p, a));
				}
			}
		}
		return result;
	}

	/** A settings page and the plugin it belongs to. */
	public static final class Page {
		public final String pluginName;
		public final SettingsPage page;

		Page(String pluginName, SettingsPage page) {
			this.pluginName = pluginName;
			this.page = page;
		}
	}

	/** New settings pages from every started extension that has one. */
	public List<Page> createSettingsPages() {
		List<Page> pages = new ArrayList<>();
		for (Named<OcelotExtension> n : extensions(OcelotExtension.class)) {
			try {
				Optional<SettingsPage> page = n.extension.createSettingsPage();
				if (page != null && page.isPresent()) {
					pages.add(new Page(n.pluginName, page.get()));
				}
			} catch (RuntimeException | LinkageError e) {
				failures.report(n.pluginName, e);
			}
		}
		return pages;
	}

	void report(String pluginName, Throwable t) {
		failures.report(pluginName, t);
	}

	// ---- Document lifecycle (called by OcelotApp)

	public void documentOpened(XLIFFDocument xliff, File file, String displayName) {
		document = new OpenDocument(xliff, file.toPath(), displayName, eventQueue, this::issueId);
		OpenDocument opened = document;
		notifyDocumentListeners("documentOpened", (l, id) -> l.documentOpened(opened.forPlugin(id)));
	}

	public void documentSaved(File file) {
		OpenDocument doc = document;
		if (doc != null) {
			// The path may have changed (Save As).
			document = doc.withPath(file.toPath(), file.getName());
			OpenDocument saved = document;
			notifyDocumentListeners("documentSaved", (l, id) -> l.documentSaved(saved.forPlugin(id)));
		}
	}

	public void documentClosing() {
		OpenDocument doc = document;
		if (doc != null) {
			notifyDocumentListeners("documentClosing", l -> l.documentClosing(doc));
			document = null;
		}
	}

	/** The open document as plugins see it, or null. */
	/** The open document as one plugin sees it, or null. */
	OpenDocument openDocument(String pluginId) {
		OpenDocument doc = document;
		return doc == null ? null : doc.forPlugin(pluginId);
	}

	OpenDocument openDocument() {
		return document;
	}

	/** Info about the open document, for Save To. */
	public Optional<DocumentInfo> documentInfo() {
		OpenDocument doc = document;
		return doc == null ? Optional.empty() : Optional.of(doc.info());
	}

	private void notifyDocumentListeners(String what, Consumer<DocumentListener> call) {
		notifyDocumentListeners(what, (l, id) -> call.accept(l));
	}

	/** Calls each document listener, with the id of its plugin. */
	private void notifyDocumentListeners(String what, BiConsumer<DocumentListener, String> call) {
		for (Named<DocumentListener> n : extensions(DocumentListener.class)) {
			quietly(n.pluginId, what, () -> {
				call.accept(n.extension, n.pluginId);
				return null;
			}, null);
		}
	}

	@Subscribe
	public void segmentEntered(SegmentTargetEnterEvent e) {
		OpenDocument doc = document;
		if (doc != null && e.getSegment() != null) {
			SegmentSnapshot s = doc.snapshot(e.getSegment());
			notifyDocumentListeners("segmentEntered", l -> l.segmentEntered(s));
		}
	}

	@Subscribe
	public void segmentExited(SegmentTargetExitEvent e) {
		OpenDocument doc = document;
		if (doc != null && e.getSegment() != null) {
			SegmentSnapshot s = doc.snapshot(e.getSegment());
			notifyDocumentListeners("segmentExited", l -> l.segmentExited(s));
		}
	}

	// ---- Issues

	String issueId(LanguageQualityIssue lqi) {
		return issueIds.computeIfAbsent(lqi, k -> "issue-" + nextIssueId.incrementAndGet());
	}

	private void notifyIssueListeners(String what, Consumer<IssueListener> call) {
		for (Named<IssueListener> n : extensions(IssueListener.class)) {
			quietly(n.pluginId, what, () -> {
				call.accept(n.extension);
				return null;
			}, null);
		}
	}

	@Subscribe
	public void issueAdded(LQIAdditionEvent e) {
		IssueInfo issue = Snapshots.issue(e.getLQI(), issueId(e.getLQI()));
		int seg = e.getSegment().getSegmentNumber();
		notifyIssueListeners("issueAdded", l -> l.issueAdded(seg, issue));
	}

	@Subscribe
	public void issueChanged(LQIEditEvent e) {
		// The issue keeps its id: the one in the segment is updated in place.
		LanguageQualityIssue inSegment = e.getSegmentLQI() != null ? e.getSegmentLQI() : e.getLQI();
		String id = issueId(inSegment);
		IssueInfo before = Snapshots.issue(e.getOldLQI(), id);
		IssueInfo after = Snapshots.issue(e.getLQI(), id);
		int seg = e.getSegment().getSegmentNumber();
		notifyIssueListeners("issueChanged", l -> l.issueChanged(seg, before, after));
	}

	@Subscribe
	public void issueRemoved(LQIRemoveEvent e) {
		IssueInfo issue = Snapshots.issue(e.getLQI(), issueId(e.getLQI()));
		int seg = e.getSegment().getSegmentNumber();
		notifyIssueListeners("issueRemoved", l -> l.issueRemoved(seg, issue));
	}

	// ---- Quality grid

	/**
	 * The active LQI grid. Kept here, from the grid events, rather than read
	 * from another component, so that plugins asking for it while they're told
	 * about a change see the new grid whichever handler runs first.
	 */
	private volatile LQIGridConfiguration qualityGrid;

	/** Sets the active grid at startup, before any grid event. */
	public void setQualityGrid(LQIGridConfiguration grid) {
		this.qualityGrid = grid;
	}

	Optional<QualityGrid> qualityGrid() {
		LQIGridConfiguration grid = qualityGrid;
		return grid == null ? Optional.empty() : Optional.of(Snapshots.grid(grid));
	}

	private void qualityGridChanged(LQIGridConfiguration grid) {
		qualityGrid = grid;
		if (grid == null) {
			return;
		}
		QualityGrid snapshot = Snapshots.grid(grid);
		for (Named<QualityGridListener> n : extensions(QualityGridListener.class)) {
			quietly(n.pluginId, "qualityGridChanged", () -> {
				n.extension.qualityGridChanged(snapshot);
				return null;
			}, null);
		}
	}

	@Subscribe
	public void qualityGridSelected(LQIConfigurationSelectionChangedEvent e) {
		qualityGridChanged(e.getNewSelectedConfiguration());
	}

	@Subscribe
	public void qualityGridsSaved(LQIConfigurationsChangedEvent e) {
		if (e.getLqiGridSavedConfigurations() != null) {
			qualityGridChanged(e.getLqiGridSavedConfigurations().getActiveConfiguration());
		}
	}

	// ---- For contexts

	Window mainWindow() {
		return mainWindow;
	}

	public void setMainWindow(Window window) {
		this.mainWindow = window;
	}

	UserProvenance userProvenance() {
		return config.getUserProvenance();
	}

	BackgroundTasks background() {
		return background;
	}

	FailureReporter failures() {
		return failures;
	}

	/** The toolbar indicator for running background tasks. */
	public JComponent backgroundTasksWidget() {
		return background.widget();
	}

	private <R> R quietly(String pluginId, String what, Supplier<R> call, R fallback) {
		try {
			return call.get();
		} catch (RuntimeException | LinkageError e) {
			failures.log(displayName(pluginId), what, e);
			return fallback;
		}
	}
}
