package com.vistatec.ocelot.xliff.freme;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.slf4j.Logger;

import com.vistatec.ocelot.its.model.EnrichmentMetaData;
import com.vistatec.ocelot.jsonld.JsonLdException;
import com.vistatec.ocelot.jsonld.RdfGraph;
import com.vistatec.ocelot.jsonld.Triple;
import com.vistatec.ocelot.its.model.TerminologyMetaData;
import com.vistatec.ocelot.its.model.TextAnalysisMetaData;
import com.vistatec.ocelot.segment.model.BaseSegmentVariant;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.enrichment.ELinkEnrichmentsConstants;
import com.vistatec.ocelot.segment.model.enrichment.Enrichment;
import com.vistatec.ocelot.segment.model.enrichment.EntityEnrichment;
import com.vistatec.ocelot.segment.model.enrichment.LinkEnrichment;
import com.vistatec.ocelot.segment.model.enrichment.TerminologyEnrichment;

/**
 * This class should be extended by all classes providing methods for converting
 * XLIFF files tag into enrichments. This class also provides methods for
 * converting enrichments to ITS meta data to be displayed in tables in Ocelot
 * left panel.
 */
public abstract class EnrichmentConverter {

	/** The logger. */
	protected final Logger logger;

	/** The source language. */
	private String sourceLang;

	/** The target language. */
	private String targetLang;

	/**
	 * Constructor.
	 * 
	 * @param sourceLang
	 *            the source language.
	 * @param targetLang
	 *            the target language.
	 * @param logger
	 *            the logger.
	 */
	public EnrichmentConverter(String sourceLang, String targetLang,
	        Logger logger) {
		this.sourceLang = sourceLang;
		this.targetLang = targetLang;
		this.logger = logger;
	}

	/**
	 * Retrieves the triple enrichments (link and terminology) from a triples
	 * formatted as a JSON-LD string.
	 * 
	 * @param jsonString
	 *            the triples formatted as JSON-LD string
	 * @param enrichments
	 *            the list of enrichments retrieved so far
	 * @return the complete list of enrichments.
	 */
	protected List<Enrichment> retrieveTriplesEnrichments(String jsonString,
	        List<Enrichment> enrichments, String language) {
		List<Enrichment> triplesEnrichments = new ArrayList<Enrichment>();
		RdfGraph tripleModel;
		try {
			tripleModel = RdfGraph.parse(jsonString);
		} catch (JsonLdException e) {
			// Keep the inline enrichments; only the linked-data details are lost.
			// The block itself is left as it is on save.
			logger.warn("Ignoring linked data that can't be read: " + e.getMessage());
			return triplesEnrichments;
		}
		for (String subject : tripleModel.subjects()) {
			Enrichment enrichment = findEnrichmentForURI(enrichments, subject);
			if (enrichment != null) {
				if (enrichment.getType().equals(Enrichment.ENTITY_TYPE)) {
					LinkEnrichment link = new LinkEnrichment(
					        enrichment.getOffsetStartIdx(),
					        enrichment.getOffsetEndIdx(), language);
					ELinkEnrichmentsConstants.fillLinkEnrichment(link,
					        tripleModel, subject);
					triplesEnrichments.add(link);
				} else if (enrichment.getType().equals(
				        Enrichment.TERMINOLOGY_TYPE)) {
					triplesEnrichments.addAll(buildTerminologyEnrichments(
					        tripleModel, subject,
					        enrichment.getOffsetStartIdx(),
					        enrichment.getOffsetEndIdx()));
					enrichments.remove(enrichment);
				}
			}
		}
		return triplesEnrichments;
	}

	private static final String TBX_DEFINITION = "http://tbx2rdf.lider-project.eu/tbx#definition";
	private static final String RDFS_COMMENT = "http://www.w3.org/2000/01/rdf-schema#comment";
	private static final String ONTOLEX_REFERENCE = "http://www.w3.org/ns/lemon/ontolex#reference";
	private static final String ONTOLEX_WRITTEN_REP = "http://www.w3.org/ns/lemon/ontolex#writtenRep";

