# Verification

## Unreleased — `GameViewOptions.msaaSamples`

Checked on 21 October 2026, macOS / JDK 17, in Pin Party:

- The library compiled for desktop and Android only; Wasm and iOS were not compiled this time.
- Fire TV Stick (AFTSSS, PowerVR GE8300), a 1280x720 buffer for a 1080p TV, presented frames read
  from SurfaceFlinger with a 30 fps cap. The log reported the sample count asked for each time
  (`2x MSAA`, `4x MSAA`). At 4x the alley ran at 12.6 fps, and 20 with fewer lanes and matte
  materials; at 2x that lighter alley held 30.0; with no MSAA both alleys held 30.0. Not every scene
  pays this much for 4x: a 1600x900 race held 30 fps at 4x on the same stick.

## Unreleased — phone pads over HTTPS, TouchSteer, tilt smoothing (RIFT RUSH Phase 14)

Checked on 14 October 2026, macOS / JDK 17, in RIFT RUSH:

- 77 desktop library tests passed, among them a real TLS socket (a client that accepts the
  self-signed certificate: the page, a phone over `wss:`, the plain twin on the next port), the
  certificate's checks (self-signed signature verifies, serverAuth, not a CA, under 825 days) and its
  keeping (the same certificate for the same address, a new one for a new address or near expiry),
  and the tilt low-pass. The library compiled for desktop, Android and Wasm; `phonepad` for Wasm.
  iOS was not compiled this time.
- Fire TV Stick (AFTSSS, PowerVR GE8300): the log said `4x MSAA` (the library build granted the
  config). The server came up at `https://<stick>:47800/`; `openssl s_client` saw TLS 1.2
  ECDHE-ECDSA-AES128-GCM-SHA256 and a certificate with the stick's IP, serverAuth, valid to 2028. A
  desktop Chromium on the plain twin (`:47801`) loaded the Compose page, joined, started a race and
  steered the car with `TouchSteer` (round trip 7-12 ms). The embedded browser refused the
  self-signed page, so the HTTPS page itself, tilt and the Safari fallback are untested in a real
  phone browser.

## Unreleased — Android 4x MSAA

Checked on 9 October 2026, macOS / JDK 17:

- 56 desktop tests (library and sample) passed; the library compiled for desktop, Android, Wasm and
  iOS simulator.
- Fire TV Stick (AFTSSS, Fire OS 7.7 / Android 9, MediaTek MT8695 with PowerVR GE8300), in a
  Joyframe game drawing a 1600x900 buffer for a 1080p TV. The device granted the 4x config. Presented
  frames read from SurfaceFlinger held 30.0 fps at a 30 fps cap, early and 75 s into a round, the same
  as without MSAA, and screenshots showed smooth edges where they had been stair-stepped. That run used
  an app-side GLSurfaceView with this same config chooser around Joyframe's renderer; the library
  build with the change compiled but has not itself been run on the device.

## Unreleased — frame limiter, render diagnostics, sky settings

Phone controllers, 9 October 2026 (macOS 26.6 host, Kotlin 2.3.20):

- 74 desktop tests passed, including `QrCodeTest` (Reed–Solomon codewords match the ISO/IEC 18004
  Annex I example; format bits read back; version 3 for a LAN URL, 10 at 200 bytes) and
  `PhonePadsTest` (through a real socket: the page, the RFC 6455 handshake with its example key,
  input in, a tap released before the poll seen once, info / vibration / pong out, a reconnect keeping
  the pad id and its info).
- QR codes of versions 1, 3, 8 and 10, and the codes in 1280×720 game screenshots, decoded correctly
  with macOS Core Image's QR detector.
- Desktop, Android Debug, Kotlin/Wasm and iOS simulator ARM64 compilation passed.
- On a Fire TV Stick 4K (2nd gen, Fire OS 8) inside RIFT RUSH: the server started on the LAN address;
  a desktop Chrome (152) acted as the phone over Wi-Fi: the Compose controller (`phonepad`, 3.7 MB
  gzipped, the largest file served in 0.49 s) loaded, joined, picked the menus, raced; round trips
  7–34 ms. No physical phone (Android or iPhone) has been tried yet; vibration and tilt are untested.

Local checks on 8 October 2026, macOS 26.6 (Apple Silicon) / JDK 21 host with a Gradle-provisioned
JDK 17 toolchain / Kotlin 2.3.20:

- **58 desktop-executed tests passed** (including 7 new: `FrameRateLimiter` cadence at 60/50/120 Hz,
  vsync jitter, stall recovery, invalid rates, sky defaults), none skipped or failing.
- Desktop, Android Debug, Kotlin/Wasm and iOS simulator ARM64 compilation passed.
- GL render path exercised through a consumer game (RIFT RUSH Phase 1) on macOS: `OffscreenRenderer`
  stills with 1, 2 and 4 panes and a night sky (`skySun = 0`, `skyClouds = 0`); `RenderDiagnostics`
  reported draw calls, triangles and frustum-culled instances consistent with the scene.
