---
name: bangla-rural-story-cartoon
description: Use when given a voiceover and SRT to build a 2D flat-vector Bangladeshi rural emotional story cartoon video in this style.
---

# Bangla Rural Emotional Story Cartoon — Production Skill

## 1. Style Summary & 5 Recognisable Traits

A clean, warm, 2D flat-vector folk-cartoon storytelling style built for long-form (12–27 minute) emotional Bangladeshi family and village dramas narrated in colloquial regional Bengali (*কথ্য/আঞ্চলিক বাংলা*). Every frame looks like a modular puppet-rigged storybook illustration with crisp uniform dark outlines, expressive oversized eyes, earthy rural architecture, and restrained slow camera motion that keeps attention strictly on the spoken story.

### The 5 Traits That Make It Immediately Recognisable
1. **Chibi-folk modular vector characters with uniform dark outlines**: Round oversized heads (~40–44% of total body height), thin uniform charcoal-black outlines (`~4–5px` at 1080p), huge white oval eyes with dot pupils + catchlights, minimal dot/arc noses, soft pink cheek blush, and crisp blue teardrop streaks during crying beats.
2. **Earthy, flat-filled rural Bangladeshi environments**: Corrugated tin-roof bamboo houses, mango/jackfruit/coconut trees, bamboo fences, clay water pots, river ghats, stepped brick stairs, wooden boats, simple interior rooms with hanging clothes and window bars, rendered in warm desaturated greens, ochres, and wood browns with flat or two-stop linear sky gradients.
3. **Ultra-clean frame with ZERO cluttered YouTube UI**: Current flagship videos do **not** burn in bottom subtitles, progress bars, emojis, or flashy pill tags. On-screen text is rare and strictly diegetic or dramatic (speech bubbles, legal documents, kinetic year counters, subtle part badge in the bottom-left corner).
4. **Slow, emotional, theatrical pacing**: First-person confession hook with ~3.5–4.5s shots, followed by calm 4.5–7.5s storytelling shots driven by subtle Ken Burns push-ins (`100% → 108–112%`), gentle eye-blinks, simple arm raises, and cross-dissolves (`0.4–0.6s`).
5. **Atmospheric time-of-day & weather palette shifts**: The exact same village courtyard background transforms seamlessly across **Day** (sky blue), **Sunset** (purple-orange dusk), **Night** (deep navy starry sky), and **Storm/Flood** (dark slate sky + diagonal rain streaks + rising water overlay) to mirror emotional arcs.

---

## 2. Inputs Required

Before building any video, verify you have all five inputs:
1. **Voiceover audio** (`.mp3` or `.wav`, Bengali narration, normalized to `-16 LUFS`).
2. **Timestamped SRT file** (`.srt` synced to the voiceover).
3. **This `SKILL.md` file**.
4. **Reference screenshots** (10–15 frames captured from the target visual style covering exterior, interior, crying/conflict, document close-up, storm/night, and end card).
5. **Generated image assets** (following `asset-pack.md`: approved character sheet, character poses/parts, backgrounds, props).

---

## 3. Output Spec & Audio Mix Levels

| Parameter | Spec |
|---|---|
| Resolution | `1920 × 1080` (16:9 landscape) |
| Frame Rate | `30 fps` (character animations intentionally feel like smooth 12–15 fps limited puppet motion / clean ease curves) |
| Duration | Match voiceover + `12–18s` end-card outro (typical full video: `12:00–27:00`) |
| Video Codec | H.264 (`.mp4`), `yuv420p`, CRF `18–20` |
| Audio Sample Rate | `48 kHz`, stereo AAC `192 kbps` |
| Voiceover Level | `-14` to `-16 LUFS` integrated, peaks `-1.0 dBTP` |
| Background Music Bed | `-24` to `-28 dB` below voice (`~-38` to `-42 LUFS`) during narration; duck `-3 dB` further on whispered/dramatic quotes; rise to `-18 dB` relative on end card |
| Ambience (Rain / Night Crickets / River) | `-28` to `-34 dB` below voice |
| Spot SFX (Paper rustle, bell ding, phone ring, knock) | `-12` to `-18 dB` below voice |

---

## 4. Design Tokens (TypeScript Theme Object)

