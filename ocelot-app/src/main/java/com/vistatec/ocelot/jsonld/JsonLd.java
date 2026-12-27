package com.vistatec.ocelot.jsonld;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Reads and writes the JSON-LD that Ocelot (and FREME) embed in XLIFF as
 * {@code <ex:json-ld>}, without an RDF library.
 * <p>
 * The reader handles the subset of JSON-LD 1.0 those blocks use, and a little
 * more: a local {@code @context} (an object, or an array of objects) with
 * prefixes, terms, {@code @vocab}, {@code @language} and {@code @type}
 * coercion; {@code @graph}; node objects with {@code @id} and {@code @type},
 * nested or not; value objects; strings, numbers and booleans. Anything else
 * (remote contexts, {@code @list}, {@code @reverse}, language or index maps,
 * named graphs, {@code @base}) is rejected with a {@link JsonLdException}
 * rather than read approximately, so a caller can leave the block alone
 * instead of rewriting it with data missing. Relative IRIs are kept as they
 * are, since the blocks have no base IRI.
 * <p>
 * The writer produces compact JSON-LD: a context mapping short terms to
 * predicate IRIs, and a {@code @graph} with one node per subject.
 */
public final class JsonLd {

	private static final ObjectMapper MAPPER = new ObjectMapper();

	private JsonLd() {
	}

	// ---------------------------------------------------------------- reading

	/** Reads a JSON-LD document into triples, in document order. */
	public static List<Triple> read(String json) throws JsonLdException {
		JsonNode root;
		try {
			root = MAPPER.readTree(json);
		} catch (JsonProcessingException e) {
			throw new JsonLdException("Not valid JSON: " + e.getOriginalMessage(), e);
		}
		if (root == null || root.isMissingNode()) {
			throw new JsonLdException("Empty JSON-LD");
		}
		Reader reader = new Reader();
		reader.readTop(root, new Context());
		return reader.triples;
	}

	/** One term definition from a context. */
	private record Term(String iri, String type, boolean hasLanguage, String language) {
	}

	/** An active context: immutable once built, so nested contexts copy it. */
	private static final class Context {
		final Map<String, Term> terms;
		final String vocab;
		final String language;

		Context() {
			this(new HashMap<>(), null, null);
		}

		Context(Map<String, Term> terms, String vocab, String language) {
			this.terms = terms;
			this.vocab = vocab;
			this.language = language;
		}

		/** The context after applying a local {@code @context} value. */
		Context with(JsonNode local) throws JsonLdException {
			Context ctx = this;
			if (local.isArray()) {
				for (JsonNode item : local) {
					ctx = ctx.with(item);
				}
				return ctx;
			}
			if (local.isNull()) {
				return new Context();
			}
			if (local.isTextual()) {
				throw new JsonLdException("Remote contexts are not supported: " + local.asText());
			}
			if (!local.isObject()) {
				throw new JsonLdException("Invalid @context: " + local);
			}
			Map<String, Term> terms = new HashMap<>(ctx.terms);
			String vocab = ctx.vocab;
			String language = ctx.language;
			if (local.has("@base")) {
				throw new JsonLdException("@base is not supported");
			}
			if (local.has("@vocab")) {
				JsonNode v = local.get("@vocab");
				vocab = v.isNull() ? null : ctx.expand(v.asText(), true);
			}
			if (local.has("@language")) {
				JsonNode l = local.get("@language");
				language = l.isNull() ? null : l.asText();
			}
			Context partial = new Context(terms, vocab, language);
			// Terms may refer to each other (prefixes), in any order.
			Map<String, JsonNode> pending = new LinkedHashMap<>();
			for (Iterator<Map.Entry<String, JsonNode>> it = local.fields(); it.hasNext();) {
				Map.Entry<String, JsonNode> e = it.next();
				if (!e.getKey().startsWith("@")) {
					pending.put(e.getKey(), e.getValue());
				}
			}
			for (String key : new ArrayList<>(pending.keySet())) {
				partial.define(key, pending, new HashSet<>());
			}
			return partial;
		}