- The edited Metal sky shader was compiled only as a Kotlin string; it was not run on an iOS device
  or simulator. Metal does not report `RenderDiagnostics` yet.
- The Android L2/R2 change compiled; it was not tried with a physical pad.
- Vertex colours (8 October 2026): 64 desktop tests passed (including 3 new in `VertexColorTest`:
  optional colours, colour-count validation, emissive modes off by default). The GL path was exercised through RIFT RUSH Phase 3: a whole city drawn from four
  vertex-coloured materials, with per-vertex emissive neon and an emissive glyph atlas, in offscreen
  stills and live 1- and 4-pane runs. The Metal shader change compiled as a Kotlin string only (no
  Metal toolchain on the host); it was not run on an iOS device or simulator.

## Alpha04 — smooth-by-default views and tilt

- **Maven Central:** released through the GitHub release workflow (signed on a macOS runner;
  12 of 12 components validated) and published on 28 September 2026. About 20 minutes later a
  separate project whose only repositories were Maven Central and Google resolved
  `io.github.rehaancubess:joyframe:0.1.0-alpha04` (desktop variant) with `--refresh-dependencies`
  and passed its 3 tests.
Local checks on 28 September 2026, macOS / JDK 17 / Kotlin 2.3.20:

- 51 library desktop tests passed (new: render sizing against the game's measured iPhone case,
  frame pacing windows and late-frame counting, tilt math, neutral/flip/wrap handling, tilt into
  drive). The library compiled for desktop, Android, Wasm and iOS simulator; the sample built for
  desktop, browser and as an Android APK.
- iOS simulator: Lake Lab ran with the capped Metal drawable in Lake and Split screen, and the new
  diagnostics read 60.0 fps, 0.0% late, worst 16.6 ms in split screen (simulator, not a device
  benchmark). The simulator stand-in pad filter was added after that run and not re-checked on screen.
- The Android render loop, 60 Hz hold and sustained-mode code are ported from the source game,
  where they were measured on a Snapdragon 730G phone. **This library build has not run on an
  Android device yet**, and tilt has not run on any device. See `device-testing.md`.

## Alpha03 — camera, split screen, controllers, weather and sound

Local checks on 28 September 2026, macOS / JDK 17 / Kotlin 2.3.20:

- 45 library desktop tests and 5 sample tests passed. New coverage: chase camera
  framing, damping, cuts and shake; fixed-step counting and caps; buoyancy against the
  swell; whirlpool pull, swirl direction and swallow; lake holes and funnel geometry
  (including the dish staying above the lake across the hole edge); split layouts
  without overlap; weather placement and near-lens fade; model bounds and turntable
  framing; controller seats across disconnects; two-player key bindings and trigger
  throttle; spatial pan and fade; audio pan, loop volume and coalesced state syncs.
- Built: Android sample APK, browser distribution, iOS simulator framework **linked**,
  iOS device sample compiled. Library compiled for desktop, Android, Wasm and iOS.
- Staged 0.1.0-alpha03 Maven artifacts; the independent `consumer-check` (2 tests,
  including the new APIs) passed, and the sample compiled for desktop and browser
  against the staged artifact.
- Offscreen macOS renders (`:sample:captureDemo`) were inspected: overview, chase,
  split screen, snow, rain, sand, a whirlpool close-up and the hangar. Two defects
  found this way were fixed: the lake's hole edge showed through the whirlpool dish,
  and weather particles filled the view near the lens.
- Browser (built-in Chromium): the page loads; overview renders; the C key switches
  to the chase camera; Split screen shows two panes; Hangar shows the boat on its turntable.
  Held-key driving could not be exercised by the test tool (it sends instant taps);
  boat handling is covered by unit tests and the rendered animation instead.

- iOS simulator (iPhone 17 Pro, iOS 26), through `tools/ios-simulator/run.sh`: Lake Lab
  launched and rendered with Metal; touch-stick sailing, the chase camera, **split screen
  (the new single-pass Metal path) at runtime**, and the Hangar all worked, and a local
  GLB loaded from bundled Compose resources. This found that the UI ignored safe areas
  (header under the Dynamic Island); fixed with `WindowInsets.safeDrawing`, which
  Android's enforced edge-to-edge needs too.
- `:sample:windowsJar` was checked to contain the Windows x64 Skia, LWJGL and GLFW
  natives, and the same jar ran on macOS (window opened, audio ready, no errors).
  It has **not** been run on Windows.

Not verified: any physical phone, tablet or controller; Windows or Linux at all; two
real controllers at once; audible output, including pan and music; Android split screen
at runtime; performance with weather on mobile GPUs. See `device-testing.md`.

## Alpha02 — Lake Lab and owned APIs

Local checks on 22 September 2026, macOS / JDK 17 / Kotlin 2.3.20:

- 32 library desktop tests and 2 sample desktop tests passed. New coverage includes
  input normalization/edges, quick keyboard taps, pause/resume, model fitting,
  mesh builders, WAV validation and audio failure/close-during-preload cleanup.
