<h1 align="center">Waymark</h1>
<p align="center"><strong>Test a location without taking the trip.</strong></p>
<p align="center">Hold a pin in place, follow a route or circle a landmark. Preview the path on the map first, then send it to Android as a mock location.</p>
<p align="center"><a href="https://github.com/MayankGH7/waymark/releases/latest">Download the signed APK</a> · <a href="CHANGELOG.md">What’s new</a> · <a href="#first-run">First run</a></p>
<p align="center">Android 8.0+ · Kotlin · Jetpack Compose · MapLibre</p>


## Screenshots

<p align="center">
  <a href="docs/screenshots/01-map-circle.jpg"><img src="docs/screenshots/01-map-circle.jpg" width="31%" alt="Map: a purple circle marks a 300 m radius and a 1.88 km loop around Harajuku"></a>
  <a href="docs/screenshots/02-saved.jpg"><img src="docs/screenshots/02-saved.jpg" width="31%" alt="Saved: a bookmarked place in Shibuya with its coordinates"></a>
  <a href="docs/screenshots/03-settings.jpg"><img src="docs/screenshots/03-settings.jpg" width="31%" alt="Settings: the Waymark and Apple interface choices above the appearance palettes"></a>
</p>
<p align="center"><strong>01</strong> Map · Circle &nbsp;&nbsp; <strong>02</strong> Saved places &nbsp;&nbsp; <strong>03</strong> Settings</p>

## Pick a simulation

| Mode | What it does |
| --- | --- |
| **Point** | Tap a place or enter decimal coordinates. Hold that position until you stop or the timer expires. |
| **Route** | Drop waypoints or draw a path. Follow the line you drew, or request a driving, walking or cycling route. Set speed independently. |
| **Circle** | Drag the centre into place and the edge to set a radius from 25 m to 5 km. Turn on Loop for another lap. |

**Preview** plays the path inside Waymark without changing the device’s location. During a live session, **Pause** holds the current position; **Stop** ends playback. Save places and routes to use again, or transfer them between devices with JSON import and export.

## First run

