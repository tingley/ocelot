package com.vistatec.ocelot.tm.okapi;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

import net.sf.okapi.tm.pensieve.writer.PensieveWriter;

import org.apache.lucene.index.CorruptIndexException;
import org.apache.lucene.index.DirectoryReader;
import org.apache.lucene.index.IndexFormatTooNewException;
import org.apache.lucene.index.IndexFormatTooOldException;
import org.apache.lucene.store.Directory;
import org.apache.lucene.store.FSDirectory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.common.io.ByteSource;
import com.google.common.io.Files;
import com.google.inject.Inject;
import com.google.inject.name.Named;
import com.vistatec.ocelot.di.Dirs;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.TransferException;
import com.vistatec.ocelot.config.json.TmManagement.TmConfig;
import com.vistatec.ocelot.config.json.TmManagement.TmConfig.TmxFile;
import com.vistatec.ocelot.tm.TmImportProgress;
import com.vistatec.ocelot.tm.TmManager;
import com.vistatec.ocelot.tm.TmTmxWriter;

/**
 * Use Okapi Pensieve to perform functionality expected of a {@link TmManager}.
 */
public class OkapiTmManager implements TmManager {
	private static final Logger LOG = LoggerFactory
	        .getLogger(OkapiTmManager.class);
	private final File tmRootDir;
	private final JsonConfigService cfgService;
	private final TmTmxWriter tmxWriter;

	/**
	 * Searches (run off the event thread) read the indexes; creating,
	 * changing or deleting a TM writes them. Searches take the read lock.
	 */
	final ReadWriteLock indexLock = new ReentrantReadWriteLock();

	@Inject
	public OkapiTmManager(@Named(Dirs.TM) File tmDir, JsonConfigService cfgService,
	        TmTmxWriter tmxWriter) throws IOException,
	        TransferException {
		this.tmRootDir = tmDir;
		this.cfgService = cfgService;
		this.tmxWriter = tmxWriter;
		discover();
	}

	private void discover() throws IOException,
	        TransferException {
		Set<String> configuredTms = new HashSet<>();

		List<TmConfig> tms = new ArrayList<TmConfig>(this.cfgService.getTms());
		for (TmConfig tm : tms) {
			if (verifyExistingTm(tm)) {
				configuredTms.add(tm.getTmName());
			}
		}

		for (String tmName : this.tmRootDir.list()) {
			if (!configuredTms.contains(tmName)) {
				initializeNewTm(tmName, new File(
				        constructDefaultTmDataDir(tmName)));
			}
		}
	}

	/**
	 * If TM config points to a non-existent directory for the root or data,
	 * delete the configuration; otherwise generate Pensieve index if missing.
	 */
	private boolean verifyExistingTm(TmConfig tmConfig)
	        throws IOException, TransferException {
		File tmDir = new File(this.tmRootDir, tmConfig.getTmName());
		if (!tmDir.exists()) {
			removeTmConfig(tmConfig);
			return false;
		}

		// File tmDataDir = new File(tmConfig.getTmDataDir());
		// if (!tmDataDir.exists() || !tmDataDir.isDirectory() ||
		// tmDataDir.listFiles().length <= 0) {
//		if (!checkTmExists(tmConfig)) {
//			deleteTm(tmConfig.getTmName());
//			return false;
//
//		} else {
//			File pensieve = getDefaultPensieveDir(tmConfig.getTmName());
//			if (!pensieve.exists()) {
//				regenerateTm(tmConfig.getTmName());
//			}
//			return true;
//		}
		File tmDataDir = new File(tmConfig.getTmDataDir());
        if (!tmDataDir.exists() || !tmDataDir.isDirectory() || tmDataDir.listFiles().length <= 0) {
            deleteTm(tmConfig.getTmName());
            return false;

        } else {
            File pensieve = getDefaultPensieveDir(tmConfig.getTmName());
            if (!pensieve.exists()) {
                regenerateTm(tmConfig.getTmName());
            } else if (!isIndexReadable(pensieve)) {
                // Typically an index written by an older Lucene, from before
                // the Okapi 1.48 upgrade. The TMX files are the source of
                // truth, so rebuild from them.
                LOG.warn("Rebuilding unreadable TM index for '{}'", tmConfig.getTmName());
                regenerateTm(tmConfig.getTmName());
            }
            return true;
        }
	}

