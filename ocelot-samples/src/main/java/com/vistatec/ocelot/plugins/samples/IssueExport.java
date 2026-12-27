package com.vistatec.ocelot.plugins.samples;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;

import org.pf4j.Extension;

import com.vistatec.ocelot.plugin.api.ActionProvider;
import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.PluginAction;
import com.vistatec.ocelot.plugin.api.PluginContext;
import com.vistatec.ocelot.plugin.api.PluginException;
import com.vistatec.ocelot.plugin.api.ProvenanceInfo;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;

/**
 * Exports the open document's quality issues and provenance as a
 * tab-separated file: an {@link ActionProvider}, which adds a menu item.
 * (This replaces the sample of the old {@code ITSPlugin} type, whose plugins
 * received the same data from an "Export Data" button.)
 */
@Extension
public class IssueExport implements ActionProvider {

	private PluginContext context;

	@Override
	public String displayName() {
		return "Sample issue export";
	}

	@Override
	public void init(PluginContext context) {
		this.context = context;
	}

	@Override
	public List<PluginAction> actions() {
		// Menus are rebuilt each time they open, so the enabled state is current.
		return List.of(new PluginAction("Export Issues and Provenance...", this::export,
				() -> context.document().isPresent()));
	}

	private void export() throws PluginException {
		DocumentAccess document = context.document()
				.orElseThrow(() -> new PluginException("Open a document first."));
		JFileChooser chooser = new JFileChooser();
		chooser.setSelectedFile(Path.of(document.info().displayName() + ".issues.tsv").toFile());
		if (chooser.showSaveDialog(context.mainWindow()) != JFileChooser.APPROVE_OPTION) {
			return;
		}
		Path out = chooser.getSelectedFile().toPath();
		try {
			Files.writeString(out, toTsv(document), StandardCharsets.UTF_8);
		} catch (IOException e) {
			throw new PluginException(PluginException.Severity.ERROR, "Couldn't write " + out, e);
		}
		JOptionPane.showMessageDialog(context.mainWindow(), "Exported to " + out, displayName(),
				JOptionPane.INFORMATION_MESSAGE);
	}

	/**
	 * One line per issue and per provenance record, after a header. Snapshots
	 * are read-only copies, so this can also run in the background.
	 */
	static String toTsv(DocumentAccess document) {
		StringBuilder tsv = new StringBuilder("segment\tkind\ttype or person\tseverity or organization\tcomment or tool\n");
		for (SegmentSnapshot segment : document.segments()) {
			for (IssueInfo issue : segment.issues()) {
				line(tsv, segment.number(), "issue", issue.type(),
						issue.severityName().orElse(String.valueOf(issue.severity())), issue.comment());
			}
			for (ProvenanceInfo prov : segment.provenance()) {
				line(tsv, segment.number(), "provenance", prov.person(), prov.organization(), prov.tool());
			}
		}
		return tsv.toString();
	}

	private static void line(StringBuilder tsv, int segment, String kind, String... fields) {
		tsv.append(segment).append('\t').append(kind);
		for (String f : fields) {
			tsv.append('\t').append(f == null ? "" : f.replaceAll("[\t\r\n]+", " "));
		}
		tsv.append('\n');
	}
}
