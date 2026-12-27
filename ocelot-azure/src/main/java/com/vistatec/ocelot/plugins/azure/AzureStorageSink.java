package com.vistatec.ocelot.plugins.azure;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Path;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.pf4j.Extension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.plugin.api.DocumentInfo;
import com.vistatec.ocelot.plugin.api.DocumentSink;
import com.vistatec.ocelot.plugin.api.PluginContext;
import com.vistatec.ocelot.plugin.api.PluginException;
import com.vistatec.ocelot.plugin.api.PluginException.Severity;
import com.vistatec.ocelot.plugin.api.SettingsPage;

/**
 * File &gt; Save To &gt; Azure Storage: uploads the document to blob storage
 * and queues a message announcing it.
 */
@Extension
public class AzureStorageSink implements DocumentSink {
	private static final Logger LOG = LoggerFactory.getLogger(AzureStorageSink.class);
	static final String SETTINGS_KEY = "connection";

	private PluginContext context;

	@Override
	public String displayName() {
		return "Azure Storage";
	}

	@Override
	public void init(PluginContext context) {
		this.context = context;
	}

	private Optional<AzureSettings> settings() {
		return context.settings().getObject(SETTINGS_KEY, AzureSettings.class);
	}

	@Override
	public boolean isReady() {
		return settings().filter(AzureSettings::configured).isPresent();
	}

	@Override
	public CompletionStage<?> save(Path savedCopy, DocumentInfo document) throws PluginException {
		AzureSettings s = settings().filter(AzureSettings::configured)
				.orElseThrow(() -> new PluginException(Severity.WARNING,
						"Azure Storage isn't set up yet. Enter the connection details in Extensions > Plugin Settings.",
						null));
		String fileName = document.displayName();
		return context.runInBackground("Saving to Azure", () -> {
			AzureStorageService service = new AzureStorageService(s.sas(), s.blobEndpoint(), s.queueEndpoint());
			String fileId = UUID.randomUUID().toString();
			if (!service.uploadFileToBlobStorage(savedCopy.toString(), "unprocessed", fileId, fileName)) {
				throw new PluginException("An error has occurred while saving the document to Azure. "
						+ "Please, try again.");
			}
			LOG.debug("File with id {} was uploaded to blob storage", fileId);
			String json = Util.serializeToJson(Util.getPostUploadRequest(fileId));
			if (!service.sendMessageToPostUploadQueue(json)) {
				// As before: the upload itself worked, so this is only logged.
				LOG.error("No message sent to Storage queue for file {}", fileId);
			}
			return null;
		}).thenRun(() -> SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(context.mainWindow(),
				"File successfully saved to Azure.", "Save to Azure", JOptionPane.INFORMATION_MESSAGE)));
	}

	@Override
	public Optional<SettingsPage> createSettingsPage() {
		AzureSettings current = settings().orElse(new AzureSettings(null, null, null));
		JPasswordField sas = new JPasswordField(current.sas(), 30);
		JTextField blob = new JTextField(current.blobEndpoint(), 30);
		JTextField queue = new JTextField(current.queueEndpoint(), 30);
		JPanel panel = new JPanel(new GridBagLayout());
		GridBagConstraints c = new GridBagConstraints();
		c.insets = new Insets(4, 4, 4, 4);
		c.anchor = GridBagConstraints.WEST;
		c.gridy = 0;
		panel.add(new JLabel("SAS token"), c);
		panel.add(sas, c);
		c.gridy = 1;
		panel.add(new JLabel("Blob endpoint"), c);
		panel.add(blob, c);
		c.gridy = 2;
		panel.add(new JLabel("Queue endpoint"), c);
		panel.add(queue, c);
		return Optional.of(new SettingsPage() {
			@Override
			public JComponent component() {
				return panel;
			}

			@Override
			public void apply() throws PluginException {
				AzureSettings s = new AzureSettings(trimToNull(new String(sas.getPassword())),
						trimToNull(blob.getText()), trimToNull(queue.getText()));
				if (!s.empty() && !s.configured()) {
					throw new PluginException(Severity.WARNING, "Fill in all three fields, or none.", null);
				}
				if (s.empty()) {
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
