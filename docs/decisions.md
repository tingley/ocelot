# Decisions to revisit

Judgment calls made while modernizing Ocelot (the `okapi_148` branch). Each is
a reasonable default rather than a settled answer. Add an entry when you make a
call someone might reasonably undo, and delete it once it has been revisited.

## Dependency injection

- **Startup order comes from a constructor's parameter order.**
  `OcelotModule.StartupComponents` takes every component, so all are created
  at startup (some only hear about things through events, so nothing else
  would create them), in parameter order, which is also the order they
  register for events. That relies on Guice resolving parameters in order,
  which it does but doesn't document; `TestEventSubscribers` would catch a
  change. Listeners register once built, so `Ocelot` (built last) now hears
  about an open file after the views do; it only queues work with
  `invokeLater`, so that's safe.
- **Guice stops at the frame.** The data model and services are Guice
  singletons; views and dialogs are built by hand (`OcelotViews`), since
  they need runtime context (owner windows, the selected segment) and have a
  Swing lifecycle Guice doesn't. Controllers that hold both state and a
  dialog (find/replace, spellcheck, profiles, review time and quality score
  widgets) are still Guice singletons; split them into a model and a view when
  they're next worked on, as the LQI grid (`LqiGrids` and `LQIGridController`)
  and the TM (`TmSearches` and `TmGuiManager`) were.
- **The startup config error still calls `System.exit(1)`** from inside
  `OcelotModule.configure()`, as before. Tests that build the module therefore
  need a writable `user.home`.

## Build and platform

- **Java 17, not 21.** Okapi 1.48 targets 17. (Jena, now only used by tests,
  also needs 21 from Jena 6.) Revisit when Okapi moves to 21.
- **All LanguageTool languages are bundled**, which makes the app jar about 280 MB.
  Shipping a few languages, or downloading them on demand, would shrink it a lot.
  The JSON library choice barely matters by comparison.
- **Javadoc runs with `doclint` `all,-missing`** (parent pom). Broken javadoc
  (bad references, stale `@param` names, broken HTML) fails `-P release`;
  undocumented members, which are most of them, don't.
- **Jackson, not Gson**, for the core `ex:json-ld` reader. Core already uses
  Jackson for its config, so Gson would be a second JSON library.

## Plugins

- **Two plugin loaders.** PF4J (`ExtensionHost`) handles the new API. Only
  Quality plugins still go through the old `PluginManager`, which skips PF4J
  jars. Retire it once `QualityPlugin` is ported. The API can now read the LQI
  grid (`PluginContext.qualityGrid()`, `QualityGridListener`); what's missing is
  a way for a plugin to supply the score (see "Quality score").
- **The ITS, Segment and Report plugin types were removed, not adapted.** The
  PF4J API covers what they did (`ActionProvider`, `DocumentListener`), and the
  only known implementations were two do-nothing samples, now ported as
  `ocelot-samples`. A jar of one of those types is skipped with a warning. The
  old Plugins dialog's "Export Data" button (for ITS plugins) and the Reports
  menu went with them.
- **The old FREME plugin type was removed, not ported.** The only
  implementation was Vistatec's internal plugin. With it went the FREME menu,
  automatic enrichment on open and on edit, the linked-data graph view (drawn by
  the plugin), and the green/red segment numbers for FREME success. A plugin can
  bring enrichment back through `DocumentAccess.addAnnotations`; there is no
  `ocelot-freme` plugin.
- **"Add Linked Data" is always in the text right-click menu** (it was only there
  with a FREME plugin enabled). It adds Text Analysis and an entity enrichment by
  hand, and now marks the document as changed, which it didn't before.
- **Enabled state is PF4J's** `disabled.txt` in the plugins folder, not Ocelot's
  config, where old-style plugins keep theirs. It was the simplest option, but it
  means two places to look.