1. Install the signed APK from [Releases](https://github.com/MayankGH7/waymark/releases). On your test device, enable **Developer options** (usually by tapping **Build number** seven times).
2. In **Developer options → Select mock location app**, choose **Waymark**. Turn on device location.
3. Open Waymark, choose a mode and mark your position or path. Start the simulation and grant location access for foreground playback. Allow notifications to keep **Stop** within reach.
4. Stop from the map or notification. To remove mock-location access, choose **None** in Developer options.

Android marks the published fixes as mock. Other apps may use, reject or ignore them. Stop playback before relying on the device for navigation.

## Maps, search and privacy

- **Map and interface.** Switch between Waymark and the iPhone-inspired **Apple** layout without changing your saved data. Choose a palette, adjust the panels or reduce motion. The city map styles are Waymark designs, not Google Maps or Apple Maps tiles.
- **Offline use.** Download a 3 × 3 km area under **Map layers → Offline areas**. Reopen the same style and area offline, or disable **Online maps and place search** for cached tiles, coordinate input and locally drawn routes. New place searches and road routing need a connection.
- **What stays local.** Saved places, routes and recent selections live in private app storage. Search and session history can be turned off or cleared. The last simulated position is still kept so the pin can be restored. Exported JSON contains coordinates in plain text, so share it deliberately.
- **What goes online.** [OpenFreeMap](https://openfreemap.org/) receives requests for the area you view or download. [Photon](https://github.com/komoot/photon) receives search queries and, in **Near map** mode, an approximate map centre. Address lookup or search fallback can use Android Geocoder. Road routing asks before sending waypoints to [OSRM](https://project-osrm.org/) or [FOSSGIS](https://routing.openstreetmap.de/about.html). The app has no sign-in or analytics SDK.
- **Location access.** Playback uses Android’s test providers through a foreground service; standard builds also use Google Play services’ fused location provider where available. There is no background location permission. Android or device power management can still interrupt a session.

Map data: [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright) · [© OpenMapTiles](https://openmaptiles.org/) · [Fix the map](https://www.openstreetmap.org/fixthemap). Public search and routing servers are best effort. For distribution at scale, provision suitable services rather than relying on public demo endpoints.

<details>
<summary><strong>Search, history and location signals</strong></summary>

- Search from two characters. **Near map** uses an approximate map centre; **Worldwide** omits that hint. Results use a short delay, cancellation and a per-dialog cache. Distances are measured from the map centre. Saved locations, recent pins and valid decimal coordinates work offline.
- Search/address requests ask for English. For Japanese-only recent labels, **Search → Find names** can query Photon with the original name and rounded location after confirmation. Only a matched Latin-script result within two metres may replace the original; otherwise preserve it. Custom saved labels stay unchanged.
- Coordinate-only older pins match saved names where possible or appear as Dropped pin. Find names may suggest a nearby place after an explicit online request, rather than recover the original selection. Stop cancels outstanding requests. Resolved names stay local.
- Set **Settings → Privacy & storage → Keep recent searches and sessions** to disable history, or Clear history to erase it. Up to 20 recent pins and 20 sessions are stored separately. Typed queries are not stored in search history.
- **My location** displays a separate blue dot before playback, after permission while using the app. It rejects stale/mock fixes and stops listening when you leave the map, background Waymark or start playback. The last published mock position is restored independently from history; a preview or real-location lookup cannot replace it.
- Standard builds enable **Google fused location** by default, alongside Android GPS and the optional network test provider. Google location live confirms Play services accepted the sample, not that another app displayed it. [Google's fused location API](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient) uses device-wide mock mode during playback. Stop requests normal operation; Android providers continue if Play services is missing or rejects a sample.

</details>

## Build

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is in `app/build/outputs/apk/debug/`. Add `-PnoPlayServices` to build with Android location providers only, or `-PsideBySide` for a separate **Waymark Preview** install. To update your normal signed install, use the release APK instead.

<details>
<summary><strong>Maintainers: signing, release checks and device testing</strong></summary>

Pull requests and branch pushes run the Gradle unit tests and assemble the optimized unsigned APK on JDK 17 / Android SDK 35. Signing uses only this verified job's unsigned artifact. The GitLab pipeline remains in the history; GitHub runs `.github/workflows/android.yml`.

**Release prerequisites:** protect the default branch against unreviewed changes, including changes to workflows and `ci/`. Set up the `release-signing` GitHub environment and restrict deployment branches to that branch; enable a required reviewer when available. Store the existing combined certificate and private key from GitLab Secure Files (`waymark-release.pem`) as a single-line base64 *environment secret* named `WAYMARK_SIGNING_PEM_B64`. Base64 is transport encoding, not encryption. Never paste this value into chat, workflow output, a Git commit or a workflow artifact. Don't generate a new signer. If using GitHub CLI on a trusted machine with the original private PEM file, the following reads it without printing it or placing it on a command line:

```sh
# Run from the authenticated destination clone, after creating the release-signing environment.
base64 < /path/to/waymark-release.pem | tr -d '\n' | gh secret set WAYMARK_SIGNING_PEM_B64 --env release-signing
```

To enable publishing after importing the history and releases, set the repository Actions variable `WAYMARK_RELEASES_ENABLED=true`. Leave it unset for a verify-only bootstrap. The first publishing run must be on the protected default branch, never a pull request or historical tag. If the GitHub account/plan cannot enforce branch protection for this private repo, signing fails closed; keep publishing from the original protected GitLab pipeline until protection can be configured. Use only one active release publisher once migration is complete.

With publication enabled, successful pushes to protected main publish signed APKs automatically; **Run workflow** also supports a deliberate rebuild. Change `VERSION` and add its section in `CHANGELOG.md`. The first release is tagged `vX.Y.Z`; additional builds use `vX.Y.Z-bN`. Build numbers are the workflow run number plus 14, continuing beyond the last migrated build 14 (code 10014). Keep the workflow identity stable and maintain this floor carefully if it ever changes. A published build with an equal or higher version code blocks a new release, and old tags and releases are never overwritten. Actions has no tag-push trigger. Running untrusted code on the protected default branch is not safe; review it before merging.

In Actions → Waymark Android → Run workflow, leave **Sign and verify an APK without publishing a release** checked for a non-publishing signing test. No release or tag is created in that mode.

The signing step pins the original certificate, verifies the signature and alignment and checks the package, version code, version name and non-debuggable flag. Each release is staged as a draft with changelog, signed APK, checksum, and third-party notice archive. The build verifies that the APK bundles the corresponding tracked notice files. The publisher downloads and hashes the assets before and after publication and checks the release tag commit. The permanent assets are on **GitHub Releases**, not on temporary workflow artifacts. The original GitLab project and its historical release links are preserved. Keep an independently encrypted owner-controlled backup of the signing identity. Before each version release, review changes to resolved Gradle runtime dependencies, bundled native libraries, fonts, and upstream component NOTICE/license files; update `app/src/main/assets/third_party_notices/` and its provenance/inventory when they change. The bundled notices and release ZIP must correspond to that build.

### Device checks

- Try changing palettes, opacity and blur. Check map gestures and the pulse at zero blur and maximum blur. Confirm Reduced motion and AMOLED survive a restart.
- Collapse and reopen the controls during a preview. Check that Stop remains reachable. Repeat in landscape and with large system fonts.

- Type a landmark name quickly, edit the last few letters, switch between Near map and Worldwide, and select a result. Disable online access and try saved names and decimal coordinates.

- Tap My location while idle, confirm the blue dot and close it. The mock selection should stay unchanged. Online map requests can reveal the area being viewed, including when centring your real position.
- Test both a route and a circle with the one-second interval. When Google location live appears, open Maps and watch the blue dot without relaunching. Stop via the notification and verify normal device updates resume.
- Close and reopen Waymark. Confirm the final simulated position is selected and playback is off. Automated tests use a simulated Play services client and cannot verify a particular Maps build.

- Zoom rapidly, switch styles, expand the map and return from Saved. Check label clarity, gesture response and camera position.
- Start a preview, pan away, resume follow and fit the route. Check that the map responds independently during playback.

- Check a fixed position in a second location test app. Confirm Stop restores normal updates.
- Try a short route, pause and resume from the notification, then lock and unlock the phone.
- Check an auto-stop timer and the end of a non-looping route. Verify the notification goes away.
- Repeat with a revoked mock selection and a denied permission. Confirm playback cannot start.
- In cached-only mode, open saved items and preview a route without connectivity.

</details>

## License and credits

Waymark’s original code is [MIT licensed](LICENSE). The dependencies, map data and fonts retain their own licenses. Glass effects use [Haze](https://github.com/chrisbanes/haze); Space Grotesk and JetBrains Mono ship with their [font licenses](app/src/main/assets/licenses). See the [third-party notices and component inventory](app/src/main/assets/third_party_notices/README.md) and the accompanying notice ZIP on Releases. Historical APKs are unchanged. The notice collection is not an exhaustive resolved dependency inventory; review each new release and upstream service terms before broader distribution.

[Changelog](CHANGELOG.md) · [Design and implementation notes](ANALYSIS.md) · [Original release records](docs/gitlab-releases.md)