	private boolean checkTmExists(TmConfig tm) {

		boolean exists = true;
		File tmDir = new File(tm.getTmDataDir());
		if (tmDir.exists() && tm.getTmxFiles() != null
		        && tm.getTmxFiles() != null && !tm.getTmxFiles().isEmpty()) {
			File tmxFile = null;
			for (TmxFile currTmxFile : tm.getTmxFiles()) {
				tmxFile = new File(tm.getTmDataDir(), currTmxFile.getName());
				if (!tmxFile.exists()) {
					exists = false;
					break;
				}
			}
		} else {
			exists = false;
		}
		return exists;
	}

	@Override
	public void initializeNewTm(String tmName, File tmDataDir)
	        throws IOException, TransferException {
		indexLock.writeLock().lock();
		try {
			LOG.debug("Creating new TM '{}' with data directory '{}'", tmName,
			        tmDataDir.getAbsolutePath());
			if (cfgService.getTmConfig(tmName) != null) {
				String errorMsg = "TM '"
				        + tmName
				        + "' already exists, cannot create a new TM with data dir '"
				        + tmDataDir.getAbsolutePath() + "'";
				LOG.error(errorMsg);
				throw new IOException(errorMsg);
			}

			if (tmDataDir.exists()) {
				File[] tmxFiles = tmxFilesIn(tmDataDir);
				if (tmxFiles != null && tmxFiles.length > 0) {
					cfgService.createNewTmConfig(tmName, true,
					        tmDataDir.getAbsolutePath());
					for (File tmx : tmxFiles) {
						indexTmx(tmName, tmx);
					}
				} else {
					LOG.error("No files in given directory '{}'",
					        tmDataDir.getAbsolutePath());
					throw new IOException("No files in given directory '"
					        + tmDataDir.getAbsolutePath() + "'");
				}
			} else {
				LOG.error("Data directory '{}' does not exist",
				        tmDataDir.getAbsolutePath());
				throw new IOException("Data directory '"
				        + tmDataDir.getAbsolutePath() + "' does not exist");
			}
		} finally {
			indexLock.writeLock().unlock();
		}
	}

	@Override
	public void initializeNewTm(String tmName, File[] tmxFiles)
	        throws IOException, TransferException {
		initializeNewTm(tmName, tmxFiles, TmImportProgress.NONE);
	}

	@Override
	public void initializeNewTm(String tmName, File[] tmxFiles, TmImportProgress progress)
	        throws IOException, TransferException {
		indexLock.writeLock().lock();
		try {
			createTm(tmName, tmxFiles, progress);
		} finally {
			indexLock.writeLock().unlock();
		}
	}

	private void createTm(String tmName, File[] tmxFiles, TmImportProgress progress)
	        throws IOException, TransferException {

		if (tmxFiles != null && tmxFiles.length > 0) {
			File tmDataDir = new File(tmxFiles[0].getParent());
			LOG.debug("Creating new TM '{}' with data directory '{}'", tmName,
			        tmDataDir.getAbsolutePath());
			if (cfgService.getTmConfig(tmName) != null) {
				String errorMsg = "TM '"
				        + tmName
				        + "' already exists, cannot create a new TM with data dir '"
				        + tmDataDir.getAbsolutePath() + "'";
				LOG.error(errorMsg);
				throw new IOException(errorMsg);
			}
			if (tmDataDir.exists()) {
				List<String> configTmxFiles = new ArrayList<String>();
				for(File tmxFile: tmxFiles){
					configTmxFiles.add(tmxFile.getName());
				}
				cfgService.createNewTmConfig(tmName, true,
				        tmDataDir.getAbsolutePath(), configTmxFiles);
				try {
					for (File tmx : tmxFiles) {
						indexTmx(tmName, tmx, progress);
					}
				} catch (IOException | RuntimeException e) {
					// Cancelled, or a bad TMX: don't leave half a TM behind.
					removeHalfMadeTm(tmName);
					throw e;
				}
			} else {
				LOG.error("Data directory '{}' does not exist",
				        tmDataDir.getAbsolutePath());
				throw new IOException("Data directory '"
				        + tmDataDir.getAbsolutePath() + "' does not exist");
			}
//		} else {
			// LOG.error("No files in given directory '{}'",
			// tmDataDir.getAbsolutePath());
			// throw new
			// IOException("No files in given directory '"+tmDataDir.getAbsolutePath()+"'");
		}

	}

