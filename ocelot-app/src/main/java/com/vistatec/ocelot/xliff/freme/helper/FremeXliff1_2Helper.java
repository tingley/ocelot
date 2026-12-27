package com.vistatec.ocelot.xliff.freme.helper;

import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.vistatec.ocelot.segment.model.enrichment.Enrichment;

public class FremeXliff1_2Helper extends FremeXliffHelper {

	private static final String UNIT_NODE_NAME = "trans-unit";

	private static final String TARGET_NODE_NAME = "target";
	
	private static final String SOURCE_NODE_NAME = "source";

	private static final String UNIT_ID_ATTR_NAME = "id";
	
	private static final String TYPE_ATTRIBUTE = "mtype";

	/**
	 * The mtype of a marker that only carries ITS attributes, as in the W3C ITS
	 * 2.0 mapping for XLIFF 1.2. XLIFF 1.2 only allows user-defined values that
	 * start with "x-".
	 */
	public static final String ITS_MTYPE = "x-its";

	/**
	 * The mtype older versions of Ocelot (and FREME) wrote on entity markers.
	 * It isn't valid XLIFF 1.2, but files that have it are still read.
	 */
	public static final String OLD_ITS_MTYPE = "its:any";

	@Override
	public String getUnitNodeName() {
		return UNIT_NODE_NAME;
	}

//	@Override
//	public int getSegmentNumber(String unitId) {
//		int unitIdNum = Integer.parseInt(unitId);
//		return unitIdNum + 1;
//	}
//
//	@Override
//	public String getUnitId(String segmentNumber) {
//		int segmentNumberNum = Integer.parseInt(segmentNumber);
//		return String.valueOf(segmentNumberNum - 1);
//	}

	@Override
	public Element getSourceElement(Element unitElement, String segmentId) {
		NodeList nodes = unitElement.getChildNodes();
		Element source = null;
		int i = 0;
		while(i<nodes.getLength() && source == null){
			if(nodes.item(i).getNodeName().equals(SOURCE_NODE_NAME)){
				source = (Element)nodes.item(i);
			} else {
				i++;
			}
		}
		
		return source;
	}

	@Override
	public Element getTargetElement(Element unitElement, String segmentId) {
		Element targetElement = null;
		NodeList nodes = unitElement.getChildNodes();
		int i = 0;
		while(i<nodes.getLength() && targetElement == null){
			if(nodes.item(i).getNodeName().equals(TARGET_NODE_NAME)){
				targetElement = (Element)nodes.item(i);
			} else {
				i++;
			}
		}
		return targetElement;
	}

	@Override
	public String getUnitId(Element unitElement) {
		return unitElement.getAttribute(UNIT_ID_ATTR_NAME);
	}

	@Override
    public void insertLinkNode(Element unitElement, Node linkNode) {
		
		if(unitElement != null && linkNode != null){
			unitElement.appendChild(linkNode);
		}
    }

	@Override
    public String getTypeAttribute() {
	    return TYPE_ATTRIBUTE;
    }

	/** Enrichments that are "its:any" markers in XLIFF 2.0 are "x-its" ones here. */
	@Override
	public String getMarkerType(Enrichment enrichment) {
		String type = enrichment.getTagType();
		return OLD_ITS_MTYPE.equals(type) ? ITS_MTYPE : type;
	}

	@Override
	public boolean isMarkerType(String type, Enrichment enrichment) {
		if (ITS_MTYPE.equals(getMarkerType(enrichment))) {
			return ITS_MTYPE.equals(type) || OLD_ITS_MTYPE.equals(type);
		}
		return super.isMarkerType(type, enrichment);
	}

}