- Desktop sample packaged; Android sample debug APK built; Wasm browser distribution built;
  iOS device sample compiled and iOS ARM64 simulator framework **linked**, not just compiled.
- Maven artifacts for all library targets staged locally. The standalone `consumer-check`
  passed its integration test without a project dependency (35 total tests across the
  three builds). The final desktop/browser/Android/iOS showcase builds also passed
  with `-Pjoyframe.usePublished=true`, consuming the locally staged Maven artifact.
- Native macOS preview rendered the lake, border trees and actual locally injected textured boat.
  Audio reported Ready. Its automated window session remained backgrounded; the complete
  gameplay interaction smoke test below was performed in the browser instead.
- Browser preview visually rendered the same imported boat/water. Drag steering changed
  boat coordinates; pause froze them despite further drag; reset returned to 0,0;
  resume and horn were exercised. Audio changed from AwaitingGesture to Ready.
  Keyboard P paused the game after pointer focus. Narrow layout was visibly checked.
  Audibility itself was not verified.
- Found and fixed a real browser integration error: ComposeViewport must own a dedicated
  div, not body, so its shadow root does not hide the WebGL canvas.
- Public-source audit passed. Preview GLB is opt-in and staged only under ignored build
  outputs. A build without the property was checked to remove it from the browser distribution.

Not yet verified: physical Android/iOS devices, Windows/Linux runtime, physical gamepads,
audible output, memory stability under repeated native scene recreation, browser context-loss
recovery, or an independently signed iOS sample app. No public release/upload was performed.
The original game's existing device coverage is not proof of this new host's coverage.

Known warnings remain: expect/actual beta declarations and duplicate native
Compose/AndroidX metadata names. They did not prevent the simulator framework link.

## Alpha01 — initial extraction

Local checks on 22 September 2026, macOS / JDK 17 / Kotlin 2.3.20:

- **18 desktop-executed tests passed**, no skipped or failing tests: frame timing,
  input mapping, PCM encoding, scene validation, water derivatives, depth ranges,
  GLB geometry/material/texture decoding and malformed data, queued-audio
  non-blocking calls, stop invalidation and foreground/loop state.
- Desktop sample Kotlin compilation passed.
- Android Debug, Kotlin/Wasm, iOS simulator ARM64 and iOS device ARM64 compilation
  passed. All target publications, including iOS x64, generated locally.
- Maven POMs, source artifacts and platform artifacts generated under ignored
  `build/staging`. No Central upload or signing was performed by these checks.
- The packaged macOS playground was visually tested: scene and Compose controls
  are both visible, rotation updates the geometry, and pause/resume updates the
  UI and rendering. The sound button was exercised without an observed crash.
  Runtime startup reached the macOS OpenAL mixer. Audibility and physical
  controller behaviour have not been verified for this extraction.

The unit tests do not render through a GPU; the separate macOS smoke test does.
Neither proves visual correctness or performance on a phone or browser. New view hosts still
need physical-device background/resume, disposal, resize and overlay testing.

Known build warnings: Kotlin expect/actual classes remain beta; native metadata
resolution reports duplicate Compose/AndroidX unique names. They did not fail
compilation, but full native app linking is a separate check not covered above.

Local macOS packaging used the installed Homebrew JDK with
`-Pcompose.desktop.packaging.checkJdkVendor=false`. LWJGL/JNA require the
`jdk.unsupported` module in the packaged runtime; the sample declares it.

Before a stable release, run the independent sample on Android, iOS, macOS,
Windows/Linux and browsers with real controllers, and record exact versions and
outcomes here. Do not substitute the original private app's results.

## Fire TV performance pass (RIFT RUSH Phase 11, 2026-10-09)

Hardware: Amazon Fire TV Stick 4K (2nd gen) AFTMA08C15, Fire OS 8 (Android 11, API 30), MediaTek
MT8696 (4× Cortex-A55 1.7 GHz), PowerVR Rogue GE9215 (GLES 3.2, no timer queries), 1.7 GB RAM,
1920×1080 UI on a 4K panel. Release build of RIFT RUSH sideloaded over adb; numbers from the game's
RIFTDIAG log (5 s windows), `top -H`, `dumpsys gfxinfo` and `dumpsys meminfo`.

Verified on that device:
- The lean scene program links and draws every RIFT RUSH material (lite draw count = draw count);
  GPU wait after submit 35 → 27 ms for one full-screen pane at render scale 0.75; screenshots show no
  mediump artifacts (fog, specular, glow).
- The software loop mixer plays 18 voices continuously; thread CPU as in the changelog. Audibility was
  not judged by ear in this session.
- Lazy shadow map: graphics memory 98 → 81 MB in a scene without a shadow-casting light.

Verified on desktop (macOS, GL 3.3 core): lean vs full program renders are identical (mean pixel
difference 0.00 over 31 frames); `LoopMixerTest` covers resampling, pan, gain ramps and stop.