		private void define(String key, Map<String, JsonNode> pending, Set<String> defining)
				throws JsonLdException {
			JsonNode def = pending.get(key);
			if (def == null) {
				return; // already defined, or not in this context
			}
			if (!defining.add(key)) {
				throw new JsonLdException("Cyclic term definition: " + key);
			}
			// Define any terms this one's IRIs use as prefixes first.
			for (String ref : referencedTerms(key, def)) {
				if (!ref.equals(key)) {
					define(ref, pending, defining);
				}
			}
			pending.remove(key);
			if (def.isNull()) {
				terms.put(key, null);
				return;
			}
			String id;
			String type = null;
			boolean hasLanguage = false;
			String language = null;
			if (def.isTextual()) {
				id = def.asText();
			} else if (def.isObject()) {
				for (Iterator<String> names = def.fieldNames(); names.hasNext();) {
					String name = names.next();
					if (!name.equals("@id") && !name.equals("@type") && !name.equals("@language")
							&& !(name.equals("@container") && def.get(name).asText().equals("@set"))) {
						throw new JsonLdException("Unsupported in the definition of " + key + ": " + name);
					}
				}
				JsonNode idNode = def.get("@id");
				id = idNode == null || idNode.isNull() ? null : idNode.asText();
				if (def.has("@type")) {
					String t = def.get("@type").asText();
					type = t.equals("@id") || t.equals("@vocab") ? t : expand(t, true);
					if (t.equals("@json")) {
						throw new JsonLdException("@json values are not supported");
					}
				}
				if (def.has("@language")) {
					hasLanguage = true;
					language = def.get("@language").isNull() ? null : def.get("@language").asText();
				}
			} else {
				throw new JsonLdException("Invalid definition of " + key + ": " + def);
			}
			String iri;
			if (id != null) {
				iri = id.startsWith("@") ? id : expand(id, true);
			} else if (key.contains(":")) {
				iri = expand(key, true);
			} else if (vocab != null) {
				iri = vocab + key;
			} else {
				throw new JsonLdException("Term " + key + " has no IRI");
			}
			terms.put(key, new Term(iri, type, hasLanguage, language));
		}

		private static List<String> referencedTerms(String key, JsonNode def) {
			List<String> refs = new ArrayList<>();
			addPrefix(refs, key);
			if (def.isTextual()) {
				refs.add(def.asText());
				addPrefix(refs, def.asText());
			} else if (def.isObject()) {
				for (String field : new String[] { "@id", "@type" }) {
					if (def.hasNonNull(field)) {
						refs.add(def.get(field).asText());
						addPrefix(refs, def.get(field).asText());
					}
				}
			}
			return refs;
		}

		private static void addPrefix(List<String> refs, String value) {
			int colon = value.indexOf(':');
			if (colon > 0) {
				refs.add(value.substring(0, colon));
			}
		}

		/**
		 * Expands a term, compact IRI or IRI. With {@code vocab}, terms and
		 * {@code @vocab} apply (property names, types); without, the value is an
		 * {@code @id}. Returns null when a vocab-relative name can't be expanded.
		 */
		String expand(String value, boolean vocab) {
			if (value.startsWith("@")) {
				return value;
			}
			if (vocab && terms.containsKey(value)) {
				Term t = terms.get(value);
				return t == null ? null : t.iri();
			}
			int colon = value.indexOf(':');
			if (colon > 0) {
				String prefix = value.substring(0, colon);
				String suffix = value.substring(colon + 1);
				if (prefix.equals("_") || suffix.startsWith("//")) {
					return value; // blank node, or an absolute IRI like http://
				}
				Term t = terms.get(prefix);
				if (t != null && !t.iri().startsWith("@")) {
					return t.iri() + suffix;
				}
				return value;
			}
			if (vocab) {
				return this.vocab != null ? this.vocab + value : null;
			}
			return value;
		}
	}

