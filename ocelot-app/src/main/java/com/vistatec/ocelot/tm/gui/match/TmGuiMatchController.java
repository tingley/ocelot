package com.vistatec.ocelot.tm.gui.match;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.io.IOException;
import java.util.List;

import javax.swing.JOptionPane;
import javax.swing.JTabbedPane;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.segment.model.SegmentVariant;
import com.vistatec.ocelot.tm.TmMatch;
import com.vistatec.ocelot.tm.TmSearches;
import com.vistatec.ocelot.tm.TmService;

/**
 * This class stands over all graphic processes pertaining the TM match
 * functionalities: translations matches and concordance search. It manages two
 * detachable panels: the <code>TranslationsPanel</code>.
 */
/**
 * The Translations and Concordance Search panels. Searching for the selected
 * segment is {@link TmSearches}'s job: this only shows what it finds.
 */
public class TmGuiMatchController implements TmSearches.Listener {
    private static final Logger LOG = LoggerFactory.getLogger(TmGuiMatchController.class);

	/** For concordance search. */
	private final TmService tmService;

	/** Finds matches for the selected segment, and applies them. */
	private final TmSearches searches;

	/** The concordance search panel. */
	private ConcordanceSearchPanel concordancePanel;

	/** The translations panel. */
	private TranslationsPanel translationsPanel;

	/** The tabbed pane containing translations and concordance search panel. */
	private JTabbedPane tmPanel;

	/** The component containing the TM tabbed panel in Ocelot main frame. */
	private Container tmPanelContainer;

	public TmGuiMatchController(final TmService tmService, final TmSearches searches) {
		this.tmService = tmService;
		this.searches = searches;
		searches.setListener(this);
	}

	@Override
	public void searching(OcelotSegment segment) {
		if (translationsPanel != null) {
			selectTranslationsTab();
			translationsPanel.setLoading();
		}
	}

	@Override
	public void found(OcelotSegment segment, List<TmMatch> matches) {
		if (translationsPanel != null) {
			translationsPanel.setTranslationSearchResults(segment, matches);
		}
	}

	/**
	 * Gets the results of the Concordance Search.
	 * 
	 * @param currentSelection
	 *            list of segment atoms containg the searched string.
	 * @return the segments matching the concordance string.
	 */
	public List<TmMatch> getConcordanceMatches(
	        List<SegmentAtom> currentSelection) {

		List<TmMatch> matches = null;
		try {
			matches = tmService.getConcordanceMatches(currentSelection);
		} catch (IOException e) {
			LOG.trace("Error while retrieving concordance search matches.", e);
			JOptionPane
			        .showMessageDialog(
			                concordancePanel.getAttachedComponent(),
			                "An error has occured while finding concordance search matches.",
			                "Concordance Search Error",
			                JOptionPane.ERROR_MESSAGE);
		}
		return matches;
	}

	/**
	 * Performs the concordance search for the string passed as parameter.
	 * 
	 * @param text
	 *            the text to be searched.
	 */
	public void performConcordanceSearch(final String text) {

		concordancePanel.setTextAndPerformConcordanceSearch(text);
	}

	/**
	 * Gets the concordance panel.
	 * 
	 * @return the concordance panel.
	 */
	public Component getConcordancePanel() {
		if (concordancePanel == null) {
			concordancePanel = new ConcordanceSearchPanel(this);
		}
		return concordancePanel.getAttachedComponent();
	}

	/**
	 * Replaces the whole content of the target in the selected segment in
	 * Ocelot main grid with the new target passed as parameter.
	 * 
	 * @param newTarget
	 *            the new target.
	 */
	public void replaceTarget(final SegmentVariant newTarget) {
		searches.useMatch(newTarget);
	}

	/**
	 * Gets the tabbed pane containing the translations panel and the
	 * concordance search panel.
	 * 
	 * @return the TM tabbed pane
	 */
	public Component getTmPanel() {

		if (tmPanel == null) {
			tmPanel = new JTabbedPane();

		}
		if (translationsPanel == null) {
			translationsPanel = new TranslationsPanel(this);
		}
		tmPanel.add(translationsPanel.getAttachedComponent());
		if (concordancePanel == null) {
			concordancePanel = new ConcordanceSearchPanel(this);
		}
		tmPanel.add(concordancePanel.getAttachedComponent());
		tmPanel.addContainerListener(new ContainerListener() {

			/*
			 * (non-Javadoc)
			 * 
			 * @see
			 * java.awt.event.ContainerListener#componentRemoved(java.awt.event
			 * .ContainerEvent)
			 */
			@Override
			public void componentRemoved(ContainerEvent e) {
				if (tmPanel.getTabCount() == 0) {
					tmPanelContainer = tmPanel.getParent();
					tmPanelContainer.remove(tmPanel);
					tmPanelContainer.repaint();
				}
			}

			/*
			 * (non-Javadoc)
			 * 
			 * @see
			 * java.awt.event.ContainerListener#componentAdded(java.awt.event
			 * .ContainerEvent)
			 */
			@Override
			public void componentAdded(ContainerEvent e) {
				if (tmPanel.getTabCount() == 1) {
					tmPanelContainer.add(tmPanel);
					tmPanelContainer.repaint();
					tmPanelContainer = null;
				}
			}
		});
		return tmPanel;
	}

	/**
	 * Gets the tabbed panel.
	 * 
	 * @return the tabbed panel
	 */
	public Component getTabbedContainer() {
		return tmPanel;
	}

	/**
	 * Selects the concordance search tab.
	 */
	public void selectConcordanceTab() {
		try {
			tmPanel.setSelectedComponent(concordancePanel
			        .getAttachedComponent());
		} catch (IllegalArgumentException e) {
			// the translation panel has been detached. It's not contained an
		}
	}

	/**
	 * Selects the translations panel tab.
	 */
	public void selectTranslationsTab() {
		try {
			tmPanel.setSelectedComponent(translationsPanel
			        .getAttachedComponent());
		} catch (IllegalArgumentException e) {
			// the translation panel has been detached. It's not contained an
		}
	}

}