```ts
export const THEME = {
  // Core outlines & ink
  outline: "#1D1916",
  outlineSoft: "#2E2723",
  outlineWidthPx: 4, // at 1920x1080 (~0.37% of frame height)

  // Sky & atmosphere palettes
  sky: {
    dayTop: "#9AD0EA",
    dayBottom: "#E7F5FA",
    sunsetTop: "#8B5296",
    sunsetMid: "#D47E87",
    sunsetBottom: "#F6BA75",
    nightTop: "#141D36",
    nightBottom: "#2A3659",
    stormTop: "#1C2430",
    stormBottom: "#3B4756",
  },

  // Rural environment & architecture
  env: {
    groundDay: "#C4A67A",
    groundSunset: "#B88262",
    groundNight: "#5E5B61",
    groundStorm: "#6C6A6E",
    grassDay: "#79AF66",
    grassDark: "#4B6F46",
    treeCanopy: "#559449",
    treeTrunk: "#755236",
    mangoYellow: "#F0AE3E",
    bambooWall: "#A8967A",
    tinRoof: "#848A90",
    tinRoofDark: "#63686E",
    woodFence: "#9E7852",
    interiorWallWarm: "#B59369",
    interiorWallBlue: "#6C83A6",
    interiorWallTeal: "#A9CFD4",
    floorWood: "#8F653E",
    riverBlue: "#59A9CC",
    riverNight: "#345973",
    ghatStone: "#C7BAAB",
    boatWood: "#8E633C",
  },

  // Character tones
  character: {
    skinDefault: "#F3C9A3",
    skinWarm: "#E8B98F",
    skinElder: "#E0BA96",
    hairBlack: "#1E1B18",
    hairGrey: "#A0A0A4",
    cheekBlush: "rgba(232, 138, 138, 0.35)",
    tearBlue: "#5CC0F5",
    sareeCream: "#EFECE3",
    sareeBlueBorder: "#569AC4",
    sareePurple: "#5E234E",
    sareeGoldTrim: "#D9A943",
    sareeBeige: "#B38E6B",
    panjabiKhaki: "#9E7B58",
    gamchaRed: "#C94039",
    kidsYellow: "#F2D16B",
    kidsPurple: "#7B5CA8",
    kidsRed: "#C84B44",
    kidsBlue: "#5A8FC9",
  },

  // UI, overlays & end card
  ui: {
    speechBubbleBg: "#FFFFFF",
    speechBubbleText: "#1E1B18",
    stampPaperBg: "#DDE7D4",
    stampInk: "#1B2E22",
    highlightRed: "#D1342F",
    chapterBadgeBg: "#1D2842",
    chapterBadgeBorder: "#D9A943",
    chapterBadgeText: "#FFFFFF",
    kineticYearYellow: "#F5C642",
    endCardNavyTop: "#0D1A3D",
    endCardNavyBottom: "#23407A",
    subscribeBtnGrey: "#5A606B",
    subscribeBellGold: "#F5B82E",
  },

  // Typography
  fonts: {
    banglaDisplay: "'Hind Siliguri', 'Noto Sans Bengali', sans-serif",
    banglaBody: "'Noto Sans Bengali', 'Hind Siliguri', sans-serif",
    banglaDocument: "'Noto Serif Bengali', 'Noto Sans Bengali', serif",
  },

  // Timing & pacing (seconds)
  timing: {
    hookShotMin: 2.8,
    hookShotMax: 4.5,
    bodyShotMin: 4.5,
    bodyShotMax: 8.0,
    crossDissolve: 0.45,
    fadeToBlack: 0.6,
    zoomSlowDuration: 4.5,
    speechBubbleIn: 0.25,
    speechBubbleOut: 0.2,
  },
} as const;
```

---

## 5. Layout & Layer Rules (% of Frame)

### Safe Zones
- **Outer Margin**: `5%` left/right, `6%` top/bottom for critical text/UI.
- **Ground Horizon Line**: Typically at `y = 66%` to `72%` of frame height (`y = 710–778px` at 1080p) for exterior village shots; `y = 68%` to `75%` for interior rooms.
- **Character Footline**: Primary standing characters anchor at `y = 82%–88%` (center-bottom third). Character heights range `38%–52%` of frame height for adults, `28%–36%` for children.
- **Top-Right Safe Exclusion**: Reserve `x = 84%–96%, y = 4%–16%` empty (no faces/text) for user's own optional channel badge.
- **Chapter / Part Badge (Optional, only on multi-part stories)**: Bottom-left `x = 3%–18%, y = 78%–88%`, dark navy rounded rectangle with thin gold border.

