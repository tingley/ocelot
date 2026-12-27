Ocelot
======
Ocelot is an open source workbench for working with XLIFF files in a post-editing and language review environment. It implements the localization quality issue and provenance data categories from the proposed ITS 2.0 standard and utilizes the Okapi Framework for parsing XLIFF files.

This fork is modified and updated by @tingley.  It should be considered a work in progress.

## Documentation ##
The original [Ocelot wiki](http://open.vistatec.com/ocelot) documented the
Vistatec releases. It may be unavailable, and it doesn't cover the changes in
this fork.

## Requirements ##
* Java 17 or later
* Maven 3.9+ for compiling, or use the included wrapper (`./mvnw`), which
  downloads the right version automatically

## Build ##
Ocelot uses Maven, so all dependencies should be resolved upon build (`./mvnw package`). The output jar file will be located in `ocelot-app/target`.

### Mac Builds ###
There is currently no Mac application bundle: on a Mac, run the jar with Java 17
or later.

### Release packaging
Use

    ./mvnw clean install -P release

This also builds source and javadoc jars for the application.

Features
========
## Filter Rules ##
Filter rules are used to selectively display segments that match enabled rules. They can be edited under View > Filters. The configuration is stored in the <code>rules.properties</code> file, located in the profile's folder: <code>&lt;home directory&gt;/.ocelot/config/&lt;profile&gt;</code> (<code>config/Default</code> for the default profile). It is created if it does not exist.

    Filter rules are in the format:
    <label>.<dataCategoryType> = <value>
    
    <label> is a String that groups together filter conditions and display rules.
    <dataCategoryType> and <value> can be the following values. Values described
    as String are regular expressions, matched against the whole value (so
    "terminology|style" matches either type).
    
    <dataCategoryType> = locQualityIssueType
    <value> = terminology |  mistranslation |  omission | 
              untranslated |  addition |  duplication |  inconsistency | 
              grammar |  legal |  register |  locale-specific-content | 
              locale-violation |  style |  characters |  misspelling | 
              typographical |  formatting |  inconsistent-entities |  numbers | 
              markup |  pattern-problem |  whitespace |  internationalization | 
              length |  uncategorized |  other
              (or any regular expression)
    
    <dataCategoryType> = locQualityIssueSeverity
    <value> = <min> - <max>
    A value matches if <min> <= value < <max>, or if it equals <min> when <min> and <max>
    are the same. The possible range of values for locQualityIssueSeverity is 0.0 - 100.0
    
    <dataCategoryType> = locQualityIssueComment
    <value> = String
    
    <dataCategoryType> = org | person | tool | revOrg | revPerson | revTool | provRef
    <value> = String

    <dataCategoryType> = mtConfidence
    <value> = <min>-<max>
    Matched as for locQualityIssueSeverity. The possible range of values for mtConfidence is 0.0 - 1.0

    <dataCategoryType> = taIdentRef | taClassRef | taConfidence | taEntity (text analysis)
    <value> = String

    <dataCategoryType> = term | termSource | termTarget | termSense | termConfidence (terminology)
    <value> = String

    <dataCategoryType> = annotatorsRef
    <value> = String
    
## Filter Display Rules ##
Filter display rules control how to display segments that match a particular filter rule. They control how the flag on a segment in the segment view appears. Possible UI types are the border color, background color, and the text. They are specified in the same file as the filter rules (the rules.properties file).

    Display rules are in the format:
      <label>.flag.<type> = <value>
    
    <label> refers to the filter rule the display rules are associated with.
    <value> and <type> can be the following values:
    
    <type> = fill | border
    <value> = #[0-9]{6} - hex representation of RGB
    
    <type> = text
    <value> = String - basically anything, though a single character is recommended.
    
## XLIFF State Qualifier Display Rules ##
These rules control how the state qualifier attribute of a target in XLIFF will be indicated in the segment view. Each rule controls the background color of the segment number of a segment that has the specified state-qualifier attribute. They are specified in the same file as the filter rules (the rules.properties file).

    The possible state qualifier rules are:
      id-match = #[0-9]{6} - hex representation of RGB
      exact-match = #[0-9]{6} - hex representation of RGB
      fuzzy-match = #[0-9]{6} - hex representation of RGB
      mt-suggestion = #[0-9]{6} - hex representation of RGB

    All other XLIFF state qualifier types will be ignored.

Plugins
=======
Plugins are jar files placed in the profile's plugins folder,
<code>&lt;home directory&gt;/.ocelot/config/&lt;profile&gt;/plugins</code>
(<code>config/Default/plugins</code> for the default profile). They are listed,
and can be enabled or disabled, under Extensions > Plugins, and their settings
are under Extensions > Plugin Settings.

Plugins are built with [PF4J](https://pf4j.org) against the plugin API in
`ocelot-plugin-api`. A plugin implements one or more extension points:

* `DocumentListener`: told when documents are opened, saved and closed, and when
  the user enters or leaves a segment
* `IssueListener`: told when quality issues are added, changed or removed
* `QualityGridListener`: told when the active LQI grid changes
* `ActionProvider` and `SegmentActionProvider`: add actions to the Extensions
  menu and the segment context menu
* `DocumentSource` and `DocumentSink`: add File > Open From and Save To
  destinations

Plugins get a `PluginContext` for reading the open document, adding annotations,
storing settings and data (in `<profile>/plugin-data/<plugin id>/`), and running
background tasks. Each plugin is loaded with its own class loader, and should
bundle its own dependencies apart from the plugin API, PF4J and SLF4J.
`ocelot-azure` and `ocelot-lingotek` are complete plugins; `ocelot-samples` is a
small example.

Older plugins that implement `QualityPlugin` are still loaded from the same
folder. The other old plugin types (ITS, Segment, Report and FREME plugins) are
no longer supported, and need porting to the plugin API.
