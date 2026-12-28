package com.vistatec.ocelot;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.UserProvenance;
import com.vistatec.ocelot.di.OcelotModule;
import com.vistatec.ocelot.events.LQIAdditionEvent;
import com.vistatec.ocelot.events.ProvenanceAddEvent;
import com.vistatec.ocelot.events.UserProfileSaveEvent;
import com.vistatec.ocelot.events.api.OcelotEventQueue;
import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.its.stats.model.ITSStats;
import com.vistatec.ocelot.segment.model.OcelotSegment;
import com.vistatec.ocelot.services.ITSDocStatsService;
import com.vistatec.ocelot.services.SegmentService;
import com.vistatec.ocelot.tm.TmManager;

/**
 * Posts events through the application as {@link OcelotModule} and
 * {@link Ocelot} wire it, and checks that the components that only ever hear
 * about things through events (and that nothing else asks for) still do.
 */
public class TestEventWiring {
    @Rule
    public TemporaryFolder tmp = new TemporaryFolder();

    private String savedHome;
    private Injector injector;
    private OcelotEventQueue eventQueue;
    private OcelotApp app;
    private SegmentService segments;

    @Before
    public void setUp() throws Exception {
        savedHome = System.getProperty("user.home");
        System.setProperty("user.home", tmp.newFolder("home").getAbsolutePath());
        injector = Guice.createInjector(new OcelotModule());
        injector.getInstance(Ocelot.class);
        eventQueue = injector.getInstance(OcelotEventQueue.class);
        app = injector.getInstance(OcelotApp.class);
        segments = injector.getInstance(SegmentService.class);

        File xliff = tmp.newFile("test.xlf");
        Files.copy(TestEventWiring.class.getResourceAsStream("/test.xlf"), xliff.toPath(),
                StandardCopyOption.REPLACE_EXISTING);
        app.openFile(xliff, false);
        // Ocelot reloads its table later, on the event thread. With no frame
        // (run() isn't called here) that fails and logs, which doesn't matter
        // to these tests.
        SwingUtilities.invokeAndWait(() -> {});
    }

    @After
    public void tearDown() {
        System.setProperty("user.home", savedHome);
    }

    @Test
    public void openingAFileReachesTheTmxWriter() throws Exception {
        assertTrue(segments.getNumSegments() > 0);
        File tmx = new File(tmp.getRoot(), "out.tmx");
        // Throws if the TMX writer never heard about the open file.
        injector.getInstance(TmManager.class).saveOpenFileAsTmx(tmx);
        assertTrue(tmx.length() > 0);
    }

    @Test
    public void addingAnIssueUpdatesTheSegmentStatsAndDirtyFlag() {
        assertFalse(app.isFileDirty());
        OcelotSegment seg = segments.getSegment(0);
        int before = seg.getLQI().size();

        LanguageQualityIssue lqi = new LanguageQualityIssue();
        lqi.setType("terminology");
        lqi.setSeverity(50);
        lqi.setComment("test");
        eventQueue.post(new LQIAdditionEvent(lqi, seg));

        assertEquals(before + 1, seg.getLQI().size());
        assertTrue(app.isFileDirty());
        ITSDocStatsService stats = injector.getInstance(ITSDocStatsService.class);
        assertTrue("doc stats should count the issue", hasStat(stats, "terminology"));
    }

    @Test
    public void addingProvenanceUpdatesTheSegmentStatsAndDirtyFlag() {
        OcelotSegment seg = segments.getSegment(0);
        int before = seg.getProvenance().size();

        eventQueue.post(new ProvenanceAddEvent(new UserProvenance("Rev Person", "Rev Org", null), seg, true));

        assertEquals(before + 1, seg.getProvenance().size());
        assertTrue(app.isFileDirty());
        ITSDocStatsService stats = injector.getInstance(ITSDocStatsService.class);
        assertTrue("doc stats should count the provenance", hasStat(stats, "Rev Person"));
    }

    @Test
    public void savingTheUserProfileReachesTheProvenanceService() {
        eventQueue.post(new UserProfileSaveEvent(new UserProvenance("Someone", "Some Org", null)));
        UserProvenance saved = injector.getInstance(JsonConfigService.class).getUserProvenance();
        assertEquals("Someone", saved.getRevPerson());
    }

    private static boolean hasStat(ITSDocStatsService stats, String value) {
        for (int i = 0; i < stats.getNumStats(); i++) {
            ITSStats stat = stats.getItsStatistic(i);
            if (value.equals(stat.getType()) || value.equals(stat.getValue())) {
                return true;
            }
        }
        return false;
    }
}