### Strict Layer Order (Bottom → Top)
1. **Layer 0 — Sky & Celestial**: Linear gradient sky + clouds + sun/moon + tiny birds/stars.
2. **Layer 1 — Far Horizon**: Flat distant hills/tree-line silhouettes.
3. **Layer 2 — Architecture & Trees**: Tin-roof house, bamboo fence, pond/river, mango/coconut trees, interior back wall + window + hanging clothes/shelves.
4. **Layer 3 — Ground / Floor**: Flat earthy courtyard or wooden plank floor with minimal horizontal seam lines.
5. **Layer 4 — Midground Props**: Wooden table/chowki, earthen kalash pots, mats, beds, lanterns, tin trunks, wooden boats.
6. **Layer 5 — Characters**: Up to 5–6 front/3⁄4 modular characters arranged along the footline with slight horizontal stagger. Never crop heads/feet abruptly at bottom edge unless intentional medium close-up.
7. **Layer 6 — Weather & Light FX**: Diagonal rain streaks, lantern warm radial glow, dust/bokeh circles in emotional scenes, rising flood wave overlay.
8. **Layer 7 — Story Overlays**: Thought cloud bubble, dialogue speech bubble, paper/stamp close-up, kinetic year counter (`২০২১ → ২০২৫`), chapter badge.
9. **Layer 8 — Transitions**: Cross-dissolve or quick black dip.

---

## 6. Scene Templates (12 Core Templates)

| # | Template | Layout & Elements | Timing | Camera | Sound | When to Use |
|---|---|---|---|---|---|---|
| 1 | **Courtyard Ensemble (Day)** | Tin-roof house left-center, mango tree right, bamboo fence back, 2–5 characters lined up at `y = 85%` | `4.0–7.5s` | Slow push-in `100% → 108%` | Light village breeze / soft pad | Family gatherings, village arbitration (*সালিশ*), introductions |
| 2 | **Two-Shot Dialogue / Conflict** | Two characters facing slightly inward (`x = 35%`, `x = 65%`), optional table/prop center, speech bubble above speaker | `3.5–6.0s` | Static or subtle zoom `100% → 106%` on speaker | Soft music bed + line pause | Emotional confrontations, key quoted lines |
| 3 | **Split-Screen Two Locations** | Exact 50/50 vertical white divider (`4px`), left warm room / right cool night room, phone held by each character | `3.0–5.0s` | Gentle dual push-in `100% → 105%` | Phone ring / dial tone + low drone | Long-distance phone calls, parallel suffering |
| 4 | **Interior Room (Night / Lamp)** | Bamboo/wood wall, barred window showing moon (`x = 68%`), floor mat/bed, glowing hurricane lantern (`#F5C852` radial glow) | `4.5–8.0s` | Slow zoom `100% → 110%` toward sitting character | Soft crickets + melancholic flute/piano | Lonely nights, illness, secret crying, prayers |
| 5 | **Storm / Heavy Rain Exterior** | Storm slate sky, dark house/river, 3 layers of diagonal rain streaks, wind-swayed flags/trees, wet character | `3.5–6.5s` | Slow horizontal pan or `100% → 109%` push-in | Continuous rain patter + occasional distant thunder | Abandonment, floods, night departures, crisis |
| 6 | **River Ghat & Boat Crossing** | Horizontal blue/sunset river (`y = 45%–70%`), stepped brick ghat left/right, wooden boat crossing horizontally | `4.5–7.5s` | Slow pan or static hold following boat | Gentle river lap + oar dip | Separation, travel between villages, passage of time |
| 7 | **Document / Letter Close-Up** | Wood plank background (`#8F653E`), angled cream-green stamp paper or letter (`width = 48%`), red hand-drawn circle/arrow | `3.5–6.0s` | Gentle zoom `100% → 110%` onto signature/date | Paper rustle + low dramatic swell | Land deeds (*দলিল*), hidden letters, form reveals |
| 8 | **Kinetic Time-Jump Counter** | Previous scene dims (`opacity 0.65` + slight blur/dark scrim), huge bold yellow Bengali digits (`২০২১` → `২০২৫`) count up center-screen | `2.5–4.0s` | Static or subtle punch `96% → 104%` | Soft ticking/whoosh per year step | Multi-year leaps (*"চৌদ্দ বছর পরে"*) |
| 9 | **Thought Cloud Flashback** | Sitting/standing character bottom-left (`x = 28%`), white cloud bubble rising top-right (`x = 62%, y = 30%`) holding a character portrait or mini-scene | `4.0–6.5s` | Slow zoom `100% → 108%` | Soft chime/harp transition + hush | Memories, missing a deceased mother/sibling |
| 10 | **Overhead Table / Plate Prop** | Wood grain table full-frame, centered white/steel plate with food/egg/fish/letter/coins, subtle highlight motion | `2.5–4.5s` | Slow zoom `100% → 112%` | Subtle clink / gentle emotional note | Symbolic props (fish piece, coin, locket, letter) |
| 11 | **Silhouette Mystery Tease** | Dark purple starry background, black silhouette figure with glowing yellow eyes + `?` on torso (`x = 68%`), framed polaroid/photo left | `3.0–5.0s` | Slow zoom `100% → 108%` | Suspense drone + heartbeat hit | Part 2 hooks, hidden antagonist reveal |
| 12 | **Starry End-Card & Filmstrip CTA** | Deep navy gradient, horizontal scrolling filmstrip of 5–6 story frames at top (`y = 3%–18%`), portrait card + speech bubble, phone call mockup, Subscribe+Bell animation, 2-line moral quote | `12.0–18.0s` | Subtle slow scroll on filmstrip | Music swells to `-18 dB` + soft bell ding | Final outro of every video |