	/**
	 * Builds one terminology enrichment per entry the term points to, keeping
	 * the triples it was built from so they can be written back on save.
	 */
	private List<Enrichment> buildTerminologyEnrichments(RdfGraph tripleModel,
	        String termResURI, int offsetStartIdx, int offsetEndIdx) {

		List<Enrichment> termEnrichments = new ArrayList<Enrichment>();
		for (Triple mainStmt : tripleModel.find(termResURI, null, null)) {
			List<Triple> tripleStmts = new ArrayList<Triple>();
			tripleStmts.add(mainStmt);
			String sense = findLiteral(tripleModel, mainStmt, RDFS_COMMENT, tripleStmts);
			String definition = findLiteral(tripleModel, mainStmt, TBX_DEFINITION, tripleStmts);
			List<String> sourceList = new ArrayList<String>();
			List<String> targetList = new ArrayList<String>();
			findSourceAndTarget(tripleModel, mainStmt,
			        tripleStmts, sourceList, targetList);
			if (!sourceList.isEmpty()) {
				TerminologyEnrichment termEnrich = new TerminologyEnrichment();
				termEnrich.setSourceTermList(sourceList);
				termEnrich.setTargetTermList(targetList);
				termEnrich.setSense(sense);
				termEnrich.setDefinition(definition);
				termEnrich.setTermTriples(tripleStmts);
				termEnrich.setOffsetStartIdx(offsetStartIdx);
				termEnrich.setOffsetEndIdx(offsetEndIdx);
				termEnrich.setTermInfoRef(termResURI);
				termEnrichments.add(termEnrich);
			}
		}
		return termEnrichments;
	}

	/** The first literal value of a property of the entry a term statement points to. */
	private String findLiteral(RdfGraph tripleModel, Triple mainTermStmt,
	        String property, List<Triple> tripleStmts) {
		if (!mainTermStmt.object().isIri()) {
			return null;
		}
		for (Triple stmt : tripleModel.find(mainTermStmt.object().value(), property, null)) {
			if (stmt.object().isLiteral()) {
				tripleStmts.add(stmt);
				return stmt.object().value();
			}
		}
		return null;
	}

	/**
	 * Finds the enrichment related to the URI passed as parameter. It could be
	 * either an entity or a terminology enrichment.
	 * 
	 * @param enrichments
	 *            the list of enrichments.
	 * @param uri
	 *            the URI
	 * @return the enrichment related to the URI
	 */
	private Enrichment findEnrichmentForURI(List<Enrichment> enrichments,
	        String uri) {

		Enrichment enrichment = null;
		if (enrichments != null) {
			for (Enrichment currEnrich : enrichments) {
				if (currEnrich.getType().equals(Enrichment.ENTITY_TYPE)) {
					if (uri.equals(((EntityEnrichment) currEnrich)
					        .getEntityURL())) {
						enrichment = currEnrich;
						break;
					}
				} else if (currEnrich.getType().equals(
				        Enrichment.TERMINOLOGY_TYPE)) {
					if (uri.equals(((TerminologyEnrichment) currEnrich)
					        .getTermInfoRef())) {
						enrichment = currEnrich;
						break;
					}
				}
			}
		}

		return enrichment;

	}

