package com.vistatec.ocelot.extensions;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.vistatec.ocelot.its.model.EnrichmentMetaData;
import com.vistatec.ocelot.its.model.TerminologyMetaData;
import com.vistatec.ocelot.its.model.TextAnalysisMetaData;
import com.vistatec.ocelot.jsonld.RdfGraph;
import com.vistatec.ocelot.jsonld.Triple;
import com.vistatec.ocelot.plugin.api.Annotation;
import com.vistatec.ocelot.plugin.api.SegmentSnapshot.Side;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.enrichment.ELinkEnrichmentsConstants;
import com.vistatec.ocelot.segment.model.enrichment.Enrichment;
import com.vistatec.ocelot.segment.model.enrichment.EntityEnrichment;
import com.vistatec.ocelot.segment.model.enrichment.LinkEnrichment;
import com.vistatec.ocelot.segment.model.enrichment.TerminologyEnrichment;

/**
 * Converts between the plugin API's {@link Annotation}s and Ocelot's
 * enrichments, with the ITS metadata that goes with them. API offsets index
 * the plain text (no tags); enrichments keep offsets into the display text too.
 */
final class Annotations {

	private Annotations() {
	}

	/** What adding one annotation changed, so it can be undone. */
	record Added(List<Enrichment> enrichments, Object metadata) {
	}

	/** The annotatorsRef recorded for a plugin's annotations. */
	static String annotatorRef(String pluginId) {
		return "urn:ocelot-plugin:" + pluginId;
	}

	/**
	 * Adds an annotation to one side of a segment: its enrichments, and the ITS
	 * Text Analysis or Terminology metadata for it (unless the segment has
	 * equal metadata already). Enrichments equal to ones already there are not
	 * added, so undoing this never removes what was there before.
	 */
	static Added add(OcelotSegment segment, Side side, BaseSegmentVariant variant,
			Annotation annotation, String pluginId, String language) {
		String plain = variant.getPlainText();
		if (annotation.start() < 0 || annotation.start() > annotation.end()
				|| annotation.end() > plain.length()) {
			throw new IllegalArgumentException("Annotation " + annotation.start() + "-"
					+ annotation.end() + " is outside the text (length " + plain.length() + ")");
		}
		int displayStart = variant.plainToDisplayOffset(annotation.start(), true);
		int displayEnd = Math.max(displayStart, variant.plainToDisplayOffset(annotation.end(), false));
		String covered = plain.substring(annotation.start(), annotation.end());
		String segPart = side == Side.TARGET ? EnrichmentMetaData.TARGET : EnrichmentMetaData.SOURCE;
		String annotator = annotatorRef(pluginId);

		List<Enrichment> enrichments = new ArrayList<>();
		Object metadata;
		if (annotation instanceof Annotation.Entity entity) {
			EntityEnrichment enrichment = new EntityEnrichment(entity.entityUri());
			enrichment.setAnnotatorRef(annotator);
			enrichments.add(enrichment);
			if (!entity.properties().isEmpty()) {
				LinkEnrichment link = new LinkEnrichment(displayStart, displayEnd, language);
				List<Triple> triples = toTriples(entity.entityUri(), entity.properties());
				ELinkEnrichmentsConstants.fillLinkEnrichment(link, new RdfGraph(triples),
						entity.entityUri());
				// Keep every property the plugin gave, not just the ones shown.
				link.setSourceTriples(triples);
				enrichments.add(link);
			}
			TextAnalysisMetaData ta = new TextAnalysisMetaData();
			ta.setEntity(covered);
			ta.setSegPart(segPart);
			ta.setTaIdentRef(entity.entityUri());
			ta.setTaClassRef(entity.classUris().isEmpty() ? null : entity.classUris().get(0));
			ta.setTaConfidence(entity.confidence().orElse(null));
			ta.setTaAnnotatorsRef(annotator);
			segment.addTextAnalysis(ta);
			metadata = ta;
		} else {
			Annotation.Term term = (Annotation.Term) annotation;
			TerminologyEnrichment enrichment = new TerminologyEnrichment();
			enrichment.setSourceTermList(new ArrayList<>(term.sourceTerms()));
			enrichment.setTargetTermList(new ArrayList<>(term.targetTerms()));
			enrichment.setSense(term.domain().orElse(null));
			enrichment.setDefinition(term.definition().orElse(null));
			enrichment.setTermInfoRef(term.termInfoUri());
			enrichment.setAnnotator(annotator);
			enrichments.add(enrichment);
			TerminologyMetaData tm = new TerminologyMetaData();
			tm.setTerm(covered);
			tm.setSegPart(segPart);
			tm.setTermSource(enrichment.getSourceTerm());
			tm.setTermTarget(enrichment.getTargetTerm());
			tm.setSense(enrichment.getSense());
			tm.setAnnotatorsRef(annotator);
			if (segment.getTerms().contains(tm)) {
				metadata = null;
			} else {
				segment.addTerm(tm);
				metadata = tm;
			}
		}

		List<Enrichment> added = new ArrayList<>();
		for (Enrichment e : enrichments) {
			e.setOffsetStartIdx(displayStart);
			e.setOffsetEndIdx(displayEnd);
			if (variant.getEnirchments() == null || !variant.getEnirchments().contains(e)) {
				variant.addEnrichment(e);
				added.add(e);
			}
		}
		return new Added(added, metadata);
	}

