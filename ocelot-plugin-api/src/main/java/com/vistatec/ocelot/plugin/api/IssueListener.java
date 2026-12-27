package com.vistatec.ocelot.plugin.api;

/**
 * Notified when ITS quality issues change, by the user or another plugin. For
 * quality scoring; replaces the {@code lqi*} methods of {@code QualityPlugin}.
 */
public interface IssueListener extends OcelotExtension {

	default void issueAdded(int segmentNumber, IssueInfo issue) {
	}

	default void issueChanged(int segmentNumber, IssueInfo before, IssueInfo after) {
	}

	default void issueRemoved(int segmentNumber, IssueInfo issue) {
	}
}
