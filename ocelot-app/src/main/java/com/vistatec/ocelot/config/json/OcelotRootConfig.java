package com.vistatec.ocelot.config.json;

import java.util.ArrayList;
import java.util.List;

public class OcelotRootConfig implements RootConfig {

	private List<PluginConfig> plugins;
	private ProvenanceConfig userProvenance;
	private TmManagement tmManagement;
	private LayoutConfig layout;
    private SpellingConfig spellingConfig;
	/** Whether to measure review time and save it in XLIFF 1.2 files. */
	private boolean trackReviewTime;
	/** Whether to show the quality score. Off by default. */
	private boolean showQualityScore;
	/** Whether to show spaces, tabs and line breaks in segment text. */
	private boolean showWhitespace;
	/** Whether the Notes column shows other tools' notes (read-only) too. */
	private boolean showOtherNotes;

	public OcelotRootConfig() {
		
		plugins = new ArrayList<PluginConfig>();
		userProvenance = new ProvenanceConfig();
		tmManagement = new TmManagement();
        spellingConfig = new SpellingConfig();
		
    }
	
	public void setPlugins(List<PluginConfig> plugins) {
		this.plugins = plugins;
	}

	public List<PluginConfig> getPlugins() {
		return plugins;
	}

	public void setUserProvenance(ProvenanceConfig userProvenance) {
		this.userProvenance = userProvenance;
	}

	public ProvenanceConfig getUserProvenance() {
		return userProvenance;
	}

	public void setTmManagement(TmManagement tmManagement) {
		this.tmManagement = tmManagement;
	}

	public TmManagement getTmManagement() {
		return tmManagement;
	}

    public void setSpellingConfig(SpellingConfig spellingConfig) {
        this.spellingConfig = spellingConfig;
    }

    public SpellingConfig getSpellingConfig() {
        return spellingConfig;
    }

	public boolean isTrackReviewTime() {
		return trackReviewTime;
	}

	public void setTrackReviewTime(boolean trackReviewTime) {
		this.trackReviewTime = trackReviewTime;
	}

	public boolean isShowQualityScore() {
		return showQualityScore;
	}

	public void setShowQualityScore(boolean showQualityScore) {
		this.showQualityScore = showQualityScore;
	}

	public boolean isShowWhitespace() {
		return showWhitespace;
	}

	public void setShowWhitespace(boolean showWhitespace) {
		this.showWhitespace = showWhitespace;
	}

	public boolean isShowOtherNotes() {
		return showOtherNotes;
	}

	public void setShowOtherNotes(boolean showOtherNotes) {
		this.showOtherNotes = showOtherNotes;
	}

	public void addPlugin(PluginConfig plugin) {

		if (plugin != null) {
			plugins.add(plugin);
		}
	}
	
	public void setLayout(LayoutConfig layout){
		this.layout = layout;
	}
	
	public LayoutConfig getLayout(){
		return layout;
	}
	

	@Override
	public String toString() {

		StringBuilder strBuilder = new StringBuilder();
		strBuilder.append("Ocelot Configuration:\n");
		if (tmManagement != null) {
			strBuilder.append(tmManagement.toString());
			strBuilder.append("\n");
		}
		if (userProvenance != null) {
			strBuilder.append(userProvenance.toString());
			strBuilder.append("\n");
		}
		if (plugins != null) {
			for (PluginConfig plugin : plugins) {
				strBuilder.append(plugin.toString());
				strBuilder.append("\n");
			}
		}
		if(layout != null){
			strBuilder.append(layout.toString());
			strBuilder.append("\n");
		}
		return strBuilder.toString();
	}
}
