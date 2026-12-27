package com.vistatec.ocelot.jsonld;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.apache.jena.rdf.model.Model;
import org.apache.jena.rdf.model.ModelFactory;
import org.apache.jena.rdf.model.RDFNode;
import org.apache.jena.rdf.model.Statement;
import org.apache.jena.rdf.model.StmtIterator;
import org.junit.Test;

public class TestJsonLd {

	private static final String RDFS = "http://www.w3.org/2000/01/rdf-schema#";

	// ------------------------------------------------ against Jena, on real data

	/** The ex:json-ld blocks in the enriched test files, unescaped. */
	private static List<String> embeddedBlocks() throws Exception {
		List<String> blocks = new ArrayList<>();
		for (String resource : new String[] { "/com/vistatec/ocelot/xliff/okapi/xliff1.2.enriched.xlf",
				"/xliff20/xliff2.0.enriched.xlf" }) {
			String xml;
			try (InputStream in = TestJsonLd.class.getResourceAsStream(resource)) {
				xml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
			}
			Matcher m = Pattern.compile("<ex:json-ld[^>]*>(.*?)</ex:json-ld>", Pattern.DOTALL).matcher(xml);
			while (m.find()) {
				blocks.add(m.group(1).replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">")
						.replace("&apos;", "'").replace("&amp;", "&"));
			}
		}
		assertEquals(13, blocks.size());
		return blocks;
	}

	private static Set<Triple> jena(String json) {
		Model model = ModelFactory.createDefaultModel();
		model.read(new StringReader(json), null, "JSON-LD");
		Set<Triple> triples = new HashSet<>();
		for (StmtIterator it = model.listStatements(); it.hasNext();) {
			Statement s = it.next();
			RDFNode o = s.getObject();
			Triple.Node object = o.isLiteral()
					? new Triple.Node(o.asLiteral().getLexicalForm(), false, o.asLiteral().getLanguage(),
							o.asLiteral().getDatatypeURI())
					: Triple.Node.iri(o.asResource().getURI());
			triples.add(new Triple(s.getSubject().getURI(), s.getPredicate().getURI(), object));
		}
		return triples;
	}

	@Test
	public void readsWhatJenaReads() throws Exception {
		int total = 0;
		for (String block : embeddedBlocks()) {
			Set<Triple> ours = new HashSet<>(JsonLd.read(block));
			assertEquals(jena(block), ours);
			total += ours.size();
		}
		assertTrue("the test data should be substantial: " + total, total > 500);
	}

	@Test
	public void jenaReadsWhatWeWrite() throws Exception {
		for (String block : embeddedBlocks()) {
			Set<Triple> triples = new HashSet<>(JsonLd.read(block));
			String written = JsonLd.write(triples);
			assertFalse(written.contains("\n"));
			assertEquals(triples, jena(written));
			assertEquals(triples, new HashSet<>(JsonLd.read(written)));
		}
	}

	@Test
	public void jenaReadsTypedValuesAndBlankNodesWeWrite() throws Exception {
		List<Triple> triples = List.of(
				Triple.iri("http://ex.org/a", Triple.RDF_TYPE, "http://ex.org/Thing"),
				new Triple("http://ex.org/a", "http://ex.org/n", Triple.Node.typed("42", Triple.XSD + "integer")),
				new Triple("http://ex.org/a", "http://other.org/n", Triple.Node.typed("x", "http://ex.org/dt")),
				Triple.literal("http://ex.org/a", RDFS + "label", "\"quoted\" & <tagged>", null),
				Triple.literal("http://ex.org/a", RDFS + "label", "Étiquette", "fr"));
		String written = JsonLd.write(triples);
		assertEquals(new HashSet<>(triples), jena(written));
		assertEquals(triples, JsonLd.read(written));
	}

	// ------------------------------------------------ the subset, feature by feature

	@Test
	public void expandsTermsPrefixesAndCoercion() throws Exception {
		String json = "{\"@context\": {"
				+ "\"dbo\": \"http://dbpedia.org/ontology/\","
				+ "\"dbpedia\": \"http://dbpedia.org/resource/\","
				+ "\"abstract\": \"dbo:abstract\","
				+ "\"ref\": {\"@id\": \"http://ex.org/ref\", \"@type\": \"@id\"},"
				+ "\"born\": {\"@id\": \"dbo:birthDate\", \"@type\": \"http://www.w3.org/2001/XMLSchema#date\"}},"
				+ "\"@graph\": [{\"@id\": \"dbpedia:Dublin\", \"abstract\": {\"@value\": \"A city\", \"@language\": \"EN\"},"
				+ "\"ref\": [\"dbpedia:Ireland\", \"http://ex.org/x\"], \"born\": \"1900-01-01\","
				+ "\"dbo:population\": 1173179, \"http://ex.org/flag\": true, \"undefinedTerm\": \"dropped\"}]}";
		String dublin = "http://dbpedia.org/resource/Dublin";
		assertEquals(List.of(
				Triple.literal(dublin, "http://dbpedia.org/ontology/abstract", "A city", "en"),
				Triple.iri(dublin, "http://ex.org/ref", "http://dbpedia.org/resource/Ireland"),
				Triple.iri(dublin, "http://ex.org/ref", "http://ex.org/x"),
				new Triple(dublin, "http://dbpedia.org/ontology/birthDate",
						Triple.Node.typed("1900-01-01", Triple.XSD + "date")),
				new Triple(dublin, "http://dbpedia.org/ontology/population",
						Triple.Node.typed("1173179", Triple.XSD + "integer")),
				new Triple(dublin, "http://ex.org/flag", Triple.Node.typed("true", Triple.XSD + "boolean"))),
				JsonLd.read(json));
		assertEquals(new HashSet<>(JsonLd.read(json)), jena(json));
	}

	@Test
	public void vocabLanguageTypesAndNestedNodes() throws Exception {
		String json = "{\"@context\": {\"@vocab\": \"http://ex.org/\", \"@language\": \"de\","
				+ "\"plain\": {\"@id\": \"http://ex.org/plain\", \"@language\": null}},"
				+ "\"@id\": \"http://ex.org/a\", \"@type\": \"Thing\", \"name\": \"Name\", \"plain\": \"no tag\","
				+ "\"knows\": {\"name\": \"Anonymous\"}, \"score\": 2.5}";
		List<Triple> triples = JsonLd.read(json);
		assertEquals(List.of(
				Triple.iri("http://ex.org/a", Triple.RDF_TYPE, "http://ex.org/Thing"),
				Triple.literal("http://ex.org/a", "http://ex.org/name", "Name", "de"),
				Triple.literal("http://ex.org/a", "http://ex.org/plain", "no tag", null),
				Triple.literal("_:b0", "http://ex.org/name", "Anonymous", "de"),
				Triple.iri("http://ex.org/a", "http://ex.org/knows", "_:b0"),
				new Triple("http://ex.org/a", "http://ex.org/score", Triple.Node.typed("2.5E0", Triple.XSD + "double"))),
				triples);
	}

	@Test
	public void rejectsWhatItCannotReadFaithfully() {
		for (String json : new String[] {
				"not json",
				"\"a string\"",
				"{\"@context\": \"http://schema.org/\", \"name\": \"x\"}",
				"{\"@context\": {\"@base\": \"http://ex.org/\"}}",
				"{\"@context\": {\"l\": {\"@id\": \"http://ex.org/l\", \"@container\": \"@list\"}}}",
				"{\"@context\": {\"t\": {\"@id\": \"http://ex.org/t\", \"@container\": \"@language\"}}}",
				"{\"@id\": \"http://ex.org/a\", \"http://ex.org/l\": {\"@list\": [1, 2]}}",
				"{\"@id\": \"http://ex.org/a\", \"@reverse\": {}}",
				"{\"@context\": {\"type\": \"@type\"}, \"@id\": \"http://ex.org/a\", \"type\": \"x\"}",
				"{\"@id\": \"http://ex.org/g\", \"@graph\": []}",
				"{\"@context\": {\"a\": \"b:x\", \"b\": \"a:y\"}}" }) {
			assertThrows(json, JsonLdException.class, () -> JsonLd.read(json));
		}
	}

	@Test
	public void graphQueries() throws Exception {
		RdfGraph graph = new RdfGraph(List.of(
				Triple.literal("http://ex.org/a", RDFS + "label", "A", "en"),
				Triple.literal("http://ex.org/a", RDFS + "label", "A", "en"),
				Triple.literal("http://ex.org/a", RDFS + "comment", "about A", null),
				Triple.iri("http://ex.org/b", RDFS + "seeAlso", "http://ex.org/a")));
		assertEquals(3, graph.size());
		assertEquals(List.of("http://ex.org/a", "http://ex.org/b"), new ArrayList<>(graph.subjects()));
		assertEquals(List.of(Triple.Node.literal("A", "en")), graph.objects("http://ex.org/a", RDFS + "label"));
		assertEquals(2, graph.find("http://ex.org/a", null, null).size());
		assertEquals(1, graph.find(null, null, Triple.Node.iri("http://ex.org/a")).size());
		assertEquals(graph.triples(), RdfGraph.parse(graph.toJsonLd()).triples());
	}
}