	private static final class Reader {
		final List<Triple> triples = new ArrayList<>();
		int blankCount = 0;

		void readTop(JsonNode root, Context ctx) throws JsonLdException {
			if (root.isArray()) {
				for (JsonNode item : root) {
					readTop(item, ctx);
				}
				return;
			}
			if (!root.isObject()) {
				throw new JsonLdException("Expected a JSON object or array, got: " + root.getNodeType());
			}
			if (root.has("@context")) {
				ctx = ctx.with(root.get("@context"));
			}
			if (root.has("@graph")) {
				for (Iterator<String> names = root.fieldNames(); names.hasNext();) {
					String name = names.next();
					if (!name.equals("@context") && !name.equals("@graph")) {
						throw new JsonLdException("Named graphs are not supported (" + name + " next to @graph)");
					}
				}
				JsonNode graph = root.get("@graph");
				for (JsonNode node : graph.isArray() ? graph : List.of(graph)) {
					if (!node.isObject()) {
						throw new JsonLdException("Expected a node object in @graph, got: " + node);
					}
					readNode(node, ctx);
				}
			} else {
				readNode(root, ctx);
			}
		}

		/** Reads a node object; returns its subject. */
		String readNode(JsonNode node, Context ctx) throws JsonLdException {
			if (node.has("@context")) {
				ctx = ctx.with(node.get("@context"));
			}
			String subject;
			if (node.hasNonNull("@id")) {
				subject = ctx.expand(node.get("@id").asText(), false);
			} else {
				subject = "_:b" + blankCount++;
			}
			for (Iterator<Map.Entry<String, JsonNode>> it = node.fields(); it.hasNext();) {
				Map.Entry<String, JsonNode> e = it.next();
				String key = e.getKey();
				JsonNode value = e.getValue();
				if (key.equals("@id") || key.equals("@context")) {
					continue;
				}
				if (key.equals("@type")) {
					for (JsonNode t : value.isArray() ? value : List.of(value)) {
						String type = ctx.expand(t.asText(), true);
						if (type != null) {
							triples.add(Triple.iri(subject, Triple.RDF_TYPE, type));
						}
					}
					continue;
				}
				if (key.startsWith("@")) {
					throw new JsonLdException("Unsupported keyword: " + key);
				}
				String predicate = ctx.expand(key, true);
				if (predicate == null) {
					continue; // not mapped to an IRI: JSON-LD drops it
				}
				if (predicate.startsWith("@")) {
					throw new JsonLdException("Keyword aliases are not supported: " + key);
				}
				if (Triple.isBlank(predicate)) {
					throw new JsonLdException("Blank node predicates are not supported: " + key);
				}
				Term term = ctx.terms.get(key);
				readValues(subject, predicate, term, value, ctx);
			}
			return subject;
		}

		void readValues(String subject, String predicate, Term term, JsonNode value, Context ctx)
				throws JsonLdException {
			if (value.isArray()) {
				for (JsonNode item : value) {
					readValues(subject, predicate, term, item, ctx);
				}
				return;
			}
			Triple.Node object = toObject(term, value, ctx);
			if (object != null) {
				triples.add(new Triple(subject, predicate, object));
			}
		}

