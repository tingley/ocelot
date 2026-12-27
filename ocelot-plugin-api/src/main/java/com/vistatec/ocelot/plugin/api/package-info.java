/**
 * The Ocelot plugin API.
 *
 * <h2>Packaging</h2>
 * A plugin is a PF4J plugin: a jar or zip with a {@code Plugin-Id},
 * {@code Plugin-Version} and {@code Plugin-Requires} (the Ocelot versions it
 * supports) in its manifest or {@code plugin.properties}. It declares this module,
 * {@code org.pf4j:pf4j} and {@code org.slf4j:slf4j-api} as {@code provided}
 * (logging goes to Ocelot's log), bundles any other dependencies, and marks each
 * implementation with {@code @org.pf4j.Extension}. Each plugin gets its own class
 * loader, so bundled libraries don't clash with Ocelot's or with other plugins'.
 * {@code ocelot-azure} and {@code ocelot-lingotek} are complete examples, including
 * the Maven setup.
 *
 * <h2>Extension points</h2>
 * Every extension point extends {@link com.vistatec.ocelot.plugin.api.OcelotExtension}.
 * One class may implement several of them. Ocelot calls
 * {@link com.vistatec.ocelot.plugin.api.OcelotExtension#init init} once, before any
 * other method.
 *
 * <h2>Rules for the whole API</h2>
 * <ul>
 * <li><b>Only API types cross the boundary.</b> Every type here is from the JDK or this
 * package. Ocelot's own model, Okapi, Jena and so on never appear, so plugins
 * can't depend on them by accident, and Ocelot can change its internals.</li>
 * <li><b>Plugins read immutable snapshots</b> ({@link com.vistatec.ocelot.plugin.api.SegmentSnapshot}
 * and the other records) and request changes through
 * {@link com.vistatec.ocelot.plugin.api.DocumentAccess}. Ocelot applies each change, records
 * provenance, marks the document dirty, and refreshes the view.</li>
 * <li><b>Threading.</b> Ocelot calls extensions on the Swing event thread, so callbacks
 * must return quickly. Use
 * {@link com.vistatec.ocelot.plugin.api.PluginContext#runInBackground runInBackground}
 * for network or other slow work. The {@code DocumentAccess} methods can be called from
 * any thread.</li>
 * <li><b>Text offsets</b> are UTF-16 indexes into
 * {@link com.vistatec.ocelot.plugin.api.SegmentSnapshot.Text#plain() plain text}
 * (segment text with inline codes removed), never into display text. Ocelot does
 * the mapping, so plugins don't depend on how tags are rendered.</li>
 * <li><b>Failures.</b> Throw {@link com.vistatec.ocelot.plugin.api.PluginException} for
 * problems the user should see. Ocelot catches and logs any other exception, so a
 * broken plugin can't take down the app.</li>
 * </ul>
 */
package com.vistatec.ocelot.plugin.api;
