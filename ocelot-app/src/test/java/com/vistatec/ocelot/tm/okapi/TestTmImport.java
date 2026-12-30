package com.vistatec.ocelot.tm.okapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.vistatec.ocelot.config.OcelotJsonConfigTransferService;
import com.vistatec.ocelot.config.OcelotJsonConfigService;
import com.vistatec.ocelot.segment.model.TextAtom;
import com.vistatec.ocelot.tm.TmImportProgress;
import com.vistatec.ocelot.tm.TmMatch;

/** Creating a TM from a TMX: progress, cancelling, and failures. */
public class TestTmImport {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File tmRoot;
	private File dataDir;
	private OcelotJsonConfigService cfg;
	private OkapiTmManager manager;

	@Before
	public void setUp() throws Exception {
		tmRoot = folder.newFolder("tm");
		dataDir = folder.newFolder("data");
		File cfgFile = new File(folder.getRoot(), "ocelot_cfg.json");
		Files.writeString(cfgFile.toPath(), "{}");
		cfg = new OcelotJsonConfigService(new OcelotJsonConfigTransferService(cfgFile));
		manager = new OkapiTmManager(tmRoot, cfg, null);
	}

	/** A TMX with this many units: "Sentence number i about things." */
	private File tmx(String name, int units, boolean truncated) throws Exception {
		return tmx(dataDir, name, "Sentence", units, truncated);
	}

	private File tmx(File dir, String name, String word, int units, boolean truncated) throws Exception {
		StringBuilder b = new StringBuilder("<?xml version=\"1.0\"?>\n<tmx version=\"1.4\"><header creationtool=\"t\" "
				+ "creationtoolversion=\"1\" segtype=\"sentence\" o-tmf=\"t\" adminlang=\"en\" srclang=\"en\" "
				+ "datatype=\"PlainText\"/>\n<body>\n");
		for (int i = 0; i < units; i++) {
			b.append("<tu><tuv xml:lang=\"en\"><seg>").append(word).append(" number ").append(i)
					.append(" about things.</seg></tuv><tuv xml:lang=\"fr\"><seg>Phrase numéro ").append(i)
					.append(" sur des choses.</seg></tuv></tu>\n");
		}
		String text = b.append("</body></tmx>\n").toString();
		if (truncated) {
			text = text.substring(0, text.length() / 2) + "<tu><tuv";
		}
		File f = new File(dir, name);
		Files.writeString(f.toPath(), text, StandardCharsets.UTF_8);
		return f;
	}

	private static class Recorder implements TmImportProgress {
		final List<Integer> counts = new ArrayList<>();
		final int cancelAfter;

		Recorder(int cancelAfter) {
			this.cancelAfter = cancelAfter;
		}

		@Override
		public void unitsIndexed(int count) {
			counts.add(count);
		}

		@Override
		public boolean isCancelled() {
			return cancelAfter > 0 && counts.size() >= cancelAfter;
		}
	}

	@Test
	public void progressIsReportedAndTheTmCanBeSearched() throws Exception {
		Recorder progress = new Recorder(0);
		manager.initializeNewTm("big", new File[] { tmx("big.tmx", 1000, false) }, progress);

		assertEquals(Integer.valueOf(1000), progress.counts.get(progress.counts.size() - 1));
		assertTrue("reported as it goes", progress.counts.size() > 2);
		assertNotNull(cfg.getTmConfig("big"));
		OkapiTmService service = new OkapiTmService(manager, matches -> matches, cfg);
		List<TmMatch> found = service.getFuzzyTermMatches(List.of(new TextAtom("Sentence number 512 about things.")));
		assertFalse(found.isEmpty());
		assertEquals(100, found.get(0).getMatchScore(), 0.01);
	}

