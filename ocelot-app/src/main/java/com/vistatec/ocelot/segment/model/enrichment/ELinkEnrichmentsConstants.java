package com.vistatec.ocelot.segment.model.enrichment;

import java.awt.Image;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.jsonld.RdfGraph;
import com.vistatec.ocelot.jsonld.Triple;

/**
 * This class provides constants and static methods for managing the link
 * enrichments.
 */
public abstract class ELinkEnrichmentsConstants {
    static final Logger LOG = LoggerFactory.getLogger(ELinkEnrichmentsConstants.class);

	/** The long description property. */
	public static final String LONG_DESCR_PROP = "http://dbpedia.org/ontology/abstract";

	/** The short description property. */
	public static final String SHORT_DESCR_PROP = "http://www.w3.org/2000/01/rdf-schema#comment";

	/** The image property. */
	public static final String IMAGE_PROP = "http://xmlns.com/foaf/0.1/depiction";

	/** The small image property. */
	public static final String SMALL_IMAGE_PROP = "http://dbpedia.org/ontology/thumbnail";

	/** The wikipedia link property. */
	public static final String WIKI_LINK_PROP = "http://xmlns.com/foaf/0.1/isPrimaryTopicOf";

	/** The homepage link property. */
	public static final String HOMEPAGE_LINK_PROP = "http://xmlns.com/foaf/0.1/homepage";

	/** The birthdate property. */
	public static final String BIRTHDATE_PROP = "http://dbpedia.org/ontology/birthDate";

	/** The deathdate property. */
	public static final String DEATHDATE_PROP = "http://dbpedia.org/ontology/deathDate";

	/** The hometown property. */
	public static final String HOMETOWN_PROP = "http://dbpedia.org/ontology/hometown";

	/** The birth place property. */
	public static final String BIRTH_PLACE_PROP = "http://dbpedia.org/ontology/birthPlace";

	/** The death place property. */
	public static final String DEATH_PLACE_PROP = "http://dbpedia.org/ontology/deathPlace";

	/** The description property. */
	public static final String DESCRIPTION_PROP = "http://purl.org/dc/elements/1.1/description";

	/** The area total property. */
	public static final String AREA_TOTAL_PROP = "http://dbpedia.org/ontology/PopulatedPlace/areaTotal";

	/** The population total property. */
	public static final String POPULATION_TOTAL = "http://dbpedia.org/ontology/populationTotal";

	/** The latitude property. */
	public static final String LATITUDE_PROP = "http://www.w3.org/2003/01/geo/wgs84_pos#lat";

	/** The longitude property. */
	public static final String LONGITUDE_PROP = "http://www.w3.org/2003/01/geo/wgs84_pos#long";

	/** The type property. */
	public static final String TYPE_PROP = "http://dbpedia.org/property/type";

	/** The location property. */
	public static final String LOCATION_PROP = "http://dbpedia.org/property/location";

	/** The entity name property. */
	public static final String ENTITY_NAME_PROP = "http://www.w3.org/2000/01/rdf-schema#label";
	
	/** The see Also property */
	public static final String SEE_ALSO_PROP = "http://dbpedia.org/ontology/wikiPageExternalLink";
	

	/**
	 * Gets the info properties.
	 * 
	 * @return the info properties.
	 */
	public static List<LinkInfoData> getInfoProperties() {

		List<LinkInfoData> properties = new ArrayList<LinkInfoData>();
		properties.add(new LinkInfoData(DESCRIPTION_PROP, "Description",
		        String.class));
		properties.add(new LinkInfoData(BIRTHDATE_PROP, "Birth Date",
		        Date.class));
		properties.add(new LinkInfoData(DEATHDATE_PROP, "Death Date",
		        Date.class));
		properties
		        .add(new LinkInfoData(HOMETOWN_PROP, "Hometown", String.class));
		properties.add(new LinkInfoData(BIRTH_PLACE_PROP, "Birth Place",
		        String.class));
		properties.add(new LinkInfoData(DEATH_PLACE_PROP, "Death Place",
		        String.class));
		properties.add(new LinkInfoData(AREA_TOTAL_PROP, "Area Total",
		        String.class, "Km2"));
		properties.add(new LinkInfoData(POPULATION_TOTAL, "Population Total",
		        Integer.class));
		properties
		        .add(new LinkInfoData(LATITUDE_PROP, "Latitude", Float.class));
		properties.add(new LinkInfoData(LONGITUDE_PROP, "Longitude",
		        Float.class));
		properties.add(new LinkInfoData(TYPE_PROP, "Type", String.class));
		properties
		        .add(new LinkInfoData(LOCATION_PROP, "Location", String.class));
		

		return properties;

	}

	/**
	 * Gets the triples context.
	 * 
	 * @return the triples context.
	 */
	public static Map<String, String> getContext() {

		Map<String, String> context = new HashMap<String, String>();
		context.put("dbo", "http://dbpedia.org/ontology/");
		context.put("rdfs", "http://www.w3.org/2000/01/rdf-schema#");
		context.put("foaf", "http://xmlns.com/foaf/0.1/");
		context.put("geo", "http://www.w3.org/2003/01/geo/wgs84_pos#");
		context.put("dbp", "http://dbpedia.org/property/");
		context.put("dc", "http://purl.org/dc/elements/1.1/");
		context.put("dbpedia", "http://dbpedia.org/resource/");
		return context;

	}

