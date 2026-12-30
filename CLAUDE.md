# Ocelot

Swing desktop workbench for reviewing/post-editing XLIFF (1.2 and 2.0), built on the
Okapi Framework. Implements ITS 2.0 LQI and provenance, plus TM (Okapi Pensieve),
spellcheck (LanguageTool), LQI grids, and a jar-based plugin system.

## Layout

- `ocelot-app/` — the application (`com.vistatec.ocelot`). Entry point `Ocelot.java`
  (Swing main frame); `OcelotApp` holds open/save logic; `di/OcelotModule` wires
  everything (Guice 7): components are singletons Guice constructs, created at
  startup by `OcelotModule.StartupComponents`, and `Ocelot` gets them through its
  constructor. Config folders are `@Named` `File`s (`di/Dirs`). Guice stops at the
  frame: views and dialogs are plain Swing, built with `new` by `OcelotViews` (which
  Guice injects with the services they need); don't put `@Inject` on them. Some
  Guice singletons still own panels or dialogs (find/replace, spellcheck, profiles,
  the toolbar widgets). The LQI grid and TM show the split to aim for: `LqiGrids` and
  `TmSearches` (Guice, no Swing) hold the state and do the work, and
  `LQIGridController` and `TmGuiManager` (made by `OcelotViews`) own the windows,
  panels and dialogs. `startOcelot()` builds
  everything on the event thread, after setting the look and feel.
- `ocelot-plugin-api/` — the PF4J plugin API (`com.vistatec.ocelot.plugin.api`):
  extension points, snapshots, `PluginContext`. Only JDK and API types cross it.
- `ocelot-azure/`, `ocelot-lingotek/` — PF4J plugins (a Save To sink and an Open
  From source), and the reference for packaging one. They depend only on the API, with
  API, pf4j and slf4j as `provided`, and shade everything else into the plugin jar,
  with the PF4J descriptor in its manifest.
- `ocelot-samples/` — an example PF4J plugin (a `DocumentListener` and an
  `ActionProvider`), built with everything else but not shipped.
- Origin is `vistatec/ocelot` (upstream `master`/`dev`); active work
  is on the `main` branch in the `tingley/ocelot` remote.

## Build & test

- Always use the wrapper: `./mvnw` (Maven 3.9.x). The system Maven may be too old;
  current plugins and the enforcer rule require 3.9+. JDK 17+ is required.
- `./mvnw -B test`: the full suite, about 245 tests in all modules. `./mvnw -B -q test-compile`
  just compiles.
- `./mvnw package` also runs launch4j (`.exe`; there is no Mac bundle any more),
  and produces a ~260 MB shaded jar (mostly LanguageTool
  language data), so it is slow. Add `-DskipTests` when you only need the jar.
- All dependency and plugin versions live in the parent `pom.xml`
  (`<properties>`, `dependencyManagement`, `pluginManagement`).
- Smoke-test the real app without touching `~/.ocelot`:
  `java -Duser.home=<scratch dir> -jar ocelot-app/target/ocelot-3.1-SNAPSHOT.jar`.
  To check plugin discovery, copy the plugin jars into
  `<home>/.ocelot/config/Default/plugins/`. `ocelot.log` is written to the cwd.
