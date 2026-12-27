package com.vistatec.ocelot.tm.okapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.List;

import org.jmock.Expectations;
import org.jmock.Mockery;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.Test;

import com.vistatec.ocelot.config.ConfigTransferService;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.config.json.OcelotRootConfig;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.segment.model.SimpleSegmentVariant;
import com.vistatec.ocelot.tm.TmMatch;
import com.vistatec.ocelot.tm.TmPenalizer;
import com.vistatec.ocelot.tm.TmTmxWriter;

public class TestOkapiTmService {
    private final Mockery mockery = new Mockery();
    private final ConfigTransferService cfgXService = mockery.mock(ConfigTransferService.class);

    private OkapiTmService tmService;
    private int buildCount;
    private File testTm;

    @Before
    public void before() throws URISyntaxException, IOException, TransferException {
        File testTmIndices = OkapiTmTestHelpers.getTestOkapiTmDir();
        OkapiTmTestHelpers.deleteDirectory(testTmIndices);
        testTmIndices.mkdirs();

        this.testTm = new File(TestOkapiTmService.class.getResource("simple_tm.tmx").toURI());
    }

    @Test
    public void testFuzzy() throws TransferException, URISyntaxException, IOException {
        final OcelotRootConfig config = new TmConfigBuilder(OkapiTmTestHelpers.getTestOkapiTmDir())
                    .tmName("simple_tm")
                    .testTmFileResource(testTm)
                    .fuzzyThreshold(0.01)
                    .maxResults(5)
                    .build();
        this.tmService = new OkapiTmServiceBuilder(config).build();

        List<SegmentAtom> appleOrange = new SimpleSegmentVariant("apple orange").getAtoms();
        List<TmMatch> appleOrangeResults = tmService.getFuzzyTermMatches(appleOrange);
        assertEquals(2, appleOrangeResults.size());
        assertEquals("apple orange pear", appleOrangeResults.get(0).getSource().getDisplayText());
        assertEquals("simple_tm", appleOrangeResults.get(0).getTmOrigin());
        assertEquals("orange apple pear", appleOrangeResults.get(1).getSource().getDisplayText());
        assertEquals("simple_tm", appleOrangeResults.get(1).getTmOrigin());

        List<SegmentAtom> orangeApple = new SimpleSegmentVariant("orange apple").getAtoms();
        List<TmMatch> orangeAppleResults = tmService.getFuzzyTermMatches(orangeApple);
        assertEquals(2, appleOrangeResults.size());
        assertEquals("orange apple pear", orangeAppleResults.get(0).getSource().getDisplayText());
        assertEquals("simple_tm", orangeAppleResults.get(0).getTmOrigin());
        assertEquals("apple orange pear", orangeAppleResults.get(1).getSource().getDisplayText());
        assertEquals("simple_tm", orangeAppleResults.get(1).getTmOrigin());

        List<SegmentAtom> watermelon = new SimpleSegmentVariant("watermelon").getAtoms();
        List<TmMatch> watermelonResults = tmService.getFuzzyTermMatches(watermelon);
        assertEquals(1, watermelonResults.size());
        assertEquals("watermelon pineapple", watermelonResults.get(0).getSource().getDisplayText());
        assertEquals("simple_tm", watermelonResults.get(0).getTmOrigin());
    }

    @Test
    public void testFuzzyThresholdIsAFraction() throws TransferException, URISyntaxException, IOException {
        // 1.0 is 100%: "apple orange" has no exact match. (The threshold used to
        // be truncated to an int percentage, so 1.0 meant 1% and 0.75 meant 0%.)
        final OcelotRootConfig config = new TmConfigBuilder(OkapiTmTestHelpers.getTestOkapiTmDir())
                    .tmName("simple_tm")
                    .testTmFileResource(testTm)
                    .fuzzyThreshold(1.0)
                    .maxResults(5)
                    .build();
        this.tmService = new OkapiTmServiceBuilder(config).build();
        List<SegmentAtom> appleOrange = new SimpleSegmentVariant("apple orange").getAtoms();
        assertEquals(0, tmService.getFuzzyTermMatches(appleOrange).size());

        config.getTmManagement().setFuzzyThreshold(0.01);
        assertEquals(2, tmService.getFuzzyTermMatches(appleOrange).size());
    }

    @Test
    public void testThresholdToPercent() {
        assertEquals(75, OkapiTmService.toPercent(0.75));
        assertEquals(70, OkapiTmService.toPercent(0.7f)); // 0.699999988 as a double
        assertEquals(1, OkapiTmService.toPercent(0.01));
        assertEquals(100, OkapiTmService.toPercent(1.0));
        assertEquals(100, OkapiTmService.toPercent(75)); // a percentage by mistake: clamped
        assertEquals(0, OkapiTmService.toPercent(-0.5));
    }

