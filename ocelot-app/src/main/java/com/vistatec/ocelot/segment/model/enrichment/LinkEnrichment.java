package com.vistatec.ocelot.segment.model.enrichment;

import java.awt.Image;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import com.vistatec.ocelot.jsonld.Triple;

/**
 * Link enrichment class.
 */
public class LinkEnrichment extends Enrichment {

	/** The marker tag. */
	public final static String MARKER_TAG = "ex:json-ld";

	/** The tag name. */
	private final static String TAG_NAME = "xmlns:ex";

	/** The tag value. */
	private final static String TAG_VALUE = "http://example.com";

	/** The reference entity. */
	private String referenceEntity;

	/** The entity name. */
	private LinkInfoData entityName;

	/** The short description. */
	private LinkInfoData shortDescription;

	/** The long description. */
	private LinkInfoData longDescription;

	/** The list of info data. */
	private List<LinkInfoData> infoList;

	/** The image URL. */
	private LinkInfoData imageURL;

	/** The image, downloaded from imageURL on first use. */
	private Image image;

	/** Tried if the image at imageURL cannot be downloaded. */
	private LinkInfoData fallbackImageURL;

	private boolean imageLoadAttempted;

	/** The homepage link. */
	private LinkInfoData homePage;

	/** The wikipedia link. */
	private LinkInfoData wikiPage;

	/** The context for the triples model. */
	private Map<String, String> context;
	
	/** The link language. */
	private String language;
	
	/** List of links about topics related to this entity. */
	private LinkInfoData seeAlsoLinks;

	/** The triples this link was read from, or null if it wasn't read from a file. */
	private List<Triple> sourceTriples;
	
	/**
	 * Constructor.
	 * 
	 * @param nifOffsetString
	 *            the NIF offset string.
	 */
	public LinkEnrichment(String nifOffsetString, String language) {
		super(Enrichment.LINK_TYPE, nifOffsetString);
		this.language = language;
	}