	/**
	 * Finds the source and target terms for an entry: the written forms of the
	 * senses that refer to it, sorted by language.
	 */
	protected void findSourceAndTarget(RdfGraph tripleModel,
	        Triple mainTermStmt, List<Triple> tripleStmts, List<String> sourceList,
	        List<String> targetList) {

		String sourceLanguage = sourceLang;
		if (sourceLang.contains("-")) {
			sourceLanguage = sourceLang.substring(0, sourceLang.indexOf("-"));
		}
		String targetLanguage = targetLang;
		if (targetLang.contains("-")) {
			targetLanguage = targetLang.substring(0, targetLang.indexOf("-"));
		}
		for (Triple referenceStmt : tripleModel.find(null, ONTOLEX_REFERENCE,
		        mainTermStmt.object())) {
			tripleStmts.add(referenceStmt);
			String sourceURI = referenceStmt.subject().replace("#Sense", "#CanonicalForm");
			List<Triple> forms = tripleModel.find(sourceURI, ONTOLEX_WRITTEN_REP, null);
			if (!forms.isEmpty() && forms.get(0).object().isLiteral()) {
				Triple sourcTgtStmt = forms.get(0);
				tripleStmts.add(sourcTgtStmt);
				String lang = sourcTgtStmt.object().language();
				if (sourceLanguage.equalsIgnoreCase(lang)) {
					sourceList.add(sourcTgtStmt.object().value());
				} else if (targetLanguage.equalsIgnoreCase(lang)) {
					targetList.add(sourcTgtStmt.object().value());
				}
			}
		}
	}

	/**
	 * Converts the enrichments assigned to a segment to a list of ITS meta
	 * data.
	 * 
	 * @param segment
	 *            the Ocelot segment.
	 */
	public void convertEnrichments2ITSMetadata(OcelotSegment segment) {

		if (segment.getSource() instanceof BaseSegmentVariant) {
			convertEnrichment2ITSMetaData(segment,
			        (BaseSegmentVariant) segment.getSource(),
			        EnrichmentMetaData.SOURCE);
		}
		if (segment.getTarget() != null
		        && segment.getTarget() instanceof BaseSegmentVariant) {
			convertEnrichment2ITSMetaData(segment,
			        (BaseSegmentVariant) segment.getTarget(),
			        EnrichmentMetaData.TARGET);
		}

	}

	/**
	 * Converts the enrichments assigned to a specific variant to a list of ITS
	 * meta data.
	 * 
	 * @param segment
	 *            the Ocelot segment
	 * @param variant
	 *            the variant
	 * @param segmentPart
	 *            a string stating the part of the segment involved.
	 */
	public static void convertEnrichment2ITSMetaData(OcelotSegment segment,
	        BaseSegmentVariant variant, String segmentPart) {

		Set<Enrichment> variantEnrichments = variant.getEnirchments();
		if (variantEnrichments != null) {
			String sourceText = variant.getDisplayText();
			TextAnalysisMetaData taAnnot = null;
			TerminologyMetaData termAnnot = null;
			for (Enrichment enrich : variantEnrichments) {
				if (enrich.getType().equals(Enrichment.ENTITY_TYPE)) {
					taAnnot = createTaMetaData((EntityEnrichment) enrich,
					        sourceText, segmentPart);
					TextAnalysisMetaData existingMetaData = findTaMetaData(
					        taAnnot.getEntity(), segment.getTextAnalysis(), segmentPart);
					if (existingMetaData == null) {
						segment.addTextAnalysis(taAnnot);
					} else {
						existingMetaData.merge(taAnnot);
					}
				} else if (enrich.getType().equals(Enrichment.TERMINOLOGY_TYPE)) {
					termAnnot = createTermMetaData(
					        (TerminologyEnrichment) enrich, sourceText,
					        segmentPart);
					if(!segment.getTerms().contains(termAnnot)){
						segment.addTerm(termAnnot);
					}
				}
			}
		}
	}
	