- **Plugins bundle their dependencies**, apart from the API, PF4J and slf4j. For
  example, Azure ships the Azure SDK with its own Jackson and Reactor (the jar
  is 7.2 MB). Plugins can't share Ocelot's libraries, but they also can't break
  when Ocelot upgrades them.
- **Plugin settings are plain JSON** in `<profile>/plugin-data/<id>/settings.json`,
  including the Azure SAS token and the Lingotek API key. That's no worse than the
  old `ocelot_cfg.json` sections, but an OS keychain would be better for secrets.
- **The settings dialog applies tabs in order.** If a later tab is rejected,
  earlier tabs are already saved. The alternative is a validate step before any
  apply, which would add a method to `SettingsPage`.
- **Not implemented in `DocumentAccess` yet:** `proposeTranslation`, which needs
  a way to add entries to the TM match panel. It throws
  `UnsupportedOperationException`.
- **Which plugin added an annotation is known only while the document is
  open.** `clearAnnotations` removes what that plugin added this session. In the
  file, a plugin's annotations carry annotatorsRef `urn:ocelot-plugin:<id>` (an
  ITS annotator IRI, made up here), but nothing reads that back yet.
- **An entity annotation's first class URI only** becomes its:taClassRef, which
  holds one value; the rest are not kept.
- **Issue ids are per session** (`issue-N`), and they're kept only while the
  issue object exists. They aren't saved in the file, so a plugin can't match
  issues across sessions.
- **Plugin failures show a modal dialog**, once per exception. A noisy plugin
  could pop up a lot of them. A status area or notification list would be gentler.
- **Background tasks can't be cancelled.** The toolbar indicator only shows
  what's running.
- **`Plugin-Requires` is compared with Ocelot's version as a semantic version**,
  so "3.1-SNAPSHOT" counts as 3.1.0, and the bundled plugins require `>=3.1.0`.

## Save To

- **Save To writes a copy.** The open file and its unsaved-changes state are left
  alone (before, the open document ended up pointing at a deleted temp file).
  Some might expect Save To to count as a save.
- **The "edited segments without an issue" check runs before any Save To
  plugin.** Before, it ran only when Azure was configured. It's really a Vistatec
  workflow rule, so it might belong in the Azure plugin, or behind a setting.
- **Azure: a failed queue message is only logged**, and the user still sees
  "saved". That's the old behavior, kept as it was.
- **Azure uses the current SDK (v12) over the JDK's HTTP client**, not Netty
  (which would add about 25 MB). Calling the Storage REST API directly would
  need no dependencies at all, if the jar size ever matters.
- **Azure queue messages are still Base64-encoded**, as the old SDK (v8) did by
  default; v12's default is plain text. Whatever reads the queue sees the same
  messages.
- **Azure blob names keep spaces.** The old code URL-encoded the file name
  itself, so `my file.xlf` was stored as `my+file.xlf`. Now it's stored as
  `my file.xlf`. The queue message carries only the file id, so this should
  only show in the blob's name.

## Logging

- **Logback, not log4j2**, as the slf4j backend, since Okapi's own deployments
  use logback. The old `-Dlog4j.configuration` override is gone (logback can't
  read log4j files); use `-Dlogback.configurationFile`. Logback's fixed-window
  rolling keeps at most 20 old logs, so `ocelot.log` now keeps 20 files of
  10 MB, not 30.

## Configuration

- **Old configs aren't migrated.** The main config now ignores unknown keys
  (dropped on the next save), so the removed `lingoTek`/`azure` sections don't
  break startup. Other config readers, such as the profile config, are still
  strict.
- **The main window's position and size are saved per profile** (in that
  profile's `ocelot_cfg.json`, `layout.mainWindow`), because that's where the
  layout settings live. A profile switch saves them to the old profile; the new
  one opens where it was last used, or packed the first time.
- **The main window's position is corrected once it's open.** WSLg's window
  manager puts a window 32 px up and left of where it's asked to go, so a
  restored window crept toward the corner on every start. If the window isn't
  where it was asked to be, it's moved by the difference, once. Where window
  managers place windows where they're told (Windows, macOS), this does nothing.

