package com.vistatec.ocelot;

import java.io.IOException;

import com.google.inject.Inject;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.extensions.ExtensionHost;
import com.vistatec.ocelot.its.stats.view.ITSDocStatsTableView;
import com.vistatec.ocelot.its.view.ProvenanceProfileView;
import com.vistatec.ocelot.lqi.LQIGridController;
import com.vistatec.ocelot.lqi.LqiGrids;
import com.vistatec.ocelot.plugins.PluginManager;
import com.vistatec.ocelot.plugins.PluginManagerView;
import com.vistatec.ocelot.rules.FilterView;
import com.vistatec.ocelot.rules.RuleConfiguration;
import com.vistatec.ocelot.segment.view.SegmentAttributeView;
import com.vistatec.ocelot.segment.view.SegmentTableModel;
import com.vistatec.ocelot.segment.view.SegmentView;
import com.vistatec.ocelot.services.ITSDocStatsService;
import com.vistatec.ocelot.services.SegmentService;
import com.vistatec.ocelot.tm.TmManager;
import com.vistatec.ocelot.tm.TmSearches;
import com.vistatec.ocelot.tm.TmService;
import com.vistatec.ocelot.tm.gui.TmGuiManager;

/**
 * Builds Ocelot's views and dialogs. Guice builds this factory, with the
 * services the views need; the views themselves are plain Swing objects,
 * made here with {@code new}, on the event thread, and registered for events
 * here, in the order these methods are called.
 */
public class OcelotViews {
    private final OcelotEventQueue eventQueue;
    private final SegmentService segmentService;
    private final RuleConfiguration ruleConfig;
    private final JsonConfigService config;
    private final LqiJsonConfigService lqiConfig;
    private final ITSDocStatsService docStatsService;
    private final ExtensionHost extensionHost;
    private final PluginManager pluginManager;
    private final LqiGrids lqiGrids;
    private final PlatformSupport platformSupport;
    private final TmManager tmManager;
    private final TmService tmService;
    private final TmSearches tmSearches;

    @Inject
    public OcelotViews(OcelotEventQueue eventQueue, SegmentService segmentService, RuleConfiguration ruleConfig,
            JsonConfigService config, LqiJsonConfigService lqiConfig, ITSDocStatsService docStatsService,
            ExtensionHost extensionHost, PluginManager pluginManager, LqiGrids lqiGrids,
            PlatformSupport platformSupport, TmManager tmManager, TmService tmService, TmSearches tmSearches) {
        this.eventQueue = eventQueue;
        this.segmentService = segmentService;
        this.ruleConfig = ruleConfig;
        this.config = config;
        this.lqiConfig = lqiConfig;
        this.docStatsService = docStatsService;
        this.extensionHost = extensionHost;
        this.pluginManager = pluginManager;
        this.lqiGrids = lqiGrids;
        this.platformSupport = platformSupport;
        this.tmManager = tmManager;
        this.tmService = tmService;
        this.tmSearches = tmSearches;
    }

    private <T extends OcelotEventQueueListener> T registered(T listener) {
        eventQueue.registerListener(listener);
        return listener;
    }

    /** The segment table. */
    public SegmentView segmentView()
            throws IOException, InstantiationException, IllegalAccessException, TransferException {
        SegmentTableModel model = new SegmentTableModel(segmentService, ruleConfig, config);
        return registered(new SegmentView(eventQueue, model, ruleConfig, extensionHost, lqiConfig));
    }

    /** The tabs of ITS metadata (Doc Stats, LQI, Prov, ...). */
    public SegmentAttributeView segmentAttributeView() {
        return registered(new SegmentAttributeView(eventQueue, new ITSDocStatsTableView(docStatsService), lqiConfig));
    }

    /** The details of the selected segment or metadata. */
    public DetailView detailView() {
        return registered(new DetailView(eventQueue, lqiConfig));
    }

    public FilterView filterView() {
        return new FilterView(ruleConfig);
    }

    public PluginManagerView pluginManagerView() {
        return new PluginManagerView(pluginManager, extensionHost);
    }

    /** It unregisters itself when it closes. */
    /** The TM panels (translations, concordance) and the TM dialogs. */
    public TmGuiManager tmGuiManager() {
        return registered(new TmGuiManager(tmManager, tmService, tmSearches, config));
    }

    /** The LQI grid window and its configurations dialog. */
    public LQIGridController lqiGridController() {
        return registered(new LQIGridController(lqiGrids, platformSupport, config.canShowManageConfsButton()));
    }

    public ProvenanceProfileView provenanceProfileView() {
        return registered(new ProvenanceProfileView(eventQueue, config));
    }
}