		Triple.Node toObject(Term term, JsonNode value, Context ctx) throws JsonLdException {
			String coerce = term == null ? null : term.type();
			if (value.isNull()) {
				return null;
			}
			if (value.isObject()) {
				if (value.has("@value")) {
					return valueObject(value, ctx);
				}
				for (String unsupported : new String[] { "@list", "@set", "@reverse", "@graph", "@included" }) {
					if (value.has(unsupported)) {
						throw new JsonLdException("Unsupported keyword: " + unsupported);
					}
				}
				if (value.size() == 1 && value.has("@id")) {
					return Triple.Node.iri(ctx.expand(value.get("@id").asText(), false));
				}
				// Any other object is a node, nested (language and index maps are
				// rejected when the context is read, so it can't be one of those).
				return Triple.Node.iri(readNode(value, ctx));
			}
			if (value.isTextual()) {
				String text = value.asText();
				if ("@id".equals(coerce)) {
					return Triple.Node.iri(ctx.expand(text, false));
				}
				if ("@vocab".equals(coerce)) {
					String iri = ctx.expand(text, true);
					return Triple.Node.iri(iri != null ? iri : text);
				}
				if (coerce != null) {
					return Triple.Node.typed(text, coerce);
				}
				String language = term != null && term.hasLanguage() ? term.language() : ctx.language;
				return Triple.Node.literal(text, language);
			}
			if (value.isBoolean()) {
				return Triple.Node.typed(value.asText(), coerceOr(coerce, Triple.XSD + "boolean"));
			}
			if (value.isNumber()) {
				return number(value, coerce);
			}
			throw new JsonLdException("Unexpected value: " + value);
		}

		Triple.Node valueObject(JsonNode value, Context ctx) throws JsonLdException {
			JsonNode v = value.get("@value");
			if (v.isNull()) {
				return null;
			}
			for (Iterator<String> names = value.fieldNames(); names.hasNext();) {
				String name = names.next();
				if (!name.equals("@value") && !name.equals("@language") && !name.equals("@type")
						&& !name.equals("@index")) {
					throw new JsonLdException("Unexpected key in a value object: " + name);
				}
			}
			String type = value.hasNonNull("@type") ? ctx.expand(value.get("@type").asText(), true) : null;
			if ("@json".equals(type)) {
				throw new JsonLdException("@json values are not supported");
			}
			if (v.isTextual()) {
				if (type != null) {
					return Triple.Node.typed(v.asText(), type);
				}
				String language = value.hasNonNull("@language") ? value.get("@language").asText() : null;
				return Triple.Node.literal(v.asText(), language);
			}
			if (v.isBoolean()) {
				return Triple.Node.typed(v.asText(), coerceOr(type, Triple.XSD + "boolean"));
			}
			if (v.isNumber()) {
				return number(v, type);
			}
			throw new JsonLdException("Invalid @value: " + v);
		}

		private static String coerceOr(String coerce, String fallback) {
			return coerce == null || coerce.startsWith("@") ? fallback : coerce;
		}

		/** Numbers become typed literals in canonical form, as JSON-LD's toRdf does. */
		private static Triple.Node number(JsonNode n, String coerce) {
			String datatype = coerce == null || coerce.startsWith("@") ? null : coerce;
			BigDecimal d = n.decimalValue();
			boolean integral = n.isIntegralNumber()
					|| (d.stripTrailingZeros().scale() <= 0 && d.abs().compareTo(BigDecimal.TEN.pow(21)) < 0);
			if (integral && (datatype == null || datatype.equals(Triple.XSD + "integer"))) {
				return Triple.Node.typed(d.toBigInteger().toString(), Triple.XSD + "integer");
			}
			if (datatype == null) {
				datatype = Triple.XSD + "double";
			}
			return Triple.Node.typed(canonicalDouble(n.doubleValue()), datatype);
		}

		/** xsd:double's canonical form, e.g. 1.1E0 or 5.3E2. */
		static String canonicalDouble(double d) {
			if (d == 0) {
				return "0.0E0";
			}
			String s = String.format(java.util.Locale.ROOT, "%.15E", d);
			int e = s.indexOf('E');
			String mantissa = s.substring(0, e).replaceAll("0+$", "");
			if (mantissa.endsWith(".")) {
				mantissa += "0";
			}
			int exponent = Integer.parseInt(s.substring(e + 1));
			return mantissa + "E" + exponent;
		}
	}

