# Waymark third-party notices (private review; inventory not exhaustive)

This notice collection accompanies the ten historical signed APKs and is bundled in future builds from the notice-covered source revision. It is not a new version of Waymark. RELEASES.tsv maps the original artifacts and digests to two groups: all/ applies to every release; v2-and-later/ additionally applies from v2.0.0 onward. The original signed APKs and tags remain unchanged.

## Materials included

- All ten tags pin MapLibre Native Android OpenGL 13.8.0 and all ten APKs contain its native binaries. The exact Android and native-core notices in all/maplibre/ cover the BSD-2-Clause copyright, terms/disclaimer and notices for bundled native components. These complement, rather than replace, the map's OpenFreeMap, OpenMapTiles and OpenStreetMap credits.
- AndroidX Activity Compose 1.10.1 and Compose BOM 2025.04.01 are specified across releases. The BOM selects dependency versions; it is not software bundled in the APK. An Apache-2.0 license as shipped, and the exact upstream licenses for OkHttp 4.12.0 and kotlinx.coroutines 1.10.2, are included. Preserve OkHttp's separate Public Suffix List notice referring to MPL 2.0. COMPONENT-METADATA.tsv lists readable release markers, including actual AndroidX versions. It is not an exhaustive dependency graph.
- All ten APKs carry Google Play services Location 21.3.0, Base 18.5.0, Basement 18.4.0 and Tasks 18.2.0 component markers. The full paired OSS notice text and machine-readable index are copied from each exact official Google Maven artifact. They cover OSS used in those artifacts, not rights to Google Play services itself. Review https://developers.google.com/android/guides/opensource and https://developers.google.com/android/guides/terms separately.
- From v2.0.0 the builds also declare Haze 1.6.10 (Apache-2.0). Those nine historical APKs ship Space Grotesk and JetBrains Mono and their SIL OFL licenses. Exact copies of the latter are included here; v1.3.0 includes neither font.
- Waymark's original code has its own MIT license. It does not relicense third-party software. Gradle and test-only libraries are not automatically APK runtime dependencies.

## Supplemental notices

The `maven-notices/` directory contains a supplemental inventory and exact notice files extracted from official Maven packages. Consult its README and provenance, including the difference between confirmed APK markers and candidate transitive dependencies.

## Review before publishing

1. Check the complete resolved release dependency graph for remaining transitive libraries and component-specific notices, additional source-availability obligations, and any SDK terms. Markers alone cannot prove completeness. This is not a legal opinion, malware analysis or vulnerability certification.
2. Accompany the original APKs with matching notice materials as separate release assets or equivalent distribution documentation. Do not rebuild or replace historical signed artifacts. Keep raw license texts verbatim and retain any upstream NOTICE text.
3. For future versions, bundle applicable notices in the APK and expose them in an accessible About / Open-source notices screen. Keep app, Google SDK, map data and geocoding/routing service terms separate. A map credit is not a substitute for native library notices.
4. PROVENANCE.tsv records exact source URLs or APK member paths and SHA-256 digests. No app binaries, developer credentials, signing keys or device data are included in this collection.
