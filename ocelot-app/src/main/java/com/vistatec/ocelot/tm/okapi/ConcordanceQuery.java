package com.vistatec.ocelot.tm.okapi;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

import org.apache.lucene.index.LeafReader;
import org.apache.lucene.index.LeafReaderContext;
import org.apache.lucene.index.PostingsEnum;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.BooleanClause;
import org.apache.lucene.search.DocIdSetIterator;
import org.apache.lucene.search.Explanation;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.Query;
import org.apache.lucene.search.QueryVisitor;
import org.apache.lucene.search.ScoreMode;
import org.apache.lucene.search.Scorer;
import org.apache.lucene.search.Weight;

/**
 * Lucene query for concordance search against a Pensieve index: scores each
 * TM entry by the percentage of the query's unique n-gram terms that it
 * contains. Unlike fuzzy matching, the length of the TM entry is not
 * penalized, so a short query matches long entries that contain it.
 * <p>
 * This is a port of Okapi's {@code SimpleConcordanceFuzzyQuery} and its scorer,
 * which were removed from Okapi when it moved to Lucene 9.
 */
class ConcordanceQuery extends Query {
	private final float threshold;
	private final List<Term> terms = new ArrayList<>();

	/**
	 * @param threshold minimum score, between 0 and 100
	 */
	ConcordanceQuery(float threshold) {
		this.threshold = threshold;
	}

	void add(Term term) {
		terms.add(term);
	}

	@Override
	public Weight createWeight(IndexSearcher searcher, ScoreMode scoreMode, float boost) {
		return new ConcordanceWeight();
	}

	@Override
	public void visit(QueryVisitor visitor) {
		visitor.getSubVisitor(BooleanClause.Occur.MUST, this);
	}

	@Override
	public boolean equals(Object o) {
		if (this == o) {
			return true;
		}
		if (!sameClassAs(o)) {
			return false;
		}
		ConcordanceQuery that = (ConcordanceQuery) o;
		return Float.compare(that.threshold, threshold) == 0 && terms.equals(that.terms);
	}

	@Override
	public int hashCode() {
		return Objects.hash(classHash(), threshold, terms);
	}

	@Override
	public String toString(String field) {
		return "concordance(" + threshold + ")" + terms;
	}

	private class ConcordanceWeight extends Weight {
		ConcordanceWeight() {
			super(ConcordanceQuery.this);
		}

		@Override
		public Explanation explain(LeafReaderContext context, int doc) throws IOException {
			ConcordanceScorer scorer = scorer(context);
			if (scorer != null && scorer.iterator().advance(doc) == doc) {
				return Explanation.match(scorer.score(), "percentage of query terms matched");
			}
			return Explanation.noMatch("below concordance threshold");
		}

		@Override
		public ConcordanceScorer scorer(LeafReaderContext context) throws IOException {
			if (terms.isEmpty()) {
				return null;
			}
			return new ConcordanceScorer(this, context.reader());
		}

		@Override
		public boolean isCacheable(LeafReaderContext ctx) {
			return false;
		}
	}

	private class ConcordanceScorer extends Scorer {
		private final LeafReader reader;
		private int[] matchCounts;
		private int uniqueTermCount;
		private int currentDoc = -1;
		private float score;

		ConcordanceScorer(Weight weight, LeafReader reader) {
			super(weight);
			this.reader = reader;
		}

		/** Count, per document, how many unique query terms it contains. */
		private void countMatches() throws IOException {
			matchCounts = new int[reader.maxDoc()];
			LinkedHashSet<Term> uniqueTerms = new LinkedHashSet<>(terms);
			uniqueTermCount = uniqueTerms.size();
			for (Term term : uniqueTerms) {
				PostingsEnum postings = reader.postings(term, PostingsEnum.NONE);
				if (postings == null) {
					continue;
				}
				int doc;
				while ((doc = postings.nextDoc()) != DocIdSetIterator.NO_MORE_DOCS) {
					matchCounts[doc]++;
				}
			}
		}

		@Override
		public float score() {
			return score;
		}

		@Override
		public int docID() {
			return currentDoc;
		}

		@Override
		public float getMaxScore(int upTo) {
			return 100.0f;
		}

		@Override
		public DocIdSetIterator iterator() {
			return new DocIdSetIterator() {
				@Override
				public int docID() {
					return currentDoc;
				}

				@Override
				public int nextDoc() throws IOException {
					if (currentDoc == NO_MORE_DOCS) {
						return NO_MORE_DOCS;
					}
					if (matchCounts == null) {
						countMatches();
					}
					while (++currentDoc < matchCounts.length) {
						if (matchCounts[currentDoc] == 0) {
							continue;
						}
						score = (matchCounts[currentDoc] * 100.0f) / uniqueTermCount;
						if (score >= threshold) {
							return currentDoc;
						}
					}
					currentDoc = NO_MORE_DOCS;
					return NO_MORE_DOCS;
				}

				@Override
				public int advance(int target) throws IOException {
					int doc;
					do {
						doc = nextDoc();
					} while (doc < target);
					return doc;
				}

				@Override
				public long cost() {
					return reader.maxDoc();
				}
			};
		}
	}
}
