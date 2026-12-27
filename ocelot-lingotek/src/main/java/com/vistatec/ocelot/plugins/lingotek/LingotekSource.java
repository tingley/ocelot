package com.vistatec.ocelot.plugins.lingotek;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import org.pf4j.Extension;

import com.vistatec.ocelot.plugin.api.DocumentSource;
import com.vistatec.ocelot.plugin.api.PluginContext;
import com.vistatec.ocelot.plugin.api.PluginException;
import com.vistatec.ocelot.plugin.api.PluginException.Severity;
import com.vistatec.ocelot.plugin.api.SettingsPage;

/** File &gt; Open From &gt; Lingotek: downloads a translation by document id. */
@Extension
public class LingotekSource implements DocumentSource {
	static final String SETTINGS_KEY = "connection";

	private PluginContext context;

	@Override
	public String displayName() {
		return "Lingotek";
	}

	@Override
	public void init(PluginContext context) {
		this.context = context;
	}

	private Optional<LingotekSettings> settings() {
		return context.settings().getObject(SETTINGS_KEY, LingotekSettings.class);
	}

	@Override
	public boolean isReady() {
		return settings().filter(LingotekSettings::configured).isPresent();
	}

	@Override
	public CompletionStage<Optional<Path>> open() throws PluginException {
		LingotekSettings s = settings().filter(LingotekSettings::configured)
				.orElseThrow(() -> new PluginException(Severity.WARNING,
						"Lingotek isn't set up yet. Enter the server and API key in Extensions > Plugin Settings.",
						null));
		String languageCode = context.user().languageCode();
		if (languageCode == null || languageCode.isBlank()) {
			throw new PluginException(Severity.WARNING,
					"Please, insert a language code in the Provenance window and try again.", null);
		}
		DownloadFromLgkDialog dialog = new DownloadFromLgkDialog(context.mainWindow());
		dialog.open();
		String documentId = dialog.getDocumentId();
		dialog.dispose();
		if (documentId == null || documentId.isBlank()) {
			return CompletableFuture.completedFuture(Optional.empty());
		}
		LingoTekService service = new LingoTekService(s.cmsRoute(), s.apiKey());
		return context.runInBackground("Downloading from Lingotek", () -> {
			try {
				return Optional.of(service.downloadFile(documentId.trim(), languageCode).toPath());
			} catch (LingoTekServiceException e) {
				Severity severity = e.getSeverity() == LingoTekServiceException.SEVERITY_ERROR ? Severity.ERROR
						: Severity.WARNING;
				throw new PluginException(severity, e.getMessage(), e);
			}
		});
	}

	@Override
	public Optional<SettingsPage> createSettingsPage() {
		LingotekSettings current = settings().orElse(new LingotekSettings(null, null));
		JTextField route = new JTextField(current.cmsRoute(), 30);
		JPasswordField key = new JPasswordField(current.apiKey(), 30);
		JPanel panel = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.anchor = GridBagConstraints.WEST;
		c.gridy = 0;
		panel.add(new JLabel("Server URL"), c);
		panel.add(route, c);
		c.gridy = 1;
		panel.add(new JLabel("API key"), c);
		panel.add(key, c);
		return Optional.of(new SettingsPage() {
			@Override
			public JComponent component() {
				return panel;
			}

			@Override
			public void apply() throws PluginException {
				LingotekSettings s = new LingotekSettings(trimToNull(route.getText()),
						trimToNull(new String(key.getPassword())));
				boolean empty = s.cmsRoute() == null && s.apiKey() == null;
				if (!empty && !s.configured()) {
					throw new PluginException(Severity.WARNING, "Fill in both the server URL and the API key, or neither.",
							null);
				}
				if (empty) {
					context.settings().remove(SETTINGS_KEY);
				} else {
					context.settings().putObject(SETTINGS_KEY, s);
				}
			}
		});
	}

	private static String trimToNull(String s) {
		return s == null || s.isBlank() ? null : s.trim();
	}
}