    @Test
    public void testConcordance() throws TransferException, URISyntaxException, IOException {
        final OcelotRootConfig config = new TmConfigBuilder(OkapiTmTestHelpers.getTestOkapiTmDir())
                    .tmName("simple_tm")
                    .testTmFileResource(testTm)
                    .fuzzyThreshold(0.01)
                    .maxResults(5)
                    .build();
        this.tmService = new OkapiTmServiceBuilder(config).build();

        List<SegmentAtom> apple = new SimpleSegmentVariant("apple").getAtoms();
        List<TmMatch> results = tmService.getConcordanceMatches(apple);
        assertEquals(4, results.size());
    }

    @Test
    public void testSearchOnlyEnabled() throws TransferException, URISyntaxException, IOException {
        final OcelotRootConfig config = new TmConfigBuilder(OkapiTmTestHelpers.getTestOkapiTmDir())
                    .tmName("simple_tm")
                    .testTmFileResource(testTm)
                    .fuzzyThreshold(0.01)
                    .maxResults(5)
                    .build();
        this.tmService = new OkapiTmServiceBuilder(config).build();

        List<SegmentAtom> apple = new SimpleSegmentVariant("apple").getAtoms();
        List<TmMatch> results = tmService.getConcordanceMatches(apple);
        assertEquals(4, results.size());

        config.getTmManagement().getTms().get(0).setEnabled(false);
        results = tmService.getConcordanceMatches(apple);
        assertEquals(0, results.size());
    }

    @Test
    public void testUnreadableIndexIsRebuilt() throws TransferException, URISyntaxException, IOException {
        final OcelotRootConfig config = new TmConfigBuilder(OkapiTmTestHelpers.getTestOkapiTmDir())
                    .tmName("simple_tm")
                    .testTmFileResource(testTm)
                    .fuzzyThreshold(0.01)
                    .maxResults(5)
                    .build();
        new OkapiTmServiceBuilder(config).build();

        // Overwrite the commit point with bytes that lack Lucene's codec
        // header. Lucene treats that the same way as an index written by
        // Lucene 3.x (what Ocelot used before Okapi 1.48): it throws
        // IndexFormatTooOldException.
        File pensieve = new File(new File(OkapiTmTestHelpers.getTestOkapiTmDir(), "simple_tm"), "pensieve");
        File[] segments = pensieve.listFiles((dir, name) -> name.startsWith("segments_"));
        assertNotNull(segments);
        assertEquals(1, segments.length);
        java.nio.file.Files.write(segments[0].toPath(), new byte[] { 0, 1, 2, 3, 4, 5, 6, 7 });

        // A new manager must notice and rebuild the index from the TMX.
        this.tmService = new OkapiTmServiceBuilder(config).build();
        List<TmMatch> results = tmService.getConcordanceMatches(new SimpleSegmentVariant("apple").getAtoms());
        assertEquals(4, results.size());
    }

    @AfterClass
    public static void cleanup() throws URISyntaxException {
        OkapiTmTestHelpers.deleteDirectory(OkapiTmTestHelpers.getTestOkapiTmDir());
    }

    private class OkapiTmServiceBuilder {
        private final OcelotRootConfig config;

        public OkapiTmServiceBuilder(OcelotRootConfig config) {
            this.config = config;
        }

        public OkapiTmService build() throws TransferException, URISyntaxException, IOException {
            // Unique names, so one test can build more than one service.
            int n = ++buildCount;
            TmTmxWriter tmxWriter = mockery.mock(TmTmxWriter.class, "tmxWriter" + n);
            final TmPenalizer penalizer = mockery.mock(TmPenalizer.class, "penalizer" + n);

            mockery.checking(new Expectations() {
                {
                    allowing(cfgXService).read();
                        will(returnValue(config));
                    allowing(cfgXService).save(with(any(OcelotRootConfig.class)));
                    allowing(penalizer).applyPenalties(with(any(List.class)));
                        will(new OkapiTmTestHelpers.ReturnFirstArgument());
                }
            });

            OcelotJsonConfigService cfgService = new OcelotJsonConfigService(cfgXService);
            OkapiTmManager tmManager = new OkapiTmManager(OkapiTmTestHelpers.getTestOkapiTmDir(), cfgService, tmxWriter);
            return new OkapiTmService(tmManager, penalizer, cfgService);
        }
    }
}
