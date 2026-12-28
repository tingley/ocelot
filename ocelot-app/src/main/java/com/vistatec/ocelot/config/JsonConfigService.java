package com.vistatec.ocelot.config;

import java.awt.Rectangle;
import java.util.EnumMap;
import java.util.List;

import com.vistatec.ocelot.SegmentViewColumn;
import com.vistatec.ocelot.config.json.PluginConfig;
import com.vistatec.ocelot.config.json.SpellingConfig;
import com.vistatec.ocelot.config.json.SpellingConfig.SpellingDictionary;
import com.vistatec.ocelot.config.json.TmManagement;
import com.vistatec.ocelot.config.json.TmManagement.TmConfig;
import com.vistatec.ocelot.plugins.Plugin;

public interface JsonConfigService {
	
	public void saveConfig() throws TransferException;

    public boolean wasPluginEnabled(Plugin plugin);
    public void enablePlugin(Plugin plugin, boolean enabled);
    public void savePluginEnabled(Plugin plugin, boolean enabled) throws TransferException;

    public PluginConfig findPluginConfig(Plugin plugin);

    public UserProvenance getUserProvenance();
    public void saveUserProvenance(UserProvenance prov) throws TransferException;

    public double getFuzzyThreshold();
    public void saveFuzzyThreshold(float threshold) throws TransferException;
    public int getMaxResults();
    public void saveMaxResults(int maxResults) throws TransferException;

    public List<TmManagement.TmConfig> getTms();
    public void saveTms(List<TmManagement.TmConfig> tmConfigs) throws TransferException;
    public TmManagement.TmConfig getTmConfig(String tmName);

    public void enableTm(String tmName, boolean enable) throws TransferException;

    public void saveTmDataDir(TmManagement.TmConfig config, String tmDataDir) throws TransferException;

    public TmManagement.TmConfig createNewTmConfig(String tmName, boolean enabled, String tmDataDir) throws TransferException;
    
    public TmConfig createNewTmConfig(String tmName, boolean enabled, String tmDataDir,
	        List<String> tmxFiles) throws TransferException;
    
    public TmManagement.TmConfig createNewTmConfig(String tmName, boolean enabled, List<String> tmxFiles) throws TransferException;
    
    public boolean isTmPanelVisible();
    
    public boolean isAttributesViewVisible();
    
    public boolean isDetailsViewVisible();
    
    public boolean canShowManageConfsButton();
    
    public boolean isColumnEnabled(SegmentViewColumn column);
    
    public void saveColumnConfiguration(EnumMap<SegmentViewColumn, Boolean> enabledColumns) throws TransferException;
    
    public boolean isShowNotTranslatableRows();
    
    public void saveNotTransRowConfig(boolean showNotTransRows) throws TransferException;

    public boolean isTrackReviewTime();

    public void saveTrackReviewTime(boolean track) throws TransferException;

    public boolean isShowQualityScore();

    public void saveShowQualityScore(boolean show) throws TransferException;

    public boolean isShowWhitespace();

    public void saveShowWhitespace(boolean show) throws TransferException;

    public boolean isShowOtherNotes();

    public void saveShowOtherNotes(boolean show) throws TransferException;

    /**
     * The main window's position and size when Ocelot last closed (when not
     * maximized), or null if none was saved.
     */
    public Rectangle getMainWindowBounds();

    /** Whether the main window was maximized when Ocelot last closed. */
    public boolean isMainWindowMaximized();

    public void saveMainWindow(Rectangle bounds, boolean maximized) throws TransferException;
    

    public SpellingConfig getSpellingConfig();

    public SpellingDictionary getSpellingDictionary(String language);

    public void saveSpellingDictionary(String language, SpellingDictionary dictionary) throws TransferException;
}