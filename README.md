# Waymark

An Android mock-location app written in Kotlin with Jetpack Compose and Material 3. Plan a test on the map, preview it, then use Android’s test providers to publish location fixes. Works on Android 8.0 (API 26) and later.

## Choose an interface

In **Settings → Interface**, choose **Waymark** (the original layout) or **Apple** (an iPhone-inspired Android layout). Change it any time. Both interfaces share the selected map, saved places, simulation settings and drafts. Waymark uses original vector symbols for its Apple interface and the device sans-serif typeface. This APK runs on Android.

New installs start with the Waymark interface, Nebula, Apple style maps, 60% panel opacity and 16 dp glass blur. Explicit preferences from earlier versions are retained. Each interface remembers its own accent. Apple starts with Glacier blue. The map theme continues to follow the app by default.

- On tall phones the Apple interface places Search in the bottom tray. In compact layouts and expanded map mode it stays at the top.
- Tap or slide across segmented controls, drag the Map layers heading down to dismiss the sheet, or use Done. Use Cancel to leave Search.
- In Saved, swipe a saved item left, then tap Delete and confirm. Screen readers also offer a delete action. Recent sessions stay read-only in this list.

## The Waymark 2 interface

Drag down on the handle above the mode selector or tap the expand icon. Tap Controls or swipe up on it to reopen the tray. During a session the collapsed view still offers Stop. Rotate a wide phone to move the tray to the side. The map camera accounts for the space covered by the controls.

In **Settings → Appearance**, choose Obsidian, Glacier, Nebula, Solar or Aurora. Adjust opacity and motion separately. Hardware-accelerated Android 12+ devices support filtered glass on the search bar and panel. Older devices and zero blur use translucent surfaces. The AMOLED setting applies to dark mode. Reduced motion disables the marker pulse, camera easing and custom layout transitions.

## First run

1. Open **Settings → About phone** on the test device. If Developer options is hidden, tap **Build number** seven times. The label can differ by manufacturer.
2. In **Developer options → Select mock location app**, choose **Waymark**. Turn on Android location.
3. Tap the map or search by place name or decimal coordinates. The first launch starts at India Gate, New Delhi. Later launches restore the most recently published mock position.
4. Tap **Start simulation**. Allow location permission for foreground playback. Allow notifications for quick access to Stop.
5. Stop from the map or the ongoing notification. To revoke mock access, choose **None** in Developer options.

Mock locations affect other apps on the device. Use a test device and stop playback before navigating. Android flags simulated fixes as mock. Apps that filter mock fixes or use another provider may ignore them.

## Live search and recent places

Tap the search bar and type two or more characters for online suggestions. Select a row to move the pin. Saved places and recent pins work offline, as do decimal coordinate pairs. Distances are measured from the map centre. **Near map** uses an approximate map centre to prioritise nearby places. **Worldwide** omits that hint. A short delay, automatic cancellation and a per-dialog cache reduce network requests.

Selecting a suggestion remembers the place name and coordinate locally when history is enabled. The search list shows the name above one coordinate line. Set **Settings → Privacy & storage → Keep recent searches and sessions** to disable recording or **Clear history** to remove both histories. Up to 20 recent pin selections are retained separately from the session list. Typed queries are never stored in search history.

Search and address lookups request English. For Japanese history labels, **Search → Find names** can look up the original name with Photon using the rounded location, after confirmation. Only a result within two metres with a Latin-script name can replace it. If no match is found the original stays. Custom saved labels are preserved.

For older entries that only contain coordinates, exact matches use an existing saved name. Otherwise Waymark shows **Dropped pin**. When online, **Find names** in Search offers to look up unnamed recent pins. After confirmation, Photon receives their coordinates one at a time. It can suggest a nearby place, which may differ from the original selection. Stop cancels outstanding requests. Resolved names stay on the device alongside the existing entries.

## Location updates in 1.2

- **My location** shows a separate blue dot before playback. Grant location access while using the app. Tap the accuracy label to centre the dot again or close it to return to the mock pin. This view rejects stale and mock readings. It stops listening when you leave the map, background Waymark or start playback.
- Waymark keeps the most recently published mock coordinate in local preferences, even with session history disabled. Restarting restores the pin without starting playback. During the first upgrade from 1.1, the first point of the most recent session is used if available. A preview or device lookup cannot replace this stored position.
- **Settings → Location signal → Google fused location** is enabled by default in standard builds. Waymark sends the same timed sample to Android GPS, the optional network provider and Google Play services. **Google location live** confirms that Play services accepted a sample. Each receiving app controls its own refresh rate and filtering.
- The [Google location API](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient) uses device-wide mock mode for fused clients during playback. Stop requests a return to normal operation. Android providers continue if Google Play services is unavailable or rejects a sample. Check the playback status if another app stops moving.

## Vector maps

