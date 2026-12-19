# Reference analysis

The reference was GPS Emulator 3.44 (344), package `com.rosteam.gpsemulator`. Static inspection used Android build tools, REA 7.2.0 and JADX headless MCP 0.8.0. The reference was never installed or run. Resource labels suggest features but do not prove that every flow works.

| Observed evidence | Waymark implementation |
| --- | --- |
| Manifest declares location, mock selection, foreground service and notifications | A user-started, non-exported foreground service publishes Android test fixes with a Stop action. |
| Service entry point distinguishes start, pause, resume, notification refresh and stop, with speed and loop state | Local track interpolation uses elapsed time, cumulative great-circle distance and bearing. Pause keeps publishing a stationary fix. |
| Resource strings describe favourites, history, bookmarks, manual, circle and road routes | Save points and paths locally and export Waymark JSON. Road calculation is optional. The original proprietary backup format is unsupported. |
| Resource strings mention accuracy, altitude, random position, speed, map animation and units | Adjustable simulation and display options plus in-app route previews. |
| Map styling includes satellite and terrain choices in the reference | MapLibre vector maps with Streets, Minimal and Night styles, automatic theme matching and cached-only mode. Satellite imagery and terrain are outside this version. |
| Boot receiver, overlay and battery exemption permissions, billing and advertising components | Omitted. The user starts each session. No paid tiers or ad integrations. |

The repository contains independently written source, a custom icon, public dependencies and build tooling. No reference APK, extracted assets, private endpoints, credentials or decompiled source are distributed.
