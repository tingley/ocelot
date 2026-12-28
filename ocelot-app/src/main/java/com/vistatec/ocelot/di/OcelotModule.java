package com.vistatec.ocelot.di;

import java.io.File;
import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.eventbus.EventBus;
import com.google.inject.AbstractModule;
import com.google.inject.Inject;
import com.google.inject.Provides;
import com.google.inject.Scopes;
import com.google.inject.Singleton;
import com.google.inject.matcher.Matchers;
import com.google.inject.name.Named;
import com.google.inject.name.Names;
import com.google.inject.spi.ProvisionListener;
import com.vistatec.ocelot.DefaultPlatformSupport;
import com.vistatec.ocelot.OSXPlatformSupport;
import com.vistatec.ocelot.OcelotApp;
import com.vistatec.ocelot.PlatformSupport;
import com.vistatec.ocelot.config.ConfigurationException;
import com.vistatec.ocelot.config.ConfigurationManager;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.LqiJsonConfigService;
import com.vistatec.ocelot.config.ProfileConfigService;
import com.vistatec.ocelot.events.api.EventBusWrapper;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.events.api.OcelotEventQueueListener;
import com.vistatec.ocelot.extensions.ExtensionHost;
import com.vistatec.ocelot.findrep.FindAndReplaceController;
import com.vistatec.ocelot.lqi.LQIGridController;
import com.vistatec.ocelot.plugins.PluginManager;
import com.vistatec.ocelot.profile.ProfileManager;
import com.vistatec.ocelot.quality.QualityScoreController;
import com.vistatec.ocelot.rules.RuleConfiguration;
import com.vistatec.ocelot.rules.RulesParser;
import com.vistatec.ocelot.services.ITSDocStatsService;
import com.vistatec.ocelot.services.OkapiXliffService;
import com.vistatec.ocelot.services.ProvenanceService;
import com.vistatec.ocelot.services.SegmentService;
import com.vistatec.ocelot.services.SegmentServiceImpl;
import com.vistatec.ocelot.services.XliffService;
import com.vistatec.ocelot.spellcheck.SpellcheckController;
import com.vistatec.ocelot.timer.ReviewTimeController;
import com.vistatec.ocelot.tm.TmManager;
import com.vistatec.ocelot.tm.TmPenalizer;
import com.vistatec.ocelot.tm.TmService;
import com.vistatec.ocelot.tm.TmTmxWriter;
import com.vistatec.ocelot.tm.gui.TmGuiManager;
import com.vistatec.ocelot.tm.okapi.OkapiTmManager;
import com.vistatec.ocelot.tm.okapi.OkapiTmService;
import com.vistatec.ocelot.tm.okapi.OkapiTmxWriter;
import com.vistatec.ocelot.tm.penalty.SimpleTmPenalizer;

/**
 * Main Ocelot object dependency context module.
 * <p>
 * Every object Guice builds that is an {@link OcelotEventQueueListener} is
 * registered with the event queue as soon as it has been built. Objects
 * created with {@code new} still register themselves.
 * <p>
 * The application's components are singletons, all created at startup by
 * {@link StartupComponents}, in the order given there: several only ever
 * hear about things through events, so nothing else would create them, and
 * Guava calls each event's handlers in the order they were registered.
 */
public class OcelotModule extends AbstractModule {
    private static final Logger LOG = LoggerFactory.getLogger(OcelotModule.class);

