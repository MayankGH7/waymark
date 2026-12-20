# Waymark changelog

## 1.3.0

- Start typing a place, address, postcode or landmark to see suggestions. Tap a result to move the pin.
- Choose **Near map** to prioritise places around the visible map, or **Worldwide** to search without sending a map centre to Photon.
- Compare addresses, categories and distances from the map centre. Saved places and recent pins appear alongside online suggestions.
- Continue typing during a lookup. Older requests are cancelled and duplicate suggestions are merged.
- Use saved places and decimal coordinates offline. Online place search uses Photon with data from OpenStreetMap and the Android geocoder as a fallback.
- This is the first release signed with Waymark’s permanent release certificate. Future releases use the same signing identity.

### Moving from Preview

Install Waymark alongside Waymark Preview. Use **Saved → Export JSON** in Preview and **Saved → Import JSON** in Waymark. Choose **Waymark** under **Developer options → Select mock location app**. If you have an older debug build named Waymark, export its saved data before removing that build.