	/** Undoes {@link #add}. */
	static void remove(OcelotSegment segment, BaseSegmentVariant variant, Added added) {
		for (Enrichment e : added.enrichments()) {
			variant.removeEnrichment(e);
		}
		if (added.metadata() instanceof TextAnalysisMetaData ta) {
			segment.removeTextAnalysis(ta);
		} else if (added.metadata() instanceof TerminologyMetaData tm) {
			segment.removeTerm(tm);
		}
	}

	/** The annotations on one side of a segment, from any source. */
	static List<Annotation> read(OcelotSegment segment, Side side, BaseSegmentVariant variant) {
		List<Annotation> annotations = new ArrayList<>();
		if (variant.getEnirchments() == null) {
			return annotations;
		}
		String segPart = side == Side.TARGET ? EnrichmentMetaData.TARGET : EnrichmentMetaData.SOURCE;
		for (Enrichment e : variant.getEnirchments()) {
			if (e.isDisabled()) {
				continue;
			}
			if (e instanceof EntityEnrichment entity) {
				TextAnalysisMetaData ta = findTextAnalysis(segment, segPart, entity.getEntityURL());
				annotations.add(new Annotation.Entity(e.getOffsetNoTagsStartIdx(),
						e.getOffsetNoTagsEndIdx(), entity.getEntityURL(),
						ta != null && ta.getTaClassRef() != null ? List.of(ta.getTaClassRef()) : List.of(),
						Optional.ofNullable(ta != null ? ta.getTaConfidence() : null),
						properties(variant, entity)));
			} else if (e instanceof TerminologyEnrichment term) {
				annotations.add(new Annotation.Term(e.getOffsetNoTagsStartIdx(), e.getOffsetNoTagsEndIdx(),
						term.getTermInfoRef(), orEmpty(term.getSourceTermList()),
						orEmpty(term.getTargetTermList()), Optional.ofNullable(term.getSense()),
						Optional.ofNullable(term.getDefinition())));
			}
		}
		annotations.sort((a, b) -> a.start() != b.start() ? Integer.compare(a.start(), b.start())
				: Integer.compare(a.end(), b.end()));
		return annotations;
	}

	private static List<String> orEmpty(List<String> list) {
		return list == null ? List.of() : list;
	}

	private static TextAnalysisMetaData findTextAnalysis(OcelotSegment segment, String segPart, String uri) {
		for (TextAnalysisMetaData ta : segment.getTextAnalysis()) {
			if (uri.equals(ta.getTaIdentRef()) && segPart.equals(ta.getSegPart())) {
				return ta;
			}
		}
		return null;
	}

	/** The properties of the link enrichment for the same entity and span, if any. */
	private static List<Annotation.Property> properties(BaseSegmentVariant variant, EntityEnrichment entity) {
		List<Annotation.Property> properties = new ArrayList<>();
		for (Enrichment e : variant.getEnirchments()) {
			if (e instanceof LinkEnrichment link && entity.getEntityURL().equals(link.getReferenceEntity())
					&& link.getOffsetStartIdx() == entity.getOffsetStartIdx()
					&& link.getOffsetEndIdx() == entity.getOffsetEndIdx()) {
				for (Triple t : link.getPropertyTriples()) {
					if (t.subject().equals(entity.getEntityURL())) {
						properties.add(new Annotation.Property(t.predicate(), t.object().value(),
								t.object().isIri(), t.object().hasLanguage()
										? Optional.of(t.object().language()) : Optional.empty()));
					}
				}
			}
		}
		return properties;
	}

	private static List<Triple> toTriples(String subject, List<Annotation.Property> properties) {
		List<Triple> triples = new ArrayList<>();
		for (Annotation.Property p : properties) {
			triples.add(new Triple(subject, p.predicateUri(), p.isUri() ? Triple.Node.iri(p.value())
					: Triple.Node.literal(p.value(), p.language().orElse(null))));
		}
		return triples;
	}
}