    @Override
    protected void configure() {
        OcelotEventQueue eventQueue = new EventBusWrapper(new EventBus());
        bind(OcelotEventQueue.class).toInstance(eventQueue);
        bindListener(Matchers.any(), new ProvisionListener() {
            @Override
            public <T> void onProvision(ProvisionInvocation<T> provision) {
                if (provision.provision() instanceof OcelotEventQueueListener listener) {
                    eventQueue.registerListener(listener);
                }
            }
        });

        bind(PlatformSupport.class).toInstance(getPlatformSupport());

        try {
            File ocelotDir = new File(System.getProperty("user.home"), ".ocelot");
            ocelotDir.mkdirs();
            ConfigurationManager confManager = new ConfigurationManager();
            confManager.readAndCheckConfiguration(ocelotDir);
            bind(ProfileConfigService.class).toInstance(confManager.getProfileConnfigService());
            bind(JsonConfigService.class).toInstance(confManager.getOcelotConfigService());
            bind(LqiJsonConfigService.class).toInstance(confManager.getLqiConfigService());
            bind(RuleConfiguration.class).toInstance(
                    new RulesParser().loadConfig(confManager.getRulesConfigs().getRulesReader()));

            File pluginsDir = confManager.getPluginsFolder();
            bindDir(Dirs.CONFIG, confManager.getOcelotMainConfigurationFolder());
            bindDir(Dirs.PLUGINS, pluginsDir);
            bindDir(Dirs.PLUGIN_DATA, new File(pluginsDir.getParentFile(), "plugin-data"));
            bindDir(Dirs.TM, confManager.getTmConfigDir());
        } catch (IOException | ConfigurationException ex) {
            LOG.error("Failed to initialize configuration", ex);
            System.exit(1);
        }

        bind(ProfileManager.class).in(Scopes.SINGLETON);
        bind(SegmentService.class).to(SegmentServiceImpl.class).in(Scopes.SINGLETON);
        bind(TmTmxWriter.class).to(OkapiTmxWriter.class).in(Scopes.SINGLETON);
        // OkapiTmService takes the OkapiTmManager itself: one instance for both keys.
        bind(OkapiTmManager.class).in(Scopes.SINGLETON);
        bind(TmManager.class).to(OkapiTmManager.class);
        bind(TmPenalizer.class).to(SimpleTmPenalizer.class).in(Scopes.SINGLETON);
        bind(TmService.class).to(OkapiTmService.class).in(Scopes.SINGLETON);
        bind(TmGuiManager.class).in(Scopes.SINGLETON);
        bind(LQIGridController.class).in(Scopes.SINGLETON);
        bind(FindAndReplaceController.class).in(Scopes.SINGLETON);
        bind(SpellcheckController.class).in(Scopes.SINGLETON);
        bind(ReviewTimeController.class).in(Scopes.SINGLETON);
        bind(QualityScoreController.class).in(Scopes.SINGLETON);
        bind(ProvenanceService.class).in(Scopes.SINGLETON);
        bind(ITSDocStatsService.class).in(Scopes.SINGLETON);
        bind(XliffService.class).to(OkapiXliffService.class).in(Scopes.SINGLETON);
        bind(OcelotApp.class).in(Scopes.SINGLETON);

        bind(StartupComponents.class).asEagerSingleton();
    }

    private void bindDir(String name, File dir) {
        bind(File.class).annotatedWith(Names.named(name)).toInstance(dir);
    }

    @Provides
    @Singleton
    ExtensionHost extensionHost(@Named(Dirs.PLUGINS) File pluginsDir, @Named(Dirs.PLUGIN_DATA) File dataDir,
            OcelotEventQueue eventQueue, JsonConfigService config, LqiJsonConfigService lqiConfig) {
        ExtensionHost host = new ExtensionHost(pluginsDir, dataDir, eventQueue, config, true);
        host.setQualityGrid(QualityScoreController.readActiveGrid(lqiConfig));
        host.start();
        return host;
    }

    /** Asks for the ExtensionHost first, so that PF4J plugins are loaded before old-style ones. */
    @Provides
    @Singleton
    PluginManager pluginManager(ExtensionHost extensionHost, JsonConfigService config,
            @Named(Dirs.PLUGINS) File pluginsDir, OcelotEventQueue eventQueue) throws IOException {
        PluginManager pluginManager = new PluginManager(config, pluginsDir, eventQueue, extensionHost);
        pluginManager.discover();
        return pluginManager;
    }

    /**
     * Creates the components at startup. Guice resolves constructor
     * parameters in order, so this order is the order they register for
     * events in. {@code TestEventSubscribers} checks the result.
     */
    static class StartupComponents {
        @Inject
        StartupComponents(ProfileManager profileManager, ExtensionHost extensionHost, PluginManager pluginManager,
                SegmentService segmentService, TmTmxWriter tmxWriter, LQIGridController lqiGridController,
                FindAndReplaceController frController, SpellcheckController spellcheckController,
                ReviewTimeController reviewTimeController, QualityScoreController qualityScoreController,
                ProvenanceService provenanceService, ITSDocStatsService docStatsService,
                XliffService xliffService, TmGuiManager tmGuiManager, OcelotApp ocelotApp) {
        }
    }

    private static PlatformSupport getPlatformSupport() {
        String os = System.getProperty("os.name");
        if (os.startsWith("Mac")) {
            return new OSXPlatformSupport();
        }
        return new DefaultPlatformSupport();
    }
}
