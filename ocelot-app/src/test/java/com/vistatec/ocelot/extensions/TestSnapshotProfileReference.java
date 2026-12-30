package com.vistatec.ocelot.extensions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import java.net.URI;
import java.util.Optional;

import org.junit.Test;

import com.vistatec.ocelot.its.model.LanguageQualityIssue;
import com.vistatec.ocelot.plugin.api.IssueInfo;

/** Plugins see an issue's profile reference as a URI, whatever kind of IRI it is. */
public class TestSnapshotProfileReference {

	private static LanguageQualityIssue issue(String profile) {
		LanguageQualityIssue lqi = new LanguageQualityIssue();
		lqi.setType("terminology");
		lqi.setSeverity(10);
		lqi.setProfileReference(profile);
		return lqi;
	}

	@Test
	public void aUrnReachesPlugins() {
		IssueInfo info = Snapshots.issue(issue("urn:example:qa-model:v2"), "1");
		assertEquals(Optional.of(URI.create("urn:example:qa-model:v2")), info.profileReference());
	}

	@Test
	public void aReferenceThatIsNotAUriIsLeftOutButKept() {
		LanguageQualityIssue lqi = issue("not a uri");
		assertFalse(Snapshots.issue(lqi, "1").profileReference().isPresent());
		assertEquals("not a uri", lqi.getProfileReference());
	}

	@Test
	public void aPluginCanFileAnIssueUnderAUrn() {
		IssueInfo info = new IssueInfo(null, "omission", "c", 20, Optional.empty(),
				Optional.of(URI.create("urn:example:qa-model:v2")), true);
		assertEquals("urn:example:qa-model:v2", Snapshots.toLqi(info).getProfileReference());
	}

	@Test
	public void noReference() {
		assertFalse(Snapshots.issue(issue(null), "1").profileReference().isPresent());
		assertNull(Snapshots.toLqi(new IssueInfo(null, "omission", "c", 20, Optional.empty(), Optional.empty(), true))
				.getProfileReference());
	}
}