	// private void indexTmx(String tmName, File[] tmxFiles){
	//
	// }

	@Override
	public void deleteTm(String tmName) throws IOException,
	        TransferException {
		indexLock.writeLock().lock();
		try {
			TmConfig config = cfgService.getTmConfig(tmName);
			if (config == null) {
				throw new IOException("'" + tmName + "' missing TM configuration!");
			}

			String defaultTmDataDir = constructDefaultTmDataDir(tmName);
			if (defaultTmDataDir.equals(config.getTmDataDir())) {
				deleteDefaultTmDataDirectory(tmName);
			}

			deletePensieveIndex(tmName);
			deleteFileDirectory(new File(tmRootDir, tmName));
			removeTmConfig(config);
		} finally {
			indexLock.writeLock().unlock();
		}
	}

	@Override
	public void saveOpenFileAsTmx(File tmx) throws IOException {
		this.tmxWriter.exportTmx(tmx);
	}

	private void removeTmConfig(TmConfig config)
	        throws TransferException {
		List<TmConfig> configs = cfgService.getTms();
		configs.remove(config);
		cfgService.saveConfig();
	}

	private void deleteDefaultTmDataDirectory(String tmName) throws IOException {
		File dataDir = new File(constructDefaultTmDataDir(tmName));
		try {
			deleteFileDirectory(dataDir);
		} catch (IOException e) {
			LOG.error("Failed to delete TM '" + tmName + "' data directory", e);
			throw e;
		}
	}

	private void deletePensieveIndex(String tmName) throws IOException {
		File pensieveIndex = getDefaultPensieveDir(tmName);
		try {
			deleteFileDirectory(pensieveIndex);
		} catch (IOException e) {
			LOG.error(
			        "Failed to delete TM '" + tmName + "' pensieve directory",
			        e);
			throw e;
		}
	}

	/**
	 * Delete directory and contents only if the contents underneath it are
	 * files.
	 */
	private void deleteFileDirectory(File dir) throws IOException {
		if (dir.exists()) {
			if (!dir.isDirectory()) {
				throw new IOException("'" + dir.getAbsolutePath()
				        + "' is not a directory!");
			}
			for (File file : dir.listFiles()) {
				if (file.isFile()) {
					file.delete();
				} else {
					throw new IOException("'" + file.getAbsolutePath()
					        + "' is not a file, cannot delete directory '"
					        + dir.getAbsolutePath() + "'");
				}
			}
			dir.delete();
		}
	}

	@Override
	public void regenerateTm(String tmName) throws IOException {
		indexLock.writeLock().lock();
		try {
			deletePensieveIndex(tmName);
			TmConfig config = cfgService.getTmConfig(tmName);
			for (File tmx : tmxFilesOf(config)) {
				indexTmx(tmName, tmx);
			}
		} finally {
			indexLock.writeLock().unlock();
		}
	}

	private static boolean isIndexReadable(File pensieveIndex) throws IOException {
		try (Directory dir = FSDirectory.open(pensieveIndex.toPath())) {
			if (!DirectoryReader.indexExists(dir)) {
				return true; // empty index; PensieveWriter will create it
			}
			try (DirectoryReader reader = DirectoryReader.open(dir)) {
				return true;
			}
		} catch (IndexFormatTooOldException | IndexFormatTooNewException | CorruptIndexException e) {
			LOG.debug("Unreadable index at " + pensieveIndex, e);
			return false;
		}
	}

	private String constructDefaultTmDataDir(String tmName) {
		String fileSeparator = System.getProperty("file.separator");
		return this.tmRootDir.getAbsolutePath() + fileSeparator + tmName
		        + fileSeparator + "tmx";
	}

	private File getDefaultPensieveDir(String tmName) {
		File fileTm = new File(tmRootDir, tmName);
		if (!fileTm.exists()) {
			fileTm.mkdirs();
		}

		return new File(fileTm, "pensieve");
	}