- Building one module alone needs the reactor (the parent pom isn't installed):
  `./mvnw -pl ocelot-azure -am package`.

## Dependency constraints (non-obvious)

- **Lucene:** Okapi Pensieve 1.48 needs Lucene 9.12. LanguageTool brings in
  Lucene 5.5, which is excluded in `ocelot-app/pom.xml`. `lucene-core` is pinned in the
  parent. Don't let them mix: compile errors in `tm/okapi` mentioning
  `ScoreMode`/`QueryVisitor` mean the wrong Lucene won.
- **Concordance search** was removed from Okapi Pensieve in 1.4x. Ocelot has its
  own port in `tm/okapi/ConcordanceQuery` + `OcelotPensieveSeeker`.
- **TM indexes:** Lucene 9 can't read indexes written by older Ocelot versions.
  `OkapiTmManager.verifyExistingTm` rebuilds an index from its TMX files when
  the index is unreadable. `FSDirectory.open` creates the directory, so check
  for an index with `DirectoryReader.indexExists`, not `File.exists()`.
- **Jena 5.x** (tests only) is the newest Jena on Java 17 (Jena 6 needs Java 21).
- **Logging:** slf4j 2 over logback (as in Okapi's own deployments), configured
  by `logback.xml` in the app jar, or `-Dlogback.configurationFile=<path>`. Tests
  use `src/test/resources/logback-test.xml` (stderr only, no `ocelot.log`). Use
  slf4j in code.
- Okapi 1.48 renders XLIFF 1.2 `<ph ctype="x">` codes as `<x{id}/>` (used to be
  `<ph{hash}/>`). Tests with hard-coded display-text offsets depend on this.

## Architecture notes

- **Events**: Guava `EventBus` wrapped as `OcelotEventQueue`; handlers use
  `@Subscribe`. Every `OcelotEventQueueListener` Guice builds is registered by a
  provision listener in `OcelotModule`; views are registered by `OcelotViews`, and
  other objects made with `new` register themselves. Guava calls an event's handlers in registration order, i.e. the
  order components are created in. `TestEventSubscribers` snapshots that order
  for events with several handlers (`event-subscribers.txt`): when it changes, check the new order, then update
  the file. Most cross-component calls go through events in
  `com.vistatec.ocelot.events`.
- **Segments**: `OcelotSegment` with `SegmentVariant` source/target/original;
  concrete variants extend `BaseSegmentVariant` (also carries enrichments).
  Okapi-specific code is in `xliff/okapi` and `segment/model/okapi`.
- **PF4J plugins** (`extensions/ExtensionHost`): loads jars with a PF4J
  descriptor from the plugins folder, each with its own class loader; one instance
  per extension (`SingletonExtensionFactory`), `init`ed with a per-plugin
  `HostedPluginContext`. Every call into a plugin is wrapped so failures are logged
  or reported, never thrown. Enabled state is PF4J's (`disabled.txt` in the plugins
  folder). Settings and data live in `<profile>/plugin-data/<plugin id>/`.
  Menus from plugins (`ExtensionMenus`) are rebuilt each time they open.
  Each plugin gets its own view of the document (`OpenDocument.forPlugin`), so
  annotations it adds (`extensions/Annotations`, enrichments plus ITS metadata) can
  be cleared per plugin. `proposeTranslation` in `DocumentAccess` is not
  implemented yet (it throws).
  `TestExtensionHost` builds a real plugin jar at test time.
- **Old-style plugins** (`plugins/PluginManager`): now only `QualityPlugin`
  (through `QualityPluginManager`, "first one wins"). It skips PF4J jars, tries
  to load every class in each other jar under the plugins folder and matches it
  against `pluginClasses`. Classes that fail to link (bundled optional deps) are
  skipped; ones built against a removed type (ITS, Segment, Report, FREME) get
  a warning. New plugin types belong in the PF4J API, not here.
- **Enrichments / JSON-LD**: XLIFF files can carry linked-data enrichments
  (entities, terms, links): inline ITS markup plus an `<ex:json-ld>` block per
  unit. Core reads and writes them without Jena, via `jsonld/` (a Jackson-based
  reader/writer for the JSON-LD subset used, and a `Triple` record).
  `xliff/freme/EnrichmentConverter*` builds `Enrichment`s on open and takes their
  inline markup *out of the segment content*; `XliffFremeAnnotationWriter` puts
  it back on save, re-parsing the saved file with DOM. It must run whenever a
  document has enrichments, or a save drops the markup. Links and terms keep the
  triples they were read from, so a save writes them back unchanged. Enrichments
  map to ITS Text Analysis / Terminology metadata (`its/model/*MetaData`).
  The old FREME plugin type is gone; plugins add enrichments through the API's
  annotation methods. The `freme`/`xliff.freme` package names are historical.
  Jena is a test-only dependency, used to cross-check `jsonld/`.
- **Review time** is a core feature (`timer/`), off by default (View > Track
  Review Time, `trackReviewTime` in `ocelot_cfg.json`). It is stored in the
  XLIFF 1.2 header as `<count-group name="review_time">` (in seconds), read back
  on open and added to. XLIFF 2.0 has no place for it (`updateTiming` is a no-op).
- **Quality score** is a core feature (`quality/`), off by default (View > Show
  Quality Score, `showQualityScore` in `ocelot_cfg.json`). `DefaultQualityScorer`
  scores issues with the active LQI grid's severity scores, category weights and
  threshold, MQM-style; `QualityScorer` is the seam for other scorers. It only
  shows a toolbar label, never a dialog. Plugins can read the grid
  (`PluginContext.qualityGrid()`, `QualityGridListener`). The old `QualityPlugin`
  still works separately.
- **Notes**: Ocelot edits only its own note per segment (1.2 `from="ocelot"`,
  2.0 id `ocelot-*`). Other tools' notes are read into `Notes` too, for
  display only (View > Show Other Tools' Notes), and must never be written.
- Link-enrichment images are downloaded lazily in `LinkEnrichment.getImage()`.
  Parsing must not do network I/O.
- Config lives in `~/.ocelot` (`ConfigurationManager`). Unknown keys in the main config
  (`JsonConfigTransferService`) are ignored and dropped on the next save, so removing
  a config field is safe. Other config readers may still be strict.

## Conventions

- `docs/decisions.md` lists judgment calls that might be worth revisiting, plus
  known bugs not yet fixed. When you make such a call, or find such a bug, add it there.
- Tabs for indentation in most files (some files mix tabs and spaces; match the
  surrounding code).
- The repo stores LF (`.gitattributes`), but checkouts may be CRLF
  (`core.autocrlf`). Preserve a file's existing line endings when editing it.
- Size windows from their contents (`ui/WindowSizing.sizeToContents`), not fixed
  pixel sizes: those clip with larger fonts or window frames (X11 under WSL).
- Tests must not depend on the network. Use `.invalid` hostnames for "unreachable
  host" cases.
