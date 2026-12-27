package com.vistatec.ocelot.jsonld;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A set of {@link Triple}s, in insertion order, with simple pattern queries.
 * Small graphs only: queries scan every triple.
 */
public final class RdfGraph {
	private final Set<Triple> triples = new LinkedHashSet<>();

	public RdfGraph() {
	}

	public RdfGraph(Collection<Triple> triples) {
		this.triples.addAll(triples);
	}

	/** Reads JSON-LD; see {@link JsonLd#read(String)}. */
	public static RdfGraph parse(String jsonLd) throws JsonLdException {
		return new RdfGraph(JsonLd.read(jsonLd));
	}

	public void add(Triple triple) {
		triples.add(triple);
	}

	public void addAll(Collection<Triple> more) {
		triples.addAll(more);
	}

	public Set<Triple> triples() {
		return Collections.unmodifiableSet(triples);
	}

	public int size() {
		return triples.size();
	}

	public boolean isEmpty() {
		return triples.isEmpty();
	}

	/** Every subject, in the order first seen. */
	public Set<String> subjects() {
		Set<String> subjects = new LinkedHashSet<>();
		for (Triple t : triples) {
			subjects.add(t.subject());
		}
		return subjects;
	}

	/** The triples matching a pattern; null matches anything. */
	public List<Triple> find(String subject, String predicate, Triple.Node object) {
		List<Triple> found = new ArrayList<>();
		for (Triple t : triples) {
			if ((subject == null || subject.equals(t.subject()))
					&& (predicate == null || predicate.equals(t.predicate()))
					&& (object == null || object.equals(t.object()))) {
				found.add(t);
			}
		}
		return found;
	}

	/** The objects of the triples matching subject and predicate; null matches anything. */
	public List<Triple.Node> objects(String subject, String predicate) {
		List<Triple.Node> objects = new ArrayList<>();
		for (Triple t : find(subject, predicate, null)) {
			objects.add(t.object());
		}
		return objects;
	}

	/** Writes the graph as JSON-LD; see {@link JsonLd#write(Collection)}. */
	public String toJsonLd() {
		return JsonLd.write(triples);
	}
}