	@Override
	public void changeTmDataDir(String tmName, File tmDataDir)
	        throws IOException, TransferException {
		changeTmDataDir(tmName, tmDataDir, TmImportProgress.NONE);
	}

	/**
	 * Points a TM at another folder, and rebuilds its index from the TMX files
	 * there (it used to add them to the old index, and index every file). If
	 * that fails, the TM keeps its old folder, and its index is rebuilt from it.
	 */
	@Override
	public void changeTmDataDir(String tmName, File tmDataDir, TmImportProgress progress)
	        throws IOException, TransferException {
		indexLock.writeLock().lock();
		try {
			TmConfig tmConfig = cfgService.getTmConfig(tmName);
			if (tmConfig == null) {
				throw new IOException("TM '" + tmName + "' does not exist!");
			}
			if (tmConfig.getTmDataDir().equals(tmDataDir.getAbsolutePath())) {
				return;
			}
			File[] tmxFiles = tmxFilesIn(tmDataDir);
			if (tmxFiles.length == 0) {
				throw new IOException("There are no TMX files in " + tmDataDir.getAbsolutePath());
			}
			LOG.debug("Set TM data directory from '{}' to '{}'", tmConfig.getTmDataDir(),
			        tmDataDir.getAbsolutePath());
			deletePensieveIndex(tmName);
			try {
				for (File tmx : tmxFiles) {
					indexTmx(tmName, tmx, progress);
				}
			} catch (IOException | RuntimeException e) {
				LOG.warn("Couldn't index '{}' from '{}'; rebuilding it from '{}'", tmName,
				        tmDataDir.getAbsolutePath(), tmConfig.getTmDataDir());
				regenerateTm(tmName);
				throw e;
			}
			List<TmxFile> names = new ArrayList<>();
			for (File tmx : tmxFiles) {
				names.add(new TmxFile(tmx.getName()));
			}
			tmConfig.setTmxFiles(names);
			cfgService.saveTmDataDir(tmConfig, tmDataDir.getAbsolutePath());
		} finally {
			indexLock.writeLock().unlock();
		}
	}

	/** The TMX files in a folder (not other files, nor folders). */
	static File[] tmxFilesIn(File dir) {
		File[] files = dir.listFiles((d, name) -> name.toLowerCase(java.util.Locale.ROOT).endsWith(".tmx"));
		return files != null ? files : new File[0];
	}

	/** A TM's TMX files: those it lists, or else all those in its folder. */
	private static List<File> tmxFilesOf(TmConfig config) {
		File dir = new File(config.getTmDataDir());
		List<File> files = new ArrayList<>();
		if (config.getTmxFiles() != null) {
			for (TmxFile f : config.getTmxFiles()) {
				File tmx = new File(dir, f.getName());
				if (tmx.isFile()) {
					files.add(tmx);
				}
			}
		}
		if (files.isEmpty()) {
			files.addAll(java.util.Arrays.asList(tmxFilesIn(dir)));
		}
		return files;
	}

	@Override
	public void importTmx(String tmName, File tmx) throws IOException {
		indexLock.writeLock().lock();
		try {
			if (!tmx.exists()) {
				throw new IOException("File '" + tmx.getAbsolutePath()
				        + "' does not exist");
			}

			TmConfig config = cfgService.getTmConfig(tmName);
			File tmDataDir = new File(
			        (config == null) ? constructDefaultTmDataDir(tmName)
			                : config.getTmDataDir());
			if (tmDataDir.exists()) {
				for (String file : tmDataDir.list()) {
					if (file.equals(tmx.getName())) {
						String errMsg = "File with the same name '" + tmx.getName()
						        + "' already exists in "
						        + tmDataDir.getAbsolutePath();
						LOG.warn(errMsg);
						throw new IOException(errMsg);
					}
				}
			} else {
				tmDataDir.mkdirs();
			}

			ByteSource tmxSource = Files.asByteSource(tmx);
			tmxSource.copyTo(Files.asByteSink(new File(tmDataDir, tmx.getName())));

			if (config == null) {
				try {
					cfgService.createNewTmConfig(tmName, true,
					        tmDataDir.getAbsolutePath());
				} catch (TransferException e) {
					String errorMsg = "Failed to create new TM configuration for '"
					        + tmName + "' when importing file '"
					        + tmx.getAbsolutePath() + "'";
					LOG.error(errorMsg, e);
					throw new IOException(errorMsg, e);
				}
			}
			indexTmx(tmName, tmx);
		} finally {
			indexLock.writeLock().unlock();
		}
	}