Open **Map layers** beside Search. The two city styles use Waymark artwork rendered by MapLibre over OpenFreeMap data. Google Maps and Apple Maps are visual references only. No Google or Apple map tiles, logos, business listings or mapping SDKs are bundled.

- **Google style** uses blue-grey major roads, mint parks, bright blue water and round category icons. It keeps more points of interest visible in dense areas.
- **Apple style** uses warmer neighbourhoods, golden main roads, rounded-square icons and more spacing between place labels.

**Settings → Map → Map theme** defaults to **Follow app**. Google style and Apple style use night colours in dark mode, including when Appearance follows a dark system theme. Choose **Light** or **Dark** to override the map independently. The same preference controls Auto. Other named styles keep their fixed palettes. Each city style shares its offline tiles across day and night.

Both styles distinguish commercial, educational, hospital, residential and industrial areas. Category symbols, park names, streets and house numbers appear progressively with zoom and depend on local OpenStreetMap coverage. Both can reuse a downloaded Streets or Paper area.

Auto pairs Obsidian with dark mode and Paper with light mode. Midnight, Mono, Streets, Minimal and Night are also available. The original three manual style choices retain their saved IDs. No map or routing credentials are needed for this private build.

- Tap **3D** and zoom to street level (15+) for raised buildings where OpenMapTiles has footprints. Missing heights use an estimate. Two fingers rotate or tilt the map. The compass restores north and a flat view.
- Show or hide buildings, roads, rail and transit, or place icons. Coverage varies by style. In Point mode tap place icons on Streets, Paper or either new city style. A place label selects the feature location when available. A long press keeps the exact spot you pressed. Long-press to inspect a location, see the straight-line distance from the current pin or request an address.
- Use **Fit route** to see the whole track. Free keeps the camera independent. Follow centres on the moving pin. Cinematic tilts and turns into the route. Panning during following pauses the camera until **Resume follow**. The selected mode and optional speed-based zoom are under Map layers.
- Playback interpolates the on-screen marker between samples along the track, except with random offset or reduced motion. It never changes the published fix cadence. Lightweight map limits rendering to 30 fps, removes blur and raised buildings and disables pulsing and interpolation.
- Under **Map layers → Offline areas**, save a 3 × 3 km square around the selected pin for zoom levels 8–16. Stay in the dialog until it says Ready. Closing pauses an unfinished area. Resume or remove it in the same menu. To reuse it offline select the saved style and centre the map on that area. New searches and road routing still need a connection. The download tool excludes latitudes beyond 80° and squares crossing the date line.

## Plan a session

| Mode | How to use it |
| --- | --- |
| Point | Select a coordinate. The service holds it until Stop or the timer expires. |
| Route | Select a position and press **Add point** for each waypoint. Drag waypoints to move them. Above 25 vertices only endpoints are shown and draggable. Draw replaces the draft with one stroke. Tap Done to return to panning. Undo restores the previous edit. Use the fork icon to follow driving, walking or cycling routes. Dense paths are sampled to 25 waypoints, retaining the endpoints. Two-stop requests ask for alternatives. Routing mode and simulation speed are independent. |
| Circle | Drag the centre to move the circle and its edge to change the radius from 25 m to 5 km. Enable Loop to repeat. |

**Preview** plays the route in the app in up to 20 seconds without starting a test provider. **Start route** uses the selected speed. A loop returns to the first point when the route ends. Add the starting point again at the end for a continuous closed path. Pause holds the current position. The stop timer includes paused time.

Use the bookmark icon to save a selection. Under **Saved**, tap a place or route to load it. Export and import use Waymark JSON. Import merges distinct entries after validation. The file contains coordinates in plain text and excludes recent history. The limits are 2,000 entries, 5,000 points per route and 30,000 points total. Keep exported files private.

## Settings

- System, light or dark appearance with five colour palettes. Metric or imperial distance display, haptics and screen wake control.
- Speed from 1 to 180 km/h with walking, cycling and driving presets. Update every 0.5, 1, 2 or 5 seconds. Optional timer and loop.
- Reported accuracy, altitude, random offset and optional network test provider alongside GPS.
- Map zoom, animated centring, map style, camera follow and cached-only mode. History holds at most 20 sessions and can be cleared or disabled.

## Data and permissions

Saved data lives in private app storage. No advertising, sign-in or analytics SDKs. Playback uses a foreground location service, a partial wake lock and Android's mock location app setting. No background location permission or boot receiver. The service starts only on request. The OS or device power management can still interrupt it.