## Review time

- **Built in and off by default** (View > Track Review Time), replacing the
  timer plugin type. The 5-minute idle timeout is fixed, not a setting. It's
  stored only in XLIFF 1.2, in whole seconds. XLIFF 2.0 has no agreed place for it.

## Quality score

- **Built in and off by default** (View > Show Quality Score). When on, it's only
  a toolbar label ("Quality 96.5 (below threshold 98)") with a breakdown in its
  tooltip: no "FAILURE" dialogs, unlike the old Quality plugin support.
- **The formula is MQM-style:** penalty = severity score &times; category weight
  per issue; score = 100 &times; (1 &minus; penalty / source words); it meets
  the threshold at or above it. The default grid's threshold of 0 therefore
  always passes. The scale (0&ndash;100, and able to go negative) is a choice;
  MQM also uses 0&ndash;1.
- **All-zero weights mean "unweighted".** Every category in the default grid
  has weight 0, which would otherwise score every document 100. A grid with
  some non-zero weights treats a 0 weight as "doesn't count".
- **Issues are matched to the grid by type and severity name**, ignoring case.
  Issues that don't match, such as ones read from a file with only an ITS
  severity (0&ndash;100), aren't scored; the tooltip says how many. Mapping ITS
  severities onto the grid's would be the next step if that's common.
- **The sample size is every segment's source words** (plain text, so tags
  don't count), not-translatable segments included. A word is a run with a
  letter in it, so numbers don't count: both as in the old Quality plugin
  support.
- **Scorers aren't pluggable yet.** `QualityScorer` is the seam; a plugin
  extension point that replaces the default scorer (for proprietary scoring
  schemes) would plug in there, and is the likely shape for porting
  `QualityPlugin`.

## Translation memory

- **The fuzzy threshold is now applied.** It used to be ignored: the stored
  fraction (0.75) was truncated to 0%, so searches returned up to max results
  however weak the matches. Now the default 75% hides weak matches, and fuzzy
  and concordance search share the one setting. If users miss the old behaviour,
  lower the default, or give concordance its own threshold.
- **Defaults for missing TM settings live in `TmManagement`'s getters** (0.75 and
  5), not in the startup save that used to overwrite the user's choice.
