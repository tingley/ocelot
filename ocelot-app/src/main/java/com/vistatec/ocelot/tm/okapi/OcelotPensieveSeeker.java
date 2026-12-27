package com.vistatec.ocelot.tm.okapi;

import java.io.IOException;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

import org.apache.lucene.analysis.TokenStream;
import org.apache.lucene.analysis.tokenattributes.CharTermAttribute;
import org.apache.lucene.document.Document;
import org.apache.lucene.index.IndexableField;
import org.apache.lucene.index.Term;
import org.apache.lucene.search.IndexSearcher;
import org.apache.lucene.search.ScoreDoc;
import org.apache.lucene.search.TopDocs;
import org.apache.lucene.store.Directory;

import net.sf.okapi.common.LocaleId;
import net.sf.okapi.common.exceptions.OkapiIOException;
import net.sf.okapi.common.query.MatchType;
import net.sf.okapi.common.resource.Code;
import net.sf.okapi.common.resource.TextFragment;
import net.sf.okapi.lib.search.lucene.analysis.NgramAnalyzer;
import net.sf.okapi.tm.pensieve.common.MetadataType;
import net.sf.okapi.tm.pensieve.common.TmHit;
import net.sf.okapi.tm.pensieve.common.TranslationUnit;
import net.sf.okapi.tm.pensieve.common.TranslationUnitField;
import net.sf.okapi.tm.pensieve.common.TranslationUnitVariant;
import net.sf.okapi.tm.pensieve.seeker.PensieveSeeker;

/**
 * {@link PensieveSeeker} with concordance search, which Okapi removed from
 * Pensieve in 1.4x.
 */
public class OcelotPensieveSeeker extends PensieveSeeker {
	/** Same n-gram length that PensieveWriter uses to index the SOURCE field. */
	private static final int NGRAM_LENGTH = 4;
	private static final NgramAnalyzer ANALYZER = new NgramAnalyzer(NGRAM_LENGTH);

	public OcelotPensieveSeeker(Directory indexDir) {
		super(indexDir);
	}

	/**
	 * Find TM entries whose source contains the query text.
	 *
	 * @param query plain text to search for
	 * @param threshold minimum percentage (0-100) of the query's n-grams that
	 *            an entry must contain
	 * @param max maximum number of hits to return
	 * @return hits, best first; never null
	 */
	public List<TmHit> searchConcordance(String query, int threshold, int max) {
		if (threshold < 0 || threshold > 100) {
			throw new IllegalArgumentException("threshold must be between 0 and 100: " + threshold);
		}
		if (max <= 0) {
			return Collections.emptyList();
		}
		String field = TranslationUnitField.SOURCE.name();
		ConcordanceQuery cQuery = new ConcordanceQuery(threshold);
		try (TokenStream tokens = ANALYZER.tokenStream(field, new StringReader(query))) {
			CharTermAttribute termAtt = tokens.addAttribute(CharTermAttribute.class);
			tokens.reset();
			while (tokens.incrementToken()) {
				cQuery.add(new Term(field, termAtt.toString()));
			}
			tokens.end();
		} catch (IOException e) {
			throw new OkapiIOException(e.getMessage(), e);
		}

		try {
			IndexSearcher searcher = getIndexSearcher();
			TopDocs topDocs = searcher.search(cQuery, max);
			List<TmHit> hits = new ArrayList<>(topDocs.scoreDocs.length);
			for (ScoreDoc scoreDoc : topDocs.scoreDocs) {
				TmHit hit = new TmHit();
				hit.setDocId(scoreDoc.doc);
				hit.setScore(scoreDoc.score);
				hit.setMatchType(MatchType.CONCORDANCE);
				hit.setTu(createTranslationUnit(searcher.storedFields().document(scoreDoc.doc)));
				hits.add(hit);
			}
			// Sort on match type, score, then source text, and drop duplicates,
			// as PensieveSeeker does for its other searches.
			List<TmHit> unique = new ArrayList<>(new LinkedHashSet<>(hits));
			Collections.sort(unique);
			return unique;
		} catch (IOException e) {
			throw new OkapiIOException("Could not complete query.", e);
		}
	}

	private static TranslationUnit createTranslationUnit(Document doc) {
		TranslationUnitVariant source = createVariant(doc, TranslationUnitField.SOURCE_LANG,
				TranslationUnitField.SOURCE_EXACT, TranslationUnitField.SOURCE_CODES);
		TranslationUnitVariant target = createVariant(doc, TranslationUnitField.TARGET_LANG,
				TranslationUnitField.TARGET, TranslationUnitField.TARGET_CODES);
		TranslationUnit tu = new TranslationUnit(source, target);
		for (MetadataType type : MetadataType.values()) {
			tu.setMetadataValue(type, fieldValue(doc, type.fieldName()));
		}
		return tu;
	}

	private static TranslationUnitVariant createVariant(Document doc, TranslationUnitField lang,
			TranslationUnitField text, TranslationUnitField codes) {
		String codedText = fieldValue(doc, text.name());
		TextFragment frag = new TextFragment();
		frag.setCodedText(codedText == null ? "" : codedText,
				Code.stringToCodes(fieldValue(doc, codes.name())), false);
		return new TranslationUnitVariant(LocaleId.fromString(fieldValue(doc, lang.name())), frag);
	}

	private static String fieldValue(Document doc, String fieldName) {
		IndexableField field = doc.getField(fieldName);
		return field != null ? field.stringValue() : null;
	}
}
