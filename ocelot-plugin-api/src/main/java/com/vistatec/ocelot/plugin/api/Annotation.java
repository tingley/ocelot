package com.vistatec.ocelot.plugin.api;

import java.util.List;
import java.util.Optional;

/**
 * A span of segment text annotated with linked data. The plain-Java version
 * of the FREME enrichments: Ocelot maps these to ITS markup and to the
 * {@code ex:json-ld} blocks in XLIFF itself, so no RDF library appears in the API.
 * <p>
 * {@code start} and {@code end} are offsets into
 * {@link SegmentSnapshot.Text#plain()}, end exclusive.
 */
public sealed interface Annotation {

	int start();

	int end();

	/**
	 * A named entity (ITS Text Analysis).
	 *
	 * @param entityUri the entity, e.g. a DBpedia resource (its:taIdentRef)
	 * @param classUris entity types (its:taClassRef)
	 * @param confidence 0 to 1 (its:taConfidence), if known
	 * @param properties facts about the entity, e.g. label, abstract, image,
	 *            home page. These were FREME e-Link "link enrichments".
	 */
	record Entity(int start, int end, String entityUri, List<String> classUris,
			Optional<Double> confidence, List<Property> properties) implements Annotation {
		public Entity {
			classUris = List.copyOf(classUris);
			properties = List.copyOf(properties);
		}
	}

	/**
	 * A term (ITS Terminology).
	 *
	 * @param termInfoUri where the term is defined (its:termInfoRef)
	 * @param sourceTerms matching terms in the source language
	 * @param targetTerms equivalents in the target language
	 * @param domain subject field, if known
	 * @param definition definition, if known
	 */
	record Term(int start, int end, String termInfoUri, List<String> sourceTerms,
			List<String> targetTerms, Optional<String> domain, Optional<String> definition)
			implements Annotation {
		public Term {
			sourceTerms = List.copyOf(sourceTerms);
			targetTerms = List.copyOf(targetTerms);
		}
	}

	/**
	 * One fact about an entity: an RDF triple whose subject is the entity.
	 *
	 * @param predicateUri e.g. {@code http://www.w3.org/2000/01/rdf-schema#label}
	 * @param value literal value, or a URI if {@code isUri}
	 * @param isUri whether {@code value} is a resource rather than a literal
	 * @param language BCP 47 language tag of a literal, if it has one
	 */
	record Property(String predicateUri, String value, boolean isUri,
			Optional<String> language) {
	}
}
