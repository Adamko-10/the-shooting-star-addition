# The sound overhaul (Sonniss)

The user's pick (2026-11-06): every sound of Halley, Luna and Proxima is remade from the Sonniss GDC 2026 game-audio
bundle (CLAUDE.md, "Decided 2026-11-06"), instead of the synthesised ones. The bundle lives outside the repo in the
project folder's `sound library\sonniss gdc 2026\` (the five zips, `files\` unpacked, `catalogue.csv` from
`sound library\catalogue.js`: length, loudness, peak per file). Only our cut, layered and mixed results go in the jar.

**Licence**: Sonniss GDC licence v2.0 allows finished projects (commercial too, no credit needed) but not supplying the
sounds themselves as files; a jar can be unzipped, so written confirmation from Sonniss is the clean route (the user's
to send). Keep every source file's name in `art/sounds/sources.md` so a pick can be swapped out if needed.

**How each sound is made**: a recipe script (like `art/overhaul_sounds.sh`) cuts the chosen source files, layers them
(each layer its own gain, filter, pitch and offset), adds the tail, sets the level by role and writes the shipped
`.ogg`. Levels by role, as the first overhaul (measured against The Shooting Star's own, never copied): impacts about
-11 to -12.5 LUFS, cues -15/-16, beds -16/-18, hums -19. Claude can't hear: every result is checked by the user in game.

## 1.9.0, Adam's third listen (2026-11-20 evening)

"for luna i prefer the other sfx like pre rework and all, like the one where it was a big boom". So Luna's impact and
everything after it is **1.8.3's again** (the 2026-11-04 overhaul, `git checkout 66b19f4`): `luna_impact`,
`luna_shockwave`, `luna_settle`, `luna_aftershock` x2, `luna_sizzle`, `luna_debris` x3, in both modes. The louder
`luna_inhale` of 1.9.0 stays, and Epic mode's fall (`luna_epic_*`) too. **Don't re-run the Luna impact recipes in
`art/sonniss_sounds.sh` into `src`**: they would put the third take back.

## 1.9.0, Adam's second listen (2026-11-19 night)

"impact and post impact sfx for luna are bad the rest is kinda fine but they kinda fit more for epic mode while the old
ones fit for main one". So: Luna's fall in **normal mode** plays the earlier sounds again (the 2026-11-04 overhaul, back
from git), and **Epic mode** plays the Sonniss cuts as `luna_epic_uplink/alarm/buildup/crack/tear/fall/entry/rumble`
(`MoonFx.forMode`; still slowed 0.8 in Epic). The impact and everything after it (`luna_impact`, `luna_shockwave`,
`luna_settle`, `luna_aftershock` x2, `luna_sizzle`, `luna_debris` x3) is a **third, new take** for both modes:
physical rather than cinematic, no trailer booms (real fireworks explosions pitched far down, a deep underwater impact,
crushed ice, a thunder crash, concrete and stone knocks); the impact compressed and decaying so it hits before it
rolls (-12.3 LUFS). Recipes in `art/sonniss_sounds.sh`. Not heard by anyone yet.

## 1.9.0 (2026-11-19): Luna's set applied

