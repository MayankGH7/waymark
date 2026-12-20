# Waymark

An Android mock-location app written in Kotlin with Jetpack Compose and Material 3. Plan a test on the map, preview it, then use Android’s test providers to publish location fixes. Works on Android 8.0 (API 26) and later.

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

## Live search in 1.3

Tap the search bar and type two or more characters for online suggestions. Select a row to move the pin. Saved places and recent pins work offline, as do decimal coordinate pairs. Distances are measured from the map centre. **Near map** uses an approximate map centre to prioritise nearby places. **Worldwide** omits that hint. A short delay, automatic cancellation and a per-dialog cache reduce network requests.

## Location updates in 1.2

- **My location** shows a separate blue dot before playback. Grant location access while using the app. Tap the accuracy label to centre the dot again or close it to return to the mock pin. This view rejects stale and mock readings. It stops listening when you leave the map, background Waymark or start playback.
- Waymark keeps the most recently published mock coordinate in local preferences, even with session history disabled. Restarting restores the pin without starting playback. During the first upgrade from 1.1, the first point of the most recent session is used if available. A preview or device lookup cannot replace this stored position.
- **Settings → Location signal → Google fused location** is enabled by default in standard builds. Waymark sends the same timed sample to Android GPS, the optional network provider and Google Play services. **Google location live** confirms that Play services accepted a sample. Each receiving app controls its own refresh rate and filtering.
- The [Google location API](https://developers.google.com/android/reference/com/google/android/gms/location/FusedLocationProviderClient) uses device-wide mock mode for fused clients during playback. Stop requests a return to normal operation. Android providers continue if Google Play services is unavailable or rejects a sample. Check the playback status if another app stops moving.

## Vector maps

Use the layers icon beside the search field to switch between **Streets**, **Minimal** and **Night**. **Auto** follows the app theme. Tap the expand icon to hide the planning panel. Back restores the controls.

- Pinch or double-tap to zoom. Tap a location to select it. Use the centre button to return to the pin.
- Tap **Fit route** to frame the whole route. Long tracks show just the end markers while retaining the full line.
- Drag during playback to explore independently. Tap **Resume follow** to follow the pin again. The camera stays still while the pin moves near the centre.

## Plan a session

| Mode | How to use it |
| --- | --- |
| Point | Select a coordinate. The service holds it until Stop or the timer expires. |
| Route | Select a position and press **Add point** for each waypoint. Undo, reverse or clear the draft. Use the fork icon and confirm to follow driving roads for 2–25 stops. |
| Circle | Choose the centre and adjust the radius from 25 m to 5 km. Enable Loop to repeat. |

**Preview** plays the route in the app in up to 20 seconds without starting a test provider. **Start route** uses the selected speed. A loop returns to the first point when the route ends. Add the starting point again at the end for a continuous closed path. Pause holds the current position. The stop timer includes paused time.

Use the bookmark icon to save a selection. Under **Saved**, tap a place or route to load it. Export and import use Waymark JSON. Import merges distinct entries after validation. The file contains coordinates in plain text and excludes recent history. The limits are 2,000 entries, 5,000 points per route and 30,000 points total. Keep exported files private.

## Settings

- System, light or dark appearance with five colour palettes. Metric or imperial distance display, haptics and screen wake control.
- Speed from 1 to 180 km/h with walking, cycling and driving presets. Update every 0.5, 1, 2 or 5 seconds. Optional timer and loop.
- Reported accuracy, altitude, random offset and optional network test provider alongside GPS.
- Map zoom, animated centring, map style, camera follow and cached-only mode. History holds at most 20 sessions and can be cleared or disabled.

## Data and permissions

Saved data lives in private app storage. No advertising, sign-in or analytics SDKs. Playback uses a foreground location service, a partial wake lock and Android's mock location app setting. No background location permission or boot receiver. The service starts only on request. The OS or device power management can still interrupt it.

[MapLibre Native](https://maplibre.org/) renders vector styles, tiles, fonts and sprites from [OpenFreeMap](https://openfreemap.org/). Map credits include [© OpenMapTiles](https://openmaptiles.org/) and [© OpenStreetMap contributors](https://www.openstreetmap.org/copyright). Requests disclose visible map areas to the provider. Queries go to [Photon](https://github.com/komoot/photon) using OpenStreetMap data. Near map includes map coordinates rounded to two decimal places. Empty or failed searches may use Android Geocoder. Valid coordinate pairs are parsed locally. After confirmation, road routing sends the waypoints to [OSRM](https://project-osrm.org/) using its public demo server. These online services are best effort. Turn off **Online maps and place search** to use only cached tiles, coordinate input and locally calculated routes. The old raster cache cannot supply vector data. If the style is unavailable, the map shows a plain background with your pin and route. Some areas can lack tiles even with a cached style.

This private build uses the Photon demo for occasional searches. For sustained use or wider distribution, deploy a dedicated Photon instance and change the endpoint in Places.kt. Arrange suitable map and routing services before large deployments. See [OpenFreeMap hosting](https://openfreemap.org/) and the [OSRM usage policy](https://github.com/Project-OSRM/osrm-backend/wiki/Api-usage-policy).

## Build and test

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The standard build includes the Google Play services location client under its own terms. To build without the Google dependency, run `./gradlew -PnoPlayServices testDebugUnitTest assembleDebug`. This version uses only Android location providers.

The debug APK is in `app/build/outputs/apk/debug/`. Tests cover route geometry, map data, input validation, backup handling and Compose navigation under Robolectric. Android GPU rendering requires separate device checks. Debug keys vary between machines. For updates install the APK from the [Releases page](https://gitlab.com/MayankGL7/waymark/-/releases).

To install alongside a build signed by another key, run `./gradlew -PsideBySide assembleDebug`. This creates **Waymark Preview** with separate app storage. This build is debug-signed with debugging disabled. Use Saved to export and import places and routes, then select the preview in Developer options.

## Signed releases

Every successful pipeline on protected main runs tests, builds the optimised release, retrieves the signing identity from GitLab **Settings → CI/CD → Secure Files** and signs with Android Build Tools. The runner verifies the certificate, package, version, signature and alignment. An APK downloaded from the Generic Package Registry must match the local SHA-256 before the job publishes the release. Its asset stays in the registry after the temporary job artifact expires.

Use `VERSION` and the matching section in [CHANGELOG.md](CHANGELOG.md) for release notes. The first pipeline uses the tag `vX.Y.Z`. Subsequent pipelines for that version use `vX.Y.Z-bN`, include intervening commits and increment the Android version code using the project pipeline number. Tags do not retrigger publishing. Branch and merge request checks omit signing and publishing.

The original signing identity is in `waymark-release.pem` in Secure Files. Its public certificate fingerprint is pinned in `ci/release.py`. Keep an encrypted backup outside GitLab. Restrict project access to trusted developers because Secure Files can be read by project developers. Never add a private key to Git or publish it as a job artifact. A missing or changed key stops the release.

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

Original implementation under the [MIT license](LICENSE). Dependency licenses remain with their authors. See [reference analysis](ANALYSIS.md) for scope and differences.