	@Test
	public void cancellingLeavesNoTmBehind() throws Exception {
		File tmx = tmx("big.tmx", 2000, false);
		try {
			manager.initializeNewTm("big", new File[] { tmx }, new Recorder(1));
			fail("not cancelled");
		} catch (CancellationException expected) {
		}
		assertNull(cfg.getTmConfig("big"));
		assertFalse(new File(tmRoot, "big").exists());
		// The user's own folder and file are left alone.
		assertTrue(tmx.exists());
		assertTrue(dataDir.exists());
		// And it can be tried again.
		manager.initializeNewTm("big", new File[] { tmx }, TmImportProgress.NONE);
		assertNotNull(cfg.getTmConfig("big"));
	}

	@Test
	public void aBrokenTmxLeavesNoTmBehind() throws Exception {
		File tmx = tmx("broken.tmx", 1000, true);
		try {
			manager.initializeNewTm("broken", new File[] { tmx }, TmImportProgress.NONE);
			fail("a broken TMX was accepted");
		} catch (Exception expected) {
		}
		assertNull(cfg.getTmConfig("broken"));
		assertFalse(new File(tmRoot, "broken").exists());
		assertTrue(tmx.exists());
	}

	private List<TmMatch> search(String text) throws Exception {
		OkapiTmService service = new OkapiTmService(manager, matches -> matches, cfg);
		return service.getFuzzyTermMatches(List.of(new TextAtom(text)));
	}

	@Test
	public void changingTheFolderRebuildsTheIndexFromItsTmxFiles() throws Exception {
		manager.initializeNewTm("tm", new File[] { tmx("old.tmx", 50, false) }, TmImportProgress.NONE);
		File newDir = folder.newFolder("new");
		tmx(newDir, "new.tmx", "Paragraph", 50, false);
		Files.writeString(new File(newDir, "notes.txt").toPath(), "not a TMX");

		Recorder progress = new Recorder(0);
		manager.changeTmDataDir("tm", newDir, progress);

		assertEquals(newDir.getAbsolutePath(), cfg.getTmConfig("tm").getTmDataDir());
		assertEquals("new.tmx", cfg.getTmConfig("tm").getTmxFiles().get(0).getName());
		assertEquals(1, cfg.getTmConfig("tm").getTmxFiles().size());
		assertEquals(Integer.valueOf(50), progress.counts.get(progress.counts.size() - 1));
		assertFalse(search("Paragraph number 7 about things.").isEmpty());
		// The old folder's units are gone (they used to stay, with the new ones added).
		assertTrue(search("Sentence number 7 about things.").stream().noneMatch(m -> m.getMatchScore() >= 100));
	}

	@Test
	public void aFailedFolderChangeKeepsTheOldFolderAndIndex() throws Exception {
		manager.initializeNewTm("tm", new File[] { tmx("old.tmx", 50, false) }, TmImportProgress.NONE);
		File newDir = folder.newFolder("new");
		tmx(newDir, "broken.tmx", "Paragraph", 50, true);
		try {
			manager.changeTmDataDir("tm", newDir, TmImportProgress.NONE);
			fail("a broken TMX was accepted");
		} catch (Exception expected) {
		}
		assertEquals(dataDir.getAbsolutePath(), cfg.getTmConfig("tm").getTmDataDir());
		assertEquals(100, search("Sentence number 7 about things.").get(0).getMatchScore(), 0.01);
	}

	@Test
	public void aFolderWithNoTmxFilesIsRefused() throws Exception {
		manager.initializeNewTm("tm", new File[] { tmx("old.tmx", 10, false) }, TmImportProgress.NONE);
		File empty = folder.newFolder("empty");
		Files.writeString(new File(empty, "readme.txt").toPath(), "hi");
		try {
			manager.changeTmDataDir("tm", empty, TmImportProgress.NONE);
			fail("a folder with no TMX was accepted");
		} catch (java.io.IOException expected) {
		}
		assertEquals(dataDir.getAbsolutePath(), cfg.getTmConfig("tm").getTmDataDir());
		assertFalse(search("Sentence number 7 about things.").isEmpty());
	}
}
