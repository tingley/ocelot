package com.vistatec.ocelot.extensions;

import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.its.model.Provenance;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.plugin.api.IssueInfo;
import com.vistatec.ocelot.plugin.api.ProvenanceInfo;
import com.vistatec.ocelot.plugin.api.QualityGrid;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Text;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.segment.model.SegmentVariant;
import com.vistatec.ocelot.segment.model.TextAtom;

/** Converts Ocelot's model to and from the plugin API's records. */
final class Snapshots {
	private Snapshots() {
	}

	static Text text(SegmentVariant v) {
		StringBuilder plain = new StringBuilder();
		for (SegmentAtom atom : v.getAtoms()) {
			if (atom instanceof TextAtom) {
				plain.append(atom.getData());
			}
		}
		return new Text(plain.toString(), v.getDisplayText());
	}

	static SegmentSnapshot segment(OcelotSegment s, Function<LanguageQualityIssue, String> issueIds) {
		List<IssueInfo> issues = s.getLQI().stream()
				.map(lqi -> issue(lqi, issueIds.apply(lqi)))
				.collect(Collectors.toList());
		List<ProvenanceInfo> provenance = s.getProvenance().stream()
				.map(Snapshots::provenance)
				.collect(Collectors.toList());
		return new SegmentSnapshot(s.getSegmentNumber(), s.getTuId(),
				Optional.ofNullable(s.getSegmentId()),
				text(s.getSource()),
				Optional.ofNullable(s.getTarget()).map(Snapshots::text),
				s.hasOriginalTarget() ? Optional.of(text(s.getOriginalTarget())) : Optional.empty(),
				s.isTranslatable(), s.isEditable(), issues, provenance);
	}

	static QualityGrid grid(LQIGridConfiguration grid) {
		List<QualityGrid.Category> categories = grid.getErrorCategories() == null ? List.of()
				: grid.getErrorCategories().stream().map(c -> new QualityGrid.Category(c.getName(), c.getWeight()))
						.toList();
		List<QualityGrid.Severity> severities = grid.getSeverities() == null ? List.of()
				: grid.getSeverities().stream().map(sv -> new QualityGrid.Severity(sv.getName(), sv.getScore()))
						.toList();
		String supplier = grid.getSupplier();
		return new QualityGrid(grid.getName(),
				supplier == null || supplier.isBlank() ? Optional.empty() : Optional.of(supplier),
				grid.getThreshold() != null ? grid.getThreshold() : 0, categories, severities);
	}

	static IssueInfo issue(LanguageQualityIssue lqi, String id) {
		Optional<URI> profile = Optional.empty();
		if (lqi.getProfileReference() != null) {
			try {
				profile = Optional.of(lqi.getProfileReference().toURI());
			} catch (URISyntaxException e) {
				// leave it out
			}
		}
		return new IssueInfo(id, lqi.getType(), lqi.getComment(), lqi.getSeverity(),
				Optional.ofNullable(lqi.getSeverityName()), profile, lqi.isEnabled());
	}

	static LanguageQualityIssue toLqi(IssueInfo issue) {
		LanguageQualityIssue lqi = new LanguageQualityIssue();
		lqi.setType(issue.type());
		lqi.setComment(issue.comment());
		lqi.setSeverity(issue.severity());
		lqi.setSeverityName(issue.severityName().orElse(null));
		lqi.setEnabled(issue.enabled());
		if (issue.profileReference().isPresent()) {
			try {
				lqi.setProfileReference(issue.profileReference().get().toURL());
			} catch (MalformedURLException | IllegalArgumentException e) {
				throw new IllegalArgumentException("Profile reference must be an absolute URL: "
						+ issue.profileReference().get(), e);
			}
		}
		return lqi;
	}

	static ProvenanceInfo provenance(Provenance p) {
		return new ProvenanceInfo(p.getPerson(), p.getOrg(), p.getTool(), p.getRevPerson(),
				p.getRevOrg(), p.getRevTool(), p.getProvRef());
	}
}
