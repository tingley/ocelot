# Ocelot

Swing desktop workbench for reviewing/post-editing XLIFF (1.2 and 2.0), built on the
Okapi Framework. Implements ITS 2.0 LQI and provenance, plus TM (Okapi Pensieve),
spellcheck (LanguageTool), LQI grids, and a jar-based plugin system.

## Layout

- `ocelot-app/` — the application (`com.vistatec.ocelot`). Entry point `Ocelot.java`
  (Swing main frame); `OcelotApp` holds open/save logic; `di/OcelotModule` wires
  everything (Guice 7, mostly `toInstance` bindings built by hand).
- `ocelot-azure/`, `ocelot-lingotek/` — plugins split out of the app (SaveProvider /
  OpenProvider plugins). They depend on the `ocelot` artifact (`provided`) and
  shade their own dependencies into the plugin jar.
- `sample_plugins/` — example ITS/Segment plugins; **not** in the parent `<modules>`
  and not maintained.
- Origin is `vistatec/ocelot` (fallow); active work is on the `ct` remote
  (`tingley/ocelot`). Branch lineage: `okapi_m40` (Okapi 1.40) →
  `okapi_m40-plugins` (plugin refactor) → `okapi_148` (Okapi 1.48, Java 17).

## Build & test

- Always use the wrapper: `./mvnw` (Maven 3.9.x). The system Maven may be too old;
  current plugins and the enforcer rule require 3.9+. JDK 17+ is required.
- `./mvnw -B test`: the full suite, about 190 tests in all modules. `./mvnw -B -q test-compile`
  just compiles.
- `./mvnw package` also runs launch4j (`.exe`) and the Mac appbundler
  (`Ocelot.app`), and produces a ~280 MB shaded jar (mostly LanguageTool
  language data), so it is slow. Add `-DskipTests` when you only need the jar.
- All dependency and plugin versions live in the parent `pom.xml`
  (`<properties>`, `dependencyManagement`, `pluginManagement`).
- Smoke-test the real app without touching `~/.ocelot`:
  `java -Duser.home=<scratch dir> -jar ocelot-app/target/ocelot-3.1-SNAPSHOT.jar`.
  To check plugin discovery, copy the plugin jars into
  `<home>/.ocelot/config/Default/plugins/`. `ocelot.log` is written to the cwd.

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
- **Jena 5.x** is the newest Jena on Java 17 (Jena 6 needs Java 21).
- **Logging:** slf4j 2 over reload4j (a maintained fork of log4j 1.2), so
  `log4j.properties` and `PropertyConfigurator` in `Ocelot.main` still work. Use
  slf4j in code, not `org.apache.log4j`.
- Okapi 1.48 renders XLIFF 1.2 `<ph ctype="x">` codes as `<x{id}/>` (used to be
  `<ph{hash}/>`). Tests with hard-coded display-text offsets depend on this.

## Architecture notes

- **Events**: Guava `EventBus` wrapped as `OcelotEventQueue`; components register
  as listeners in `OcelotModule` and use `@Subscribe`. Most cross-component calls
  go through events in `com.vistatec.ocelot.events`.
- **Segments**: `OcelotSegment` with `SegmentVariant` source/target/original;
  concrete variants extend `BaseSegmentVariant` (also carries enrichments).
  Okapi-specific code is in `xliff/okapi` and `segment/model/okapi`.
- **Plugins** (`plugins/PluginManager`): tries to load every class in each jar
  under the plugins folder and matches it against a fixed list of interfaces
  (`pluginClasses`). It keeps one `Map<XPlugin, Boolean>` per type. To add a plugin type, edit that list,
  add a map, and add `loadPlugins(...)`, `getPlugins()`, `isEnabled`/`setEnabled`
  branches. Several types are "first one wins" (`iterator().next()`).
  `QualityPlugin` and `FremePlugin` are special-cased. Classes that fail to link
  (bundled optional deps) are skipped.
- **FREME / Jena**: Apache Jena is used for FREME linked-data enrichment, *and*
  it is part of core XLIFF I/O. `xliff/freme/EnrichmentConverter*` parses the
  `ex:json-ld` blobs in XLIFF on every open, and `XliffFremeAnnotationWriter`
  rewrites them on save (only when a FREME plugin is enabled). Jena types leak into
  `BaseSegmentVariant` (`tripleModel`), `LinkEnrichment`, `TerminologyEnrichment`
  and the `FremePlugin` interface. Enrichments map to ITS Text Analysis /
  Terminology metadata (`its/model/*MetaData`).
- **Review time** is a core feature (`timer/`), off by default (View > Track
  Review Time, `trackReviewTime` in `ocelot_cfg.json`). It is stored in the
  XLIFF 1.2 header as `<count-group name="review_time">` (in seconds), read back
  on open and added to. XLIFF 2.0 has no place for it (`updateTiming` is a no-op).
- Link-enrichment images are downloaded lazily in `LinkEnrichment.getImage()`.
  Parsing must not do network I/O.
- Config lives in `~/.ocelot` (`ConfigurationManager`).

## Conventions

- Tabs for indentation in most files (some files mix tabs and spaces; match the
  surrounding code).
- The repo stores LF (`.gitattributes`), but checkouts may be CRLF
  (`core.autocrlf`). Preserve a file's existing line endings when editing it.
- Tests must not depend on the network. Use `.invalid` hostnames for "unreachable
  host" cases.