---

## 7. Camera Presets

Use smooth Remotion `interpolate()` with `Easing.out(Easing.cubic)` or `Easing.inOut(Easing.sin)`. **Never use shaky handheld jitter or rapid whip-pans.**

- **`slowPushIn`**: `scale: 1.0 → 1.08` over scene duration, `translateY: 0 → -1.5%`, ease-out.
- **`dramaticPushIn`**: `scale: 1.0 → 1.15` over `3.0–4.5s`, centered on character face/prop, ease-in-out.
- **`slowPullOut`**: `scale: 1.12 → 1.0` over `4.0–6.0s`, ease-out (used for reveals/departures).
- **`gentlePanLeftToRight`**: `scale: 1.06`, `translateX: -2.5% → +2.5%` over `5.0–7.0s`, linear/sine.
- **`staticHold`**: `scale: 1.0` fixed (used for split-screens and quick quote beats).

---

## 8. Animation Presets

All character motion uses **clean modular puppet animation** (no squash-and-stretch rubber hose physics, no wild anime smears):
- **Eye Blink**: Scale eye vertically `1.0 → 0.08 → 1.0` over `0.18s`, every `2.8–4.5s` (randomized offset per character).
- **Idle Breathing**: Subtle torso/head `translateY: 0 → -3px → 0` over `2.6s` sine loop.
- **Arm Raise / Point / Wipe Tear**: Rotate upper/lower arm pivot at shoulder over `0.45s` `ease-out`, hold, return `0.45s`.
- **Tear Drop**: Small blue tear oval spawns under eye, translates down `28–45px` over `1.1s`, fades opacity `1 → 0`, loops gently while crying.
- **Lip Sync (Simple)**: Swap between `closed` and `open` mouth sprite at `~5–7 Hz` strictly when that character's quoted dialogue plays in SRT. Narrator voiceover does **not** move everyone's mouth.
- **Walk Cycle**: Translate character X position linearly across floor while alternating stepped leg swing (`±12°` rotation at hip, `0.35s` per step).
- **Speech Bubble Enter**: `scale: 0.85 → 1.0`, `opacity: 0 → 1` over `0.25s` `ease-out`.
- **Rain Loop**: 45–65 thin angled white/pale-blue lines (`strokeWidth: 1.5–2px`, opacity `0.25–0.45`) translating diagonally downward-left at constant speed.
- **Lantern Glow Pulse**: Radial gradient yellow overlay pulsing `opacity: 0.25 ↔ 0.42` over `3.2s` sine.

---

## 9. Transition Presets

- **Cross-Dissolve (Primary, ~70% of cuts)**: `0.45s` linear opacity fade. Used between consecutive scenes in the same chapter/mood.
- **Quick Cut / Hard Cut (~20% of cuts)**: `0s`, triggered on abrupt emotional twists, dialogue reactions, or document close-ups.
- **Dip to Black (~10% of cuts)**: `0.5s` fade out to `#0D0E12`, `0.2s` hold, `0.5s` fade in. Used strictly for major act breaks, death scenes, or multi-year time jumps.
- **Never use**: 3D cube flips, star wipes, glitch flashes, zoom-blur transitions, or TikTok whip transitions.

---

## 10. Caption Rules

