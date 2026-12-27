package com.vistatec.ocelot.plugins.samples;

import static org.junit.Assert.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import org.junit.Test;

import com.vistatec.ocelot.plugin.api.Annotation;
import com.vistatec.ocelot.plugin.api.DocumentAccess;
import com.vistatec.ocelot.plugin.api.DocumentInfo;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.ProvenanceInfo;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Text;

public class IssueExportTest {

	private static SegmentSnapshot segment(int number, List<IssueInfo> issues, List<ProvenanceInfo> provenance) {
		return new SegmentSnapshot(number, "u" + number, Optional.empty(), new Text("Hello", "Hello"),
				Optional.of(new Text("Bonjour", "Bonjour")), Optional.empty(), true, true, issues, provenance);
	}

	/** Just enough of a document for the export. */
	private static DocumentAccess document(List<SegmentSnapshot> segments) {
		return new DocumentAccess() {
			public DocumentInfo info() {
				return new DocumentInfo(Path.of("a.xlf"), "a.xlf", "en", "fr", segments.size());
			}
			public List<SegmentSnapshot> segments() {
				return segments;
			}
			public Optional<SegmentSnapshot> segment(int number) {
				return segments.stream().filter(s -> s.number() == number).findFirst();
			}
			public void addAnnotations(int segmentNumber, Side side, List<Annotation> annotations) {
			}
			public void clearAnnotations(int segmentNumber, Side side) {
			}
			public List<Annotation> annotations(int segmentNumber, Side side) {
				return List.of();
			}
			public void proposeTranslation(int segmentNumber, String plainText, String origin) {
			}
			public IssueInfo addIssue(int segmentNumber, IssueInfo issue) {
				return issue;
			}
		};
	}

	@Test
	public void exportsIssuesAndProvenance() {
		IssueInfo issue = new IssueInfo("issue-1", "terminology", "Wrong\tterm\nhere", 50, Optional.of("major"),
				Optional.empty(), true);
		IssueInfo unnamed = new IssueInfo("issue-2", "style", null, 10, Optional.empty(), Optional.empty(), true);
		ProvenanceInfo prov = new ProvenanceInfo("Alex", "Vistatec", null, null, null, null, null);
		String tsv = IssueExport.toTsv(document(List.of(segment(1, List.of(issue, unnamed), List.of()),
				segment(2, List.of(), List.of(prov)), segment(3, List.of(), List.of()))));
		assertEquals("segment\tkind\ttype or person\tseverity or organization\tcomment or tool\n"
				+ "1\tissue\tterminology\tmajor\tWrong term here\n"
				+ "1\tissue\tstyle\t10.0\t\n"
				+ "2\tprovenance\tAlex\tVistatec\t\n", tsv);
	}
}