[MapLibre Native](https://maplibre.org/) renders vector styles, tiles, fonts and sprites from [OpenFreeMap](https://openfreemap.org/). Map credits include [© OpenMapTiles](https://openmaptiles.org/) and [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Requests disclose visible map areas to the provider. Queries go to [Photon](https://github.com/komoot/photon) using OpenStreetMap data. Near map includes map coordinates rounded to two decimal places. Empty or failed searches may use Android Geocoder. Valid coordinate pairs are parsed locally. Address lookup sends a selected coordinate to Android Geocoder only when requested. After confirmation, driving uses the [OSRM demo](https://project-osrm.org/), and walking and cycling use the [FOSSGIS OSRM servers](https://routing.openstreetmap.de/about.html). These services receive waypoints and may log requests. [Fix the map](https://www.openstreetmap.org/fixthemap). Offline downloads also disclose the selected area to OpenFreeMap. These online services are best effort. Turn off **Online maps and place search** to use only cached tiles, coordinate input and locally calculated routes. The old raster cache cannot supply vector data. If the style is unavailable, the map shows a plain background with your pin and route. Some areas can lack tiles even with a cached style.

This private build uses the Photon demo for occasional searches. For sustained use or wider distribution, deploy a dedicated Photon instance and change the endpoint in Places.kt. Arrange suitable map and routing services before large deployments. See [OpenFreeMap hosting](https://openfreemap.org/) and the [OSRM usage policy](https://github.com/Project-OSRM/osrm-backend/wiki/Api-usage-policy).

## Build and test

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The standard build includes the Google Play services location client under its own terms. To build without the Google dependency, run `./gradlew -PnoPlayServices testDebugUnitTest assembleDebug`. This version uses only Android location providers.

The debug APK is in `app/build/outputs/apk/debug/`. Tests cover route geometry, map data, input validation, backup handling and Compose navigation under Robolectric. Android GPU rendering requires separate device checks. Debug keys vary between machines. For updates install the APK from the [Releases page](../../releases).

To install alongside a build signed by another key, run `./gradlew -PsideBySide assembleDebug`. This creates **Waymark Preview** with separate app storage. This build is debug-signed with debugging disabled. Use Saved to export and import places and routes, then select the preview in Developer options.

## Signed releases on GitHub

Pull requests and branch pushes run the Gradle unit tests and assemble the optimized unsigned APK on JDK 17 / Android SDK 35. Signing uses only this verified job's unsigned artifact. The GitLab pipeline remains in the history; GitHub runs `.github/workflows/android.yml`.

**Owner setup (after the full migration):** protect the default branch against unreviewed changes, including changes to workflows and `ci/`. Set up the `release-signing` GitHub environment and restrict deployment branches to that branch; enable a required reviewer when available. Store the existing combined certificate and private key from GitLab Secure Files (`waymark-release.pem`) as a single-line base64 *environment secret* named `WAYMARK_SIGNING_PEM_B64`. Base64 is transport encoding, not encryption. Never paste this value into chat, workflow output, a Git commit or a workflow artifact. Don't generate a new signer. If using GitHub CLI on a trusted machine with the original private PEM file, the following reads it without printing it or placing it on a command line:

```sh
# Run from the authenticated destination clone, after creating the release-signing environment.
base64 < /path/to/waymark-release.pem | tr -d '\n' | gh secret set WAYMARK_SIGNING_PEM_B64 --env release-signing
```

Once the history and old Releases are fully imported, set the repository Actions variable `WAYMARK_RELEASES_ENABLED=true`. Leave it unset for a verify-only bootstrap. The first publishing run must be on the protected default branch, never a pull request or historical tag. If the GitHub account/plan cannot enforce branch protection for this private repo, signing fails closed; keep publishing from the original protected GitLab pipeline until protection can be configured. Use only one active release publisher once migration is complete.

Future successful pushes to protected main publish signed APKs automatically; **Run workflow** also supports a deliberate rebuild. Change `VERSION` and add its section in `CHANGELOG.md`. The first release is tagged `vX.Y.Z`; additional builds use `vX.Y.Z-bN`. Build numbers are the workflow run number plus 14, continuing beyond the last migrated build 14 (code 10014). Keep the workflow identity stable and maintain this floor carefully if it ever changes. A published build with an equal or higher version code blocks a new release, and old tags and releases are never overwritten. Actions has no tag-push trigger. Running untrusted code on the protected default branch is not safe; review it before merging.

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

## Project

Glass rendering uses [Haze](https://github.com/chrisbanes/haze). [Space Grotesk](https://github.com/google/fonts/tree/main/ofl/spacegrotesk) and [JetBrains Mono](https://github.com/google/fonts/tree/main/ofl/jetbrainsmono) ship with their SIL Open Font Licenses in [assets/licenses](app/src/main/assets/licenses).

Original implementation under the [MIT license](LICENSE). Dependency licenses remain with their authors. See [third-party notices](app/src/main/assets/third_party_notices/README.md) and the accompanying ZIP on Releases; the historical APK bytes are unchanged and the notice inventory is still subject to dependency and distribution review. See [reference analysis](ANALYSIS.md) for scope and differences.
