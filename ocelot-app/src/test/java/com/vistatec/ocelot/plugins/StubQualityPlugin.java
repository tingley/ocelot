package com.vistatec.ocelot.plugins;

import java.awt.Window;
import java.io.File;
import java.util.List;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.lqi.model.LQIGridConfiguration;
import com.vistatec.ocelot.segment.model.OcelotSegment;

/** A quality plugin that does nothing, for {@link TestPluginManager} to find in a jar. */
public class StubQualityPlugin implements QualityPlugin {

	@Override
	public String getPluginName() {
		return "Stub Quality Plugin";
	}

	@Override
	public String getPluginVersion() {
		return "1.0";
	}

	@Override
	public void loadAuditProfile(File file) {
	}

	@Override
	public void loadLQIGridConfiguration(LQIGridConfiguration configuration) {
	}

	@Override
	public File createNewAuditProfile(Window ownerWindow) {
		return null;
	}

	@Override
	public File createAuditProfileFromExistingOne(File file, Window ownerWindow) {
		return null;
	}

	@Override
	public void viewAuditProfileProps(Window ownerWindow) {
	}

	@Override
	public boolean evaluateQualityScore(Window owner) {
		return false;
	}

	@Override
	public void documentOpened(int sampleSize, List<LanguageQualityIssue> lqiList, List<OcelotSegment> segments,
			String fileName) {
	}

	@Override
	public void enableEvaluationOnTheFly(boolean enable) {
	}

	@Override
	public void lqiCreated(LanguageQualityIssue lqi) {
	}

	@Override
	public void lqiEdited(LanguageQualityIssue oldLqi, LanguageQualityIssue newLqi) {
	}

	@Override
	public void lqiRemoved(LanguageQualityIssue lqi) {
	}

	@Override
	public void displayOnTheFlyResult(Window owner) {
	}
}
