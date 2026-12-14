# Xpan-Mode

*English version · [Tiếng Việt](README.md)*

An Android camera app built for the XPan 65:24 panoramic frame. Its interface and capture effects imitate the X-Pan mode on OPPO × Hasselblad phones.

## Features

- **Two interfaces**, switched with the ⇄ button in the top-left corner:
  - **Hasselblad:** dark grey background, HASSELBLAD wordmark, zoom scale 0.6 · 1 · 2 · 3×, white shutter button, filter badge.
  - **Minimal:** black background, faded viewfinder border, orange shutter button, focal-length buttons 14 · 23 · 65 · 135 mm.
- **Capture effect:** inverted negative → flat grey → fade into the photo.
- **Review screen:** white frame + HASSELBLAD wordmark + specs (device name, FL, aperture, shutter speed, ISO). Tap the thumbnail to open it; there is a button to save the framed image.
- **Full lens detection:** merges the cameras in `cameraIdList` + hidden physical cameras inside logical cameras + a probe of IDs 0–99. See the detailed list under ⚙ Settings (real focal length, 35mm equivalent, aperture, sensor, MP, OIS, RAW...).
- **Image quality:** captures JPEG at each lens's maximum resolution, `JPEG_QUALITY=100`, noise reduction / sharpening / aberration correction in `HIGH_QUALITY` mode. The 65:24 frame and digital zoom are cropped from the original image (no interpolated upscaling) and saved as quality-100 JPEG with EXIF. Optionally also save DNG (RAW) and the full-frame original.
- **HQ 5-frame merge:** sub-pixel Lucas-Kanade alignment, frames decoded and aligned in parallel, luminance accumulated on a 2× grid and colour on a 1× grid. This mode is shown as **LUNA Engine**; the per-stage timing notification is disabled (`SHOW_TIMING = false` in `PhotoProcessor.kt`).
- **Low light (LUNA Night):** enable via **XPAN >** menu → **Low light**. When on, a 🌙 badge with the exposure time appears next to the XPAN button; tap it to cycle 3 → 5 → 8 → 10 seconds. Press the shutter: the viewfinder freezes and gradually brightens while a countdown ring runs; press the shutter again to stop early. How it works:
  - Shoots continuously for N seconds. Phone steady (gyroscope) → frames ≤ 0.3 s, low ISO; handheld → frames ≤ 1/30 s, plus a 0.3 s wait for the shake from the button press to settle. If the camera allows manual control, it uses the preview AE's (time × ISO) product multiplied by the required extra brightness; otherwise AE lock + low FPS range + exposure compensation.
  - Frames blurred by shake are down-weighted or dropped (compared with the sharpest frame). Each frame is aligned (LUNA Engine: coarse + sub-pixel Lucas-Kanade, on the gain-applied image) and accumulated in linear space as soon as it is captured, with noise-level-based anti-ghosting weights (passing cars leave no ghost trails).
  - Low-light tone mapping: lifts shadows on a base layer (lower envelope + log bilateral), clamps per-pixel gain and fades it back to 1 in bright areas (lights don't blow out, no halos), adaptive black point. Then 2-pass chroma denoise, stronger luma denoise (LUNA `denoiseLuma(strength=1.35)`) and gated sharpening.
  - Not combined with HQ / light trails / RAW (turning one on turns the other off). Code: `LunaNight.kt`, `CameraController.captureNight`, `PhotoProcessor.processNight`, `NightFxView` / `NightBadgeView` in `Views.kt`.
- **Filters:** Original, Natural, Portrait, Landscape, XPan Chrome, Golden Hour, Mono (natural colour style, soft contrast, moderate saturation).
- Tap to focus/meter, swipe vertically on the left side for exposure compensation, pinch to zoom.
- Photos are saved to `Pictures/Xpan-Mode`.

## Build

**Option 1 – GitHub Actions (nothing to install):** push the whole folder to GitHub, open the *Actions* tab → *Build APK* workflow → download the `Xpan-Mode-debug-apk` artifact.

**Option 2 – Android Studio:** open the folder, wait for Gradle sync, press Run.

Every build is signed with `app/xpan-release.keystore` (fixed), so builds can be installed over each other.

Requirements: Android 10+ (API 29), JDK 17.

## Notes

- The name "Hasselblad" and the interface style belong to the trademark owner. This project uses text only, not the original logo; use it for personal/educational purposes.
- Filter previews are approximated with `ColorMatrix`; exported photos use per-channel curves, so they may differ slightly.
- Some phones block third-party apps from opening physical cameras; the app falls back to the logical camera automatically.

## Editing & custom filters

The "sliders" button next to the settings button opens the **Edit** panel (compact, live preview):

- **Camera:** EV, shutter speed (S), ISO, white balance (WB), AF/MF focus. Speed/ISO/MF only appear when the camera lets third-party apps use manual control.
- **Colour:** contrast, cool ↔ warm, cyan ↔ magenta-red, saturation, sharpness (sharpness applies only at capture, not in the viewfinder preview).
- **Save as filter:** saves all edits (colour + camera parameters) as a named filter that appears in the filter tray. Long-press a custom filter to rename, overwrite or delete it.

## HQ vs. HQ RAW

The **XPAN >** menu has two separate buttons: **High quality** (merges the phone's JPEG frames) and **HQ RAW** (merges RAW frames; the app develops the image itself: black-level subtraction, white balance, vignetting correction, Hamilton-Adams demosaicing, tone matching to the phone's JPEG). Both use the same LUNA merger, so the comparison is fair. The HQ RAW button is always shown; lenses that don't give RAW to third-party apps say so and can't be enabled. Saved file names carry a suffix to tell them apart: `_HQ` (merged from JPEG), `_HQRAW` (merged from RAW); no suffix = a normal photo, or HQ RAW that had to fall back to JPEG (with a notice). The "Light hunter" button has been removed.

## UP (Ultra Pixel)

The **XPAN >** menu has an **UP** button for comparison with High quality / HQ RAW. UP merges **9** JPEG frames (regular HQ uses 5; `UP_FRAMES` in `CameraController.kt`), sharpens more strongly on the 2× grid (`UP_SHARP1` / `UP_SHARP2` in `PhotoProcessor.kt`), then upscales to **3×** (≈ 12288×4536, 55.8 MP) with Lanczos-3 (`UP_OUT_SCALE = 1.5f`). The extra upscaling is interpolation and adds no real detail; if memory runs out it keeps the 2× image. Regular HQ / HQ RAW are unchanged.

- Viewfinder top-left caption: **Shot with LUNA. UP**; LUNA logo on the photo (if enabled): **LUNA. UP**.
- Settings → **"UP: device processing"**: when on, UP merges frames already processed by the phone (noise reduction/sharpening not forced off, lighter post-merge sharpening); when off (default), it merges raw frames and the app does the processing.
- File names: `_UP` (raw frames), `_UPDEV` (device-processed frames).

## Self-timer (lever)

**XPAN >** menu → **Self-timer**: the shutter button is replaced by a film-camera-style lever (metal hub, long arm pointing down), and a `00.00s` pill appears to the left of the XPAN button.

- Hold the tip or the arm and rotate it up and to the left to wind it: perpendicular (pointing left) = **5 s**, straight up = **10 s** (maximum); the number on the pill follows. Each 0.25 s step gives a haptic tick; the 5 s / 10 s marks and hitting either end give a stronger buzz.
- Tap the hub to start the countdown: the arm swings back, a continuous clockwork-spring sound plays (`res/raw/selftimer_run.wav`, a loop cut from a user-supplied recording, quieter and slower over the last 0.4 s), and the photo is taken when time runs out. Tap the hub again to cancel. Tapping the hub without winding (0 s) shoots immediately.
- Haptics use `Vibrator` (VIBRATE permission); sound follows the app's general sound setting.
- When the self-timer is on, the right-hand button cluster rearranges to leave room for the sweeping arm: album moves to the bottom, filter + edit sit side by side at the top, focal-length buttons shift left.

## Flash (3.5)

The flash button sits just right of the settings button; tap to cycle: **off** (crossed-out bolt) → **on** (outlined bolt: light turns on for ~0.45 s, then shoots, then turns off) → **always on** (solid bolt: light stays on while framing and shooting). Uses camera2 `TORCH` mode so every frame of HQ / UP / low light gets the same light; the choice is remembered. Lenses without a flash show a notice.

## Mode splash screen

Right after enabling High quality / HQ RAW, a black screen fades in with **REAL DETAILS With LUNA. 3** (orange dot) and a small note **( Without AI )** below, then fades out, ~1 s in total. UP mode shows **ULTRA PIXEL With LUNA. 3**. Implemented in `ModeSplashView` (`Views.kt`).

## Fixing the purple-pink cast in LUNA Night

Dark areas are brightened dozens of times, so the colour cast of near-black JPEG (excess red + blue vs. green) shows up as purple-pink patches. `LunaNight.toneMap` now (1) computes a separate black point per channel instead of one shared level (`BPC_MAX`), (2) pulls near-black pixels toward neutral grey according to colour confidence (`CH0` / `CH1`, computed on linear luminance before lifting). If shadows still have a cast: increase `CH1`; if shadows look too washed out: decrease `CH1`.

## LUNA Night: cinematic colour + 2× pixels

- **Colour:** partial white balance (`WB_STRENGTH`), film-style S-curve (`GRADE_CONTRAST`), slightly cool shadows / slightly warm highlights, colour fading in the highlights.
- **Size:** after merging + denoising, the image is upscaled 2× (Lanczos-3) and gate-sharpened (`NIGHT_OUT_SCALE` in `PhotoProcessor.kt`). The extra resolution is interpolation, not real detail.

## Low light: device processing (3.5)

Settings → **"Low light: device processing"**. When on, LUNA Night shoots with the phone's own night mode (Camera2 Extensions `EXTENSION_NIGHT`, Android 12+) if the manufacturer allows third-party apps to use it; it produces one image already processed by the phone's night/AI pipeline, which then goes through filters + frame like a normal photo. If unsupported or it fails, the app's own LUNA Night is used automatically (after one failure, it is skipped for the rest of the session). LUNA Night's white balance (`WB_STRENGTH`) has been raised to 0.85 so white walls come out close to white, as in the stock camera app.

## Fixing edges / halos around dark objects

The thin bright outline around dark objects (bags, headboards) had three sources, all fixed: (1) `MultiFrame.refine` (sharpening) clamps its result to the 5×5 min–max range of the source pixel, so there are no more halos; (2) `MultiFrame.upscale` (Lanczos) is anti-ringing: the result never exceeds the range between the two nearest source pixels; (3) LUNA Night tone mapping interpolates the lift gain with a joint bilateral (taking each pixel's luminance into account), so a bright wall pixel next to a dark object is no longer lifted like a dark tile.

## Night ART (4.0)

**XPAN >** menu: the **Long exposure** and **Low light** buttons are merged into a single **Night ART** button (caption **( LUNA. Night Art 1 )**). Tapping it opens a submenu with the two old buttons. Photos taken in these two modes (including the device night-mode path), with the LUNA logo enabled, get **LUNA. Night Art** printed in the top-left corner (constant `NIGHT_ART_LOGO` in `PhotoProcessor.kt`). The LUNA logo switch in the menu now appears when HQ, Long exposure or Low light is on.

## Live Art + menu panel

- **Live Art** (XPAN menu): a moving photo like Live Photo, for normal shots (not with HQ / UP / Night ART). When on, the camera session gets an extra small YUV stream (`CameraController.liveMode`) and `LiveArt.Recorder` keeps the last ~1.5 s of REAL frames, already cropped to the 65:24 frame + zoom like the photo (not read from the `TextureView`, so it doesn't freeze when the capture screen covers the viewfinder); after the shutter press it keeps another ~1.5 s. After the still is processed and saved, the frames' colour is matched to the still (per-channel histogram matching, since the camera preview stream's colour differs from the JPEG), encoded as ~3 s H.264 MP4 with real timestamps, and embedded into the JPEG itself in **Motion Photo** format (Google XMP: MotionPhoto + MicroVideo, MP4 appended to the file). The photo file is ~1 MB larger.
- **Menu panel:** pinned to the bottom of the screen, full width, translucent grey → near-black gradient background, two rounded top corners; landscape 6 columns (2 rows), portrait 3 columns; submenus with few buttons shrink and centre at the bottom.

## Live Art: frame + watermark, 24 fps, mutual exclusion

- Live Art video now has the same **frame + watermark** as the still: each video frame is framed with exactly the photo's framing function (`PhotoProcessor.frameBitmap`); the blurred background / device-name text is taken from each frame.
- Colour is matched on the **image area only** (excluding the frame border): the previous version matched against the whole framed image, so the blurred border made the video look washed out with a teal-yellow cast.
- **24 fps**; frames are prepared in parallel (multiple threads), so processing time is about the same as the 12-frame version.
- Enabling Live Art automatically turns off HQ / HQ RAW / UP (and Night ART); enabling those modes turns Live Art off.

## XPAN menu as a right-side panel (4.5)

Landscape: the XPAN button menu is a vertical panel pinned to the right edge (~62% of screen width), full screen height, two rounded left corners, OPAQUE dark-brown gradient background (not see-through), a vertical grab handle on the left edge, round buttons in a 4-column grid (3 rows) evenly spaced vertically, sliding in from the right; the viewfinder stays visible behind it. Portrait is still a 3-column bottom sheet. Submenus (Night ART) shrink to fit their columns.

## Live Art: 30 fps + viewfinder caption

- Live Art records at **30 fps** (`LiveArt.FPS`); frame timing comes from the camera sensor timestamps (regular) instead of when the app receives the frame, so video is smoother with no stutter. If the camera only delivers ~15–24 fps (low light), the video is limited to that.
- With Live Art on, the viewfinder's top-left corner shows **Shot with LUNA. Live Art**, as with HQ.

## Colour palette (Photographic Styles-like) – the single mechanism replacing the filter tray

Tap the filter button to open the palette drawer (two rounded left corners, no more white grab bar):

- **List:** all filters – the **Built-in** group (Original, Natural, Portrait, Landscape, XPan Chrome, Golden Hour, Mono, Fuji Film, Leica M9, Vivo Zeiss) and the **Mine** group (custom filters). Each tile has a two-colour swatch (a warm and a cool colour after the filter, `filterAccent`). Long-press one of your tiles to rename / overwrite / delete.
- **Dot-grid touch pad:** horizontal = **Color** (muted ↔ vivid), vertical = **Tone** (bright at the top, dark at the bottom). Double-tap to reset to centre; dragging near the centre snaps to 0. Applied after the filter (`PaletteSel` in `Palette.kt`).
- **Palette slider:** strength of the selected filter, 0–100 (`XpanFilter.scaled`, stored in `Prefs.filterStrength`). 0 = original image, 100 = full effect; black-and-white filters fade into desaturation.
- Choosing another filter resets Tone / Color to centre and Palette to 100. "Save as filter" (in the Edit panel) also saves strength + Tone / Color.
- The drawer does not close when tapping outside or pressing the shutter (in any mode), and isn't hidden during capture; close it with the back arrow at the top near the drawer's left edge, the filter button, or the phone's Back button.
- The live preview uses an approximate `ColorMatrix`; the exported photo uses the full LUT/formula.
- **Animation:** the dot grid has a lens effect around the knob, the knob grows when touched; the back arrow pops out when the drawer opens. (The old `FilterItemView` is no longer used.)

## Palette: clearly distinct filters + soft list edges

- The built-in filters were retuned so each has a clearly distinct "character": besides colour balance / saturation / contrast they now tint shadows and highlights separately (`shR..hiB` in `XpanFilter`). For example, on neutral grey: Golden Hour leans orange-gold, Vivo Zeiss leans cool blue, Fuji leans green-cyan, Leica leans deep warm.
- The touch pad's **Color** axis now also amplifies / reduces the selected filter's own character (`PaletteSel.colorCharacter`: -100 → ×0.2, 0 → ×1, +100 → ×1.8, via `XpanFilter.scaled`), so the same coordinates give different results with different filters. **Palette** (strength) multiplies into this factor. Standalone Tone / Color strength has been reduced so the pad's corners don't blow out the image.
- Top / bottom edges of the filter list: tiles near the edge fade out, shrink slightly and blur slightly (Android 12+; older phones only fade + shrink) instead of being cut off; at the very start / end of the list they stay unchanged (`PalettePanel.updateEdges`).

## 4.5.1

- The **Edit** panel (camera parameters + colour) is a bit wider toward the left: 320 dp → **350 dp** (max 50% of screen width).
- The **"Watermark (framed photo)"** switch moved from the Capture effects dialog to the **Watermark** section itself (XPAN menu ▸ Photo frame).
- Removed the orange ring (glow) around the knob when dragging sliders; the knob still grows slightly when touched.
- `versionName 4.5.1`, `versionCode 25`.

## Live Art: fixed "Live only works on my phone, not others"

- **Ask MediaStore to rescan after embedding the video** (`LiveArt.writeBack`): previously the still was scanned when saved and then silently overwritten, so some manufacturers' galleries (OnePlus, iQOO/vivo...) still remembered it as a "normal photo". Now it sets `IS_PENDING` 1 → write → 0 and updates size / modified date.
- **More robust video encoding** (`LiveArt.encode`): tries each of the phone's H.264 encoders in turn (hardware first, then software; each tried with the full key set, then a minimal one), automatically aligning dimensions to each chip's multiples / limits.
- **Specific error messages:** if muxing still fails, the app shows "Live Art is not in this photo: <reason>" (e.g. encoder name and error) instead of silently leaving only the still.

## X2D II interface (4:3)

**XPAN** button menu ▸ **4:3 (X2D II)** switches to a Hasselblad X2D II camera body; the first menu item then becomes **65:24 (XPAN)** to switch back. All capture features (HQ, UP, Live Art, Night ART, self-timer, filters, palette, photo frame...) stay the same; only the crop ratio (`Body.ratio`, 4:3 instead of 65:24, applied to photos, Live Art, long exposure, low light) and the interface (`X2dViews.kt`, `CameraLayout.layoutX2d`) change.

The layout follows the **958×438** design exactly (coordinates measured directly from the design image, then scaled to fit the screen):

- **One-piece grey body** (`X2dDecorView`). Left edge: **Settings** (vertical pill, gear icon) and below it **Flash** (small round button, bolt icon: crossed out when off, orange when on).
- **Dark grey screen block:** black bezel around the 4:3 screen, a black strip below with the **HASSELBLAD** wordmark (real logo image, `res/drawable-nodpi/x2d_wordmark.png`); to the right, 4 vertical keys: **filter** (opens the palette drawer) · **adjust** (Edit panel) · **album** (latest photo + ▶) · **X2D II menu** (vertical orange text); a small indicator light at the bottom.
- **Faux-leather grip** (texture taken from a sample leather photo, `res/drawable-nodpi/x2d_leather.png`, processed to tile seamlessly with no visible seams): horizontal **dial** at the top, a column of **focal-length buttons** (60 / 23 / 14, orange outline, bold numbers) on the left of the grip, and an orange-bronze domed **shutter button** engraved with a dark Hasselblad H logo inside a black ring in the bottom-right corner (it sinks when pressed).
- **EV / MF dial:** a cylinder face with white ridges; the middle ridge is larger + brighter, ridges toward the ends get narrower, fade and bunch together (cylindrical perspective), so swiping left / right looks like a real rotating dial; shading at both ends, a specular highlight, an orange arrow marking the position; on release it coasts briefly then stops; one haptic tick per step. In the middle is a text pill: label (EV / MF) + current value (+0.7, 0.40m, ∞, AF). By default it adjusts **EV**; turn on Settings ▸ **X2D II (4:3)** ▸ **Dial: manual focus** to make it control manual focus (swiping fully left returns to autofocus).
- **The album key always responds:** with photos, it opens the newest photo in the Gallery; with none yet, it opens the phone's Gallery app (long-press to view photos in-app).
- **On-screen info** (`X2dHudView`): ratio icon (top left), battery + ISO + AF/MF (top right), two vertical bars on the right (ISO, shutter speed by current metering), a horizontal EV bar at the bottom (drag to change EV), and a mode line P/M · EV · f/ · speed · [estimated shots remaining based on free storage]. Updates ~3 times per second.
- The light/dark button and full-screen interface toggle are not present in X2D II (this interface always uses the faux-camera style).

## 3.7

- **X2D II (4:3)** interface following the new design (XPAN button menu ▸ 4:3), EV/MF dial with perspective, faux-leather grip, orange shutter engraved with the H logo.
- Fixed the album button in X2D II (opens the Gallery app when there are no photos yet).
- Live Art: MediaStore rescan + video encoding tries multiple encoders, with specific error messages.
- `versionName 3.7`, `versionCode 26` (bumped so the phone treats it as an update).

## X2D II: round 3 tweaks

- **The body extends to the left edge of the screen** (previously it left a black strip the width of the front camera's safe area); extra horizontal space is given to the grip width (`CameraLayout.layoutX2d`, `X2dDecorView.unit`).
- **The shutter button uses exactly the icon you provided** (`x2d_shutter.png`: orange-bronze disc engraved with the H logo inside a black ring); when pressed it shrinks slightly and darkens a little.
- **Focal-length button column is smaller** (diameter 50 design units, previously 61).
- **Leather texture changed** to a new black cracked-grain leather photo (`x2d_leather.png`), tiled with mirroring (`MIRROR`) so seams aren't visible.

## X2D II: mode button + dial toggle button

- **Mode button** (dark pill under the dial, right-aligned with the dial) shows the current mode: **Normal · LUNA. HQ · LUNA. HQ RAW · LUNA. UP · LUNA. Night Art · LUNA. Live Art**. Tap to open a dropdown list for quick selection (tap outside to close). Modes are mutually exclusive, so enabling one turns off the others, as in the XPAN menu; choosing Night Art opens a small submenu (Long exposure / Low light); choosing HQ RAW on a lens without RAW shows a notice and changes nothing.
- The mode caption in the screen's top-left ("Shot with LUNA…") is **no longer shown** in X2D II (the mode button replaces it); the XPAN interface is unchanged.
- **Grey button with a red dot** to the left of the shutter: tap to quickly toggle the dial between **EV ⇄ MF** (same value as Settings ▸ X2D II ▸ Dial); the red dot glows brightly with a halo while in MF.

## X2D II: the two on-screen bars = electronic level

- Removed one vertical bar; what remains is a **horizontal bar** (tilt left / right) and a **vertical bar** (camera pitched up / down), range ±15°, with a 0° centre mark.
- The knob moves with the deviation (toward the side / end of the phone that is higher, like a spirit-level bubble); black knob with a white ring when off-level, solid white when the phone is level and the camera faces straight ahead (both deviations < 1.2°; once level, it holds up to 2° to avoid flicker).
- Uses the gravity sensor (falls back to the accelerometer), runs only while in the X2D II interface with the app in the foreground; supports both landscape orientations (`ROTATION_90 / 270`).
- The horizontal bar **no longer drags to adjust EV** (EV is set with the dial); touches on these two bars pass through to the viewfinder as normal.

## X2D II: right-hand side adjusted to the new mockup

- The **dial moved up**, aligned to the right of the grip panel (16 design units from the right edge), height 34; directly below is the **mode button**, width 141, sharing the dial's right edge.
- **Focal-length column larger**, 54 (previously 50), centred at 707.5 / 237.5; **red-dot grey button** diameter 38 at (823.5; 275); **shutter moved up and right** (883.5; 326.5), still aligned to the right edge on long screens.
- **Grip panel corner radius smaller** (26 instead of 32). Leather texture and dial details are unchanged.

## X2D II: engraving + smaller focal-length buttons

- Focal-length buttons shrunk to **47** design units (from 54).
- Added the engraving **X2D II · HANDMADE IN SWEDEN** (`x2d_engrave.png`, grey background removed, only the letterforms kept) at the bottom-left of the grip, below the focal-length column and left of the shutter; drawn sunk into the leather: dark letterforms + a thin light edge offset down-right (`X2dDecorView.engrave`).

## X2D II: new shutter button icon

`x2d_shutter.png` replaced with a new icon: background removed (only the circle — dark grey ring + orange disc — kept), cropped to a perfect circle, upscaled to 512×512, lightly denoised + sharpened; the H logo was redrawn as a thin dark-brown vector (two slanted strokes + a crossbar extending left) instead of the blurry original. The button drawing code is unchanged.

Tapping the red-dot grey button to toggle EV ⇄ MF no longer shows a toast; check the state via the EV / MF label on the dial and the brightness of the red dot.

## X2D II: new gold disc in the shutter button

- The gold disc engraved with an H (the high-resolution image you provided) replaces the old orange disc inside the shutter button; the dark grey outer ring is unchanged, with a thin dark gap and a soft drop shadow added between ring and disc so the disc looks recessed (`x2d_shutter.png`, 512×512, transparent background). The button drawing code is unchanged.

## X2D II: dial + mode button back to their previous positions

- The **dial** is back in the middle of the grip (width 231, height 38, centre y = 90); the **mode button** (width 124) sits directly below, right-aligned with the dial. These two still shift with the screen's extra width (half the extra), while the other buttons keep their positions from the latest mockup.

## X2D II: the two level knobs turn white independently

- The horizontal bar's knob turns white when the phone isn't tilted left / right; the vertical bar's knob turns white when the camera faces straight ahead (not pitched up / down). Each knob is evaluated on its own; both don't need to be level at once. Threshold 1.2° (once white, held up to 2°).

## Speed / memory optimisation for HQ · RAW · UP in 4:3 (X2D II)

**Cause:** 4:3 uses the full 12.6 MP frame (65:24 is only ~6.2 MP), so every merge step is ~2× heavier; UP additionally upscaled another 1.5× to 113 MP (a 450 MB image), and the merger kept all frames as 4-byte-per-pixel ARGB (9 frames ≈ 450 MB heap) → out of memory / the system killed the app, then "Merge failed" was shown.

- **Compact merge frames** (`MultiFrame.Compact`): 1 byte luminance + 2×2 Cb/Cr at 1 byte each ≈ **1.5 bytes/pixel** (previously 4), compressed right after alignment; the original `IntArray` frames are released early. On phones with heap < 700 MB and frames > 8 MP: single-threaded alignment to lower peak memory.
- **Fewer frames in 4:3:** HQ/RAW **4** frames (XPAN: 5), UP **7** frames (XPAN: 9) — constants `X2D_MF_FRAMES`, `X2D_UP_FRAMES` in `CameraController`; raise them if the phone has RAM to spare.
- **UP in 4:3 skips the extra 1.5× upscale:** the image stays at the 2× grid (50 MP), because that step is pure interpolation (no added detail) yet the most expensive (`UP_MAX_PIXELS` ≈ 58 MP; XPAN still upscales 3× as before).
- **If merging runs out of memory**, it retries with 2/3 of the frames (minimum 3) instead of abandoning the batch and saving only 1 frame (`PhotoProcessor.mergeWithRetry`).
- **JPEG quality 95 for images > 30 MP** (instead of 98/100): noticeably faster encoding, smaller files.

## X2D II: moss-green edition

- Settings ▸ **X2D II (4:3)** ▸ **Body colour: moss green** (on / off; applied when Settings is closed). Default remains black-grey.
- Palette (`X2dPalette`), darkened to match photos of the real camera: body gradient `#43534E → #37443D → #28332F`, screen block `#0D1615`, keys `#2E3A34 → #19231E`, left buttons `#3E4944`, focal-length buttons `#212C26`, mode button `#212E2A`, moss-green faux-leather grip (average ~`#20241C`, colour filter R×0.66 G×0.76 B×0.56). Shutter, logo, white dial and indicator light are unchanged.

## Faster options menu

The menu opening animation (XPAN / X2D II button) cut from **~0.9 s to ~0.3 s**: the panel slides in over 220 ms (previously 280 ms); buttons rise by row / column instead of one by one (max delay ~100 ms, each button animates 150 ms instead of 240 ms) — still slide + fade, so it stays smooth. Menu closing time is unchanged (190 ms).

The moss-green edition was darkened (it was a bit too light): colours are region averages taken from the photo you sent.

## X2D II: custom-designed filters + palette

- In X2D II, tapping the **filter key** (top key in the key column) no longer opens the right-hand drawer (the interface no longer shrinks / feels disjointed). Instead (`CameraLayout.setX2dFilter`):
  - A **filter selector card** slides into the grip, just below the mode button: colour bar + name + subtitle of the current filter, orange outline, arrow on the right (`X2dFilterCard`).
  - A **palette card** (Tone × Color touch pad + Palette slider) scales up in the bottom-right corner of the viewfinder (`X2dPaletteCard`).
  - Tap the arrow / card to drop down a **filter list popup** just below the card (`X2dFilterPopup`: slides down + scales from the top edge + fades in over 200 ms, arrow rotates 180°). After choosing a filter the popup stays open so you can keep trying; tap the arrow again to collapse the popup (150 ms). Tap the filter key again or Back to close filter mode entirely.
- All three panels (XPAN drawer, popup, palette card) always stay in sync for filter / Tone × Color / Palette selection; long-pressing a filter still opens the editor as before. The XPAN interface keeps its old drawer.

## X2D II: palette + filter popup refinements

- The palette is now **just the Tone × Color touch pad**: removed the black border / card background and the Palette slider below; placed tight to the bottom-right corner of the viewfinder, 7 dp from the edge (`CameraLayout.layoutX2d`, `X2dPaletteCard`). Filter strength (Palette) stays at 100 in X2D II; the XPAN drawer still has the Palette slider.
- **Filter popup:** filter tiles are shorter (40 dp, previously 44) with 9 dp side margins + 4 / 6 dp top/bottom so the selected tile's orange outline doesn't touch the popup border (`PalettePanel.setCompact`); popup background is nearly opaque (α `0xFA`).
- **Background blur behind the popup:** while the popup is open, the shutter button and red-dot button beneath it gradually blur (Android 12+: `RenderEffect` blur 16 dp, 220 ms) and dim to 50% brightness; older phones only dim. Closing the popup restores them (160 ms).

## Orientation lock

- `AndroidManifest.xml`: `screenOrientation` changed from `sensorLandscape` (auto-flips between both landscape directions) to `landscape` (locked to one landscape direction): the shutter button is always on the phone's bottom edge (charging-port side), and turning the phone upside down no longer flips the interface.

## X2D II: "Curtain shutter" capture sound

- The X2D II interface uses its own curtain-shutter sound (`res/raw/x2d_curtain.wav`, made from the mp3 you provided: converted to 44.1 kHz stereo WAV, ~45 ms of leading silence trimmed so it sounds the instant you press). It consists of two sounds ~0.4 s apart (shutter opening then closing), ~1 s long.
- The XPAN interface keeps the old curtain sound (`curtain.wav`). The preview played when selecting "Curtain shutter" in the Capture effects dialog also uses the sound for the current interface (`MainActivity.playCurtainSound`).
- Applies only to Curtain shutter mode; Film wash mode, HQ, Long exposure... still use the old sounds. Still respects the sound switch in Settings and the phone's silent mode.
