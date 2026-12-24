# Waymark changelog

## 2.3.2

- Search and address lookups now request English names. Tapping a map label prefers its English or Latin-script name over a Japanese-only label.
- Search history uses English names from bilingual labels and matching local pins when available. To update older Japanese entries, open **Search → Find names** while online and confirm the lookup. Waymark checks the location before accepting a replacement and keeps the original if it cannot find a close match.
- Saved labels, routes and coordinates remain unchanged. Some places have no English name in the map data.

## 2.3.1

- Tap the speed summary in Route or Circle to open Settings directly at Playback. Speed, movement presets, looping and update interval are grouped there. Tapping the live route speed opens the same controls. Changes during playback apply to the next session.
- Tap the accuracy summary in Point mode to go straight to Location signal.
- Both Waymark and Apple interfaces support the shortcuts. After the jump you can scroll freely. Opening Settings from the navigation bar still starts at the top.

## 2.3.0

- **Waymark** remains the default interface. New installations start with the **Apple style** map, **Nebula** accent, **60%** panel opacity and **16 dp** glass blur. Updates keep explicitly saved preferences.
- Switch to **Settings → Interface → Apple** for an iPhone-inspired layout with original symbols, a floating tab bar, grouped settings, sliding selectors and a separate blue accent. Switch back at any time without losing your map choice or Waymark accent.
- On taller phones Search moves into the Apple map tray. Drag the Map layers heading down to close it. In Saved, swipe left to reveal Delete. Removing a saved item still requires confirmation.
- Both interfaces use the same OpenStreetMap data. The controls use a stronger tint where live blur is unavailable to keep street names from interfering with the text.

## 2.2.1

- Google style and Apple style now follow the app theme by default, including Android day and night changes when Appearance is set to System. Google style uses cool blue roads at night. Apple style keeps warm amber main roads.
- Choose **Settings → Map → Map theme → Light** to keep a bright map with a dark app, or choose **Dark** for a night map with a light app. **Follow app** restores automatic switching. This also controls Auto. Fixed styles such as Paper and Midnight stay as selected.
- Map previews, place labels, buildings and marker colours adjust with the map. Your selected style is preserved and the city styles reuse existing offline tiles.

## 2.2.0

- Open **Map layers** to try **Google style** or **Apple style**. These Waymark designs draw on Google Maps and Apple Maps for visual inspiration. Both use OpenStreetMap data through OpenFreeMap and require no personal API keys.
- Look for colour-coded icons for food, cafés, shops, health, transport, parks, cultural attractions and more. Zoom in for business names and building numbers where mapped. Tap a place label in Point mode to inspect it and select its mapped position.
- **Saved and recent** now uses the selected place name as the heading and shows coordinates once, underneath. Choosing a search result adds it to recent pins even if you never start a simulation.
- Older coordinate-only pins use matching saved names where available. For remaining dropped pins, tap **Find names** in Search to request nearby names from Photon. The app asks before sending coordinates. These suggestions can differ from the original place.
- **Settings → Privacy & storage → Clear history** clears both search selections and recent sessions. Saved places and routes are kept.

Install directly over the previous signed Waymark release. Existing style choices and map downloads are preserved.

## 2.1.0

- Open **Map layers** to choose Obsidian, Midnight, Paper or Mono alongside the original three styles. Auto pairs Obsidian with dark mode and Paper with light mode. Toggle buildings, roads, transit and place icons.
- Map style thumbnails stay within their frames so streets and waterways cannot cross the style names.
- Tap **3D** for a tilted view with raised buildings at street level. Rotate or tilt with two fingers and tap the compass to reset.
- Pick **Free**, **Follow** or **Cinematic** during playback. The pin moves along the route between updates, and the completed section fades to grey. Enable speed-based zoom or use Lightweight map in Settings.
- Drag waypoints to edit a route. Choose **Draw** to replace a draft with a single stroke, then tap **Done** to pan again. Undo restores the previous draft. Drag the edge of a circle to resize it.
- Choose driving, walking or cycling under **Follow roads**. For two stops, select an alternative if the routing service returns one. Waymark asks before sharing coordinates.
- Long-press to inspect a point, measure distance from the pin or request its address. Tap place icons on Paper and Streets in Point mode.
- In **Map layers → Offline areas**, download a 3 × 3 km square around the selected pin. Leave the dialog open while downloading. Choose the same style when offline.

### Updating

Install over the previous signed release. No personal API key is needed. Online tiles, search, address lookup and road routing depend on external services. The app keeps existing saved places and routes.

## 2.0.0

- The map now fills the screen. Drag the panel handle down for more room, then swipe up on Controls or tap the expand button to bring it back. In landscape, the controls sit beside the map.
- Choose Obsidian, Glacier, Nebula, Solar or Aurora in Settings. Pick a light, dark or system appearance and optionally use pure black backgrounds in dark mode.
- Adjust glass opacity, blur intensity on supported Android 12+ devices, animation speed, haptics and the marker pulse. Set blur to zero for a lighter rendering load.
- New playback controls keep progress, coordinates and speed together. Stop is still available with the panel collapsed.
- Stopping a route or circle preview now discards any pending position update, including when the panel is collapsed.
- Saved, search and settings share a new visual style with custom controls, Space Grotesk headings and JetBrains Mono readouts.

### Updating

Install this APK directly over the signed 1.3.0 release. The app keeps your saved places, routes, mock position and existing settings. Preview remains a separate installation. To move its saved entries, use Export JSON in Preview and Import JSON in Waymark.

## 1.3.0

- Start typing a place, address, postcode or landmark to see suggestions. Tap a result to move the pin.
- Choose **Near map** to prioritise places around the visible map, or **Worldwide** to search without sending a map centre to Photon.
- Compare addresses, categories and distances from the map centre. Saved places and recent pins appear alongside online suggestions.
- Continue typing during a lookup. Older requests are cancelled and duplicate suggestions are merged.
- Use saved places and decimal coordinates offline. Online place search uses Photon with data from OpenStreetMap and the Android geocoder as a fallback.
- This is the first release signed with Waymark’s permanent release certificate. Future releases use the same signing identity.

### Moving from Preview

Install Waymark alongside Waymark Preview. Use **Saved → Export JSON** in Preview and **Saved → Import JSON** in Waymark. Choose **Waymark** under **Developer options → Select mock location app**. If you have an older debug build named Waymark, export its saved data before removing that build.