	// ---------------------------------------------------------------- writing

	/**
	 * Writes triples as compact JSON-LD on one line. Each predicate gets a short
	 * term (the end of its IRI) when that's unambiguous, otherwise its full IRI is
	 * the key. IRI objects are written as {@code {"@id": ...}}, so no type
	 * coercion is needed to read them back.
	 */
	public static String write(Collection<Triple> triples) {
		JsonNodeFactory f = JsonNodeFactory.instance;
		Map<String, String> termForPredicate = chooseTerms(triples);

		ObjectNode context = f.objectNode();
		termForPredicate.forEach((predicate, term) -> {
			if (!term.equals(predicate)) {
				context.put(term, predicate);
			}
		});

		Map<String, Map<String, List<Triple.Node>>> bySubject = new LinkedHashMap<>();
		for (Triple t : triples) {
			bySubject.computeIfAbsent(t.subject(), s -> new LinkedHashMap<>())
					.computeIfAbsent(t.predicate(), p -> new ArrayList<>())
					.add(t.object());
		}
		ArrayNode graph = f.arrayNode();
		bySubject.forEach((subject, properties) -> {
			ObjectNode node = graph.addObject();
			node.put("@id", subject);
			properties.forEach((predicate, objects) -> {
				if (predicate.equals(Triple.RDF_TYPE) && objects.stream().allMatch(Triple.Node::isIri)) {
					putValues(node, "@type", objects.stream().map(o -> (JsonNode) f.textNode(o.value())).toList());
				} else {
					putValues(node, termForPredicate.get(predicate),
							objects.stream().map(JsonLd::toJson).toList());
				}
			});
		});

		ObjectNode root = f.objectNode();
		if (!context.isEmpty()) {
			root.set("@context", context);
		}
		root.set("@graph", graph);
		try {
			return MAPPER.writeValueAsString(root);
		} catch (JsonProcessingException e) {
			throw new IllegalStateException(e); // can't happen for a tree of plain nodes
		}
	}

	private static void putValues(ObjectNode node, String key, List<JsonNode> values) {
		if (values.size() == 1) {
			node.set(key, values.get(0));
		} else {
			node.putArray(key).addAll(values);
		}
	}

	private static JsonNode toJson(Triple.Node object) {
		JsonNodeFactory f = JsonNodeFactory.instance;
		if (object.isIri()) {
			return f.objectNode().put("@id", object.value());
		}
		if (object.hasLanguage()) {
			return f.objectNode().put("@value", object.value()).put("@language", object.language());
		}
		if (object.datatype().equals(Triple.XSD_STRING)) {
			return f.textNode(object.value());
		}
		return f.objectNode().put("@value", object.value()).put("@type", object.datatype());
	}

	/** Predicate IRI to the key used for it: a short term, or the IRI itself. */
	private static Map<String, String> chooseTerms(Collection<Triple> triples) {
		Map<String, Set<String>> predicatesByName = new HashMap<>();
		Set<String> predicates = new java.util.LinkedHashSet<>();
		for (Triple t : triples) {
			if (predicates.add(t.predicate())) {
				predicatesByName.computeIfAbsent(localName(t.predicate()), n -> new HashSet<>()).add(t.predicate());
			}
		}
		Map<String, String> terms = new LinkedHashMap<>();
		for (String predicate : predicates) {
			String name = localName(predicate);
			boolean usable = !name.isEmpty() && name.matches("[A-Za-z_][A-Za-z0-9_.-]*")
					&& predicatesByName.get(name).size() == 1;
			terms.put(predicate, usable ? name : predicate);
		}
		return terms;
	}

	private static String localName(String iri) {
		int cut = Math.max(iri.lastIndexOf('#'), Math.max(iri.lastIndexOf('/'), iri.lastIndexOf(':')));
		return iri.substring(cut + 1);
	}
}