- **Adding a TM indexes it in the background, behind a modal progress dialog**
  (`TmImportDialog`), which can cancel it. Modal, so nothing else changes the
  TMs meanwhile; the window repaints, but can't be used until it's done (about
  23 s for 100,000 units). A cancelled or failed import removes the half-made
  TM (never the user's TMX folder). Letting work go on during an import would
  need the TM list and searches to cope with a TM that isn't ready.
- **Fuzzy searches run off the event thread**, one at a time, and only the
  latest selection's results are shown (`TmSearches`). A TM is
  searched under a read lock (`OkapiTmManager.indexLock`) that creating,
  changing or deleting a TM takes for writing. Concordance search is still on
  the event thread: it's quick (7 ms at 100,000 units) and only on request.
- **Configure TM applies its changes on Save.** The dialog edits copies:
  removing a TM, changing its folder, reordering, penalties and Enabled all
  wait for Save, and Cancel (or closing the window) just forgets them. It used
  to apply each at once and undo them on Cancel by re-creating removed TMs,
  re-indexing on the event thread. Adding a TM is the exception: it's indexed
  at once (with progress), so Cancel deletes it. A folder change re-indexes on
  Save, behind a progress dialog with no Cancel (the old index is already
  gone; if indexing fails, it's rebuilt from the old folder). A TM is indexed
  from the TMX files it lists, or else the `.tmx` files in its folder; a
  folder change used to add the new folder's units to the old index, and
  index every file there.

## Enrichments and JSON-LD

- **A small JSON-LD reader of our own, not a library.** `jsonld/JsonLd` reads
  the subset Ocelot and FREME write (local contexts, prefixes, type coercion,
  `@graph`, nested nodes), and is tested against Jena on the sample files. It
  rejects the rest (remote contexts, `@list`, language maps, named graphs). A
  block it can't read is left alone on save, and only its linked-data details are
  missing in the editor. If files with fuller JSON-LD turn up, titanium-json-ld
  (a complete JSON-LD 1.1 processor, no Jena) is the next step up.
- **Writing is a union.** On save, the triples of a unit's enrichments are
  added to the block that's already there; nothing is removed. So the triples
  of an enrichment that was deleted or disabled stay in the file. That's how
  the Jena version worked too.
- **The annotation writer now runs whenever a document has enrichments**, not
  only when a FREME plugin is enabled. Without it, a save drops the inline
  entity and term markup (the parser takes it out of the segments). The cost
  is a DOM re-parse and rewrite of the saved file, which can change its
  formatting.
- **XLIFF 1.2 entity markers are written with `mtype="x-its"`, and both
  `x-its` and `its:any` are read.** Older Ocelot and FREME wrote `its:any`, the
  XLIFF 2 value. In 1.2 it isn't valid (user-defined values must start with
  `x-`), and the W3C ITS 2.0 mapping for XLIFF 1.2 (an Interest Group
  recommendation, not a standard) uses `x-its` for markers that only carry ITS
  attributes. Okapi writes `x-its` too. Older Ocelot versions still read
  `x-its` files: Okapi turns the ITS attributes into Text Analysis whatever the
  `mtype` is. XLIFF 2.0 files still get `type="its:any"`, which is also what
  Okapi's own XLIFF 2 library writes (`ITSWriter.annotate` in
  `okapi-lib-xliff2`, 1.40 and 1.48), so Ocelot's 2.0 output matches Okapi's.
  XLIFF 2.1's ITS module uses `its:generic` instead, but Ocelot writes 2.0.
  Ocelot writes these markers itself (the annotation writer edits the saved
  file's DOM), with one value per enrichment type for both versions. That's
  probably how the 2.0 value ended up in 1.2 files: both were added in one
  2015 commit (c5a56b8).
- **The `mtype` of an entity marker is dropped on read and re-created on
  write.** Okapi 1.48 keeps any 1.2 `mtype` it has no meaning for as an
  annotation of its own (`xliff_mrk_custom_type`). Left in place, it kept the
  marker's code in the segment, so the offsets went wrong and opening the file
  threw an NPE. Other custom `mtype`s are kept, and their codes count in the
  offsets.
- **Links read from a file are written back from the triples they were read
  from**, not rebuilt from their fields. Rebuilding tagged every literal with
  the link's language (so each save added `@en` and `@fr` copies of untagged
  dates) and would invent an `rdfs:label` for an entity that had none. Links
  created in Ocelot are still built from their fields.

## Notes and whitespace

- **Other tools' notes are always read, and only shown on request** (View >
  Show Other Tools' Notes, `showOtherNotes`, off by default). They're kept in
  the segment's `Notes` next to Ocelot's own note but are never written: the
  writers only look for Ocelot's note (1.2 `from="ocelot"`, 2.0 an id
  starting `ocelot-`). So the setting only changes the Notes column and needs
  no reload. An old fork showed every note by removing the `from` check, which
  would also have let the writer overwrite or delete another tool's note.
- **They're shown read-only**, in gray italics above Ocelot's note, led by
  the 1.2 `from` or 2.0 `category` when there is one. Editing a note only
  edits Ocelot's.
- **XLIFF 2.0 notes belong to the unit.** A note goes to the segment whose
  comment marker (`ref="#n=id"`) points at it; one no segment points at goes
  to the unit's first segment.
- **The Notes column now counts toward row height**, so long notes aren't
  clipped. Rows can get tall when other tools write long notes.