Adam, after his 1.9.0 test: Luna's sounds "dont sound good". So the Sonniss set below (Luna) replaced the shipped ones
(the 2026-11-04 overhaul of the old synthesised sounds): all 18 `luna_*` files except the music and the title cards,
same lengths (a drop-in). Both inhales (`halley_inhale`, new in 1.9.0, and `luna_inhale`) were made louder (-12.5 LUFS
aimed, about -14 after the limiter; Adam could barely hear Halley's). New in 1.9.0 as well: `convergence_panel` x3,
`convergence_shatter`, `halley_title`, `luna_title_in`, `luna_title_out`. Halley's shipped sounds are still the
2026-11-04 ones. Not heard by anyone yet.

## Status (2026-11-06, evening): all made, waiting for the user's ears

- **`art/sonniss_sounds.sh <out dir> [names]`** makes all 52 files (the 40 the game plays + Proxima's 12 new film
  ones) in ~3 minutes; **`art/sounds/sources.md`** (written by it) lists every layer: Sonniss file, cut, gain, start,
  filters. No default out dir on purpose. How a recipe works: each cut is levelled to -20 LUFS first (so a layer's gain
  means the same whatever the source), faded a few ms at both ends, filtered (pitch = `asetrate`, reverse, EQ,
  envelope), delayed, mixed, trimmed by samples to the length the code expects, then `finish` (level by role, limiter
  at -1 dBFS, up to three make-up passes, mono Vorbis q5). The countdown is generated (53 ticks on the old schedule,
  1 s gap shrinking 8% a tick to 0.09 s, a latch thunk under the first 20); Luna's debris is twenty seeded-random small
  knocks (books, a case, wood, a rattle, punches, pitched down) over gravel.
- Picks were made by measuring (the project folder's `sound library\envelope.js <catalogue row or file>`: level and
  three bands per 0.1 s, onsets, spectral peaks; Claude can't hear). Main sources: trailer booms 011/075/214 (hit 0.25 s
  in), 344 Audio bass drops, Kopeikin ice (crush, snap, fissure, ice field), ESM ice shatter / glass shards / fire
  whoosh / electric impact, Jake Fielding thunder rumble, The Noisery moaning metal and hurricane wind, AEROJet blast
  off (Halley's approach, Proxima's ascent), trailer alarm WholeNotes_011 (Luna's alarm), InMotionAudio arcs, campfire
  "putting out fire" (steam sizzle), a freight truck pass-by (Proxima's wave: high coming, low going).
- Kept from the old ones: every length and timing the code relies on (Luna's rumble swelling then near-silent for its
  last 0.5 s, the inhales ending on the impact, the build-up ending on FALL, the beam's discharge 0.5 s in, the wave's
  pass at ~1 s); Proxima's radio keeps the old synthesised whine (as planned), cleaned, with real static under it.
  Changed: `proxima_beam` is 4.0 s now (was 1.8; a sub-bass tail after the discharge, as the previz asks).
- The hits get a decay over the whole mix (trailer booms hold their tails loud; without it the limiter made attack and
  tail one wall). Levels reached: within 0.5 dB of target, except the hits 0.5-1.5 dB under (limiter-bound; the old ones
  were 1.5-2 dB under).
- **For the user to judge**: the listening folder `test builds\2026-11-06 Sonniss sounds\` (`new\` all 52, `old\` the
  40 shipped ones, same names, for A/B) and the test jar there (main's jar with the 40 swapped in; nothing else
  changed). **The old files stay in `src/` until the user approves**; then run the script with
  `src/main/resources/assets/shooting_star_addition/sounds` (it also writes the 12 film ones, unused until the film
  code and their `sounds.json` entries come).
- Proxima's new film events (uplink, ascent, space, star, creak, iris, reconnect, lens, gate, front, inhale, after)
  are cut to the previz's shot lengths; `proxima_front` is FRONT to HUSH (8 s) and `proxima_inhale` 0.65 s, so they can
  replace the borrowed `luna_rumble`/`luna_inhale` in ProximaFx once wired.

## Halley (SA-01)

| Event | When | What it should be | Layers to look for |
|---|---|---|---|
| halley_mark | the target locks | a sharp sci-fi lock-on | UI sci-fi ping, glassy snap |
| halley_countdown | each countdown step | a tight tick with a sub thump | UI arp/ping, low thump |
| halley_sight | the comet seen | a cold shimmering reveal | ice shimmer, magic light, riser tail |
| halley_approach | the comet coming in | a rising icy roar | wind rush, whoosh, riser |
| halley_boom | the sonic boom | a hard double boom | trailer boom, thunder crack |
| halley_touchdown | it touches down | a heavy crunching hit | trailer boom, ice crush, debris |
| halley_plough | ploughing the trench | a grinding, crunching rumble | ice field cracking, debris, low rumble |
| halley_impact | the impact | the biggest hit: sub drop, crack, rolling tail | bass drop, trailer boom, ice shatter, debris |
| halley_frost | frost spreading | crackling ice | ice cracks, fissures |
| halley_hum (x3) | the comet's hum | an icy, tonal hum | sci-fi drone, metal bowed tonal |
| halley_evac | the evac lift | a quick whoosh | wind whoosh |
| halley_dusk | the sky darkening | a low swell | dark drone, braam (soft) |
| halley_burst (x3) | ice bursts | short icy shatters | ice break, glass shards |

## Luna (SA-02)

| Event | When | What it should be | Layers to look for |
|---|---|---|---|
| luna_uplink | the remote's uplink | a sci-fi confirm | UI sci-fi, radio |
| luna_alarm | EARTH SYSTEM SHUT DOWN | an ominous alarm | trailer alarms |
| luna_buildup | alarm to the fall | a rising rumble and drone | riser, braam, low rumble |
| luna_crack | the moon cracks | a huge rock crack | ice/rock crack pitched down, metal stress |
| luna_tear | it tears loose | a groaning tear | moaning metal, rock grind, sub |
| luna_fall | the fall | a deep roaring descent | wind, rumble, low whoosh |
| luna_entry | it hits the air | a fiery boom | fire whoosh, trailer boom |
| luna_rumble | before the impact | a swelling rumble into near silence | rumble, sub swell |
| luna_inhale | the air drawn in | a reversed rush | reversed whoosh/boom |
| luna_impact | the impact | the biggest hit | bass drop, trailer booms, debris |
| luna_shockwave | the shock wave | a rolling blast | explosion tail, wind blast |
| luna_settle | it settles | grinding and groaning | moaning metal, rock grind |
| luna_aftershock (x2) | aftershocks | deep rumbles | thunder rumble, sub |
| luna_sizzle | the molten seam | hissing and spitting | fire crackle, steam |
| luna_debris (x3) | falling debris | pattering rocks | debris whoosh, rubble |

## Proxima (SA-04A Flare; the previz film)

| Event | When | What it should be | Layers to look for |
|---|---|---|---|
| proxima_uplink | the press | a low uplink hum under the remote's press | electric hum, sci-fi drone |
| proxima_ascent | the zoom-out | wind rising and rushing, cut to near silence | wind rush, whoosh |
| proxima_space | space shots | a deep sub drone | sci-fi drones, dark ambience |
| proxima_star | the star in its shell | a huge muffled roar | fire roar pitched down, storm |
| proxima_creak | the shell's panels | metal creaks and ticks | moaning metal, latches |
| proxima_iris | the iris opening | servos and locking clamps, one clank a ring | servo whine, mechanism thunks, metal hits |
| proxima_reconnect | the loops | crackle rising to a snap | electric arcs, zaps |
| proxima_lens | the lens assembling | panels thudding into place | metal impacts, latches |
| proxima_beam | the lens firing | a charge whine and a thunderous discharge | arc power-up, bass drop, trailer boom |
| proxima_gate | the gate catching the beam | a far whoosh and a resonant hum | whoosh, tonal drone |
| proxima_flash | the flash | a searing rush with crackling fire, a low thump | fire whoosh, crackle, sub |
| proxima_radio | the radio burst | a whine falling in pitch (keep the current one, cleaned) | radio static, AM sweep |
| proxima_front | the front coming down | a rolling roar building | storm wind, rumble |
| proxima_inhale | before the impact | the air drawn in | reversed whoosh |
| proxima_impact | the impact | sub drop, crack, roaring tail, plasma sizzle | bass drop, trailer boom, fire, electric |
| proxima_wave | the wave passing | a roar coming on high and leaving low | wind blast, fire whoosh, debris |
| proxima_after | afterwards | wind returning, sizzling glass | wind, fire crackle, ice/glass ticks |

## SA-03B JuMBO (2026-12-18, Fable, sounds part E): its own sounds, made as SA-04A's

`art/make_jumbo_film.sh` (a copy of `make_proxima_film.sh`: its helpers, mix and `cut()`; JuMBO's sources, layers and
lengths). Run: `SONNISS=<the bundle's files folder> bash art/make_jumbo_film.sh` (about 25 minutes; `KEEP=<dir>` keeps the
three mixes as wav, `SOURCES=<file>` writes the rows of `art/sounds/sources.md`). Every borrowed (MOON_*, ROCHE_*, HUM,
PROXIMA_*) and vanilla sound JuMBO's client played is gone (`client/jumbo/JumboFx`, `JumboPush`).

- **Two film soundtracks** (stereo, streamed, played through `StrikeMusic.film` only when the film is seen from its start,
  as `ProximaFx` does; while one plays, JuMBO's world sounds are left out for that player: `JumboFx.scored()`):
  `jumbo_film` (54.0 s, time 0 = the cast, the film's clock `host.filmTime`, `JumboPlan.FILM_END` 1080) and
  `jumbo_pass_film` (23.0 s, time 0 = L pressed; LET IT PASS's clock is `JumboState.sincePass()`, world ticks, so it is
  kept in step at speed 1 whatever the remote's slider; it plays while `JumboPassHud.watching`, i.e.
  `JumboPassCutscene.weight > 0`). Film mixes at -16 LUFS (measured: -16.2 and -16.2; the pass film is limited at 0.80 so
  that the encode need not turn it down), true peak under -1 dBTP. LET IT PASS's world cuts (`JumboPush`) play at the world's
  pace too (`JumboFx.playPaced`: not pitched by the speed slider), since they are timed by their length.
- **Cue list of the cast's film** (seconds): press 0.35 (SA-04A's uplink), lift-off and punch to orbit 1.5-3.0 (SA-04A
  section 2), space bed 3-25 (SA-04A's orbit bed made 22 s long, a deep hum under it), JuMBO's drone from 7.0 (a death
  whistle's drone two octaves down, a far animal moan), the title card 8.0 (SA-04A's title hit), "its tides grip the Earth"
  14.5-19 under one soft deep swell (a real wave slowed to 0.4, lowpassed), Earth's spin braking 18.6-25 (a slow dark braam,
  metal scrape, a downer, an ice squeal two octaves down, a long low sub to the punch), the sky
  lurching 27.2, **the sun stops 29.0** (SA-04A's impact layers plus a metal thud two octaves down and a braam), the sea
  drawn back 29.4, the wall of wind 30.5-33.75 (storm, rocket blast, freight pass-by, rumble, gusts, a dark horn), the
  sea breaking 33.2, the hush 33.75, **the wall hits 34.45** (SA-04A's section 11 and 12), trees torn 35.6-41.2, THE
  SPLIT 36.1 (a boom, an ice fissure an octave down, an ice field grinding), blasts 37.9 / 40.0 / 42.4, the flung moon
  on its own shot 38.9-41.5 (jumbo_fling's layers, closest 39.5), the remote's overload 37-44 (arcs faster and faster, hum and power-up rising), the wind-up 43.0, **TIME LOCK
  44.0** (flash boom, ice shatter, electric hit, chord, clunk, the `ring`), frozen to 54.0 (a thin tension drone, a small
  bells' shimmer an octave down, the deep hum: near-silent, glassy).
- **LET IT PASS's film**: still frozen, the card 1.9 (chord, ice snapping), the clock's ticks on `JumboPass.steps`, ice
  cracking as its colour comes back, the wind-up 5.0-8.25 (SA-04A's lens charge), the held breath 8.25 (SA-04A's hush),
  **the push 9.35** (SA-04A's shot), the wave over the Earth 11.4, JuMBO sent 15.4, the day back 18.4 (wind, a meadow
  faintly, a soft hit on its card 19.0), the remote's ping 21.8.
- **World sounds** (mono, `sounds.json` + `HalleyContent` + subtitles, played by `JumboFx`/`JumboPush` where the code
  played the borrowed ones, pitch 1.0 times the speed slider as before; LUFS measured on the whole cut, the hits' own
  first second in brackets):

| Sound | Length | LUFS | When it plays |
|---|---|---|---|
| jumbo_drone | 7.5 | -19.0 | DRONE 140, +150, +300 (from the sky) |
| jumbo_brake | 3.3 | -16.4 | BRAKE 380 - 8 (round 5; cut from 18.6) |
| jumbo_lurch | 1.75 | -15.8 | LURCH 544 |
| jumbo_stop | 3.0 | -13.6 (-12.4) | IMPACT 580, the hit ~0.1 s in |
| jumbo_wall | 3.35 | -16.0 | 81 ticks before the wall reaches the camera |
| jumbo_inhale | 0.65 | -17.2 | 13 ticks before it |
| jumbo_hit | 6.5 | -13.3 (-12.8) | the wall reaching the camera |
| jumbo_jolt | 2.6 | -16.3 (-14.0) | the later blasts (JOLTS[1..]) |
| jumbo_split | 4.0 | -15.9 (-13.4) | a fissure opening |
| jumbo_crumble | 0.8 | -18.4 | a fissure's running tip, every 5 ticks |
| jumbo_quake | 3.0 | -16.8 | the quake's start and second blast |
| jumbo_rumble | 1.6 | -18.8 | the quake, every 9 ticks |
| jumbo_wind | 30.0 loop, stereo, streamed | -20.1 | round 5: one seamless loop with the camera while the wind blows, volume = the wind (`JumboWindLoop`) |
| jumbo_gust (4 variants) | 3.2 / 3.8 / 4.2 / 3.6 | -17.4 / -17.0 / -17.0 / -17.1 | round 5: gusts, when the gust band at the camera rises past ~1.2 |
| jumbo_twister | 2.5 | -17.1 | near a tornado, every 40 ticks |
| jumbo_drawback | 3.0 | -17.4 | the sea drawing back |
| jumbo_crest | 1.6 | -17.1 | the crest coming in, every 8 ticks |
| jumbo_sea | 3.5 | -14.4 (-13.3) | SURGE 664 |
| jumbo_splash | 1.0 | -16.6 | the flood held, every 9 ticks |
| jumbo_fling | 4.0 | -15.1 | FLING_CLOSEST - 40 (loudest 2 s in) |
| jumbo_crackle | 0.5 | -18.1 | the overload 740-880, faster and faster (the caster) |
| jumbo_overload | 3.0 | -18.1 | OVERLOAD + 40 |
| jumbo_windup | 2.0 | -17.8 | LOCK - 40, ends on the lock |
| jumbo_lock | 5.0 | -16.4 (-12.3) | LOCK 880, the hit ~0.1 s in |
| jumbo_tick | 0.5 | -21.2 | LET IT PASS: each step of its clock |
| jumbo_thaw | 2.0 | -17.1 | JumboPass.THAW_FROM 44 |
| jumbo_pass_windup | 4.15 | -16.6 | pass tick 104, ends on the push 187 |
| jumbo_push | 5.0 | -14.6 (-12.8) | PUSH 187 |
| jumbo_wave_back | 5.0 | -15.7 | WAVE_BACK - 40 (it rolls over 2 s in) |
| jumbo_treecrack | 1.6 | -15.8 | round 5: a tree torn by the wind (`JumboStrike`) |

Nobody has listened to any of it (Claude can't hear): levels, envelopes and where each hit lands were measured; how it
sounds is for Adam's ears.

### Round 5 (2026-12-18, Fable, S2; Adam after CME 7)

- The cast film on round 5's clock (shot 3 ends 7.5, title 8.0-13.5, shot 5 from 14.5, BRAKE 380, the new shot FLUNG PAST
  38.9-41.5): the title's and the shot borders' cues 1.5 s earlier, the brake's 3.0 s earlier (measured: the title hit's
  jump from 9.5 to 8.0, the brake's from 22.5 to 19.5). "Remove and maybe replace the sfx ... its tides grip the earth": the
  metal pass-by (15.85) and the metal-box drag (16-25) are gone; one soft deep swell (WAVES, a pebble beach's wave break
  slowed to 0.4, lowpassed at 280 Hz) from 14.3.
- "Both the sfx for the wind dotn fit in": `jumbo_wind` is one 30 s seamless loop (3 s equal-power crossfade) of a real storm
  recording (InMotionAudio Back Garden Storm 11, 40-70 s), stereo, streamed, played by `client/jumbo/JumboWindLoop` with the
  camera, its volume easing to the wind, pitch 1 (not the speed slider); `jumbo_gust` four real swells (two of a chimney gale,
  two of the garden storm), nothing designed. The "Synthesized Nature" whip is gone from the wind, the tornado and the film's
  storm; the tornado's designed eye-of-the-storm layer too. The films keep their other wind layers (Eye Of The Storm, the
  City Rain gusts): not asked about.
- New: `jumbo_treecrack` (a wooden clack, a heavy wooden hit, ice splinters, debris), and the CME's `proxima_cme_bounce_far`
  / `_ext` registered here (files: the CME's recipe).

## SA-04B Proxima CME (2026-12-18, Fable, sounds part D1): its film soundtracks and world cuts, made as SA-04A's

Recipe `art/make_proxima_cme_film.sh` (a copy of `make_proxima_film.sh`: its helpers, mix and `cut()`, with its own layers and a
clock switch): `CLOCK=short|long|both bash art/make_proxima_cme_film.sh [out dir]` (`SONNISS=` the bundle's files folder; about
10 minutes a clock). Laid out on `ProximaCmeClock` (ticks / 20 = seconds, time 0 = the cast); the recipe warns if the clock's jolts
or snaps change. Where SA-04A has the same moment (uplink, pull-up and punch, orbit, warp, the arrival and its card, the flash and
its card, the hush, the impact, the wave) its layers are reused, shifted to our seconds. New for the CME: thirteen jolts (a metal
thud, a blade-on-metal clang slowed far down, a deep latch, a sub thump, the field groaning), the hold (thin: a wire whine, dry ice
squealing), twelve snaps (a whip crack, an ice snap, a clang, a sub, an arc), the implosion cut dead to almost nothing for 0.4 s, the
shot as a heavy roaring fireball (no zaps), the ride beside it (jet roar and fire pitched down, a deep hum), the gate's catch (a deep
clang, a strained hum rising), its shock wave (a deep whump, highs cut), the fall (a growing roar, a truck's pass slowed for the
doppler), and a clean glassy aftermath (bell shimmer, a spell's tone, radio static, a coil's hum), no fire.

(Round 5's numbers, 2026-12-18; what changed: "Round 5" below.)

| File | Length (s) | LUFS | True peak (dBTP) | What |
|---|---|---|---|---|
| proxima_cme_film | 59.5 | -16.0 | -1.5 | the short film, stereo, streamed; silent from ~55.6 s (PASS + 5.5) |
| proxima_cme_film_ext | 102.5 | -16.1 | -1.2 | the extended film, stereo, streamed; silent from ~95.9 s |
| proxima_cme_gate | 3.25 | -15.4 | -1.6 | the catch and the hold (CATCH to SHOCK) |
| proxima_cme_shock | 2.5 | -14.4 | -1.8 | the gate's shock wave |
| proxima_cme_flash | 2.6 | -14.4 | -1.5 | the flash |
| proxima_cme_fall | 4.05 | -15.3 | -1.5 | the mass coming down (PILLAR to HUSH) |
| proxima_cme_fall_ext | 6.45 | -15.5 | -1.5 | the same on the long clock |
| proxima_cme_inhale | 0.6 | -21.4 | -1.7 | the hush's drawn-in air (SA-04A's own inhale: -23.8) |
| proxima_cme_impact | 7.0 | -13.7 | -1.3 | the impact (SA-04A's: -13.4) |
| proxima_cme_wave | 3.5 | -15.4 | -1.7 | the shock wall passing (at 0.5 s into the file) |
| proxima_cme_after | 24.0 | -24.0 | -6.2 | a low wind and a dark tone, the auroras' trace: a seamless loop from its own stem |
| proxima_cme_windup_far | 18.65 | -20.1 | -1.5 | the jolts and snaps from far off (lowpass 800) |
| proxima_cme_windup_far_ext | 21.1 | -20.0 | -1.8 | the same on the long clock |
| proxima_cme_bounce_far | 5.95 | -20.0 | -3.0 | the climax, implosion, bounce and shot from far off (IMPLOSION - 0.2 to FIRE + 3, lowpass 800) |
| proxima_cme_bounce_far_ext | 6.2 | -20.1 | -4.2 | the same on the long clock |

Limiter 0.80 (SA-04A's 0.89 let the Vorbis files reach -0.6 dBTP); the film and each cut get a second gain pass after the limiter,
and a cut still over -1.1 dBTP is encoded again that much quieter. Measured in the rendered files: every jolt's and snap's onset
within 0.05 s (one tick) of its tick on both clocks, every cue's hit on its second (table in `RETURN/parts/C3-cme/sounds/D1-notes.md`).
Sources: `art/sounds/sources.md`, its last section. Nobody has listened to any of it (Claude can't hear): how it sounds is for
Adam's ears. Not wired yet: part D2 plays them (`ProximaCmeFx`, `HalleyContent`, `sounds.json`).

### Round 5 (2026-12-18, Fable, S1; Adam after CME 7: "theres a lack of sfx during and after the implosion and the very end of cme sfx are too much just like make them quieter and maybe swap them and also they last waaaaaaayyyyy too long")
- **The implosion**: the climax no longer stops dead on it: the star's roar runs to the point, the power-up and reactor go on into it
  pitched down, the three backward swells start at a quarter (not from silence), and a deep inward pull under them (a noise-box hit
  reversed, an evil presence's onslaught up to its peak, a sub drop reversed), all cut on the point. The point keeps its silent beat,
  with a faint wobbling tail and the deep hum louder. 1 s windows (momentary, energy mean) over the implosion: short -14.6/-16.8/-17.6
  (were -16.1/-22.8/-22.2), long -13.5/-14.6/-15.0 (were -15.7/-21.2/-20.1); the point -38 dB RMS (was -46).
- **The CME card** 3 dB up and a slowed crash shimmer on it: within 1.8 dB of the shot (short -13.4 vs -11.6), 0.5 dB long.
- **After the shot**: the ride fuller, and a roar rising under the gate shot after its white cut. Fire to catch, every 1 s window at
  -18 or above except those touching the gate's white cut (short: -19.8, -20.0 there; long: -18.6, -20.0 in the two seconds after it,
  were -18.8, -22.7).
- **The end**: the film's aftermath is short and soft and ends by PASS + 4 s (the film's sound is silent from ~PASS + 5.5 s; it ran to the
  file's end): a chimney's wind lowpassed and a dark spell ambience slowed and dulled, a thin bell trace, the far rumble, the deep hum;
  the radio static, the coil's hum, the three arcs and the hurricane vents are gone (the wall's gust is the chimney's swell too). Over
  6 kHz it is 10.3 dB (short) / 12.6 dB (long) under the old one in the same seconds.
- **The world's bed** `proxima_cme_after`: a 24 s seamless loop from its own stem (never in the film; the last 4 s crossfaded over the
  first, equal power), -24 LUFS (was 8 s at -18 with the wall's boom at every start); over 6 kHz -50.7 dB RMS (was -30.6). In
  `ProximaCmeFx`: `AFTER_VOLUME` 0.3 (was 0.45), full to 300 ticks after the impact, gone by 600 (it followed the magnetic storm's
  6000; the storm's sparks and the auroras keep their five minutes), and not played for the caster whose film was heard past the impact.
- **The land** hears the implosion, bounce and shot (`proxima_cme_bounce_far`, cued at IMPLOSION - 4 ticks from the red star's way): it
  heard nothing for 7.8 s (13.5 s long) between the windup and the gate.
- The CME's own synthesised strain (the gate's whine) is now a real recording (the dry ice squealing on metal, slowed far down, rising).
  SA-04A's three synthesised layers (warp, scream, ring) stay. The fireball's layers (fire whooshes, cauldron, fire loop) stay until the
  projectile's look is settled.
- The impact itself is untouched (SA-04A's section 12).

### The review (2026-12-18, Fable, sounds): what changed in both recipes
- Every `.ogg` of both recipes is encoded with `-map_metadata -1 -map_metadata:s:a -1`: ffmpeg copied the first input's tags into
  the output, so the shipped mixes carried a library file's comment (keyword lists), `encoded_by` (publishers' names) and date.
  Now only the encoder's own tag is left (checked with ffprobe on all 44 files). **SA-04A's `make_proxima_film.sh` has the same
  leak** (its `proxima_film`, `proxima_impact` ...): it needs the same line and a re-render (not done here: not this part's file).
- The CME's SA-04B PROXIMA card: its braam now on the card's second (FLASH + 0.25, was + 0.15) with the CORONAL MASS EJECTION card's
  chord hit under it. Measured: no change in the loudness envelope; the flash's boom 0.25 s before covers it at both clocks.
- Measuring trap: ffmpeg reading an `.ogg` straight from `G:\My Drive` decodes only the first ~1.0 s of some files (proxima_cme_flash:
  1.00 s of 2.60). Measure a local copy or a pipe (`cat file | ffmpeg -i pipe: ...`).

## SA-03A Roche (2026-12-22, Fable, 2.0.1): a film soundtrack, a rain that is heard, its own sounds

Recipes: `art/make_roche_film.sh` (a copy of `make_jumbo_film.sh`'s helpers and mix; about 9 minutes; `ONLY="film"` or names for a
part) and `art/make_roche_music.sh`. Played by `client/roche/RocheSounds`. All from real recordings, nothing synthesised.

- **The film** (`roche_film`, through `StrikeMusic.film`, as JuMBO's): while it plays the world's sounds are left out (`scored()`).
  **The landings and the main hit are not in it**: the pieces' places, sizes and ticks change with every strike, so they are played
  live on top of it, with and without a film. The rain in the mix is only a dull far barrage under them.
- **How it carries**: `RocheSounds.nearness` works out the gain (whole to 60 blocks, -6 dB at 150, -12 at 300, -18 at 600, nothing past
  1,000) and the sound is placed a few blocks off in its direction, as the CME's. Before, a sound's volume set its reach: about a
  quarter of the near landings could be heard, and the main hit not at all from power 3 on. The main hit is now whole as far as its film's
  camera stands (2.5 crater radii, at least 150 blocks) and never under 0.06. Without a film, sounds of the land come later with
  distance (17 blocks a tick, at most 30).
- **One sound a landing** (it was four to six), rubble and steam mixed in. At most 3 plain near landings start in a tick, plain ones about
  6 dB under heavy ones, never more than 90 voices (far fireballs and whistles stop at 45, plain pieces at 67).
- **The hush**: from tick 968 everything fades in 4 ticks, what is still on its way is dropped, only the breath in is heard.
- **The break-up** has a blast of its own; the cracks now snap on their tick (their recording was cut from its start, its snap a second
  late, so the last ones came after the break-up).
- **The music** was 8 dB too quiet (its echoes turned it down): -18 LUFS now, as Luna's and Proxima's. The music itself is the same.

| Sound | Length (s) | LUFS | True peak (dBTP) | When it plays |
|---|---|---|---|---|
| roche_film | 57.00 | -16.4 | -1.2 | the caster's film, stereo, streamed |
| roche_music | 51.36 | -18.0 | -1.3 | HUM 140, stereo, streamed; its drop at 42.0 s = tick 980; silent from 47.4 s = tick 1087 |
| roche_hum | 7.00 | -19.0 | -3.6 | HUM 140, +110, +220, +330: each laid over the end of the last |
| roche_groan_1 | 5.00 | -16.2 | -1.3 | STRETCH_FROM + 20, 60, 100, 140, each higher (one of four at random) |
| roche_groan_2 | 5.00 | -16.0 | -1.2 | STRETCH_FROM + 20, 60, 100, 140, each higher (one of four at random) |
| roche_groan_3 | 5.00 | -16.1 | -1.6 | STRETCH_FROM + 20, 60, 100, 140, each higher (one of four at random) |
| roche_groan_4 | 5.00 | -16.1 | -1.4 | STRETCH_FROM + 20, 60, 100, 140, each higher (one of four at random) |
| roche_rumble | 5.00 | -17.2 | -1.2 | STRETCH_FROM + 40 |
| roche_crack_1 | 2.60 | -15.6 | -1.3 | every 23 ticks while it is pulled; 15 closing in, ticks 480 to 557 |
| roche_crack_2 | 2.60 | -15.7 | -1.4 | every 23 ticks while it is pulled; 15 closing in, ticks 480 to 557 |
| roche_crack_3 | 2.60 | -16.0 | -1.2 | every 23 ticks while it is pulled; 15 closing in, ticks 480 to 557 |
| roche_buildup | 2.45 | -15.4 | -1.3 | UNRAVEL - 60, cut off for the breath |
| roche_inhale | 0.65 | -17.2 | -1.3 | UNRAVEL - 14 and IMPACT - 13 |
| roche_burst | 6.00 | -13.6 | -1.1 | UNRAVEL 570 |
| roche_ring | 6.00 | -18.2 | -5.0 | RING_FROM + 20 |
| roche_whistle_1 | 1.25 | -16.0 | -1.1 | 25 ticks before a landing nearer than 180 blocks; ends on it |
| roche_whistle_2 | 1.25 | -15.9 | -1.2 | 25 ticks before a landing nearer than 180 blocks; ends on it |
| roche_whistle_3 | 1.25 | -15.8 | -1.8 | 25 ticks before a landing nearer than 180 blocks; ends on it |
| roche_hit_1 | 2.60 | -15.0 | -1.2 | a landing nearer than 180 blocks |
| roche_hit_2 | 2.60 | -14.8 | -1.1 | a landing nearer than 180 blocks |
| roche_hit_3 | 2.60 | -14.9 | -1.1 | a landing nearer than 180 blocks |
| roche_hit_4 | 2.60 | -15.0 | -1.1 | a landing nearer than 180 blocks |
| roche_hit_heavy_1 | 5.00 | -13.4 | -1.3 | a heavy one |
| roche_hit_heavy_2 | 5.00 | -13.1 | -1.1 | a heavy one |
| roche_hit_heavy_3 | 5.00 | -13.5 | -1.2 | a heavy one |
| roche_hit_far_1 | 3.00 | -17.0 | -1.4 | a landing 180 to 1,000 blocks off |
| roche_hit_far_2 | 3.00 | -15.4 | -1.3 | a landing 180 to 1,000 blocks off |
| roche_hit_far_3 | 3.00 | -16.5 | -1.2 | a landing 180 to 1,000 blocks off |
| roche_splash_1 | 3.00 | -15.0 | -1.2 | a landing in water |
| roche_splash_2 | 3.00 | -14.2 | -1.1 | a landing in water |
| roche_fall | 1.40 | -14.9 | -1.1 | IMPACT - 40, to the hush |
| roche_impact | 13.00 | -12.1 | -0.1 | IMPACT 980: the 2.0.0 file, untouched |
| roche_impact_far | 8.00 | -14.2 | -1.4 | the same hit, its highs gone, further off than 600 blocks (or 4 radii) |
| roche_wind | 28.00 | -26.1 | -8.7 | ticks 1000 to 1380, a seamless loop, stereo, streamed; not after a film heard to its end |
| roche_shard | 0.90 | -21.6 | -2.1 | a Ring Shard, now and then |

Simulated offline from the finished files and the code's own numbers (power 1, 60 pieces on flat land): all 60 heard from the
film's camera, at most about 50 to 60 voices at once; the loudest 0.4 s of the whole film is the main hit (-7 LUFS), then the break-up
(-8); the music and all else included. Nobody has listened to any of it (Claude can't hear): how it sounds is for Adam's ears.