	/**
	 * Constructor.
	 * 
	 * @param offsetStartIndex
	 *            the offset start index.
	 * @param offsetEndIndex
	 *            the offset end index.
	 */
	public LinkEnrichment(int offsetStartIndex, int offsetEndIndex, String language) {
		super(Enrichment.LINK_TYPE, offsetStartIndex, offsetEndIndex);
		this.language = language;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see com.vistatec.ocelot.segment.model.enrichment.Enrichment#getTagType()
	 */
	@Override
	public String getTagType() {
		return null;
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see com.vistatec.ocelot.segment.model.enrichment.Enrichment#getTag()
	 */
	@Override
	public String getTag() {
		return TAG_NAME;
	}

	/**
	 * Gets the entity name.
	 * 
	 * @return the entity name.
	 */
	public LinkInfoData getEntityName() {
		return entityName;
	}

	/**
	 * Sets the entity name.
	 * 
	 * @param entityName
	 *            the entity name.
	 * @param propName
	 *            the entity property name.
	 */
	public void setEntityName(String entityName, String propName) {
		this.entityName = new LinkInfoData(propName, null, String.class);
		this.entityName.setValue(entityName);
	}

	/**
	 * Gets the short description.
	 * 
	 * @return the short description.
	 */
	public LinkInfoData getShortDescription() {
		return shortDescription;
	}

	/**
	 * Sets the the short description.
	 * 
	 * @param shortDescription
	 *            the short description.
	 * @param propName
	 *            the short description property name.
	 */
	public void setShortDescription(String shortDescription, String propName) {
		this.shortDescription = new LinkInfoData(propName, null, String.class);
		this.shortDescription.setValue(shortDescription);
	}

	/**
	 * Gets the long description.
	 * 
	 * @return the long description.
	 */
	public LinkInfoData getLongDescription() {
		return longDescription;
	}

	/**
	 * Sets the long description.
	 * 
	 * @param longDescription
	 *            the long description.
	 * @param propName
	 *            the long description property name.
	 */
	public void setLongDescription(String longDescription, String propName) {
		this.longDescription = new LinkInfoData(propName, null, String.class);
		this.longDescription.setValue(longDescription);
	}
	
	public LinkInfoData getSeeAlsoLinks(){
		return seeAlsoLinks;
	}
	
	public void setSeeAlsoLinks(List<String> links, String propName){
		this.seeAlsoLinks = new LinkInfoData(propName, null, String.class );
		this.seeAlsoLinks.setValueList(links);
	}
	

	/**
	 * Gets the list of info data.
	 * 
	 * @return the list of info data.
	 */
	public List<LinkInfoData> getInfoList() {
		return infoList;
	}

	/**
	 * Sets the list of info data.
	 * 
	 * @param infoList
	 *            the list of info data.
	 */
	public void setInfoList(List<LinkInfoData> infoList) {
		this.infoList = infoList;
	}

	/**
	 * Gets the image.
	 * 
	 * @return the image.
	 */
	public synchronized Image getImage() {
		if (image == null && !imageLoadAttempted) {
			imageLoadAttempted = true;
			if (imageURL != null) {
				image = ELinkEnrichmentsConstants.downloadImage(imageURL.getValue());
			}
			if (image == null && fallbackImageURL != null) {
				image = ELinkEnrichmentsConstants.downloadImage(fallbackImageURL.getValue());
				if (image != null) {
					imageURL = fallbackImageURL;
				}
			}
		}
		return image;
	}

	/**
	 * Sets the image.
	 * 
	 * @param image
	 *            the image.
	 */
	public void setImage(Image image) {
		this.image = image;
	}

	/**
	 * Gets the home page and wikipedia links.
	 * 
	 * @return the links.
	 */
	public List<String> getLinks() {

		List<String> links = new ArrayList<String>();
		if (wikiPage != null) {
			links.add(wikiPage.getValue());
		}
		if (homePage != null) {
			links.add(homePage.getValue());
		}

		return links;
	}

	/**
	 * Sets the home page link.
	 * 
	 * @param homePage
	 *            the home page link.
	 * @param propName
	 *            the home page property name.
	 */
	public void setHomePage(String homePage, String propName) {
		this.homePage = new LinkInfoData(propName, null, String.class);
		this.homePage.setValue(homePage);
	}

	/**
	 * Gets the home page link.
	 * 
	 * @return the home page link.
	 */
	public LinkInfoData getHomePage() {
		return homePage;
	}

	/**
	 * Sets the wikipedia page link.
	 * 
	 * @param wikiPage
	 *            the wikipedia page link.
	 * @param propName
	 *            the wikipedia page property name.
	 */
	public void setWikiPage(String wikiPage, String propName) {
		this.wikiPage = new LinkInfoData(propName, null, String.class);
		this.wikiPage.setValue(wikiPage);
	}

	/**
	 * Gets the wikipedia page link.
	 * 
	 * @return the wikipedia page link.
	 */
	public LinkInfoData getWikiPage() {
		return wikiPage;
	}

	/**
	 * Sets the referenced entity.
	 * 
	 * @param referenceEntity
	 *            the referenced entity.
	 */
	public void setReferenceEntity(String referenceEntity) {
		this.referenceEntity = referenceEntity;
	}

	/**
	 * Gets the referenced entity.
	 * 
	 * @return the referenced entity.
	 */
	public String getReferenceEntity() {
		return referenceEntity;
	}

	/**
	 * Gets the image URL.
	 * 
	 * @return the image URL.
	 */
	public LinkInfoData getImageURL() {

		return imageURL;
	}

	/**
	 * Sets the image URL.
	 * 
	 * @param imageURL
	 *            the image URL.
	 * @param propName
	 *            the image URL property name.
	 */
	public void setImageURL(String imageURL, String propName) {
		this.imageURL = new LinkInfoData(propName, null, String.class);
		this.imageURL.setValue(imageURL);
	}

	/**
	 * Sets an image URL to try if the one from {@link #setImageURL} cannot be
	 * downloaded.
	 */
	void setFallbackImageURL(String imageURL, String propName) {
		if (imageURL == null) {
			this.fallbackImageURL = null;
		} else {
			this.fallbackImageURL = new LinkInfoData(propName, null, String.class);
			this.fallbackImageURL.setValue(imageURL);
		}
	}

	/**
	 * Sets the context for the triples model.
	 * 
	 * @param context
	 *            the context for the triples model.
	 */
	public void setContext(final Map<String, String> context) {
		this.context = context;
	}

	/**
	 * Gets the context for the triples model.
	 * 
	 * @return the context for the triples model.
	 */
	public Map<String, String> getContext() {
		return context;
	}
	
	
	/*
	 * (non-Javadoc)
	 * 
	 * @see java.lang.Object#toString()
	 */
	@Override
	public String toString() {

		return entityName.getValue();
	}

	/*
	 * (non-Javadoc)
	 * 
	 * @see
	 * com.vistatec.ocelot.segment.model.enrichment.Enrichment#getTagValue()
	 */
	@Override
	public String getTagValue() {
		return TAG_VALUE;
	}

	@Override
	public String getMarkerTag() {
		// TODO Auto-generated method stub
		return MARKER_TAG;
	}
	
	
	/**
	 * Gets the link language.
	 * @return the link language.
	 */
	public String getLanguage() {
		return language;
	}

	/**
	 * Records the triples this link was read from, which
	 * {@link #getPropertyTriples()} then returns as they are.
	 */
	public void setSourceTriples(List<Triple> sourceTriples) {
		this.sourceTriples = sourceTriples == null ? null : new ArrayList<>(sourceTriples);
	}

	/**
	 * This link's properties as triples about the referenced entity, as written
	 * to the {@code ex:json-ld} block on save. A link read from a file gives back
	 * the triples it was read from, unchanged; rebuilding them from the fields
	 * would tag every literal with this link's language and invent a label for
	 * an entity that had none.
	 */
	public List<Triple> getPropertyTriples() {
		if (sourceTriples != null) {
			return new ArrayList<>(sourceTriples);
		}
		List<Triple> triples = new ArrayList<>();
		addLiteral(triples, entityName);
		addLiteral(triples, shortDescription);
		addLiteral(triples, longDescription);
		if (imageURL != null) {
			// Untagged: image URLs are read back whatever the language.
			triples.add(Triple.literal(referenceEntity, imageURL.getPropName(), imageURL.getValue(), null));
		}
		addLiteral(triples, homePage);
		addLiteral(triples, wikiPage);
		if (seeAlsoLinks != null && seeAlsoLinks.getListOfValues() != null) {
			for (String value : seeAlsoLinks.getListOfValues()) {
				triples.add(Triple.iri(referenceEntity, seeAlsoLinks.getPropName(), value));
			}
		}
		if (infoList != null) {
			for (LinkInfoData info : infoList) {
				triples.add(Triple.literal(referenceEntity, info.getPropName(), info.getValue(), language));
			}
		}
		return triples;
	}

	private void addLiteral(List<Triple> triples, LinkInfoData info) {
		if (info != null) {
			triples.add(Triple.literal(referenceEntity, info.getPropName(), info.getValue(), language));
		}
	}

	@Override
	public boolean equals(Object obj) {

		if (obj instanceof LinkEnrichment) {
			return referenceEntity
					.equals(((LinkEnrichment) obj).referenceEntity)
					&& offsetStartIdx == ((LinkEnrichment) obj).offsetStartIdx
					&& offsetEndIdx == ((LinkEnrichment) obj).offsetEndIdx;
		} else {
			return super.equals(obj);
		}
	}

	@Override
	public int hashCode() {
		return 31 * referenceEntity.hashCode() * offsetStartIdx * offsetEndIdx;
	}
}