- **Whitespace is painted, not modelled** (View > Show Whitespace,
  `showWhitespace`, off by default): dots for spaces, circles for other spaces
  (no-break, ideographic, ...), arrows for tabs, pilcrows for line breaks,
  drawn over the text in `SegmentTextCell`. The text and its atoms are
  unchanged, so spellcheck, find and replace, and editing offsets are
  unaffected. The old fork split whitespace into separate styled atoms
  instead. The setting is global (a static), so the TM panes show it too.
- **Whitespace in files is as Okapi reads it.** Without `xml:space="preserve"`,
  XLIFF 1.2 runs of whitespace are collapsed on read, so there's nothing to
  show.

## LQI grids and issues

- **The profile reference belongs to the LQI grid, not to each issue.** ITS
  `locQualityIssueProfileRef` names the quality model an issue's type and
  severity come from, so it's a grid setting (Profile Reference in the grid
  editor, `LQIGridConfiguration.profileReference`), stamped on every issue
  filed with that grid: from the Add Language Quality Issue form, the grid's
  buttons and shortcuts, and spellcheck. The form shows it but can't change
  it. An existing issue keeps its own reference when edited (it may come
  from another tool), and plugins set their own. It's kept as a string, since
  ITS allows IRIs (URNs, say) that `java.net.URL` can't hold; until this,
  those were dropped, and an XLIFF 2.0 file with one wouldn't open. The grid
  editor only checks that it parses as a URI. The bundled grid has none.
- **Editing a grid doesn't change the issues already filed with it.** An
  issue keeps its own copy of its type (the category name), severity name and
  score, and profile reference; nothing links it to the grid. So after a
  category or severity is renamed or removed, existing issues no longer match
  the grid: the quality score counts them as unscored, and the issue form shows
  their values marked "(not in the active grid)" (it used to quietly select the
  grid's first category instead, so saving changed the issue). A changed
  severity score is scored at once (the score matches issues by severity name)
  but the issue keeps, and saves, its old number. Switching to another grid has
  always worked this way. Carrying renames over would need categories and
  severities to have stable ids rather than names; see the severity entries
  under Known issues.
- **The active grid can be edited** (Manage Configurations), but not deleted.
  The edit dialog works on a copy, which replaces the original on Save, so a
  cancelled edit changes nothing, and the original says which shortcuts to
  remove.

## Segment view

- **Row heights are estimated, then measured** (`SegmentViewTable`). Measuring
  a row takes about 0.35 ms, so on open and on every resize only the rows on
  screen are measured; the rest get an estimate from their text's length and
  are measured in the background, 15 ms at a time (20,000 rows take about 10 s).
  Until then the scroll bar is a little off, and its thumb shifts as estimates
  are replaced (what's on screen doesn't move). The estimate ignores the
  segment number and Notes columns, which are rarely the tallest.

## Known issues (found, not fixed yet)

- **Deleting Ocelot's XLIFF 1.2 note leaves `<note from="ocelot"/>`** in the
  file: Okapi's `NoteAnnotation` has no way to remove a note, so the writer
  empties it.
- **The severity name isn't saved in XLIFF**, only the score (as ITS
  `locQualityIssueSeverity`). So issues in a reopened file have no severity
  name: the quality score counts them all as unscored, and the issue form
  guesses the name from the active grid's severity with the same score.
- **The grid's severity score is written as the ITS severity unscaled.** ITS
  severity runs 0 to 100, with its meaning set by the profile; the bundled grid
  writes 1, 2 and 4, which other tools will read as trivial. This and the entry
  above belong to one change: map Ocelot's own model (categories, severity
  names, MQM-style scores) to ITS when writing XLIFF, and keep the native
  values alongside in Ocelot's own namespace.
- **Opening a file parses it on the event thread**, freezing the window with no
  feedback (2.4 s for 20,000 units). So does saving (1 s).
- **Every save writes an edit distance report** (CSV) to `~/Ocelot Reports/`,
  unasked and undocumented (`EditDistanceReportService`).
- **Saving a document with enrichments looks up each unit's segments by
  scanning all of them** (`FremeXliffHelper`), which is quadratic. Not measured.

