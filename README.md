# Waymark

An Android mock-location app written in Kotlin with Jetpack Compose and Material 3. Plan a test on the map, preview it, then use Android’s test providers to publish location fixes. Works on Android 8.0 (API 26) and later.

## First run

1. Open **Settings → About phone** on the test device. If Developer options is hidden, tap **Build number** seven times. The label can differ by manufacturer.
2. In **Developer options → Select mock location app**, choose **Waymark**. Turn on Android location.
3. Tap the map or search by place name or decimal coordinates. The default pin is at India Gate, New Delhi. It does not represent the device’s location.
4. Tap **Start simulation**. Allow location permission for foreground playback. Allow notifications for quick access to Stop.
5. Stop from the map or the ongoing notification. To revoke mock access, choose **None** in Developer options.

Mock locations affect other apps on the device. Use a test device and stop playback before navigating. Android flags simulated fixes as mock. Apps that filter mock fixes or use another provider may ignore them.

## Plan a session

| Mode | How to use it |
| --- | --- |
| Point | Select a coordinate. The service holds it until Stop or the timer expires. |
| Route | Select a position and press **Add point** for each waypoint. Undo, reverse or clear the draft. Use the fork icon and confirm to follow driving roads for 2–25 stops. |
| Circle | Choose the centre and adjust the radius from 25 m to 5 km. Enable Loop to repeat. |

**Preview** plays the route in the app in up to 20 seconds without starting a test provider. **Start route** uses the selected speed. A loop returns to the first point when the route ends. Add the starting point again at the end for a continuous closed path. Pause holds the current position. The stop timer includes paused time.

Use the bookmark icon to save a selection. Under **Saved**, tap a place or route to load it. Export and import use Waymark JSON. Import merges distinct entries after validation. The file contains coordinates in plain text and excludes recent history. The limits are 2,000 entries, 5,000 points per route and 30,000 points total. Keep exported files private.

## Settings

- System, light or dark theme with Lagoon, Iris or Ember accents. Metric or imperial distance display, haptics and screen wake control.
- Speed from 1 to 180 km/h with walking, cycling and driving presets. Update every 0.5, 1, 2 or 5 seconds. Optional timer and loop.
- Reported accuracy, altitude, random offset and optional network test provider alongside GPS.
- Map zoom, animated centring, dark tiles, camera follow and cached-only mode. History holds at most 20 sessions and can be cleared or disabled.

## Data and permissions

Saved data lives in private app storage. No advertising, sign-in or analytics SDKs. Playback uses a foreground location service, a partial wake lock and Android's mock location app setting. No background location permission or boot receiver. The service starts only on request. The OS or device power management can still interrupt it.

Map tiles are requested from [OpenStreetMap](https://www.openstreetmap.org/copyright) through osmdroid. Visible map areas are disclosed to the tile provider. Place names use Android Geocoder. After confirmation, road routing sends the waypoints to [OSRM](https://project-osrm.org/) using its public demo server. These online services are best effort. Turn off **Online maps and place search** to use only cached tiles, coordinate input and locally calculated routes. Cache coverage is not guaranteed.

Before a large deployment, arrange a suitable tile host and routing service. See the [OSM tile policy](https://operations.osmfoundation.org/policies/tiles/) and [OSRM usage policy](https://github.com/Project-OSRM/osrm-backend/wiki/Api-usage-policy).

## Build and test

Use JDK 17, Android SDK Platform 35 and Build Tools 35.0.0. Set ANDROID_HOME or configure the SDK in Android Studio.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is in `app/build/outputs/apk/debug/`. Tests cover route geometry, input validation, backup handling and Compose navigation under Robolectric. GitLab CI retains debug APKs and test reports for 14 days. Debug keys vary between machines. For stable upgrades use a dedicated release key kept outside the repository.

### Device checks

- Check a fixed position in a second location test app. Confirm Stop restores normal updates.
- Try a short route, pause and resume from the notification, then lock and unlock the phone.
- Check an auto-stop timer and the end of a non-looping route. Verify the notification goes away.
- Repeat with a revoked mock selection and a denied permission. Confirm playback cannot start.
- In cached-only mode, open saved items and preview a route without connectivity.

## Project

Original implementation under the [MIT license](LICENSE). Dependency licenses remain with their authors. See [reference analysis](ANALYSIS.md) for scope and differences.