- **Current Flagship Style (Default)**: **NO burned-in subtitles at the bottom of the screen.** Keep the picture pure like a broadcast cartoon.
- **Allowed On-Screen Text Only**:
  - Dialogue **speech bubbles** for 1–2 short memorable quotes per act (`Hind Siliguri` / `Noto Sans Bengali`, 24–30px equivalent at 1080p, dark `#1E1B18` on pure white `#FFFFFF` rounded pill with black border).
  - **Document/Stamp/Signboard** text (`Noto Serif Bengali`, e.g., tea stall name, school gate sign, legal paper heading).
  - **Kinetic Year Numbers** (`২০২১` → `২০২৫`, bold `#F5C642` with thin dark stroke).
  - **Optional Part Badge** in bottom-left only for multi-part series.
  - **End-Card Moral Text & CTA Question** (`Noto Sans Bengali`, white `#FFFFFF`, crisp fade-in).
- *(Optional override only if user explicitly asks for captions)*: Semi-transparent black rounded pill (`rgba(0,0,0,0.68)`), bottom center (`y = 86%`), white bold text, 6–10 words max per caption, instant fade swap.

---

## 11. Sound Map & Music Rules

| Event / Cue | Sound Effect / Music Change | Level (vs Voice) |
|---|---|---|
| Opening hook (`0:00`) | Minimal melancholic piano/flute pad enters immediately at `-26 dB` | `-26 dB` |
| Rain / Storm scene | Soft continuous rain loop fades in over `1.0s` | `-28 dB` |
| Night exterior / courtyard | Quiet cricket ambience | `-34 dB` |
| Document / letter reveal | Soft crisp paper rustle (`0.6s`) | `-16 dB` |
| Emotional climax / betrayal | Brief `0.5–1.0s` music hush, then soft warm low string/flute swell | `-22 dB` |
| Year jump counter | Subtle soft whoosh/tick per step | `-20 dB` |
| Phone call visual | Realistic soft mobile ring / double beep | `-16 dB` |
| Subscribe + Bell CTA | Gentle crisp bell ding | `-14 dB` |
| End-card final quote | Music swells smoothly after voice ends, fades out last `2.5s` | `-18 dB` |

---

## 12. Pacing & Full Video Skeleton

| Act | % of Runtime | Visual & Pacing Formula |
|---|---|---|
| **Hook (In Media Res)** | `0:00–0:26` (~2–3%) | Start at the peak emotional regret/betrayal. 5–7 rapid visual cuts (`ASL ~3.8s`). End hook with an unanswered mystery question (*"কী লেখা ছিল...?"*). |
| **Backstory & Bond** | `3%–22%` | Establish warmth, sacrifice, village home, key childhood prop (fish, dress, locket, letter). Day/sunset palettes. `ASL ~5.5–7.0s`. |
| **Conflict & Injustice** | `22%–50%` | Introduce greed, misunderstanding, gossip, or betrayal. Public courtyard arbitration (*সালিশ*), night/rain atmosphere, crying teardrops. `ASL ~4.5–6.0s`. |
| **Time Jump & Consequence** | `50%–72%` | Kinetic year counter (`২০১১ → ২০২৫`), quiet suffering, character growth, discovery of an old hidden document/box/envelope. `ASL ~5.0–6.5s`. |
| **Climax & Revelation** | `72%–90%` | Confrontation or emotional reunion at school gate / ghat / stage. Reveal the hidden truth from the hook. Deep pauses, close push-ins. `ASL ~4.0–5.5s`. |
| **Resolution & Moral** | `90%–96%` | Calm sunset/day final shot showing emotional closure. Brief poignant line. |
| **End-Card CTA** | Last `14–18s` | Template 12: Starry navy background, scrolling filmstrip, character question + phone call graphic, Subscribe+Bell, 2-line moral quote. |

---

## 13. Character Bible & Map Bible

### Character Bible
- **Head-to-body ratio**: `1 : 2.3` to `1 : 2.5` (chibi-simplified folk proportions; big round oval head ~40–44% of total height).
- **Body build**: Simple rounded rectangular/trapezoid torso, tubular thin straight limbs with rounded mittens/simple oval feet. Minimal anatomy detail.
- **Face design**:
  - Large oval white eyes (`~22%` of head width each) with crisp `#1D1916` outline, solid dark pupil + 1 tiny white top-left specular dot.
  - Thin curved eyebrows (`3px`) conveying emotion clearly (angled up inside = sad, angled down inside = angry, raised = surprised).
  - Nose: tiny vertical curve or dot only.
  - Mouth: crisp thin arc (smile, frown, flat neutral, oval open for speaking).
  - Soft pink oval blush on cheeks for sympathetic/female/child characters.