	/**
	 * Removes from the segment all the metadata related to enrichments.
	 * @param segment the segment
	 * @param variant the variant
	 */
	public static void removeEnrichmentMetaData(OcelotSegment segment,
			BaseSegmentVariant variant, boolean target) {

		if (variant.getEnirchments() != null) {
			for (Enrichment enrich : variant.getEnirchments()) {
				String sourceText = variant.getDisplayText();
				TerminologyMetaData termAnnot = null;
				TextAnalysisMetaData taAnnot = null;
				String segPart = target?TextAnalysisMetaData.TARGET:TextAnalysisMetaData.SOURCE;
				if (enrich.getType().equals(Enrichment.ENTITY_TYPE)) {
					taAnnot = createTaMetaData((EntityEnrichment) enrich,
					        sourceText, null);
					TextAnalysisMetaData existingMetaData = findTaMetaData(
					        taAnnot.getEntity(), segment.getTextAnalysis(), segPart);
					if(existingMetaData != null){
						if(taAnnot.getTaAnnotatorsRef() != null){
							existingMetaData.setTaAnnotatorsRef(null);
						}
						if(taAnnot.getTaClassRef() != null){
							existingMetaData.setTaClassRef(null);
						}
						if(taAnnot.getTaConfidence() != null){
							existingMetaData.setTaConfidence(null);
						}
						if(taAnnot.getTaIdentRef()  != null){
							existingMetaData.setTaIdentRef(null);
						}
						if(existingMetaData.isEmpty()){
							segment.removeTextAnalysis(existingMetaData);
						}
					}
				} else if (enrich.getType().equals(Enrichment.TERMINOLOGY_TYPE)) {
					termAnnot = createTermMetaData(
					        (TerminologyEnrichment) enrich, sourceText,
					        segPart);
					segment.removeTerm(termAnnot);
					
				}
			}
		}
	}

	/**
	 * Finds the Text-Analysis meta data related to a specific entity.
	 * 
	 * @param entity
	 *            the entity string
	 * @param metaDataList
	 *            the list of meta data
	 * @return the Text-Analysis meta data related to the entity
	 */
	private static TextAnalysisMetaData findTaMetaData(String entity,
	        List<TextAnalysisMetaData> metaDataList, String segPart) {

		TextAnalysisMetaData taMetaData = null;
		if (metaDataList != null) {
			for (TextAnalysisMetaData metaData : metaDataList) {
				if (metaData.getEntity().equals(entity) && metaData.getSegPart().equals(segPart)) {
					taMetaData = metaData;
					break;
				}
			}
		}

		return taMetaData;

	}

	/**
	 * Creates a text-analysis meta data starting from an entity enrichment.
	 * 
	 * @param enrichment
	 *            the enrichment
	 * @param wholeText
	 *            the whole text assigned to the involved segment part
	 * @param segmentPart
	 *            a string stating which segment part is involved (source,
	 *            target or segment)
	 * @return the text-analysis meta data
	 */
	private static TextAnalysisMetaData createTaMetaData(EntityEnrichment enrichment,
	        String wholeText, String segmentPart) {
		TextAnalysisMetaData taAnnot = new TextAnalysisMetaData();
		taAnnot.setTaIdentRef(enrichment.getEntityURL());
		taAnnot.setEntity(wholeText.substring(enrichment.getOffsetStartIdx(),
		        enrichment.getOffsetEndIdx()));
		taAnnot.setTaAnnotatorsRef(enrichment.getAnnotatorRef());
		taAnnot.setSegPart(segmentPart);
		return taAnnot;
	}

	/**
	 * Creates a terminlogy meta data starting from a terminology enrichment.
	 * 
	 * @param enrichment
	 *            the terminology enrichment
	 * @param wholeText
	 *            the whole text assigned to the involved segment part
	 * @param segmentPart
	 *            a string stating which segment part is involved (source,
	 *            target or segment)
	 * @return the terminology meta data
	 */
	private static TerminologyMetaData createTermMetaData(
	        TerminologyEnrichment enrichment, String wholeText,
	        String segmentPart) {

		TerminologyMetaData termAnnot = new TerminologyMetaData();
		termAnnot.setAnnotatorsRef(enrichment.getAnnotator());
		termAnnot.setSense(enrichment.getSense());
		termAnnot.setTermSource(enrichment.getSourceTerm());
		termAnnot.setTermTarget(enrichment.getTargetTerm());
		termAnnot.setTerm(wholeText.substring(enrichment.getOffsetStartIdx(),
		        enrichment.getOffsetEndIdx()));
		termAnnot.setSegPart(segmentPart);
		return termAnnot;
	}

}