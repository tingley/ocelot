package com.vistatec.ocelot.jsonld;

import java.util.Objects;

/**
 * An RDF statement. Subjects are IRIs or blank nodes ({@code _:label}); the
 * object is a {@link Node}.
 */
public record Triple(String subject, String predicate, Node object) {

	public static final String XSD = "http://www.w3.org/2001/XMLSchema#";
	public static final String XSD_STRING = XSD + "string";
	public static final String RDF_TYPE = "http://www.w3.org/1999/02/22-rdf-syntax-ns#type";
	public static final String RDF_LANG_STRING = "http://www.w3.org/1999/02/22-rdf-syntax-ns#langString";

	public Triple {
		Objects.requireNonNull(subject, "subject");
		Objects.requireNonNull(predicate, "predicate");
		Objects.requireNonNull(object, "object");
	}

	/** A statement whose object is an IRI (or blank node). */
	public static Triple iri(String subject, String predicate, String object) {
		return new Triple(subject, predicate, Node.iri(object));
	}

	/** A statement whose object is a string literal, with a language tag if not null or empty. */
	public static Triple literal(String subject, String predicate, String value, String language) {
		return new Triple(subject, predicate, Node.literal(value, language));
	}

	public static boolean isBlank(String iri) {
		return iri.startsWith("_:");
	}

	/**
	 * The object of a statement: an IRI, a blank node, or a literal.
	 *
	 * @param value the IRI, or the literal's lexical form
	 * @param isIri whether this is an IRI or blank node rather than a literal
	 * @param language a literal's language tag, lower-cased, or "" if none
	 * @param datatype a literal's datatype IRI; {@link #XSD_STRING} for a plain
	 *            string and {@link #RDF_LANG_STRING} when it has a language
	 */
	public record Node(String value, boolean isIri, String language, String datatype) {

		public Node {
			Objects.requireNonNull(value, "value");
			if (isIri) {
				language = "";
				datatype = null;
			} else {
				language = language == null ? "" : language.toLowerCase(java.util.Locale.ROOT);
				if (!language.isEmpty()) {
					datatype = RDF_LANG_STRING;
				} else if (datatype == null || datatype.equals(RDF_LANG_STRING)) {
					datatype = XSD_STRING;
				}
			}
		}

		public static Node iri(String iri) {
			return new Node(iri, true, null, null);
		}

		public static Node literal(String value, String language) {
			return new Node(value, false, language, null);
		}

		public static Node typed(String value, String datatype) {
			return new Node(value, false, null, datatype);
		}

		public boolean isLiteral() {
			return !isIri;
		}

		public boolean hasLanguage() {
			return !language.isEmpty();
		}

		@Override
		public String toString() {
			if (isIri) {
				return Triple.isBlank(value) ? value : "<" + value + ">";
			}
			String quoted = '"' + value.replace("\\", "\\\\").replace("\"", "\\\"") + '"';
			if (hasLanguage()) {
				return quoted + "@" + language;
			}
			return datatype.equals(XSD_STRING) ? quoted : quoted + "^^<" + datatype + ">";
		}
	}

	@Override
	public String toString() {
		String s = Triple.isBlank(subject) ? subject : "<" + subject + ">";
		return s + " <" + predicate + "> " + object + " .";
	}
}