- **Hair & age cues**: Solid black cap/bun/braids for youth/adults; grey hair, simple wrinkles under eyes, white beard/tupi/headscarf for elders.
- **Outline**: Uniform `#1D1916`, `~4px` at 1080p (`~0.37%` of frame height).
- **Shading**: **Flat cel fills ONLY** — ZERO soft airbrush shading, ZERO drop shadows on characters, ZERO glossy rim lights. Only an occasional subtle darker flat band along clothing borders or saree folds.
- **Poses & Expressions**: Neutral standing, hands folded/clasped, one hand raised speaking/pointing, wiping eye/crying, arms crossed/on hips (angry/stubborn), sitting cross-legged on floor mat, lying in bed under blanket, walking side-3/4 view.
- **Movement**: Modular pose/part swaps + smooth pivot rotations (shoulders, head tilt) + gentle breathing bob.

### Map Bible
- **Status**: **NOT USED** in this channel's standard storytelling style (all geography is shown through village locations, signboards, and river ghats).
- **Fallback (only if a future script explicitly asks for a district/river route map)**: Use real geographic data (`d3-geo` + Natural Earth / `world-atlas`), flat muted pastel-green land (`#C9D9B8`), calm blue river/water (`#59A9CC`), thin charcoal borders (`#3A3A3A`, `1.5px`), clean `Noto Sans Bengali` place labels, dashed route line animation (`stroke-dashoffset`), zero 3D globe tilt.

---

## 14. NEVER List (Verified Absent From Channel)

1. **NO burned-in subtitles** in current flagship videos (keep picture clean).
2. **NO progress bars or chapter tabs** overlaid along the top/bottom edges.
3. **NO emoji overlays** or flying reaction stickers anywhere inside the story scenes.
4. **NO card frames or white borders** around standing characters during narrative scenes (only in the starry end-card portrait).
5. **NO film grain, VHS noise, or chromatic aberration**.
6. **NO soft 3D rendering, realistic lighting, or airbrushed character shading**.
7. **NO aggressive shake, glitch, whip-pan, or flashy TikTok zoom cuts**.
8. **NO presenter face-cam or stock live-action video clips**.
9. **NO neon cyberpunk/glowy SaaS UI graphics** inside village scenes.
10. **NO cluttered multi-line text walls** on screen (max 1 short speech bubble or 1 short CTA sentence at a time).
11. **NO hand-drawn SVG/CSS characters** when generating videos in Remotion — always use the prepared image assets.
12. **NO copying the reference channel's exact logo, watermark, mascot, character names, or scripts**.

---

## 15. Claude Workflow (Verbatim Rules)

a) Priority: reference frames > this file > any other skill, template or default habit. Do not add grain, gradients, badges, cards or effects that the reference does not have.
b) If reference frames or assets are missing, ask for them before building.
c) Never draw characters or detailed illustrations with SVG, CSS or shapes. Use the image assets and only animate them.
d) For maps use real geographic data (d3-geo with world-atlas / Natural Earth, or a supplied map image). Never draw borders by hand.
e) Make a scene plan from the SRT: time | line | template | assets | camera | transition | sound.
f) STYLE TEST FIRST: render 3 still frames, place each beside the closest reference frame, list every difference (character, color, layout, type, spacing), fix, repeat. Show me the comparison and wait for my approval before rendering the full video.
g) Render, inspect frames from every scene, fix, re-render. Check sync against the SRT.

---

## 16. Final Checklist & Match Score

Before delivering any rendered video, score each category `1–10` against the reference screenshots (anything **under 8** must be fixed or honestly reported):

- [ ] **Character Proportions & Line Work**: `_/10` (uniform dark outline, round head ~1:2.3, flat fills, expressive eyes)
- [ ] **Color & Atmosphere**: `_/10` (earthy village palette + day/sunset/night/storm shifts)
- [ ] **Layout & Layering**: `_/10` (clean horizon ~68%, characters anchored ~85%, no clutter)
- [ ] **Typography & Diegetic Text**: `_/10` (`Noto Sans Bengali` / `Hind Siliguri`, clean bubbles/documents only)
- [ ] **Camera Motion**: `_/10` (slow smooth push-ins/pans, zero jitter)
- [ ] **Character Animation**: `_/10` (blinks, breathing, arm gestures, tears, lip-sync on quotes)
- [ ] **Sound & SRT Sync**: `_/10` (voice clear `-15 LUFS`, soft music bed `-26 dB`, SFX timed precisely)