	/**
	 * Fills in a link enrichment from the triples about its entity.
	 * 
	 * @param linkEnrichment
	 *            the link enrichment, whose language picks among literals
	 * @param linkModel
	 *            the triples read from the unit's {@code ex:json-ld} block
	 * @param entityURL
	 *            the entity
	 */
	public static void fillLinkEnrichment(LinkEnrichment linkEnrichment,
	        RdfGraph linkModel, String entityURL) {
		String language = linkEnrichment.getLanguage();
		linkEnrichment.setReferenceEntity(entityURL);
		List<Triple> used = new ArrayList<Triple>();

		String name = firstInLanguage(linkModel, entityURL, ENTITY_NAME_PROP, language, used);
		if (name != null) {
			linkEnrichment.setEntityName(name, ENTITY_NAME_PROP);
		} else {
			int index = entityURL.lastIndexOf("/");
			linkEnrichment.setEntityName(entityURL.substring(index + 1)
			        .replaceAll("_", " "), ENTITY_NAME_PROP);
		}
		String shortDescr = firstInLanguage(linkModel, entityURL, SHORT_DESCR_PROP, language, used);
		if (shortDescr != null) {
			linkEnrichment.setShortDescription(shortDescr, SHORT_DESCR_PROP);
		}
		String longDescr = firstInLanguage(linkModel, entityURL, LONG_DESCR_PROP, language, used);
		if (longDescr != null) {
			linkEnrichment.setLongDescription(longDescr, LONG_DESCR_PROP);
		}

		List<Triple> smallImages = linkModel.find(entityURL, SMALL_IMAGE_PROP, null);
		List<Triple> fullImages = linkModel.find(entityURL, IMAGE_PROP, null);
		String smallImageURL = smallImages.isEmpty() ? null : smallImages.get(0).object().value();
		String fullImageURL = fullImages.isEmpty() ? null : fullImages.get(0).object().value();
		if (smallImageURL != null) {
			used.add(smallImages.get(0));
		}
		if (fullImageURL != null) {
			used.add(fullImages.get(0));
		}
		if (smallImageURL != null) {
			linkEnrichment.setImageURL(smallImageURL, SMALL_IMAGE_PROP);
			linkEnrichment.setFallbackImageURL(fullImageURL, IMAGE_PROP);
		} else if (fullImageURL != null) {
			linkEnrichment.setImageURL(fullImageURL, IMAGE_PROP);
		}

		String wikiPage = firstInLanguage(linkModel, entityURL, WIKI_LINK_PROP, language, used);
		if (wikiPage != null) {
			linkEnrichment.setWikiPage(wikiPage, WIKI_LINK_PROP);
		}
		String homePage = firstInLanguage(linkModel, entityURL, HOMEPAGE_LINK_PROP, language, used);
		if (homePage != null) {
			linkEnrichment.setHomePage(homePage, HOMEPAGE_LINK_PROP);
		}

		// Any subject's external links, as before (not only the entity's).
		List<String> seeAlsoLinks = new ArrayList<String>();
		List<String> existingLinks = linkEnrichment.getLinks();
		for (Triple seeAlso : linkModel.find(null, SEE_ALSO_PROP, null)) {
			Triple.Node node = seeAlso.object();
			if (node.isIri() && !existingLinks.contains(node.value())
			        && !seeAlsoLinks.contains(node.value())) {
				seeAlsoLinks.add(node.value());
				used.add(seeAlso);
			}
		}
		linkEnrichment.setSeeAlsoLinks(seeAlsoLinks, SEE_ALSO_PROP);

		List<LinkInfoData> enrichmentInfo = new ArrayList<LinkInfoData>();
		for (LinkInfoData infoProp : getInfoProperties()) {
			String value = firstInLanguage(linkModel, entityURL, infoProp.getPropName(), language, used);
			if (value != null) {
				infoProp.setValue(value);
				enrichmentInfo.add(infoProp);
			}
		}
		linkEnrichment.setInfoList(enrichmentInfo);
		linkEnrichment.setSourceTriples(used);
	}

	/**
	 * The value of the first IRI, or literal in the given language or with no
	 * language, for a property of the entity. Adds the triple to {@code used}.
	 */
	private static String firstInLanguage(RdfGraph graph, String entity, String property,
	        String language, List<Triple> used) {
		for (Triple triple : graph.find(entity, property, null)) {
			Triple.Node node = triple.object();
			if (node.isIri() || !node.hasLanguage()
			        || node.language().equalsIgnoreCase(language)) {
				used.add(triple);
				return node.value();
			}
		}
		return null;
	}

	/**
	 * Downloads an image from a specific URL. If the URL is redirecting to
	 * another, it follows the URL chain till the image is found.
	 * 
	 * @param imagUrl
	 *            the image URL
	 * @return the image
	 */
	public static Image downloadImage(String imagUrl) {

		Image image = null;
		try {
			URL url = new URL(imagUrl);
			while (image == null && url != null) {
				image = ImageIO.read(url);
				if (image == null) {
					HttpURLConnection conn = (HttpURLConnection) url
					        .openConnection();
					HttpURLConnection.setFollowRedirects(false);
					String urlStr = conn.getHeaderField("Location");
					if (urlStr != null) {
						url = new URL(urlStr);
					} else {
						url = null;
					}
				}
			}
		} catch (MalformedURLException e) {
			LOG.error("Error in the image URL: " + imagUrl, e);
		} catch (IOException e) {
			LOG.error("Error while downloading the image with URL " + imagUrl, e);
		}
		return image;
	}
}