	/** Removes the index and configuration of a TM whose import failed. */
	private void removeHalfMadeTm(String tmName) {
		try {
			deleteTm(tmName);
		} catch (IOException | TransferException e) {
			LOG.warn("Couldn't remove the TM '" + tmName + "' after its import failed", e);
		}
	}

	private void indexTmx(String tmName, File tmx) throws IOException {
		indexTmx(tmName, tmx, TmImportProgress.NONE);
	}

	private void indexTmx(String tmName, File tmx, TmImportProgress progress) throws IOException {
		DirectoryWrapper luceneIndex;
		try {
			luceneIndex = loadTm(tmName);
		} catch (TransferException e) {
			LOG.error(
			        "Failed to save new TM configuration for '{}' when importing '{}'",
			        tmName, tmx.getAbsolutePath());
			throw new IOException(e);
		}

		PensieveWriter writer = new PensieveWriter(luceneIndex.luceneDir,
		        !luceneIndex.hasPensieveIndex);
		try {
			new OkapiTmTmxImporter().parse(tmx, writer, progress);
		} finally {
			writer.close();
		}
	}

	/**
	 * Ensure the given TM is visible by the TM manager
	 */
	private DirectoryWrapper loadTm(String tmName) throws IOException,
	        TransferException {
		if (cfgService.getTmConfig(tmName) == null) {
			throw new IOException(tmName + " is missing a TM configuration!");
		}

		File pensieveIndex = getDefaultPensieveDir(tmName);
		// FSDirectory.open() creates the directory, so ask Lucene whether
		// there is an index in it rather than checking for the directory.
		Directory dir = FSDirectory.open(pensieveIndex.toPath());
		return new DirectoryWrapper(dir, DirectoryReader.indexExists(dir));
	}

	/**
	 * Return searchable TMs, in the TmConfig list order.
	 */
	Iterator<TmPair> getSeekers() throws IOException {
		List<TmPair> seekers = new ArrayList<>();
		for (TmConfig tm : this.cfgService.getTms()) {
			try {
				DirectoryWrapper luceneIndex = loadTm(tm.getTmName());
				seekers.add(new TmPair(tm.getTmName(), new OcelotPensieveSeeker(
				        luceneIndex.luceneDir)));
			} catch (TransferException e) {
				LOG.error("Failed to create TM config for '" + tm.getTmName()
				        + "'", e);
			}
		}
		return seekers.iterator();
	}

	@Override
	public List<TmConfig> fetchTms() {
		return cfgService.getTms();
	}

	@Override
	public TmConfig fetchTm(String tmName) {
		return cfgService.getTmConfig(tmName);
	}

	@Override
	public void saveTmOrdering(List<TmConfig> orderedTms)
	        throws TransferException {
		cfgService.saveTms(orderedTms);
	}

	/**
	 * Mapping between the TM name and the PensieveSeeker used to search the
	 * Lucence index generated by Pensieve.
	 */
	static class TmPair {
		private final String tmOrigin;
		private final OcelotPensieveSeeker seeker;

		public TmPair(String tmOrigin, OcelotPensieveSeeker seeker) {
			this.tmOrigin = tmOrigin;
			this.seeker = seeker;
		}

		public String getTmOrigin() {
			return tmOrigin;
		}

		public OcelotPensieveSeeker getSeeker() {
			return seeker;
		}

	}

	/**
	 * Wrapper around a Lucene Directory that indicates whether Pensieve needs
	 * to create a new TM index.
	 */
	static class DirectoryWrapper {
		private final Directory luceneDir;
		private final boolean hasPensieveIndex;

		public DirectoryWrapper(Directory luceneDir, boolean hasPensieveIndex) {
			this.luceneDir = luceneDir;
			this.hasPensieveIndex = hasPensieveIndex;
		}
	}

}
