package com.vistatec.ocelot.extensions.testplugin;

import java.nio.file.Paths;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import javax.swing.JComponent;
import javax.swing.JLabel;

import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.DocumentListener;
import com.vistatec.ocelot.plugin.api.DocumentSource;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.IssueListener;
import com.vistatec.ocelot.plugin.api.QualityGrid;
import com.vistatec.ocelot.plugin.api.QualityGridListener;
import com.vistatec.ocelot.plugin.api.PluginContext;
import com.vistatec.ocelot.plugin.api.PluginException;
import com.vistatec.ocelot.plugin.api.SettingsPage;

/**
 * Packed into a plugin jar by TestExtensionHost and loaded through PF4J, so
 * its class here and in the jar are different classes. It reports what
 * happened through its settings, which the test reads from disk.
 * <p>
 * Deliberately not annotated with {@code @Extension}: TestExtensionHost writes
 * the extension index itself, and the annotation would also index it on the
 * test classpath.
 */
public class RecordingExtension implements DocumentSource, DocumentListener, IssueListener, QualityGridListener {

	/** A settings value with structure, to check records bind across class loaders. */
	public record Sample(String name, int count) {
	}

	private PluginContext context;

	@Override
	public String displayName() {
		return "Recording source";
	}

	@Override
	public void init(PluginContext context) throws PluginException {
		this.context = context;
		context.settings().put("initialized", "true");
		context.settings().put("language", String.valueOf(context.user().languageCode()));
		context.settings().putObject("sample", new Sample("x", 2));
		Optional<Sample> back = context.settings().getObject("sample", Sample.class);
		context.settings().put("sampleRoundTrip", String.valueOf(back.equals(Optional.of(new Sample("x", 2)))));
	}

	@Override
	public void dispose() {
		context.settings().put("disposed", "true");
	}

	@Override
	public boolean isReady() {
		return context.settings().get("ready").isPresent();
	}

	@Override
	public CompletionStage<Optional<java.nio.file.Path>> open() throws PluginException {
		if (context.settings().get("failOpen").isPresent()) {
			throw new PluginException("Open failed on purpose");
		}
		CompletableFuture<Optional<java.nio.file.Path>> f = context.runInBackground("Fetching",
				() -> Optional.of(Paths.get("fetched.xlf")));
		return f;
	}

	@Override
	public Optional<SettingsPage> createSettingsPage() {
		return Optional.of(new SettingsPage() {
			@Override
			public JComponent component() {
				return new JLabel("Recording");
			}

			@Override
			public void apply() {
				context.settings().put("applied", "true");
			}
		});
	}

	@Override
	public void documentOpened(DocumentAccess document) {
		context.settings().put("opened", document.info().displayName() + ":" + document.info().segmentCount());
		throw new IllegalStateException("Listener failure on purpose");
	}

	@Override
	public void qualityGridChanged(QualityGrid grid) {
		context.settings().put("gridChanged", grid.name() + ":" + grid.threshold() + ":"
				+ grid.categories().size() + ":" + grid.supplier().orElse("-") + ":"
				+ context.qualityGrid().map(QualityGrid::name).orElse("none"));
	}

	@Override
	public void issueAdded(int segmentNumber, IssueInfo issue) {
		context.settings().put("issueAdded", segmentNumber + ":" + issue.type() + ":" + issue.id());
	}

	@Override
	public void issueRemoved(int segmentNumber, IssueInfo issue) {
		context.settings().put("issueRemoved", segmentNumber + ":" + issue.id());
	}
}
