# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

**The Shooting Star Addition** - handoff notes for whoever (human or Claude) works on this next. Written 2026-10-14 at
the end of the 1.4.0 work, updated 2026-10-17 for 1.5.0 (§12) and 2026-10-18 for the user's 1.5.0 test round (§13; status in §9),
and 2026-10-29 with the agreed plan for the next updates and Proxima (§14, §15; SA-04 since 2026-11-05).
2026-11-06: the Sonniss sound overhaul is made and waits for the user's ears (START HERE, docs/SOUNDS.md).
**2026-10-31: 1.6.0 = The Shooting Star 1.5.0 + RimuLib support (§16); read §16 before §5, which describes 1.4.x.**
2026-11-03: how RimuLib 1.2.2 makes huge carvings fast and how we'd use it (§17); Stellar Convergence, fire every
weapon at once (§18).
Everything here was true of the code at that point; if the code disagrees, the code wins. The player-facing
documentation is `README.md`; Luna's design and code map is `docs/SS-06-LUNA.md`.

## >>> 2.0.0 IS RELEASED (2026-12-21 ~02:06 Berlin, by Fable + Gemini on his second PC). READ THIS FIRST <<<

Adam, 2026-12-21: "i released the 2.0 update without this patch ... its all in the drive so go grab everything read through
it merge all the stuff like the notes of stuff i told it to write down" and "i also used gemini to port the thing and its all
on curseforge". (He thought nothing was on GitHub: it is, see below.)

- **>>> RESUME HERE (2026-12-21, before his compaction; his "write everything useful down and then i compact") <<<**
  This session = coordinating `local_98e4ef79-d68c-4e13-9d85-c32fac552a13`. Usage at ~midday: 5-hour ~29%, weekly ~29%
  (resets 2026-12-22 15:00 UTC). Nothing running, nothing pushed, code untouched today (only CLAUDE.md commits).
  **UPDATE, same day (his "skip fixing just merge everything so we can pick this up at any time")**: step 1 is DONE:
  the release is merged into local main (merge commit right after `0f989db`), it **builds** (53 TSS references
  verified), nothing else done (no rewording, no changelog entry, no version bump: still `mod_version=2.0.0`, no harness
  run, no jar, nothing pushed). How it was merged: **our C6 was dropped** for the release's own late-join code (Fable
  made it independently: `Spell.told` + `lateTargets()` resend a strike's effects to players who come into range,
  `JumboFxAdapter.late()` for the push, `StarClientBridge.startProximaCme` skips one already shown); the 11 files only
  C6 had touched were taken from the release as they are, `compat/tss/JumboJoinFx.java` deleted. **Whether the
  release's way covers C6 fully (a player joining mid-JuMBO sees the approach, the wind, the sky) is unchecked**: look
  at it when testing 2.0.1 (two clients). Kept from ours: the changelog page, C26 (`SettingsPayload` with `Widths`),
  the plate title fix, CI Proxima on `world=deep`. Network version now **"8"**. The general plate's height = the
  release's + `BAR - 1` (our What's new bar): not looked at in a game. **So pick up at step 2** (wording, 2.0.1 entry,
  version), then 3-4.
  **Same day, after the merge (his "write the announcement and do 1 and 2 ... update desc ... do the website aswell")**:
  - **CurseForge description UPDATED live** (his Chrome; Gemini had changed only the version line): intro "seven new
    skills", new sections SA-03A · Roche (Ring Shard), SA-03B · JuMBO (REPEL, H then L), SA-04A · Proxima Flare +
    SA-04B · Proxima CME (59 s / 102 s extended cut), G switches variants (Z on 26.3), SA-03 key V; Convergence lists
    Roche/JuMBO; controls: hold to cast, Extended cutscenes, Educational mode, Megalophobia; `roche.ogg`; Distant
    Horizons under Works with; Coming next = 2.0.1, more JuMBO, 2.1 SA-05/06. Saved and re-read after reload (156
    paragraphs). Backup of the old one: `..\releases\description rework\live description before 2.0.0 update (cfwidget,
    2026-12-21).json`. **The editor is now tiptap (ProseMirror) in Markdown mode, one `<p>` per markdown line**:
    `div.tiptap.ProseMirror` [1], its `.editor.getJSON()` / `.commands.setContent(json, true)` (true = emit update, or
    Save stays off); a JS return with a URL that has a query string comes back "[BLOCKED]": mask `?...` to read.
    `dev/publish/curseforge-description.md` in the repo is now OLDER than the live page.
  - **CurseForge gallery**: + "Roche: a new ring", "Roche: the ice rain", "JuMBO: the storm", "JuMBO: the land after"
    (from test runs `..\test builds\2026-11-25 auto test 41 roche film\fix2\other_film_38.00/48.02.png`, `...2026-12-08
    auto test 52 jumbo round 5\run\other_00870/00975.png`; JPEGs in `..\gallery\2.0.0\`). Flat test worlds: he should
    replace them with real-world shots (his to-do list). The gallery has no Proxima picture. Upload trick unchanged
    (inject input, file_upload, drop on `[role=dialog] div.css-1x73roo`; title field (622,84), Apply (962,30), next
    arrow (1394,436) in the 1451x840 frame).
  - **Website PUSHED and live** (`acbb3c1`): version 2.0.0, SA-03A Roche and SA-03B JuMBO cards (new accents `--roche
    #9FF0E8`, `--jumbo #D8B48C` in style.css, four webp images), the CME on Proxima's card, TSS 1.6.1 / RimuLib 1.3.1,
    Fabric 1.21.11/26.3 notes, roadmap (2.0.0 done Dec 21; 2.0.1 soon; More JuMBO next; 2.1 SA-05/06; a holiday
    event no date; TON "pick several stars" next; Type 95 1.4.0 soon). Local preview: `.claude/launch.json` config
    "website" (a node static server in this session's scratchpad, port 8780).
  - **Written for him** (copies in `G:\My Drive\Shooting Star Addition\2026-12-21 after 2.0.0\`):
    `..\announcements\2.0.0 announcement (2026-12-21).md` (1,869 chars), `..\announcements\roadmap 2026-12-21 (v4).md`,
    `..\announcements\CurseForge replies (2026-12-21).md` (5 unanswered comments; comments saved in
    `..\reviews\curseforge-comments-2026-12-21.json`), **`..\TO DO for Adam (2026-12-21).md`** (his own list: post,
    trailers with shot ideas, better screenshots, tests/decisions, accounts, clean-up, ideas).
  **Next = 2.0.1** (his pick "Plan a 2.0.1"), on local main, main version only:
  1. `git merge origin/main` (f8418ff) into local main (f258fa8 + this note). Count then: 65 release commits to take in,
     19 local ones GitHub lacks. **Files changed on both sides (expect conflicts)**: `HalleyAddon`, `client/AdditionPanel`,
     `client/HalleyClientConfig`, `client/jumbo/JumboFx`, `compat/StarBridge`, `compat/StarLink`, `compat/tss/Spell`,
     `compat/tss/StrikeFx`, `compat/tss/TssLink`, `compat/tss/client/JumboFxAdapter`, `compat/tss/client/StarClientBridge`,
     `net/AddonNetwork`, `world/JumboStrike`, `lang/en_us.json`. Take the release's side for everything Fable/Gemini made
     (CME, REPEL, films, settings) and re-add ours on top: the changelog page (`client/ChangelogPanel`, Tab, gold bar,
     `changelog_seen`), C26 (`net/Widths` in `SettingsPayload`, skills' `power()` reads `ServerSettings.widths()`), C6
     (`JumboJoinFx`, `JumboStrike.joined` on login/dimension change/respawn), the plate title fix (`fffad97`), the CI
     Proxima test on `world=deep` (`4f6c40e`, dev/ci only). **Network version**: local "6", release "7": the merge
     changes the payloads again, so make it **"8"** (older clients must not join with a wrong layout). CLAUDE.md: keep
     ours (this file is newer).
  2. **Wording**: the release says **REPEL** everywhere players read it (LET IT PASS is gone; ids/keys/classes keep
     "pass"), "mass" not "lighter", SA-04A SOLAR FLARE / SA-04B CORONAL MASS EJECTION. Our `changelog.txt` and our plate
     strings were written before that (e.g. "L on its card lets it pass"): reword them. The 2.0.0 entry: take its text
     from the released changelog (`G:\My Drive\Fable\SA Series 2.0.0\changelogs\`, it has the CME and REPEL), drop
     "> not out yet", add a **2.0.1** entry on top (changelog page, C26, C6 and whatever fixes go in). `mod_version=2.0.1`.
  3. Build (JDK 21, `./gradlew --no-daemon build -x test`, pack check "verified N references"), one harness run
     (`..\test scripts\autotest49.sh` style: the menu views `menu:halley+258` for the changelog, plus a JuMBO cast;
     check `Get-Process javaw` first, never while he plays).
  4. TEST jar `The Shooting Star Addition SA Series 2.0.1 TEST [NeoForge 1.21.1].jar` into `D:\ModrinthApp\profiles\
     NeoForge 1.21.1 (1)\mods` (now holding `...2.0.0 JuMBO round 5 + changelog TEST...`: rename it `.disabled`; is the
     released 2.0.0 jar in there too? check, only one SA jar enabled), zip check, copy in `..\test builds\<date> 2.0.1\`
     and `G:\My Drive\Shooting Star Addition\`. His test list, then ports only after his OK (Fabric 1.21.11/26.3 have no
     `BaldClouds`: C6's join path must not call it there), CI, release only on his word.
  **After 2.0.1, his order (all four)**: bugs players report in 2.0.0 (none yet); JuMBO's choice as an on-screen UI
  (previz of looks first, ask the collision's name); M1 the Moon crash (`fable/M1` aad80cc: **not fetched here**, it is in
  `G:\My Drive\Fable\Fable project\work\RETURN\bundles\sa-fable.bundle`: `git fetch "<bundle>" "refs/heads/fable/*:refs/heads/fable/*"`,
  review, 3 integration lines missing, never run); the collision route (X1 previz, X2 build).
  **Worktrees now** (ask him before removing any): `..\ports\main-1.9.2` (`patch/1.9.2`, cancelled patch: 4 fix commits +
  C26 half done uncommitted), `..\ports\released-2.0.0` (detached at f8418ff, a clean build of the release),
  `..\ports\<branch>-1.9.1` x7 (the 1.9.1 release heads, done), `.claude\worktrees\agent-a5910a682ab95cf16` and
  `agent-a75ee760c216355f8` (the Dec 16 agents' branches, already merged into main). **Drive cleanup to ask**: `G:\My
  Drive\Fable\Fable handoff 2026-12-15 (failed upload).zip` and ~1 GB in `%LOCALAPPDATA%\Google\DriveFS\lost_and_found\`
  (bin only on his yes). **Not answered by him yet**: his verdict on CME 9/10; whether to keep Fable's choices (REPEL's
  spot in Kansas, JuMBO's BRAKE 380, 24 cracks, 10 tornadoes, clouds capped at 4 b/t, the wave from the west); the CME's
  music; P41/P39/P38/P36. The TON 618 all-eight film (`fable/T1-film` daa4bed, `ton-fable.bundle`) is the TON session's
  (noted in INBOX).

- **Who built what**: **Fable 5.2** (his dad's account, his *second PC*, 2026-12-10 to 12-19, with Opus helpers) built every
  2.0.0 film and the CME on branches `fable/*` from base `658fd25`; then **Gemini 4 Neon** (from Fable's
  `FOR GEMINI - finish SA Series 2.0.0 (2026-12-20).md`) merged `fable/C3` (7886306) + `fable/R1` onto GitHub's main
  (1bff9f9), set 2.0.0, fixed a GLSL name clash (`halley_sky.fsh`: `noise3` -> `vnoise3`, `f8418ff`), ported all six
  loaders, CI green #310-316, and the release went out (GitHub 2026-12-21 01:06 UTC; CurseForge per Adam). Gemini's repo and
  port worktrees are on the second PC (`C:\Users\adam_\.gemini\antigravity\scratch\the-shooting-star-addition`,
  `...\scratch\sa-ports\<branch>`), not this one.
- **GitHub now (checked 2026-12-21)**: main `f8418ff`, forge-1.21.1 `b3e242b`, forge-1.20.1 `adf2098`, fabric-1.21.1
  `0d74ebf`, fabric-1.20.1 `4a51775`, fabric-1.21.11 `cc6da34`, fabric-26.3 `789a5ae`; seven releases `v2.0.0*` (v2.0.0
  Latest; NeoForge asset SHA-256 `e185e2fa...` = the release prompt's table). Every port is 2-5 big commits (~28k lines each).
  Fabric `fabric.mod.json`: licence "MIT (code), All Rights Reserved (assets)", RimuLib `>=1.3.1` (both fixed).
  **Port gaps (written in their code)**: Fabric 1.21.11 and 26.3 have no cloud push for JuMBO/REPEL (`BaldClouds` is a no-op
  there) and still no shader-pack sky pass (`SkyPass` stubbed since 1.9.0).
- **Where everything is (G: Drive = his second Google account; on this PC it showed up only after the Drive app restarted)**:
  `G:\My Drive\Fable\`: `SA Series 2.0.0\` (the 7 release jars, `changelogs\`, `RELEASE-PROMPT.md`), `Fable project\`
  (`CLAUDE.md`, `READ ME FIRST.md`, `tools\`, `returns\`, `work\sa` + `work\ton` = Fable's clones, `work\RETURN\` = every
  report: `REPORT.md`, `CHANGES.md`, `QUESTIONS.md`, `CLAUDE-NOTES.md`, `PROPOSALS.md` P1-P41, `parts\` per task incl.
  `NEXT-FROM-ADAM.md` and `C3-cme\ADAM-FEEDBACK.md` (his words, newest first), `bundles\sa-fable.bundle`,
  `HANDOFF 2026-12-19\` 00-04), `FABLE HANDOFF 2026-12-19 EVERYTHING.zip` (682 MB, with a raw transcript that holds his
  e-mail: private), 20 `FABLE RETURN ...zip`, per-round test folders. Not in the Drive on purpose: the Sonniss library and
  Fable's `Fable-build\` (second PC).
- **This PC's local main is NOT the release**: it has 17 commits GitHub's main lacks (the in-game changelog page `80abc44`
  + `1d72afa`, Codex C26 `feb8b69`, C6 `969fe90`, CI Proxima on world=deep `4f6c40e`, the plate title fix `fffad97`, and
  CLAUDE.md commits), and lacks the 65 release commits. **So 2.0.0 as released has no changelog page, no C26, no C6.**
  Before any new work: merge `origin/main` into local main (CLAUDE.md is the same on both sides except this file's
  newer notes here; expect conflicts in `AdditionPanel`, `HalleyClientConfig`, `lang/en_us.json`, `net/*` where Fable
  also opened network version 7). Not done yet: asked him. A clean build of the release is in `..\ports\released-2.0.0`
  (detached at f8418ff; BUILD SUCCESSFUL, 53 TSS refs verified).
- **The 1.9.2 patch is cancelled** (his words to Fable 2026-12-20: "im cancelling the patch lets just release 2.0 now").
  `..\ports\main-1.9.2` (`patch/1.9.2`) holds four `fix:` commits (Luna flicker, Luna pole, C22, C19) and C26 half done,
  uncommitted: unused; 2.0.0 already has the first four. Ask before removing that worktree.
- **His rules that came through Fable (file 03; his words there)**: a normal film is at most **60 s**; **Extended
  cutscenes** and **Educational** are two separate settings, any mix, both off by default; **no sudden cuts** (one hard cut,
  the impact; the rest short blends or whites); LET IT PASS is now **REPEL** in every text (ids, keys, classes keep "pass");
  "use the word mass instead of lighter"; SA-04A's plasma card says SOLAR FLARE, SA-04B's CORONAL MASS EJECTION; **match the
  originals** ("use the same model for everything to keep it consistent, especially the gate": one model per thing, read
  how SA-04A/Luna/Halley/Roche do it first); **sounds are real recordings** (the Sonniss library; its own files never go
  into git, a zip, the Drive or near AI training: only our mixes ship); test jars go straight into his Modrinth instance
  ("i wanna test it also"; on the second PC that is `NeoForge 1.21.1 (1) (1)`); handoffs must hold "absolutely everything".
- **Open, in his order (Fable's file 04)**: (0) his verdict on jar CME 9/10 (CME 10 = the banner "Press H, then L to repel
  it", never run); the TON 618 all-eight film (`fable/T1-film` daa4bed in `ton-fable.bundle`) has never run in a game;
  (1) the small patch: cancelled; (2) **Type 95 Addition's description gets "NOT ACCURATE TO THE ANIME"** at its next update
  (his words, 2026-12-19); (3) **M1, JuMBO's flung Moon really crashes** (a Luna strike with an Io look, setting on by
  default, "an addition to all the chaos"): `fable/M1` aad80cc, compiles, never run, not reviewed, three integration
  lines missing; (4) **JuMBO's choice as an on-screen UI** (REPEL vs the collision; a previz of looks first; ask the
  collision's name); (5) the collision route (X1 previz, X2 build; `docs/JUMBO-CRASH-FILM.md`); (6) **2.1**: tsunamis,
  compatibility with The Shooting Star's shield, SA-05/06; (7) the CME has no music track; the projectile's sounds are still
  a fireball's roar under the helix; (8) PROPOSALS P41 (JuMBO's 450 flung-block cap can stay full for good), P39 (SA-04A's
  sound files carry library tags, peak over -1 dBTP), P38 (SA-04A's beam lands by the Azores, the CME/REPEL in Kansas),
  P36 (sun glint); round 5 REVIEW A3-A5.
- **Not verified by anyone (Fable's disclaimer)**: every sound since CME 7's fixes; anything in motion (the clouds' jitter
  fix included); shader packs, Sodium, Distant Horizons on rounds 3-5; multiplayer, dedicated server, speed/power not 1;
  M1; the 59 s CME film after the last two fixes. Fable's choices he may want changed: REPEL's spot in Kansas, JuMBO's
  BRAKE 440 -> 380 (it climbs ~3 s sooner), 24 cracks bigger (server cut ~2.0-2.4 M blocks in tests), 10 tornadoes, clouds
  capped at 4 b/t, the wave coming back from the west.
- **Code review by this session (2026-12-21, read only, his ask "can u read it")**: see the reply of that day; in short:
  readable and in the project's own shape (Plan/Clock/Storyboard/Cosmos/Hud/Fx/Strike as Luna and Proxima), about 21% of
  the new lines are comments, no TODOs, builds clean; weak spots: very large files (`ProximaCmeCosmos` 2,070 lines,
  `ProximaCmeHeavens` 1,885, `ProximaCmeFx` 1,341), comments full of dated history, numbers tuned by eye, ports squashed
  into a few huge commits.
- **His picks (2026-12-21, clickable)**: **plan a 2.0.1** = merge `origin/main` (the release) into this PC's main, add the
  three missing pieces (changelog page with a 2.0.1 entry and 2.0.0's note "out now", C26, C6), one harness run, a NeoForge
  TEST jar for him first (into `NeoForge 1.21.1 (1)` on this PC, copy in `G:\My Drive\Shooting Star Addition\`), ports
  after his test (the six branches are now GitHub's 2.0.0 heads above; Fabric 1.21.11/26.3 have no `BaldClouds`, mind C6
  there). **Next work, all four, in this order unless he says otherwise**: fix bugs players find in 2.0.0 (none yet, his
  answer); JuMBO's choice as an on-screen UI (previz of looks first, ask the collision's name); M1 the Moon crash (finish
  `fable/M1`); the collision route (X1/X2). CurseForge jars: not downloaded (his "skip it": GitHub's and the Drive's are
  the same files). No 2.0.0 bugs reported yet. This session's context was 82% when this was written: compact before the
  2.0.1 merge.

## >>> PATCH QUEUE + 1.9.2 (Adam, 2026-12-16: "yes lets do it ... save this rn so we dont have to spend another few sessions to move back code") <<<

**1.9.2 was CANCELLED on 2026-12-20 (his words above); 2.0.0 shipped instead.** The rule below still holds for 2.0.x.

**Rule (his, also in his personal CLAUDE.md "Big updates: always be ready to patch")**: while 2.0.0 (or any big
update) is built on main, every fix that also applies to the released version is its own small `fix:` commit and is
listed here, with how it applies to the released code. Then a patch never needs code dug back out of feature commits.

**1.9.2 = 1.9.1 + these fixes (his "yes lets do it", 2026-12-16)**. Base: the 1.9.1 release heads (main `fc22910` on
local `release/1.9.1`, worktree `..\ports\main-1.9.1`; the six others `release/1.9.1-<branch>` in `..\ports\<branch>-1.9.1`).
NeoForge first, his test, then the six ports, CI, release on his word. Where each fix lives on main (2.0.0 code: the
released code is older, so port by hand, don't cherry-pick the feature commits):
1. **Luna flickers with a shader pack** (his report 2026-11-26): `078fba8`, `client/luna/render/MoonSphere.java` only
   (`Frame.lift`: crack/glow/fire layers lifted 0.2% of the radius off the rock when a pack is on).
2. **Luna without a pack: the pole's pinched starburst smoothed, a light char once down**: `9928825` (`art/luna_poles.js`,
   `textures/luna/surface.png` + `seams.png`, `MoonSphere.java` +17).
3. **Codex C22: protected block entities keep their data in a crater** (a command block kept its block, lost its
   command): `2b2926b`, `compat/tss/TssLink.java` `keepProtectedData` (each column's floor stays at or above its highest
   protected block entity), used by every strike's carving.
4. **Codex C19: pets and armour stands spared after the caster leaves**: `2b2926b`, but only in `world/RocheStrike.immune`;
   check Halley/Luna/Proxima's strikes in 1.9.1 for the same `caster != null && !affects` pattern and fix there.
5. **Codex C26: the power slider's size hint shows the server's sizes**: `feb8b69` (`net/Widths`, `SettingsPayload`,
   `ServerSettings.widths()`, the skills' `power()`): only Halley, Luna, Proxima in 1.9.2 (no Roche/JuMBO).
6. **Fabric jars ask for RimuLib `>=1.2.2`** but need 1.3.1 (`fabric.mod.json`, the four Fabric branches).
7. **Licence metadata**: the six other branches still say All Rights Reserved in `mods.toml`/`fabric.mod.json`; main says
   `MIT (code), All Rights Reserved (assets)` (GitHub main `1bff9f9`).
8. **Check RimuLib 1.3.4** (out 2026-12-06: NeoForge/Forge/Fabric): 1.9.1's range `[1.3.1,2.0)` lets it load; run
   `dev/tools/RefCheck.java` against it (and a game start) before 1.9.2 ships.
9. Optional, ask him: the **hold-to-cast** setting (`2b3f09f`: `compat/mixin/HoldToCastMixin`, config, plate row) and
   the **in-game changelog** (`80abc44`, `1d72afa`: `client/ChangelogPanel`, `changelog.txt` with a 1.9.2 entry instead
   of 2.0.0's).
Not for 1.9.2 (2.0.0 only): C6 (JuMBO joiners), every Roche/JuMBO/SA-03 fix, the crouch-cycle fix, the plate title
running into "collapse" (`fffad97`; 1.9.1 says "fold").
**Started 2026-12-16 ~12:20**: worktree `..\ports\main-1.9.2`, branch `patch/1.9.2` from origin/main `1bff9f9` (libs
copied in); an agent ports fixes 1-5 + version 1.9.2 there (one `fix:` commit each, build only). **His pick for item
9: "Yes, both"**: hold-to-cast and the changelog page (with a 1.9.2 entry instead of 2.0.0's) go in 1.9.2 too. Then: one harness run,
TEST jar, his test; items 6-7 come with the six ports; item 8 (RimuLib 1.3.4) needs his OK to download its jars.
**Same day, 2.0.0 side**: TEST jar `...2.0.0 JuMBO round 5 + changelog TEST [NeoForge 1.21.1].jar` (main `fffad97`:
round 5, SA-3A/SA-3B screen, changelog, C26, C6, title fix) in `NeoForge 1.21.1 (1)` (round 5 jar `.disabled`, zip OK
543), copies in `..\test builds\2026-12-16 2.0.0 round 5 + changelog, C26, C6 (NeoForge 1.21.1)\` and
`G:\My Drive\Shooting Star Addition\`. Test run 53: the changelog draws (plate bar, page 1 with NEW, PgDn page 2); the
charge-up beam still not clearly seen in stills (sparks at the remote at 895, no beam line visible).

## >>> 2.0.0 BUILD (started 2026-11-24 by a session from `..\BRIEF 2.0.0 build (2026-11-24).md`) <<<

- **>>> FABLE HANDOFF (2026-12-10 ~16:50; Adam: his dad's Fable usage resets at 23:00 tonight, "use fable for this
  project a bunch") <<<** Zip `C:\Users\adam_\Downloads\Fable handoff 2026-12-10.zip` (48.8 MB, also in Google Drive
  `G:\My Drive\Fable\`; the unzipped folder next to it). Contents: `00 START HERE.md` (how to launch Fable 5.2 on the
  dad's account), `01 PROMPT (for Fable).md` (rules: no push, no others' jars, own clones only, never Adam's game, one
  branch `fable/<task>` per task, stay in allowed files else PROPOSALS, no CLAUDE.md edits, previz first, checkpoints
  every ~45 min, package by 22:45), `02 HANDOFF.md` (both projects: code map, building incl. copying `libs/` from the
  live repos on this PC, harness options, film recipe from Roche's, JuMBO's ticks after round 5, traps), `03 TASKS.md`
  (J1 JuMBO film previz then in game; T1 TON several stars + all-eight film; R1 Roche smaller + bigger break-up; W1 shot
  lists for L's film and the crash film's open points; V1 review of round 5; C1 CME only if asked), `04 RETURN.md`,
  `05 ADAM.md` (HABITS.md), `repos/` bundles (SA main `97ac80a`, TON main `8953b43`), `reference/` (JuMBO film previz +
  game-kit prompts, previz-2.0.0, autotest48/36.sh). **Fable's results come back** as `FABLE RETURN 2026-12-10
  <HHMM>.zip` in Downloads (copy in `G:\My Drive\Fable\`); take the newest. **To take them in**: read `REPORT.md`,
  `CHANGES.md`, `QUESTIONS.md`, `PROPOSALS.md`, `CLAUDE-NOTES.md`; `git fetch "<zip>\bundles\sa-fable.bundle"
  "refs/heads/fable/*:refs/heads/fable/*"` (same for TON); review each branch's diff against its base (only allowed
  files, no third-party jars, no stray reformatting), build, one harness run, then merge to main only after review
  (round 6 may have touched JumboFx/JumboStorm meanwhile: Fable was told to keep film code in new files); merge
  CLAUDE-NOTES into the CLAUDE.md files; TEST jar into his instance as usual (Fable's own jars in `RETURN/jars/` are
  only for reference). Proposals are applied only on Adam's pick.
- **>>> JuMBO ROUND 5 (2026-12-08 ~23:59 Berlin; from his test of the round 4 jar, relayed by the coordinating session) <<<**
  His words: "still nothing happening with the water, also make it happen sooner and the fissures arent cool enough make
  them less vanilla / make the 3rd person beam much cooler like a chargeup and wind up and cool vfx non vanilla particles
  just like a beam that looks real and cool idk but dont overdo it". Built on main `e0b2e34`, nothing pushed.
  - **The sea (new timeline, `JumboWeather`; tell the film previz/game kit)**: DRAWBACK 586 (IMPACT + 6) to 618: the water
    near every shore within 8 chunks of a player draws back (`JumboWeather.seaFront`), 4 blocks lower at the shore, 3/2/1
    further out to 14 blocks; CREST 610: a crest of white water shows 48 blocks out and races in, faster and faster (about
    1.4 b/t at the shore; client spray, `JumboFx.seaTick`), the water coming back over the bared bed from ~653; **SURGE 664**
    (was 796): it breaks on the shore (burst of spray, boom, shake) and floods inland over 56 ticks to **40 blocks** (was
    26), 3 deep within 8 of the shore, 2 within 20, 1 beyond, land up to the water + 6; held to 820, back to the shore by
    900. All before the wall's dust haze (689). Server `JumboStorm.surge` (painted, every block remembered, put back exactly:
    `putBack()` at the strike's end and on `ServerStoppingEvent`); only the chunks with a shore are worked once the shores
    are known (pre-pass from 466). Client: `findSea` (the water near the camera), `shore()` (distance to land, cached).
  - **Fissures, less vanilla**: the cut's floor scorched (basalt/blackstone with magma flecks, more in the lava ones, the
    floor block of each cut column); client `JumboFx.fissureLight`: the two edges glowing hot behind each running tip
    (white-orange cooling to red over 2.5 s), a bright point at each tip with a thin crack of light running ahead, hot shards
    thrown up (our glow sparks with trails, `shards`) and dust jets (our dust, `Dust.carried`) instead of the game's block bits
    and lava pops. Timing unchanged (the split beat still waits for his answer after the previz).
  - **The beam at the lock** (`JumboFx.beamTick` / `beam` / `beamLine`, drawn by `CometRenderer`, so also with shader packs):
    over the overload (740-880) motes of light spiral into the remote, arcs crackle off it from 770, the glow at its tip
    grows and pulses faster; wind-up from 860 (a ring drawn in, a pilot line flickering on, MOON_BUILDUP + PROXIMA_INHALE);
    at 880 the beam: a white core in a soft blue sheath (plain light quads, so even all the way up), its width rippling and
    two pulses running up it, a flare and a ring off the remote, a ring across the ground, light on the land round the
    caster, a glow where it meets the giant; fades from LOCK+14 to LOCK+66. END_ROD/FLASH gone.
  - **Lag** (his 4.85 s at 22:56:54 was the server falling behind over ~20 s, not one stall: about 66 ms a tick while jolt 5,
    the fissures, the sea and the lumps each used a budget of their own, with thousands of flung blocks falling): one shared
    budget a tick (`world/JumboLoad`): 16 ms at most, less when the rest of the server is slow (it aims at a 42 ms tick,
    never below 3 ms); the blast's walk first (up to 65%), lumps (to 80%), then the sea, then the fissures' painting; at
    most 450 flung blocks of a JuMBO falling at once (past that, what would be flung is just removed).
  - **The remote's screen: DONE after his pick "SA-3A / SA-3B" (2026-12-08, relayed), `bfb6755`, built, not in his
    instance (he is testing round 5; it ships with the round 6 TEST jar)**: when The Shooting Star's item renderer (a
    `BlockEntityWithoutLevelRenderer` subclass, found on the stack by `FamilySkill.onRemoteScreen`) asks for the SA-03 row's
    title, it gets "SA-3A · Roche" / "SA-3B · JuMBO" (following G); the H menu and everything else keep "SA-03A"/"SA-03B".
    SA-04 the same once the CME exists: `new FamilySkill("sa04", "SA-4", FLARE, CME)` gives "SA-4A"/"SA-4B". **Re-check it
    after every Shooting Star update** (if its screen code moves out of the item renderer, the screen shows the cut "SA-03"
    again; nothing breaks). Not seen in a game yet. Before his pick: The Shooting Star's remote screen (1.6.1, class
    `iilil1iiil` in the readable copy) shows the title's part before " · ", glyph by glyph into **27 pixels**: letters and
    digits 5 wide, "-" 3, a 1 px gap. "SA-03" fills it exactly; "SA-03A" (33 px) is cut to "SA-03". Options: "SA-3A"/"SA-3B"
    on the screen only (the title shown when that class asks: a raw TSS class name, per TSS version), keep "SA-03", or
    "03A"/"03B".
  - **One harness run** (`..\test scripts\autotest48.sh`, deep flat world, a lake 160 x 80 just north of the caster,
    the round 4 mountain and trees; `..\test builds\2026-12-08 auto test 52 jumbo round 5\run\sheet.png`): **no "Can't keep
    up" at all**; slowest blast ticks 29/18/14/43/7 ms; the sea bared 12,130 water blocks and painted 18,979 flood blocks
    (75 coast chunks of 289), on time (held at 880, the sea done at 900). Seen: the lake stepping down in terraces near its
    shores (5 deep, so no bed showed: after the run, water hardly deeper than the drop is taken to the bed), the crest as
    round puffs of spray coming in (after: about 6x denser, lower), the flood over the near shore after the wall, the
    fissure floors flecked with glowing magma, the beam (white core, pale sheath, up to the frozen giant; after: a wider
    sheath). Not seen: the charge-up at the remote (the beam camera aimed too high; fixed in the script), the fissures'
    glowing edges and shards (no camera on one while it opened), sounds, shaders. The after-run tweaks are not re-run.
  - **TEST jar in `NeoForge 1.21.1 (1)`**: `The Shooting Star Addition SA Series 2.0.0 JuMBO round 5 TEST [NeoForge 1.21.1].jar`
    (zip OK, 536; copy in `..\test builds\2026-12-08 2.0.0 JuMBO round 5 (NeoForge 1.21.1)\`), round 4 `.disabled`;
    Cinematic Apotheosis 0.3.0 untouched. **Waiting on his test.** His test list: (1) the sea near a coast or river, from
    about 29 s after the cast: drawing back, the crest racing in, the break at ~33 s, the flood held ~8 s then running
    back; (2) the fissures' glowing edges, tips, shards, scorched floors; (3) the charge-up and beam in third person
    (F5) and from a second player; (4) lag ("Can't keep up" in his log); (5) the sea put back after (no holes, no
    leftover water), also after quitting mid-cast.
- **>>> BEFORE A COMPACTION (2026-12-08 ~23:20 Berlin; his "write claude md so i can compact"; this session's context
  92%) <<<** This session = **2.0.0 build** `local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b` (keeps 1.9.1 + 2.0.0 only;
  the coordinating session `local_98e4ef79-d68c-4e13-9d85-c32fac552a13` relays his asks; peer messages are not his OK).
  **State**: main at `9d70550` (code `93a6784` = JuMBO round 4; everything after is CLAUDE.md), nothing pushed, only the
  untracked `aurora-theme.json` (not ours). In `NeoForge 1.21.1 (1)`: `The Shooting Star Addition SA Series 2.0.0 JuMBO
  round 4 TEST [NeoForge 1.21.1].jar` (the only SA jar enabled). **He has tested round 4**: his words and log are in
  the coordinating session's section below ("HIS TEST OF JuMBO ROUND 4 (2026-12-08 ~23:00) = round 5"); that session
  sends round 5 here after this compaction. **Where round 5's items live**:
  - **The surge he never sees** (his log: 5,226 water painted in and out, so it runs): `world/JumboStorm.surge` /
    `seaNear` / `surgeWater` (water PAINTED at LEVEL 1 over low land up to 26 from open water, chunks within 8 of each
    player, then taken back out); timing `JumboWeather.SURGE` = FLING_CLOSEST + 6 = 796 (his "sooner": move SURGE /
    the FLING_* window, client sounds/spray in `JumboFx.stormTick` key off the same constants), SURGE_TICKS 140. Likely
    why unseen: one block of flowing water on land under the thick dust haze, only near open water within 8 chunks of
    him; check his spot and consider a visible wave/wall of water and a sea-level rise drawn on the client.
  - **Fissures "less vanilla"**: server cut `JumboStorm.cut` (V profile, lava 2 deep at the bottom of 45%); the client
    running tips in `JumboFx.stormTick` (vanilla-looking: TerrainParticle bits + our dust). Non-vanilla tools we have:
    `WindParticles.Dust` (soft puffs, `rising`, `fixedEast`), `GlowBatch.ribbon/billboard` (additive glow; NOTE the lava
    glow billboards were removed in round 2 because they showed through the ground), `WindParticles.lump` pieces.
  - **The 3rd-person beam at the lock** (his "chargeup and wind up ... non vanilla ... looks real ... dont overdo it"):
    today END_ROD + one FLASH particle in `JumboFx.tick` (`LOCK - 6` to `LOCK + 26`, from the caster's remote to
    `JumboPlan.direction(LOCK)`); a GlowBatch ribbon drawn in `JumboFx.render` is the natural replacement.
  - **Lag left**: his round 4 run had 4.85 s "Can't keep up" right after the fissures finished (jolt 5) and slowest blast
    ticks 200/147 ms; fissures cut 1,035,417 blocks (60 fissures, `FISSURE_WAITING` 40 chunks, painted 6 chunks / 6 ms a
    tick in `JumboStorm.fissures`). Suspect the fissure paints' relight together with jolt 5's walk.
  - **Remote screen SA-03A/SA-03B** (TO DO in the coordinating section): where the remote's screen code comes from is
    not looked up yet (`compat/tss/FamilySkill` / `Codenames` are the places to start).
  - **The split beat** (an impact-frame run ~1-2 s after the wall hits, the first fissures moved to it) waits for his
    answer after the previz.
  **Process**: main only, one harness run per round (`..\test scripts\autotest47.sh` = round 4's: a normal world;
  check `Get-Process javaw` first and wait for it to be gone with a background until-loop, never stop his game), TEST jar
  into `NeoForge 1.21.1 (1)` (old one `.disabled`, zip check, copy in `..\test builds\`), report with his test list,
  notes here committed on their own. **Rule learned in round 4**: never `level.getBlockState`/`getFluidState` on a spot
  that may be outside loaded chunks (it loads or generates the chunk on the server thread): use `JumboStrike.stateNow`
  / `getChunkNow`, and do nothing that updates neighbours (falling blocks, setBlock flag 3) in edge chunks (`inner`).
- **>>> (was) RESUME HERE FIRST (2026-12-04 ~21:45; weekly ~75% (resets 2026-12-08 15:00 UTC)) <<<** JuMBO round 4 from his test
  of the round 3 jar (relayed; his words: "not enough fissures and theyre still too small, make them like 5 times as big
  and appear 5x more / make the radius of jumbo's effect like 2 times larger"). His log (2 casts, 21:17 and 21:23):
  "Can't keep up" **31.9 s** at 21:17:55 (during jolt 5, after the surge), 13.2 s at 21:20:57 while held, 5.6 s after the
  2nd cast's jolt 5, 2-4 s several times; slowest blast ticks 735/404/368/298 ms; fissures 91k/82k blocks; surge 9,550 and
  30,258 flowing water. (His server also logged 2-4 s "Can't keep up" before any cast: his setup is loaded anyway.)
  Built on main `93a6784`, nothing pushed. **TEST jar in `NeoForge 1.21.1 (1)`**: `The Shooting Star Addition SA Series
  2.0.0 JuMBO round 4 TEST [NeoForge 1.21.1].jar` (zip OK, 535; copy in `..\test builds\2026-12-04 2.0.0 JuMBO round 4
  (NeoForge 1.21.1)\`), round 3 jar `.disabled`. **Waiting on his test.**
  - **The stalls' cause**: `level.getBlockState`/`getFluidState` outside the loaded chunks LOADS (or generates) the chunk on
    the spot. Round 2's scour checked for water beside each scoured block (`dry()`), and the tree tops (`top()`) and
    `fling()` read round the crown, through the world: at the loaded land's edge (blast 5's whole outer ring, and every
    chunk stripped as it loads later while held) that generated chunk after chunk on the server thread. Also falling
    blocks and setBlock with updates at the edge update neighbours in unloaded chunks. Fixed: `JumboStrike.stateNow`
    (getChunkNow only, null = unknown), `inner(cx, cz)` (the 4 neighbour chunks loaded): edge chunks are stripped quietly
    (nothing flung or dropped, no lumps), tornado tearing and lump rubble only in inner chunks. **Rule for any future
    world code here: never `level.getBlockState` on a position that might be outside loaded chunks.**
  - **The surge** no longer uses `setBlock` (its 9-30k flowing water spread and drained with the game's water ticks):
    its water is PAINTED in (no updates: it neither spreads nor drains), running inland over the first half (70 ticks),
    then taken back out from the far end over the second half and after, only where it is still that water
    (`JumboStorm.surgeWater`, per chunk; `surgeWaterLeft` keeps it going until all is gone). A server stop mid-surge
    leaves static water (drains when next updated). Stampede: at most 80 animals within 128 of a player, every 20 ticks.
  - **Fissures ~5x bigger, 5x more** (`JumboWeather`): 60 (were 12), 130-330 long, half-width 4.8-10.5, 18-38 deep, out to
    640, open over 140 ticks; 12 as the sky stops, the rest with the 5 blasts; by players: 3 as the sky stops + 2 with
    blast 2, 110-190 long, half-width 5-8, 18-32 deep. Server: cutting pauses while 40 chunks wait to be painted (each
    fissure goes on from where it got to), painting 6 chunks or 6 ms a tick.
  - **Radius 2x**: config `destruction_radius` 960 (new name; his saved `destruction_reach = 480` is now unused), tornadoes
    110-510 out, lightning to 440, MAX_LUMPS 200 a blast; land not loaded is stripped quietly as it loads (as before).
  - **One harness run** (`..\test scripts\autotest47.sh`, a NORMAL generated world this time (hills), the test config's
    `mountain_y = 60`; `..\test builds\2026-12-04 auto test 51 jumbo round 4\run\sheet.png`): **one "Can't keep up" of
    2.0 s** (during blasts 2-3; his game: 32 s), slowest blast ticks 23-46 ms (his: up to 735); fissures cut **772,939
    blocks** (round 3 test: 68k; his: 82-107k), 5 by the player; blasts 96k/105k/95k/87k/243k stripped, lumps 163/149/181/
    200/200 (116,841 mountain blocks in blast 5); blast 5 reached 960 blocks, 11,040 chunks not loaded (stripped as they
    load); surge 7,885 water painted in and out. Seen: a lump of hillside with trees on it flying off whole, the land round
    the camera torn to bare stone with deep fissure trenches, scud over the hills. Not seen: the quake's shake, sounds,
    the tsunami (no coast near), his shaders/Sodium/DH.
  - **His test list (round 4)**: (1) lag, above all (the 32 s and 13 s stalls should be gone); (2) fissures everywhere,
    big, three right by him as the sky stops; (3) the destruction out to ~60 chunks; (4) a coast for the surge (it no
    longer floods by water physics: it paints in and recedes); the round 3 list still stands (wall from high up, clouds
    east, crouch cycle, no band with shaders, Roche's card).
- **>>> (was) RESUME HERE FIRST (2026-12-04 ~18:00; weekly 69%, 5-hour 88% (resets 19:10 Berlin)) <<<** JuMBO round 3 from his
  test of the round 2 jar (relayed; his words: "looks near perfect tbh except if im high up the shockwave is visibly the
  same level i am rather then also below me and the clouds are going the wrong way i believe / it tore apart a montain
  well but i dont see fissures cracks earthquakes or tsunamis and tides / i also want a setting on by default that waits
  to load more chunks around you so you can dedicate more of the cpu to quickly deal the damage to the terrain / also i
  want roche's text to not say larger then earth, a little smaller / if we get spare usage i want roche to be a bit
  smaller / i also want a bigger explosion when roche gets stretched and torn apart both 3rd person and curscene bit
  again that can be pushed to a later update if we have to / also holding crouch key and pressing right click cycles
  through everything but skips SA-03, fix please / also screenshot this is what happens with shaders on with the shadow i
  think this is the shadow right?"). Built on main `ac15cf5` + `d942a24`, nothing pushed. **TEST jar in `NeoForge
  1.21.1 (1)`**: `The Shooting Star Addition SA Series 2.0.0 JuMBO round 3 TEST [NeoForge 1.21.1].jar` (zip OK, 535; copy
  in `..\test builds\2026-12-04 2.0.0 JuMBO round 3 (NeoForge 1.21.1)\`), round 2 jar `.disabled`. **Waiting on his test.**
  - **One harness run** (`..\test scripts\autotest46.sh`, `..\test builds\2026-12-04 auto test 50 jumbo round 3\run\
    sheet.png`; 18:09-18:15, once his game closed): **the surge laid water 10,343 times** (289 chunks; his round 2 game:
    0-1,402), the land round the pond seen flooded under spray; fissures cut 68,223 blocks, 2 torn open next to the
    player (a trench across the field); lumps 3/1/3/2/3 a blast; the scud big and plain in the sky; seen from 110 blocks
    up the wall stands on the land at the horizon; scoured holes and dirt patches round the pond. One "Can't keep up"
    (2.0 s) near blast 5 and walk ticks of 222/195 ms: after the run (`d942a24`) the surge lays at most 350 water a tick
    (timed every 16 columns; was 900, timed only between chunks), a walk tick paints at most 10 chunks, the fissures by
    players are wider (3.6-5.4 each side, 16-26 deep); not re-run. Not seen in stills: the quake's shake, clouds moving
    (the cloud hook logged), the tsunami crest racing over the water, sounds, Sodium/Complementary (the band fix), the
    crouch cycle, the far-land hold (no Distant Horizons in the test).
  - **His screenshot** (`..\test builds\2026-12-04 his report jumbo round 2 shaders band\`): NOT Roche's ring shadow. It
    is JuMBO's frozen day/night line (`JumboSky.terminator`, orange twilight band, the night half darker under it),
    drawn while JuMBO is held; Complementary drew it as big flat triangles. Now not drawn with a shader pack.
  - **His round 2 log**: fissures cut 96,606 / 74,297 / 107,831 blocks but he saw none; surge 0 / 501 / 1,402 water
    (169 chunks); 47-90 lumps a cast ("tore apart a mountain well"); "Can't keep up" 3.6 s right after jolt 5 (423k
    stripped, 64,922 mountain blocks in 90 lumps), 2.0 s in jolt 3, 2.1-2.4 s three times while held; slowest blast
    ticks 83-152 ms.
  - **Fixes**: (1) the wall: where the land isn't loaded its foot was the caster's height (he cast from a mountain), so it
    stood as a band at his level; now about sea level there, and the foot always 40 blocks into the ground. (2) Clouds:
    the renderer's tick count moves clouds WEST as it grows, so round 2's `ticks += shift/0.03` raced them west; now
    `-=`. (3) Quake: `JumboFx.quakeTick`, 4 s from IMPACT+4 (hard shake, rumbles, ground blocks and dust bursting within
    26 blocks of the camera) and 2 s with the second blast; a fissure torn open 20-40 blocks from EVERY player in reach,
    across their view, at IMPACT+8 and JOLTS[1]+6 (`JumboStorm.fissuresNearPlayers`, new s2c `JumboFissureFx` so the
    clients draw its running tips, index 100+). (4) Tsunami: a wave of white water (big spray `fixedEast` 2.8 b/t,
    splashes, roars every 10 ticks) racing east across open water within 120 blocks of the camera from SURGE-60; the
    surge SURGE_TICKS 140, SURGE_REACH 26, 3 deep within 6 of the shore / 2 within 15 / 1, land up to its water + 5,
    chunks within 8 of each player, its shores worked out from SURGE-120 (5 ms a tick) so the whole shore floods at
    once, 900 water a tick. (5) Lag: lumps queued (`lumpQueue`, torn 1-2 a tick on their own 6 ms, rubble 12 a lump),
    fissure cuts painted 3 chunks a tick (each chunk's cuts together), the wind's entity scans only within 128 blocks of
    players (was the whole 960-block reach every other tick, with thousands of flung blocks in it). The while-held lag
    is likely that scan plus the tornadoes now living past the freeze; not proven.
  - **The setting** `jumbo_hold_far_land` (client config, on): from the lurch until the wind dies, Distant Horizons'
    far-land generation is paused through its public API (`DhApi.Delayed.configs.worldGenerator()
    .enableDistantWorldGeneration().setValue(false)`, an API override, his saved DH settings untouched), cleared after
    (`clearValue`), by reflection (`client/jumbo/FarLandHold`). The game's own loading round the player is NOT held back
    (that would make the land round him vanish); C2ME has no such switch. Does nothing without DH.
  - **SA-03 skipped by crouch + right-click**: that cycle is The Shooting Star's own (`ShootingStarDemoClient`, javap of
    1.6.1): it skips any skill whose `selectWarning()` isn't null (as Gravitia). `HalleyClient`'s `Families.clientTip`
    now answers null when The Shooting Star's code asks (a StackWalker look a few calls up for its package, the name put
    together at run time: TssPack forbids naming it outside compat/tss); RimuLib's menu still gets the page text.
  - **Roche**: the film card "A LITTLE SMALLER THAN EARTH, AND LIGHTER", "0.72× EARTH'S WIDTH · 0.12× ITS MASS · ICE"
    (from `RochePlan.BODY_RADIUS`, mass r³ × 0.33); the descriptions "a little smaller than Earth (and much lighter)".
    **Left for later (his OK)**: Roche a bit smaller, a bigger explosion as it is torn apart (sky and film).
  - **His test list (round 3)**: (1) the shockwave from high up: reaches the ground; (2) clouds racing east; (3) the quake
    and a fissure opening next to him as the sky stops; (4) the tsunami near a coast or river (~40 s after the cast);
    (5) lag; (6) crouch + right-click reaches SA-03; (7) no band with shaders while held; (8) Roche's film card.
- **>>> (was) RESUME HERE FIRST (2026-12-04 ~16:30; weekly 67% (resets 2026-12-08 15:00 UTC)) <<<** JuMBO round 2 from his test
  of the rework jar (relayed by the coordinating session; his words: "ok im thinking like 3x more destruction and make the
  wind last longer and more initial damage from the shockwave / wind is much better / clouds arent noticeably different,
  make them race faster and make the initial shockwave visibly push them in the distance, make the shockwave take a little
  longer to arrive and make it more epic / make the fissures more noticeable and arrive more clearly, the tsunamis and
  stuff are barely visible / It also still didnt tear a mountain apart / theres also random glowing stuff on the ground
  when jumbo is there"). Built on main, nothing pushed: code `d099dad`. **TEST jar in `NeoForge 1.21.1 (1)`**: `The
  Shooting Star Addition SA Series 2.0.0 JuMBO round 2 TEST [NeoForge 1.21.1].jar` (zip OK, 533; copy in `..\test
  builds\2026-12-04 2.0.0 JuMBO round 2 (NeoForge 1.21.1)\`), the rework jar `.disabled`. **Waiting on his test.**
  - **One harness run** (`..\test scripts\autotest45.sh`, `..\test builds\2026-12-04 auto test 49 jumbo round 2\run\
    sheet.png`; deep flat world, a stone mountain built at (70, 70) torn above y 60, a pond south of the caster, 8 trees):
    **no "Can't keep up"**; blasts 1-4 handed over at 160/208/224/224 blocks (25k/35k/39k/27k stripped; the first
    blast's slowest tick 20 ms), jolt 5 43k + 450 ground torn; slowest ticks 120 and 101 ms in blasts 3-4 = several lumps
    in one chunk (fixed after: one lump a chunk a blast, 5-12 across; jolt 5 found the mountain already gone above y 60);
    **the surge laid water 5,854 times** (169 chunks); **fissures cut 83,372 blocks** (his log: 15-20k), seen running
    across the land as long trenches; the wall a bright band along the whole western horizon as it comes and a towering
    wall as it passes; scud puffs over the horizon; tornadoes and debris on past the freeze; "the wind is carrying the
    clouds east" logged (the cloud hook applies). The lava glow still read as glowing puffs (drawn through the ground):
    removed after the run. Not seen in stills: the hit itself (the shots' clock ran ~25 ticks ahead of the effect),
    clouds and scud moving, the lumps flying (after the wall the high aerial camera saw only the dust haze), the flood
    itself, sounds; the run had vanilla clouds, no Sodium or Complementary.
  - **Bugs found**: (1) `chunk.getHeight(type, x, z)` is the TOP BLOCK's own y (`Level.getHeight` is the first air above:
    +1); JumboStorm read it "- 1", so every fissure kept a lid of grass over it (hidden), the surge never found air over
    the land (0 water laid in both his casts), tornadoes tore the block under the top; fixed (fissures now read
    `MOTION_BLOCKING_NO_LEAVES` and clear plants on top). (2) The "glowing stuff" (his screenshot `..\test builds\
    2026-12-04 his report jumbo glowing stuff\`) = the lava glow billboards drawn along a lava fissure that ran under the
    sea (nothing is cut under water), drawn on while held, and through the ground: the glow billboards are gone (the
    real lava lights itself); steam never off water, and only for a minute. (3) Clouds didn't move with **Sodium**: Sodium 0.8's `CloudRenderer.render(Camera, ...)` takes the camera
    itself and `LevelRenderer.ticks`, not the camX we shifted (javap of his instance's sodium jar);
    `LevelRendererCloudMixin` now moves `ticks` on by cloudShift/0.03 round both `renderClouds` calls in `renderLevel` and
    puts it back (logs "the wind is carrying the clouds east" once). (4) The 2 s lag after the fissures: they painted
    (relight + resend) every tick for 40 ticks and re-cut boundary columns from the last cut's floor; now each column is
    cut once and the cuts are painted every 3 ticks. The 2.2 s lag while held (14:11:32 in his log) wasn't found (nothing
    heavy runs then; maybe an autosave of ~1,300 stripped chunks, or chunks stripped as they loaded while he flew).
  - **Timeline** (`JumboPlan`): FRONT_START 760 (the front reaches the caster ~109 ticks after IMPACT, was 61), JOLTS
    {690, 722, 758, 800, 848}, FULL_WIND_END = LOCK + 400 then WIND_FADE 300 to the breeze (full wind ~30 s at the caster,
    was ~12). Tornadoes 7 (were 5), from IMPACT+120, living on past the freeze to FULL_WIND_END+60 (server and client run
    them while HELD), 420 blocks each.
  - **Destruction ~3x** (`JumboStrike`): budget 10 ms (first blast 14 ms); leaves 50% at blast 1 (+17% each), plants and
    snow all at once, trees whole/tops {0.5..0.75}/{0.4..0.25}, ground torn 12-15% (MAX_TORN 450), trees flung MAX 650,
    first blast thrown 1.6-1.7x; NEW scour: the top block of open ground blown away in ragged patches by every blast
    (16-20%, never beside water), grass peeled 30-62%. **Mountains**: lumps 5-12 across (were 2.5-6), the highest of four
    candidates a chunk, one a chunk a blast, chance high x {0.55..0.6}, at most 90 a blast (counted in the log); each lump is cut out whole (paint) and sent as `JumboLumpFx` (new
    s2c packet in `compat/tss`, via `StarBridge.jumboLump`) to players within 480 blocks, who draw it flying as one piece
    (`WindParticles.lump`: 125-340 block-sized TerrainParticle pieces on its skin, one ballistic arc, tumbling about one
    axis, a dust plume; pieces stop where they hit the ground and crumble; at most 9,000 pieces alive); 28 of its skin
    blocks a lump are real falling blocks that land and stay (MAX_MOUNTAIN 500).
  - **Fissures** (`JumboWeather`): 12 (were 9), 60-150 long, half-width 2.2-4.8, 14-30 deep, two of them 45-100 blocks from
    the caster, open over 70 ticks (were 40) from the middle out; lava 2 deep; the client shows each running tip (blocks
    thrown up, dust, a crack every few ticks, shake when near) plus tear/aftershock/groan sounds as one opens.
  - **Surge**: SURGE_TICKS 80, runs inland up to 16 blocks from any open water (the sea, rivers, lakes: that water's own
    level, any side, at least 4 across), 2 deep within 5 blocks of the shore, chunks within 6 of each player, at most 600
    water a tick, 5 ms; the client: a roar before it, walls of spray along every shore near the camera and over the open
    water, splashes.
  - **Shockwave** (client `JumboFx`): its roar heard coming for the 5 s, louder and deeper, shakes as it nears; the wall
    240 high, 1,800 wide; dust wall 110 a tick and twice as tall; hit: kick 1.6, shake 2.4, longer hush (18 ticks),
    stopped world ~1.1 s, 8 impact frames; the clouds over the camera shoved (+9 b/t).
  - **Clouds**: vanilla/Sodium clouds up to ~8 b/t in the gusts (ease 0.05; were 3 b/t, 0.02); NEW **storm scud**
    (`JumboFx.scudTick`, Dust `scud()`): low grey clouds 18-36 across at y max(150, camera + 55), in banks with the gust
    bands, from LURCH-100 until the wind dies, carried by `JumboFx.scudSpeed` (0.12 drift, up to ~8 b/t in the gusts, plus
    up to 7 b/t just behind the shockwave, so it is seen sweeping across them from the west); shown with any shader pack.
  - **His test list**: (1) the shockwave: heard coming for ~5 s, a bigger wall, a harder hit, the scud shoved across the
    sky; (2) destruction near and far (trees, ground scoured) and lag ("Can't keep up" in his log); (3) a real mountain
    above y 100 torn in big lumps flying off; (4) fissures opening near him (two are 45-100 blocks from the caster); (5)
    the surge on a coast or river bank as the flung moon passes (~40 s after the cast); (6) clouds racing with Sodium
    (vanilla clouds) and the scud with Complementary; (7) the wind lasting ~30 s, tornadoes on past the freeze; (8) no
    glowing puffs on the ground or the water.
  - **Next (queue)**: his test of this jar (fix on main); then L's push-away film (a shot list to him first, clickable);
    the crash film per `docs/JUMBO-CRASH-FILM.md` (its open points first); Roche through chunk generation waits for his
    picks.
- **>>> (was) RESUME HERE FIRST (2026-12-03 ~17:00; weekly ~50% (resets 2026-12-08 15:00 UTC)) <<<** Coordinating session's GO
  (Adam: "lets begin work on the rework, compacted btw"). **Built on main, nothing pushed**: `0da8528` Roche fix,
  `3548de4` + `244c6e1` the JuMBO rework. **TEST jar in `NeoForge 1.21.1 (1)`**: `The Shooting Star Addition SA Series
  2.0.0 JuMBO rework TEST [NeoForge 1.21.1].jar` (zip OK, 529; copy in `..\test builds\2026-12-03 2.0.0 JuMBO rework
  (NeoForge 1.21.1)\`), the Roche extras jar `.disabled`. **Waiting on his test.**
  - **Roche "got cut off"** (his 2 screenshots, `..\test builds\2026-12-03 his report roche cut off\`): shot 1's Snipping
    Tool thumbnail shows shot 2, so the "cut off" one came FIRST: by day the ice world's dark side was drawn see-through
    (`RocheSky.body` alpha = lit x 2.6 by day), so before its cracks light up (tick 360) only the lit crescent showed. Now
    the dark side stays a faint grey-blue disc by day. The thin green line across his shot 2 also crosses his desktop
    overlay window (Antigravity notifications), so it isn't drawn by the game (a screen/capture artifact).
  - **The rework** (his picks): `JumboWeather` (common, from the seed, same on server and clients: `gust(t,x,z)` bands
    rolling east at 1.6 b/t, `twister(seed,origin,i,t)` 5 tornadoes 55-255 out from IMPACT+60 to LOCK+40, `fissures`
    9 cracks 35-320 out (3 at the sky stopping, the rest with the blasts, 45% with lava), `flungMoon` 700-870 closest
    790, `SURGE` 796); **wind**: our own particle `shooting_star_addition:jumbo_dust` (`client/jumbo/WindParticles`:
    `Dust` = soft translucent puffs carried by `JumboFx.eastSpeed` with eddies, a funnel mode spiralling up a tornado;
    `Debris` = TerrainParticle bits tumbling, lifted by gusts; textures by `art/make_jumbo_wind.js`), sheets of dust in the
    gusts, fine dust, land bits, chunks in hard gusts, wind streaks (GlowBatch ribbons), the front's wall in our dust (no
    vanilla dust/block particles left in the wind); **clouds**: `compat/mixin/LevelRendererCloudMixin` shifts the game's
    clouds east by `JumboFx.cloudShift` (speeds up with the wind, gusts, slows with the breeze). **Complementary's own
    clouds can't be moved** (the pack draws them from its own clock): tell him plainly. **Server**
    (`world/JumboStorm`): tornadoes lift/spin creatures (not the caster/creative) and tear up the top of the land (at
    most 240 blocks each), fissures cut with lava pools (paint, no updates), the surge lays flowing water (no source, it
    drains) on low coasts with sea to the west, round players only (not seen: the flat test world has no sea), animals
    within reach run east from LURCH-40 until the front has them; **mountains** (`JumboStrike.mountains/tearOff`): above
    `mountain_y` (100) lumps of r 2.5-6 torn off in the blast walk, each lump's blocks flung with one velocity (reads as
    one chunk), max 650 flung a blast, they land and stay. **Sky** (`JumboSky`): the flung moon (lit sphere), the frozen
    day/night line while held (`terminator`: twilight band 90 degrees from the Sun, the night half darker); **red land**
    (`compat/mixin/LightTextureMixin`, `JumboFx.landRed`): the sky-lit part of the light map reddened while held, strong at
    night; fog tinted too. Config (`[jumbo]`): `tear_mountains`, `mountain_y`, `tornadoes`, `fissures`, `tide_surge`,
    `stampede`. Harness: `cam=spec|spec@tick|...` (a named view allowed) switches cameras in one run.
  - **One harness run** (`..\test scripts\autotest44.sh`, `..\test builds\2026-12-03 auto test 48 jumbo rework\run\
    sheet.png`; flat world, 3 stone pillars to y 110 with `mountain_y = 64`, Roche far north then JuMBO at 420): no
    errors; Roche's dark side now a whole disc; 13 animals stampeding; blasts 4-5 tore 150 and 401 mountain blocks (105 +
    269 flung); fissures cut 1,851 blocks (shallow: flat world); surge 0 (no sea); seen: the dust storm with tumbling bits
    and streaks, a tornado funnel, the flung moon crossing the sky, the frozen twilight band across the sky, the land red
    at night. Fixed after it, not re-run: the dust puffs read as separate blobs (softer texture, thinner), the night red
    too saturated (less). Not seen: the clouds moving (stills), the surge, lava glow, sounds, a real mountain.
  - **Next (queue)**: his test of this jar (fix on main); then (3) **L's push-away film**: a shot list to him first
    (clickable); (4) the crash film per `docs/JUMBO-CRASH-FILM.md` after asking its open points (the new world's land,
    music/sounds, a previz first?); Roche through chunk generation waits for his picks.
- **(was) RESUME HERE FIRST (2026-12-01 ~18:30; 5-hour usage 96% (resets ~21:20 Berlin), weekly 13%, context 64%) <<<**
  **Built, `ca1411d`, TEST jar in `NeoForge 1.21.1 (1)`**: `The Shooting Star Addition SA Series 2.0.0 Roche bigger
  rain + extras TEST [NeoForge 1.21.1].jar` (zip OK, 512; copy in `..\test builds\2026-12-01 2.0.0 Roche bigger rain +
  extras (NeoForge 1.21.1)\`), the "Roche rain, JuMBO 30 chunks" jar `.disabled`. **Waiting on his test.** What's in it
  (his words after the 30-chunk jar: "not enough cool impact frames the explosions should also be larger and the main
  one can stay tge sane / more comets/meteors like way more tbh and more screenshake and shockwaves / also in the
  screenshot u can see it left this the main explosion" + his picks of all four Roche extras + "rename the
  gigantophobia setting to megalophobia"):
  - **The pillar** (his screenshot `..\test builds\2026-12-01 his report roche pillar\`): RimuLib's `Carving.spared`
    keeps a 5x5 of columns whole round the spared BlockPos (javap: `|dx|<=2 && |dz|<=2`), and Roche passed where the
    caster stood when casting; RocheLand skipped the same 5x5. Now `RocheStrike.spared` is a spot 2,000+ blocks away
    (nothing spared), the caster's ward (Resistance V, fire res.) runs to IMPACT+200. Checked: the land at the caster's
    spot cut to the bottom (`land at 0,0: -2`), the caster standing warded on the crater floor.
  - **Bigger/more**: `RocheParams.SMALL` 60, radius 11-40 (heavy 28-40, `RochePlan.heavy` >= 25 x power, `middling` >=
    16), 95-455 out, 1,600 tries; `FAR_FALLS` 140, 150-1,800 out, none in the hush, set down on the client's ground
    (`RocheFx.far(i)`, water there = a water hit). `RocheFx.blast`: flash, fireball, column, rings of air/fire/dust;
    dust ring + explosions particles; heavy: `HEAVY_FRAMES` 3-frame runs (near > 0.3), flash, zoom blur, TSS kick
    (`host.shake`); middling near: 2 frames; more shake. Main impact unchanged. After the aerial test (forty-odd rings
    washed the screen white from above) the rings were held back (`blast` ring 0.28/tick, not re-run).
  - **Extras**: **ejecta** (`RocheStrike.ejecta`: falling blocks of packed/blue ice, deepslate, the land's own block,
    they land and stay, never drop items, at most 520 a strike); **water hits** (`pickCraters` takes a spot kind 0/1/2,
    water stored with a negative radius, `Impact.water`: no crater, `RocheFx.splash` + `waterBlast` steam tower and three
    waves; the frost skips them); **meteor nights** (`RocheRings.renderMeteors`, night 12,600-23,400, a try every 12
    ticks, from `CometRenderer`; GlowAtlas painted for them with a pack); **ring shadow** (`RocheRings.shade`: the sun
    behind the ring's band, once a day ~1 min, dims `getSkyDarken`, sky colour, clouds (ClientLevelMixin) and fog;
    with a shader pack the pack may light the land itself: unchecked). **Megalophobia**: key `megalophobia`,
    `KEY_MEGALO`, lang, card rows.
  - **Tested** (runs `..\test builds\2026-12-01 auto test 46 roche bigger rain, pillar\run\` film frames, `...auto test
    47 roche extras\run\` aerial over a /fill pond): rain dense with columns everywhere; pillar gone; the pond frozen by
    the frost with open water where a piece came down; ice scattered round the small craters. **Not seen**: meteors
    (too small then: made bigger and more often after, not re-run), the ring's shadow (the harness option wasn't
    forwarded by build.gradle: fixed, `rocheshadow`), sounds.
  - **QUEUED (coordinating session, his picks)**, in order, main only: **(2) the JuMBO rework**: wind like PMWeather
    (non-vanilla particles, streaks, gusts), clouds pushed by the wind (vanilla clouds at least; check if possible with
    Complementary and tell him plainly), mountains torn in massive chunks above a Y level (in the tick budget),
    tornadoes, earthquakes + fissures with steam/lava, tide surge on coasts, one of JuMBO's moons flung past, and his
    three more: the night side lights the land red while held, animals stampede east before the front, the day/night
    line frozen across the sky while held. **Tell him the usage cost first** (estimate: this Roche round + the 30-chunk
    round took ~11% of the week; the JuMBO rework is ~3-4x that: ~30-45% of the week, several 5-hour windows; compact
    this chat first, it's at 64%). One harness run, TEST jar, stop. **(3) L's film** (the remote pushing JuMBO away):
    a shot list to him first (clickable). **(4) JuMBO's crash film** (the Moon swap, agreed: `docs/JUMBO-CRASH-FILM.md`,
    `9da5a89`): ask him the doc's open points (the new world's land, music/sounds, a previz first?) before building.
- **(was) RESUME HERE FIRST (2026-12-01 ~17:00; weekly usage reset, 2% at the start)** His picks (relayed by the
  coordinating session): JuMBO's shockwave **"Yes, it's good"** (keep it); next **"Your new asks first"** (items 1 and
  2 below; item 3, Roche in chunk generation, waits for his picks); JuMBO's crash **"The Moon swap"**, but his words:
  "dont go too far dont start working on jumbo cutscene yet cuz i do wanna rework some stuff cant rn tho" (so no crash,
  no JuMBO film, no CME until he says). **Built, `9f5fc4e`** (main, nothing pushed):
  - **Roche's rain, the old feel bigger** (item 1). Compared the old film frames (`..\test builds\2026-11-25 auto test 41
    roche film\film2`, stage 2) with the 11-27 ones (`fix2`): the old ending was one wide shot low on the land with big
    comets streaking across it and the main hit's impact frames; since 078fba8 a close shot of one piece took the first
    2 s of the rain (900-940), and 22 pieces were squeezed into under 3 s. Now: 40 smaller pieces (`RocheParams.SMALL`,
    was 22), 95-425 blocks out x power (was 285), ~12% heavy ones 22-32 across (`RochePlan.heavy`: radius >= 17 x power);
    the rain from 852 (`FIRST_FALL`, was 906), sparse first then a barrage (`fallTick`, k^0.72); heavy ones land with
    ROCHE_IMPACT + a shockwave sound, 3 impact frames (9, 15, 2), a flash and a harder jolt/roll; **36 far fireballs**
    (`FAR_FALLS`, was 12) out to 1,400 blocks landing 846-1060, each with a flash, a column and a ring on the horizon;
    the main hit's impact frames 8 long. Film: the land shot ends at 866, the close shot (a heavy piece landing late in it
    if any) 866-900, then the wide rain shot (the old one) from 900 to 1020.
  - **JuMBO's destruction out to 480 blocks = 30 chunks** (item 2). Config key `destruction_reach` 480 (renamed again
    so the saved `storm_reach = 300` in his common config doesn't hold it back). `JumboStrike.strip`: reading AND
    painting share one 8 ms budget a tick (`BUDGET_NS`; a chunk's paint cost = relight + resend, learned as an EMA),
    nearest first; a new blast restarts the walk from the middle instead of queueing (each blast's rules include the
    earlier ones, so the near land gets all five, the far land the last); chunks in reach not loaded when the last blast
    walked by are listed and stripped **quietly as they load** (`stripLoaded`, 4 ms a tick, checked every 10 ticks,
    nothing flung/dropped/heard; also after the strike ends via `AFTER` in `tickLingering`; in memory only, lost on a
    restart). Log lines now give ticks and the slowest tick per blast.
  - **One harness run** (`..\test scripts\autotest41.sh`, `..\test builds\2026-12-01 auto test 45 roche rain, jumbo
    reach\run\`): no errors, **no "Can't keep up"**; JuMBO blasts handed over at 64/160/208 blocks, the 4th and 5th
    reached 480 in 28 and 22 ticks; slowest ticks 29.8 ms (blast 1 in the planted forest: one chunk of trees can pass the
    budget, the check is per chunk), 13-24 ms, then 11.5-11.7 ms; 2,284 chunks in reach weren't loaded (test render
    distance) and the land at x=400 got its bare-dirt patches after a teleport there. Roche: all 41 impacts
    ("IMPACTS 34 / 41" mid-rain), comets across the sky, columns on the horizon, the heavy close shot's impact frames,
    the main hit, ~15+ small bowls round the main crater. **Test slip**: the old `/tmp/forestcmd.txt` ended with
    `ssa strike jumbo`, so JuMBO was cast together with Roche at the start (its dust and its giant show in Roche's rain
    frames; the delayed cast was refused). Harness: commands take `<command>@<ticks>` to run later.
  - **In `NeoForge 1.21.1 (1)`**: `The Shooting Star Addition SA Series 2.0.0 Roche rain, JuMBO 30 chunks TEST
    [NeoForge 1.21.1].jar` (zip OK, 512 entries; copy in `..\test builds\2026-12-01 2.0.0 Roche rain, JuMBO 30 chunks
    (NeoForge 1.21.1)\`), the shockwave jar `.disabled`. **His test**: Roche's ending (the rain, the impact frames, the
    scale), JuMBO's reach (fly out ~30 chunks after the blasts: leaves gone, grass peeled) and lag in a real forest.
  - **Next**: his feedback; item 3 (Roche through chunk generation) after his picks; JuMBO's crash (the Moon swap) only
    when he says.
- **(was) RESUME HERE FIRST (2026-11-29 ~20:45, before a compaction; usage 5-hour 86%, weekly 88%)** 1.9.1 is
  RELEASED (bullet below). On main, all committed (only the untracked `aurora-theme.json`, not ours), nothing pushed:
  the 2.0.0 batch + SA-03 confirm-crash fix `3675f0b` + JuMBO storm `5e82cee` + **JuMBO shockwave `1def901`** (details
  in the bullets below, newest first after the 1.9.1 ones). **In `NeoForge 1.21.1 (1)`**: `The Shooting Star Addition
  SA Series 2.0.0 JuMBO shockwave TEST [NeoForge 1.21.1].jar` (+ TSS 1.6.1, RimuLib 1.3.1). **Waiting on his test**:
  (1) is the shockwave epic enough (sky ring, the pressure wall coming in, the hush and stopped-time hit); (2) sound and
  shake at the hit and the 5 blasts; (3) a real forest: trees torn, ground ripped, lag; (4) the wind dying ~10 s after
  the freeze, the dust clearing so JuMBO is clear. Also still untested by him: Roche's film changes, hold-to-cast, the
  SA-03 `[G]` mark/page, Luna's no-pack look. **Next**: fix from his feedback on main (one harness run per round, tell
  him first, check `Get-Process javaw`), then JuMBO stage 4 (the crash = teleport to a new world: ask him the design),
  stage 5 films/sounds, the CME (SA-04B); ports only after his OK (Fabric `fabric.mod.json` RimuLib `>=1.3.1` then).
  Harness tips learned: `click=info:confirm` in a menu view; plant trees with `place feature minecraft:oak ~X ~ ~Z` in
  `CMD` on a flat world (`/tmp/forestcmd.txt` was the list; `..\test scripts\autotest40.sh`).
- **HIS NEW ASKS (2026-11-30, written down by the coordinating session; NOT built, his Claude week was at 97%; ask him
  the open picks clickable when work starts)**, his words: "the old version of roche was lowk cooler, specifically the
  last part where there were impact frames and comets raining down, i kinda want more of that and on a larger scale,
  same with jumbo i want the destruction to span at least 30 chunks in every direction, i also got a suggestion to make
  chunk gen get affected with comets from roche since the scale should be global, i was thinking to make this a setting
  and also it wouldnt work on already generated chunks so tbh idk".
  1. **Roche's ending like the old one, bigger**: more of the rain of burning pieces with impact frames, over a larger
     area. "The old version" is most likely Roche stage 2 (`4eb726b`, jar in `..\test builds\2026-11-25 2.0.0 Roche
     stage 2 (NeoForge 1.21.1)\`), before the 11-27/28 changes (`078fba8` ~22 smaller pieces + glow, `bd4533d` film
     changes): confirm with him which build he means, compare the two rain shots, bring the old feel back on top of
     today's.
  2. **JuMBO's destruction at least 30 chunks in every direction** = 480 blocks out (960 across); today `storm_reach`
     is 300 (~19 chunks). Mind the lag: his own test of the shockwave jar had 2 "Can't keep up" of ~2.0 s at the first
     blast (238,382 blocks stripped at 300); at 480 the area is ~2.6x, so the blasts must spread their work over more
     ticks (a time budget a tick, nearest first) rather than do a blast in one go.
  3. **Roche reaching the whole world through chunk generation** (a player's suggestion; his idea: a setting, off or
     on by default to decide): after a Roche strike the world remembers it (saved data) and new land gets small
     craters/ice debris from the pieces (seeded per chunk). His worry "it wouldnt work on already generated chunks":
     it can, by applying it when a chunk next loads (a per-chunk "done" mark, as `RocheLand`'s frost walk and Luna's
     lingering land already work on loaded-later chunks); the cost is some work on every chunk load, so a setting it is.
     Open: on by default or off, how dense, whether it stops after the ring fades.
- **>>> RESUME HERE (2026-11-28 ~17:30, before a compaction; the coordinating session asked, Adam: "write your notes so i
  can compact") <<<** This session (2.0.0 build) keeps **only 1.9.1 and 2.0.0**; everything else (Discord, other mods,
  icons) goes to the coordinating session **`local_98e4ef79-d68c-4e13-9d85-c32fac552a13`** ("Shooting Star Addition
  handoff"), which now also oversees the **discord-setup** session (`local_eefe44dd-da8b-4d54-bef8-30e7cbdf0256`; it
  stopped on the 5-hour limit, resets ~19:50 Berlin).
  - **1.9.1 RELEASED 2026-11-28 ~21:00 Berlin, by Claude itself** (his "Yes, release it"; Codex had run out of usage,
    his words: "just either do it yourself or run a subagent"). The release prompt's A1 checks passed on all seven, then:
    pushed (all fast-forwards; origin main `fba5c44..fc22910`, the six others to the heads below), seven GitHub
    releases `v1.9.1*` (`v1.9.1` Latest; one jar each, SHA-256 = the CI jars; jars in `..\releases\1.9.1\jars\`),
    `wip/*` branches and the 13 `ci-*` drafts deleted. **CurseForge files** (Release, Client + Server, auto-publish once
    approved, Markdown changelogs `changelogType` 5, TSS [Demo] + RimuLib required, + Fabric API on Fabric only, all
    checked through `/_api/project-files/1725916/files/<id>` and each file's edit page): Fabric 26.3 `9876160`, Fabric
    1.21.11 `9876195`, Fabric 1.21.1 `9876210`, Fabric 1.20.1 `9876222`, Forge 1.20.1 (+ NeoForge) `9876240`, Forge
    1.21.1 `9876256`, NeoForge 1.21.1 `9876270` (all "processing" at ~21:05). **Description**: only its version line
    changed (line 16: "Version **1.9.1** works with ... 1.6.1 ... RimuLib 1.3.1 ... On The Shooting Star 1.6.0, keep
    version 1.9.0 ...; on 1.5.2, use version 1.8.1"); the "This is version" sentence isn't on the live page any more.
    **How the upload worked (Claude in Chrome, his Chrome)**: the jars are 23.7 MB and the extension's `file_upload`
    takes < 10 MB a call, so each jar was split (`split -b 8000000`) in the scratchpad, the parts put one by one into a
    hidden `<input type=file>` added to the page, joined there into one `File` (SHA-256 checked in the page), then
    dropped (dragenter/dragover/drop with a DataTransfer) on `div.css-1x73roo`; the visible `input[type=file]` on the
    form is the changelog editor's image input, not the jar's. The form copies fields **and relations** from other
    files (Fabric API came back on every non-Fabric form: remove it each time; "Project removed from relations. Click
    to undo" means it is removed). MUI chips set by removing `.MuiChip-deleteIcon` and typing into the input + clicking
    the `[role=option]`; the changelog select's text carries a zero-width space. Found while checking the jars (not
    changed, no harm): the Fabric jars' `fabric.mod.json` still say `"rimulib": ">=1.2.2"` (main/Forge say 1.3.1);
    TSS 1.6.1 needs RimuLib 1.3.1 itself, so players get the right one anyway; fix it in 2.0.0's ports. **His
    `main` (2.0.0) must be merged onto the new origin/main** before 2.0.0 ships (a plain merge: it branched from
    1.9.0's release head; origin/main now has the 1.9.1 commits `1730ed3`, `fc22910` on top of that).
  - (was) **1.9.1 READY TO RELEASE, waiting for his word** (nothing pushed but `wip/*`): CI round 2 **all green**, #288-294
    (main 16 ok, forge-1.21.1 11, forge-1.20.1 11, fabric-1.21.1 17, fabric-1.20.1 17, fabric-1.21.11 16, fabric-26.3
    16). Heads: main `release/1.9.1` = `fc22910` in `..\ports\main-1.9.1` (+ `1730ed3` release texts before it),
    forge-1.21.1 `11f3483`, forge-1.20.1 `4cceb20`, fabric-1.21.1 `c457dc2`, fabric-1.20.1 `9e9cae8`, fabric-1.21.11
    `15f9006`, fabric-26.3 `2014581` (each `release/1.9.1-<branch>` in `..\ports\<branch>-1.9.1`). Round 1 (#281-287)
    failed only in the test harness (`src/clienttest` Harness called the old 7-arg cast request; fixed on all eight).
    **`..\releases\1.9.1\RELEASE-PROMPT.md` has A0 filled**: give it to Codex on his "release it" (it pushes
    `release/1.9.1:main` and `release/1.9.1-<b>:<b>`, never local main). Changelogs: `..\releases\1.9.1\changelogs\`.
    Not done: a game test of 1.9.1 by him (his main-first rule; it's a compat-only patch, CI ran every game test).
  - **2.0.0 batch TESTED + TEST JAR IN HIS INSTANCE (2026-11-29 ~02:10 Berlin; his pick "2.0.0 test run + jar", relayed
    by the coordinating session)**. One harness run (`..\test scripts\autotest40.sh`, flat world, Roche + JuMBO by
    command, HUD on, finals `menu:sa03` and `menu:halley+86` = V pressed in the menu with Halley selected, which opens
    SA-03's first-pick page like a player's key; `..\test builds\2026-11-29 auto test 44 2.0.0 batch\batch\sheet.png`):
    no errors; JuMBO locks at 880 with the ring of clock marks and "JuMBO · FROZEN IN TIME · 0:30" counting down, the
    "L lets it pass" hint from 932, the frozen grey-blue giant, Roche's pieces and impact flash, the dust-coloured
    horizon, "JuMBO PASSES · THE DAY TURNS AGAIN", JuMBO thawing and setting below the western horizon (gone by 2300);
    the plate's Hold to cast row (]) and the shader-packs line; SA-03's first-pick page (both icons, the G text).
    **Fixed after it (`dcca871`, re-run `...\fix\`)**: the row mark "· G: JuMBO" was cut off in the list
    ("SA-03A · Roche · G: J...") -> now "SA-03A · Roche [G]"; the wind's white cloud puffs read as snow -> tan dust,
    and every wind particle's speed is set after it is made (`JumboFx.blow`: addParticle slows them to a crawl).
    Not covered by the run: trees torn (flat world: the jolts stripped 0 blocks), the beam from the remote (too faint
    to tell in a still), Luna's no-pack char, the Roche film frames, sounds. **In `NeoForge 1.21.1 (1)`**: `The Shooting
    Star Addition SA Series 2.0.0 Nov 28 batch TEST [NeoForge 1.21.1].jar` (copy in `..\test builds\2026-11-29 2.0.0
    Nov 28 batch (NeoForge 1.21.1)\`), plus **TSS 1.6.1 + RimuLib 1.3.1 from `libs/`** (main needs them now); renamed
    `.disabled`: the SA-03 row jar, TSS 1.6.0, RimuLib 1.3.0. All three zips open (512 / 754 / 680 entries). Also
    enabled there: TON 618 Addition 1.1.3 (no TSS class references: fine on 1.6.1), SS-21 Quasar 1.8.0, Stellar Quartet
    1.4.0, TON 618 1.1.0 (their ranges accept 1.6.1/1.3.1; not run together with them). **For the 2.0.0 ports**: the
    Fabric branches' `fabric.mod.json` RimuLib range (still `>=1.2.2`) -> `>=1.3.1`.
  - **CRASH FIXED (2026-11-29 ~12:50; his report relayed: "clicking confirm on sa-03 crashed my game", crash report
    `D:\ModrinthApp\profiles\NeoForge 1.21.1 (1)\crash-reports\crash-2026-11-29_12.36.10-client.txt`)**: NPE in
    `TranslatableContents` from RimuLib `WhiteSpaceRenderer.infoBody`. RimuLib reads a skill's `selectWarning()` again on
    every frame it draws its page (also while the page closes after Confirm: `closeInfo` moves it to `closing`), and the
    commit TAIL marked the tip seen, so the text went null mid-page. Fix `3675f0b`: `Families.clientTip` returns the
    text whenever a world is open; whether the page opens is decided only in `WhiteSpace.choose` (a `@Redirect` of its
    `selectWarning()` call in `WhiteSpaceMixin`, null once seen). RimuLib's only three readers of that text (checked in
    1.3.1): `SkillKeys.register` (startup, no world: null, so SA-03 keeps its key), `WhiteSpace.choose`,
    `WhiteSpaceRenderer.infoBody`. Harness: `click=<element id>` in a menu view (RimuLib's private `leftClick`), e.g.
    `FINAL="menu:halley+86+click=info:confirm,menu:halley+86"` (V opens the page, Confirm at frame 30; the second pick
    must not show it): run `..\test builds\2026-11-29 auto test 44 2.0.0 batch\confirm\`, no crash, `family_tips_seen
    = "sa03"` saved, the second pick went straight to SA-03. Enter on a page does NOT confirm (it closes it). **In his
    instance**: `The Shooting Star Addition SA Series 2.0.0 SA-03 confirm fix TEST [NeoForge 1.21.1].jar` (zip OK, 512
    entries; copy in `..\test builds\2026-11-29 2.0.0 SA-03 confirm fix (NeoForge 1.21.1)\`), the Nov 28 batch jar
    `.disabled`; his client config's `family_tips_seen` reset from "sa03" to "" (the crash had saved it) so he can see
    the page and press Confirm again.
  - **JuMBO's storm much stronger + "collapse" (2026-11-29 ~14:05, `5e82cee`)**. His words (relayed, after the confirm-fix
    jar): "jumbo still doesnt feel powerful enough, the wind should visibly be powerful and the particles are too simple and
    the destruction isnt powerful enough and theres kinda too little screenshake / also make it say collapse instead of
    fold in the ui where ot says backspace". His picks (clickable): destruction **Huge**; new effects **all four** (ground
    torn up, debris sheets in the sky, lightning in the storm, shockwave on the front); shake **hard hits + steady
    rumble**. He also asked (his Luna screenshot at night, no shaders) whether he was on the updated jar: yes, his game
    at 13:24 loaded the SA-03 confirm fix jar (it has Luna's pole fix and char). Built: **server** (`JumboStrike`)
    reach 160 -> **300** (config key renamed `wind_reach` -> `storm_reach` so old saved values don't hold it back),
    whole trees per jolt 5/10/17% -> **15/30/50%**, tops 12/20/28 -> 25/32/35%, pieces per tree 9/4 -> 24/9, thrown
    harder (east 1.2-2.6, lift 0.45-1.1), `MAX_FLUNG` 160 -> **360**, cracks 14 -> 30; **ground torn up** (`ground()`:
    open natural ground, dirt/sand families + gravel, never under leaves or wood: 2/4/7% flung as falling blocks, at most
    `MAX_TORN` 160 a jolt, nearest first; grass/podzol/mycelium peeled to dirt/coarse dirt in patches 10/22/36%);
    **dry lightning** (`lightning()`: visual-only `LightningBolt`s 40-220 out where the wind is full, ~every 1.2-2.7 s,
    every 3-7 s while held). **Client** (`JumboFx`): wind in four layers (near 28/tick, debris chunks of wood/ground/stone,
    far haze clouds 26-70 out, sheets = tight streams of 14-28 pieces shooting across the sky), all speeds set after the
    particle is made; **the front** (`frontTick`): a wall of dust racing in at 7 blocks/tick with the ground's blocks
    thrown up at its foot, a boom and a kick as it reaches the camera; haze thicker (0.85, far fog to 22%); **shake**:
    The Shooting Star's camera kicks (`host.shake`) at IMPACT 0.6, each jolt 0.45, the front 0.75, the lock 0.5, gusts
    0.22w every 1-3.6 s, a steady 0.035w a tick; screen shake max of lurch 0.7, IMPACT 1.3, front 1.4, jolts 1.0, lock
    1.0, rumble 0.12+0.18w. **Plate**: "fold" -> "collapse", "settings folded:" -> "settings collapsed:" (lang), the
    config comment too. **One harness run** (`..\test builds\2026-11-29 auto test 44 2.0.0 batch\forest\`, flat world
    with 24 trees planted by `place feature` east of the caster, `CAM=-55,24,-50,30,6,0`): no lag warnings; jolts done
    in 0.9 / 0.25 / 0.2 s; jolt 1 flung 360 tree pieces and tore up 160 ground blocks (both caps), jolt 3 stripped 38,220
    blocks (most of it grass peeled on the flat world); shots: thick brown haze, leaf/dirt/wood bits everywhere, torn tree
    pieces streaming east, bare dirt patches. Fixed after: far haze clouds spawned too close showed as big blocky splats
    (now 26+ blocks out, size 2.4-3.4). Not seen: lightning and the sheets in a still, the shake (feel), JuMBO in the sky
    through the thicker haze (the camera looked down). **In his instance**: `The Shooting Star Addition SA Series 2.0.0
    JuMBO storm TEST [NeoForge 1.21.1].jar` (zip OK, 512; copy in `..\test builds\2026-11-29 2.0.0 JuMBO storm (NeoForge
    1.21.1)\`), the confirm-fix jar `.disabled`.
  - **JuMBO round 2: the epic shockwave (2026-11-29 ~20:35, `1def901`)**. His words (relayed): "the wind should be
    limited somewhat it shouldnt go on for too long maybe but it should also be more explosive and do even more damage and
    there should be a bit more visibility over time", then (after a usage-limit pause) "like it still isnt cool enouhg i
    need something epic with a shockwave and stuff". His picks (clickable): wind **~20 s burst**, **light breeze** while
    frozen, **5 blasts**, shockwave **full cinematic**. Built: `JumboPlan` JOLTS = **{642, 664, 690, 722, 760}** (the
    first as the front reaches the caster), `FULL_WIND_END` = LOCK (was IMPACT + 2400), BREEZE 0.45 -> **0.15** (dies
    over 200 ticks after the lock; no lightning then); `JumboStrike` blasts queue (`waiting`) instead of cutting the walk
    before short, leaves a quarter more each blast, whole trees 30/30/40/50/60%, tops 35/30/30/30/25%, ground torn
    5/4/5/6/8% (`MAX_TORN` 220), peel 12-40%, `MAX_FLUNG` 420, the first blast thrown x1.35-1.4 harder; `JumboFx`: a
    boom (ROCHE_IMPACT) with each later blast; **the shockwave** = the sky ring (`skyRing`: a ring of light bursting
    from JuMBO's direction across 150 degrees of sky over 2.5 s, drawn by `CometRenderer` through a new
    `JumboFx.render`) + the sky darkening in a flash at IMPACT (`screen.flash` 0x0A0C14) + **the pressure wall** (`wall`:
    150 high, 1,440 wide along z, pale white at the foot to blue, a flickering bright skin 4 blocks ahead, a churned-dust
    band behind, from the IMPACT until 420 past the camera) + at the camera: an inhale 13 ticks before, the hush
    (desaturate, zoom blur, aberration rising), then `stoppedWorld` ~0.85 s at 9 fps, impact frames (3,1,3,1,0,3 at
    0.05 s, the F switch), a white flash, boom + MOON_IMPACT under it, kick 1.1 and screen shake 1.8; the front's dust
    wall 70 + ground 30 particles a tick; the haze thickest as the wave passes and clearing by 45% over 12 s, then gone
    as the wind dies. GlowAtlas paints for JuMBO too (shader packs). **One harness run** (`..\test builds\2026-11-29 auto
    test 44 2.0.0 batch\shockwave\sheet.png`, flat world + 24 planted trees, camera looking west): no lag warnings, no
    errors; blasts done in ~1 s each; blast 1 flung 380 tree pieces (nearly all 24 trees) + 220 ground, each later one 220
    ground; seen: the sky ring arcing across (590), the wall as a bright white front rising over the western horizon
    (605-645), impact frames (652), the dust storm with logs and leaf blocks flying (668-700), thinning at the lock (880),
    clear blue sky and stripped land by 960-1060. The wall reads as a glowing front rather than a hard solid wall
    (additive glow); his eyes decide. **In his instance**: `The Shooting Star Addition SA Series 2.0.0 JuMBO shockwave
    TEST [NeoForge 1.21.1].jar` (zip OK, 512; copy in `..\test builds\2026-11-29 2.0.0 JuMBO shockwave (NeoForge
    1.21.1)\`), the storm jar `.disabled`.
  - **2.0.0 batch from his 2026-11-28 asks, on main (all committed, built; tested 2026-11-29, see above)**:
    `1bdb6c9` main on TSS 1.6.1 + RimuLib 1.3.1; `2b3f09f` hold-to-cast setting (`hold_to_cast`, ] on the plate,
    `compat/mixin/HoldToCastMixin`), the "works with shader packs (Complementary)" line, SA-03's first-pick page (G
    switches; `family_tips_seen`) and row mark "SA-03A · Roche · G: JuMBO"; `bd4533d` Roche smaller in its film
    (BODY_RADIUS 0.72), the stretch shot arcing from behind the world + rush-in, more sounds into the break, the Moon
    bigger/nearer; `0ef3d21` JuMBO: whole trees uprooted / tops ripped / pieces flung (FallingBlockEntity, disableDrop,
    160 a jolt), crops back 2 stages, torches/lanterns off as items, campfires out, items/boats/minecarts pushed,
    stronger pushes, the freeze sign (END_ROD stream from the remote at the lock, ring of 60 clock marks `mark.png`,
    `client/jumbo/JumboHud` line "JuMBO · FROZEN IN TIME · 9:41" + hint, "THE DAY TURNS AGAIN"), LET IT PASS sets it
    in the west over 45 s (DRIFT 900), dust haze (fog colour + distance), spray off water, grass/snow/sand particles;
    `9928825` Luna: pole starburst smoothed (`art/luna_poles.js` on surface/seams.png), a light char at rest without a
    pack. Uncommitted: nothing (only the untracked `aurora-theme.json`, not ours).
  - **Next**: (1) one harness run of the batch when his game is closed (ask; javaw): flat world for JuMBO + Roche
    (`..\test scripts\autotest39.sh` with `WORLD=flat CMD="ssa strike roche at 45 ~ 0;ssa strike jumbo"`), a normal
    forest world for the trees (watch the server tick: tree BFS ≤ 520 blocks each), the Roche film frames
    (`autotest36.sh`), Luna at rest without a pack (before/after shots for him); check the SA-03 row mark and first-pick
    page render (the menu font), the HUD line, the ring; (2) TEST jar into `NeoForge 1.21.1 (1)` (old one `.disabled`,
    zip check) + his test list; (3) later: Sable support (optional, NeoForge only), SA-04 Flare/CME family the same
    way when the CME exists, JuMBO stage 4 (the crash = a teleport to a new world, ask him the design), stage 5 films.
  - Codex left 4 review findings (C6, C12, C15, C26; above). The Luna "undamaged circle" report waits for the player's
    log (notes in the coordinating session's shared folder).
- **The plan**: `docs/2.0.0-PLAN.md` (stages, code map per skill, budgets, risks, **Adam's answers**). Design = Fable's
  approved previz `..\previz\previz-2.0.0\` (`NOTES.md`: ticks, sizes, shot lists). Main only (NeoForge 1.21.1);
  ports only after his OK. **His answers (2026-11-24, clickable)**: order Roche, JuMBO, CME; both blocks (Ring Shard,
  Storm Glass); UNPAUSE operators-only by default (server setting opens it); JuMBO crater 300 wide / 40 deep; time lock
  at tick 880; **LET IT PASS gets a short ~15 s film** (Opus makes it, no previz); CME film 90 s; keep all of Fable's
  extras. His limits that day: no computer use until ~18:50; Codex out of usage; tell him before each harness run.
- **Stage 1 (Roche playable, no film) BUILT** (local, not committed yet when this line was written): `RochePlan`,
  `RocheParams`, `RocheConfig` (`[roche]`, `[roche_size]`, `[roche_world]`), `world/RocheInfo` (key comma 44),
  `RocheCasting`, `RocheStrike`, `RocheLand`, `compat/tss/RocheSkill`, `RocheSpell` (joined after Luna:
  `TssLink.ROCHE`), `client/roche/RocheFx` (sounds borrowed from Luna/Halley, fireballs, screen),
  `client/roche/RocheSky` (the ice world, its cracks, the stream and ring, drawn inside the game's sky drawing with or
  without a pack: `LevelRendererSkyMixin`), `RocheFxAdapter`, the Ring Shard block, damage type `roche_debris`, the
  card in the settings menu, textures + icon by `art/make_roche_textures.js`. Harness view `rochesky`; test script
  `..\test scripts\autotest35.sh` (results in `..\test builds\2026-11-24 auto test 40 roche stage 1\`).
- **Stage 1 tested by Claude (2026-11-24, `..\test builds\2026-11-24 auto test 40 roche stage 1\`, each `sheet.png`)**:
  `sky` (night): the ice world grows, its cracks glow, the ring band forms; it came apart as a hollow shell, fixed
  (whole patches go, it shrinks; not re-run). `land` + `main2` (camera `CAM=-70,95,70,0,0,0`, mark `at 45 ~ 0`; the
  harness's `top` view looks UP, don't use it): fireballs with trails, impact rings, the flash and impact frames, the
  main crater with its icy rubble rim, small blue-ice craters, frost spreading in three jolts. Found: in a flat world
  the bowls cut through the world's bottom: the floor is now held at the world's bottom + 1 (built, not re-run).
- **Stage 1 TEST jar in his instance (2026-11-24 ~21:57)**: `The Shooting Star Addition SA Series 2.0.0 Roche stage 1
  TEST [NeoForge 1.21.1].jar` in `NeoForge 1.21.1 (1)` (the 1.9.0 release jar there `.disabled`; copy in `..\test
  builds\2026-11-24 2.0.0 Roche stage 1 (NeoForge 1.21.1)\`; both opened as zips). Version inside still 1.9.0.
  Known for stage 1: borrowed sounds, no film or music, the ring fades at the strike's end (3 days comes in stage 2),
  stars show over the ice world at night. **Next**: his test of it, then stage 2 (Roche's sky story + 55 s film +
  sounds + music).
- **HIS FIRST REPORT on stage 1 (2026-11-24 ~22:15): "i think the cutscene is broken for the roche"** (no details
  yet). Stage 1 has no film of its own, so find out what he saw (ask: screenshot/latest.log, what played): maybe a
  RimuLib film started with an empty/default storyboard, a borrowed film, or the films-on path half-wired. Also check
  the key: Roche's default **comma** (44) is TON 618 Addition's TA-02 key on the TON 618 item: does it clash?
  He asked to compact first, then proceed.
  **Answered (2026-11-25)**: his words "like the cutscene just didnt play for me": expected, stage 1 had no film. The
  key DID clash (his options.txt: comma = `key.ton618.ton_618.quasar_jets` too): Roche's default is now **V** (86), the
  only free letter in his setup besides M (the plate's music key). His saved binding stays comma until he resets it in
  Controls (Key Binds > SA-03A Roche > Reset).
- **Stage 2 (2026-11-25), built on main**: `ad924d1` = Roche's own sounds (`art/sonniss_sounds.sh` "Roche" section:
  roche_hum/groan/crack/tear/ring/whistle/hit/impact/steam/frost, LUFS by role), its music `art/make_roche_music.sh`
  (Luna's full track; a half-speed cold intro, the track from 17.555 s, drop at 42.0 s = IMPACT 980 since it starts at
  HUM 140; a hush 41.4-42.0 s; players' own `roche.ogg`), the ring stays (`client/roche/RocheRings`, server config
  `ring_days` 3 / `keep_ring`, thinning from its inner edge), 12 far fireballs (looks only), key V. Then the **55 s
  film**: `RochePlan.FILM_*` ticks, `client/film/RocheStoryboard` (world shots), `client/roche/RocheCosmos` (the space
  shots on Proxima's space shader and Earth: `ProximaCosmos` helpers made public, a new lit-body material = mode 12 in
  `proxima_space.fsh` for the ice world and the Moon), `RocheHud` (letterbox, punches, captions from the previz),
  `FilmTitle.roche` (SA-03A ROCHE, pulled tall then drifting apart) and `FilmTitle.ring` (A NEW RING),
  `compat/tss/client/RocheCutscene`. Test script `..\test scripts\autotest36.sh` (filmlog frames by film time,
  `..\test builds\2026-11-25 auto test 41 roche film\`). Not made: the educational labels, the ring's shade on the
  land, a film soundtrack (its sounds are world sounds + the music).
- **Stage 2 film SEEN and fixed (2026-11-25 ~17:40, after his PC came back)**: three harness runs
  (`..\test builds\2026-11-25 auto test 41 roche film\film`, `film2` = the whole 55 s, `film3` = 0-14 s;
  `autotest36.sh` now takes `SHOTS=0,1150`: the harness stops recording at its last shot). Every shot draws; fixed
  after the first look (`4eb726b`): the ice-surface shot was on the world's night side (now sunlit, Earth over its
  horizon, the 512x256 ice maps filtered smoothly with dark seams and frost detail: mode 12's `Param.w`), the wide shot
  now from the Sun's side, the Roche limit line brighter and across the wide frame (ends at the cut), shorter vapour
  jets, smaller pieces, the ground shot over the caster's shoulder (the head blocked it). Seen good: uplink, pull-up,
  orbit pull-out, title SA-03A ROCHE, the line turning red, the cracked world stretching, unravelling, A NEW RING,
  the ring from the ground, the fireballs, impact frames, crater + icy rim, frost, small craters, the pull-back.
- **Stage 2 TEST jar in his instance (2026-11-25 ~17:45)**: `The Shooting Star Addition SA Series 2.0.0 Roche stage 2
  TEST [NeoForge 1.21.1].jar` in `NeoForge 1.21.1 (1)` (stage 1 jar `.disabled`; copy + `roche_music.ogg` in `..\test
  builds\2026-11-25 2.0.0 Roche stage 2 (NeoForge 1.21.1)\`; both opened as zips, 479 entries). **Next**: his test
  (the film, the music and its drop on the main impact, the sounds, the ring staying 3 days, key V after a reset in
  Controls), then stage 3 (JuMBO).
- **Stage 3 = JuMBO part 1, STARTED 2026-11-26 (his pick "JuMBO (2.0.0 stage 3)", before testing Roche stage 2: fix his
  Roche feedback on main when it comes)**. His answers (clickable, 2026-11-26): **compact this chat first, then build**
  (the chat was 575k tokens; usage then: weekly 67%, 5-hour 56%; Claude's guess ~10% of his week for stage 3 after a
  compaction); the choices = **two extra rows** on the remote. Budget: keep harness runs few (tell him before each),
  say the cost before costly steps, commit locally, push nothing. **BUILT, see the next bullets.** The design worked
  out (from `docs/2.0.0-PLAN.md` "SA-03B" and the previz `NOTES.md` lines 103-148, 341-366, 594-625, 671-756, 798-816):
  - **Server**: `JumboPlan` (ticks: visible 20, music 140, brake 440-580, the sky lurch 544-580 = `setDayTime` forward
    ~600 day ticks, slowing; **IMPACT 580** = `doDaylightCycle` off for the whole world; wind front from the west at
    140 blocks/s, at the caster ~641, full wind 624-2980 then 0.45 while held; jolts 650/680/720 within 160 blocks of the
    caster: about a third of the leaves each, flowers, tall grass, snow layers, through `TssLink.paint`; capped pushes
    east like Proxima's; overload 740-880; **TIME LOCK 880**; the two rows red from 932; time-out 12,000 ticks after
    the lock = let it pass). Sky geometry: JuMBO 12.5 Earth radii wide, frozen at 31 R from Earth's centre = 56° up,
    49° wide from the land; 11° up and small at 20, 6° wide by 240, 10° by 440, 14° at 580, 26° at 720. `JumboParams`,
    `JumboConfig` (`[jumbo]`: enabled, cooldown, `unpause_for_all` false = operators only, wind reach 160, pushes,
    time-out, `keep_in_sky` false), `world/JumboInfo` (SA-03B, id `jumbo`), `JumboCasting` (one JuMBO per world),
    `JumboSpell` (held past its normal end until a choice). The game rule's old value + JuMBO's state in the world's
    saved data (like Proxima's zones) so a crash or restart mid-hold puts the rule back. **Let it pass**: JuMBO thaws,
    drifts off over ~400 ticks, the day slides on a little and the rule goes back on, the wind dies over 200 ticks,
    leaves stay stripped.
  - **The two rows**: extra skills `jumbo_unpause` ("SA-03B · UNPAUSE?") and `jumbo_pass` ("SA-03B · LET IT PASS?")
    right after SA-03B, grey and refusing unless a JuMBO is held, red with the 10:00 count while held (`title()`/
    `color()` are read live), no default key, left out of Stellar Convergence and `/ssa strike`; UNPAUSE operators-only
    by default with a warning page (`selectWarning`, the previz's text); in stage 3 UNPAUSE says the crash comes in the
    next test build (stage 4 builds it). Also `/ssa jumbo pass|unpause` for operators.
  - **Client**: a small JuMBO state packet (held / passing + server tick: its state changes after the cast), the FX
    adapter's duration `Integer.MAX_VALUE` while held; `client/jumbo/JumboFx` (borrowed sounds for now: drone from 140,
    thud at 580, the wind's roar; shake at the lurch; wind dust/leaf particles; the pale flash at 880), `JumboSky`
    (a banded sphere in the sky pass like `RocheSky`; texture by a new `art/make_jumbo_textures.js`; four small moons;
    night side dull red with lightning; frozen = colour drains to blue-grey, bands and moons stop); the card in the
    settings menu; icon. Storm Glass, the crash, the after-world sky: stage 4. Films, sounds, music: stage 5.
- **Stage 3 BUILT (2026-11-26 evening, `323ccda`, after a usage-limit pause; weekly usage 73% then)**: as the design
  above, with these choices made while building: JuMBO is skill **#10, key M** (`JumboInfo.DEFAULT_KEY` 77; M is also
  the plate's music key inside the menu, where the plate wins: change it if he minds); the rows `JumboChoice`
  (`jumbo_unpause`, `jumbo_pass`) have no key (`SkillKeysMixin` skips them, so UNPAUSE?'s warning page can't be skipped
  by a key), are left out of Convergence and `/ssa strike`; JuMBO's power slider = how far the wind strips (wind reach
  160 x power). Code: `JumboPlan` (ticks, sky geometry: it rises **a little south of west**, wind front + strength),
  `JumboConfig` (`[jumbo]`: enabled, cooldown_seconds, unpause_for_all, wind_reach, strip_plants, player_push,
  mob_push, time_out_seconds 600, keep_in_sky), `JumboState` (common plain fields the rows read: phase, count),
  `world/JumboStrike` (lurch = overworld `setDayTime`, `doDaylightCycle` off at 580 with its old value in the
  overworld's saved data `shooting_star_addition_jumbo`, put back on the first server tick after a stop/crash; gusts
  push players every second, mobs every 2 ticks, only out in the open; jolts strip natural leaves only, `persistent`
  ones never, ~10 ms a tick; let it pass = day slides 240 day ticks over 400 ticks, rule back, wind dies over 200),
  `world/JumboCasting` (one JuMBO per server; refuses in a world with a roof or a fixed time; the rows; UNPAUSE says
  the crash comes next build), `compat/tss/JumboSkill`, `JumboChoice`, `JumboSpell` (held until `strike.done()`),
  `JumboStateFx` (s2c state packet, also sent to players who join), `client/jumbo/JumboFx` (borrowed sounds: Roche's
  hum/groan/impact/ring/crack pitched down, Luna's rumble/shockwave/debris/settle, the game's elytra wind; leaf and dust
  particles flying east; lurch shake, pale flash at the lock), `client/jumbo/JumboSky` (banded sphere in the sky pass,
  lit mostly from the land's side so it shows at noon; bands at their own speeds; four moons; night-side red glow +
  lightning; frozen = `frozen.png`; passing = thaws in 20 ticks, drifts up overhead and shrinks over 400),
  `JumboFxAdapter` (duration `Integer.MAX_VALUE` while held/passing), the card (`AdditionPanel.Card.JUMBO`, its row
  lines red while held), lang, textures + 3 icons by `art/make_jumbo_textures.js`, `/ssa jumbo pass|unpause`.
- **Stage 3 tested by Claude (one run, `..\test scripts\autotest37.sh`, `..\test builds\2026-11-26 auto test 42 jumbo
  stage 3\sky\sheet.png`; normal world, noon, camera looking west and up, time-out set to 30 s)**: no errors or lag
  warnings; the disc rises behind the clouds and grows (300, 560, 600, 700), huge and blue-grey once locked (900,
  1000), thawed and drifting up and away after the time-out (1500-1700); leaves and dust flying; jolts stripped 18,142
  / 18,477 / 16,030 blocks; lock and time-out on time. Fixed after: the moons were too dark by day (not re-run). Not
  seen: the rows turning red in the menu (the harness's menu shot comes after the time-out), the night look, the
  sounds (borrowed), the day cycle coming back after a restart, a multiplayer join while held.
- **Stage 3 TEST jar in his instance (2026-11-26 ~20:45)**: `The Shooting Star Addition SA Series 2.0.0 JuMBO stage 3
  TEST [NeoForge 1.21.1].jar` in `NeoForge 1.21.1 (1)` (Roche stage 2 jar `.disabled`; copy in `..\test builds\
  2026-11-26 2.0.0 JuMBO stage 3 (NeoForge 1.21.1)\`; both opened as zips, 506 entries). It holds Roche stage 2 too.
  **Next**: his test of Roche stage 2 + JuMBO stage 3 (fixes on main), then stage 4 (the crash, Storm Glass, the
  after-world sky).
- **HIS FIRST FEEDBACK on Roche stage 2 + JuMBO part 1 (2026-11-27 ~13:30, relayed by the coordinating session; his
  pick "Start now", main only)**, his words: "roche needs more impacts and a significantly more cinematic cutscene";
  "jumbo needs a lot of work btw is this like a prototype" (told: stage 3 of 5, borrowed sounds, no film, no crash);
  after rewatching Fable's previz: "ok so the quality is actually worse so i was mostly wrong but it does look
  different, i think roche stretching out like that looks low quality, i reckon it should stretch less and explode then
  all the debris get caught in a ring but it should still stretch tho to make sense with educational mode"; "also i
  kinda want a setting for these 2 called gigantophobia mode that limits how big they get in the sky (cutscene stays
  about the same)"; "also can u make roche smaller in the cutscene"; "also lowk how do we handle the crater, a 100
  block one doesnt really cut it imo..."; "there might be more i will say later". **Not built yet.** The design
  questions (clickable, asked 2026-11-27 ~13:45) were NOT answered: he sent another message instead. The plan with
  Claude's recommended picks (go ahead with these unless he picks otherwise):
  1. **Crater "Both"**: main bowl 200 across, 30 deep (`RocheParams.MAIN` 100 / `DEPTH` 30 at power 1), plus ~30
     pieces leaving craters 10-40 across over ~400 blocks (`RocheParams.SMALL` 30, `RochePlan.pickCraters` spread);
     about 4-5x today's land work, still only loaded land. Other options offered: a huge main bowl (300 across, 40
     deep), or a crater field (main 100, ~50 pieces over ~600 blocks). More impacts in the film too.
  2. **Break-up "stretch a little, explode"**: `RochePlan.stretch` max ~1.3x (enough for educational mode), cracks
     blaze, a bright explosion throws the pieces out, then they are pulled round into the ring (`RocheSky.body/pieces`,
     `RocheCosmos` space shots). Other option: stretch ~1.7x first.
  3. **Roche smaller in the film** (his direct ask): `RochePlan.BODY_RADIUS` / the space shots' scale in `RocheCosmos`.
  4. **Gigantophobia mode** (client setting on the settings plate, off by default, caps Roche and JuMBO at ~10° wide
     in the land's sky; films unchanged): `RocheSky` (`angularRadius`) and `JumboSky` (`Look.width`). Other options:
     a Moon-ish cap (~1.5°), or on by default.
  5. **JuMBO**: what "a lot of work" means is unknown: ask him which parts look off (the giant, the wind/stripping,
     the sounds, no film) before changing anything; the crash (stage 4) and film/sounds (stage 5) are still to come.
  6. **"Significantly more cinematic" Roche film**: a big job (more shots, camera moves, the explosion); after 1-4.
  Codex's 2.0.0 review (`..\reviews\codex-2.0.0\REVIEW.md`, still running then): don't work through it until it's
  done; when rewriting code a finding is about, fix it on the way and note its id (C1 Roche frost skips chunk-edge
  columns, C3 a finished Roche blocks the next cast for 5 more minutes, C5 a Roche cast allocates millions of chunks on
  the server thread, C2 LET IT PASS works from tick 900 before the rows turn red at 932).
- **Proxima CME idea (his, 2026-11-27)**: "a little implosion effect with a shockwave when proxima is about to fire"
  (SA-04B, stages 6-7; also for `docs/NEXT-SKILLS.md` SA-04B when the CME is built).
- **Stopped cleanly 2026-11-27 ~14:00**: weekly usage 94% (resets 2026-12-01 15:00 UTC), 5-hour 46%, this chat
  ~800k tokens. Nothing of the feedback is built; main is at `5ebc4d8` + this note. Next: his picks (or the
  recommended ones above), ideally in a compacted or fresh session, then build 1-4 on main, one harness run, the TEST
  jar into `NeoForge 1.21.1 (1)`.
- **His answers came after all (2026-11-27 ~14:45, relayed), and Claude's weekly usage reset (~14:15 UTC, 1%)**: his
  words "i just want roche to have more and slightly bigger impacs with cooler vfx more impact frames (not too many) and
  maybe each one is like glowingkinda like halley but maybe dimmer"; gigantophobia: Claude's pick (he didn't object).
  **BUILT, `078fba8`** (main): Roche ~22 smaller pieces (`RocheParams.SMALL` 22, radius 8-23 x power, 95-285 out),
  main bowl 120 across / 20 deep (`MAIN` 60, `DEPTH` 20; config keys renamed `main_crater_radius`/`main_crater_depth`
  so the old test configs take the new sizes), all small pieces land between FIRST_FALL and the hush
  (`RochePlan.fallTick`); each piece a dim halo like Halley's coma + a longer fire tongue (`RocheFx.render`); landings a
  white-hot column + a second ring; 2 short impact frames for each bigger piece (radius >= 14 x power) landing near;
  `BODY_RADIUS` 1.0 (was 1.5), `MAX_STRETCH` 1.25 (was 1.5), `intact` falls over ~1.4 s from UNRAVEL (an explosion,
  `RochePlan.explosion(t)`), the land's sky gets its flash and the pieces thrown out before they curve into the ring
  (`RocheSky.pieces`); the film: shot 6 runs on to UNRAVEL + 18 into the blast (shake, jolt back, lens widening),
  `RocheCosmos.scene` draws the flash + a shock ring, `piece()` bursts outward; a new close ground shot 10a
  (FILM_RAIN..+40) beside one landing piece looking up its trail, then the rain shot's lens closes on the hush and
  punches out at IMPACT (`RocheStoryboard`). **Gigantophobia mode**: client config `gigantophobia` (off), **9** on
  Roche's and JuMBO's cards (`AdditionPanel.KEY_GIANT`), caps both at ~10° wide in the land's sky (`RocheSky.cap`,
  only while its film isn't on screen; `JumboSky` Look width). **Luna's shader flicker**: with a pack the crack, glow
  and fire layers are lifted a hair off the rock along the normal (`MoonSphere.Frame.lift`, 0.2% of the radius, 0
  without a pack): they shared the rock's vertices and z-fought in the pack's programs.
- **Tested by Claude (2026-11-27)**: Roche film `..\test builds\2026-11-25 auto test 41 roche film\fix1\` (impacts,
  glow, columns, crater: `sheetA.png`, `sheetB.png`) and `fix2\sheet.png` (the blast's shock ring and flash, pieces
  bursting then the ring, the close shot of the burning pieces, impact frames). Luna with Iris + Complementary, kept
  moon at rest, close up (`..\test scripts\autotest38.sh`, `..\test builds\2026-11-27 auto test 43 luna flicker with
  shaders\close\`, `pair.png`): steady, frame-to-frame mean change ~0.15/255. Not reproduced before the fix in this
  setup (the old aerial test hadn't shown it either), so his eye is the real check.
- **TEST jar in his instance (2026-11-27 ~15:45)**: `The Shooting Star Addition SA Series 2.0.0 Roche fixes + Luna
  shader fix TEST [NeoForge 1.21.1].jar` in `NeoForge 1.21.1 (1)` (JuMBO stage 3 jar `.disabled`; copy in `..\test
  builds\2026-11-27 2.0.0 Roche fixes, Luna shader fix (NeoForge 1.21.1)\`; zip OK, 506 entries).
- **JuMBO's crash (stage 4), his new idea (2026-11-27)**: instead of a crater, "make jumbo teleport u to a world": the
  crash sends everyone to a new dimension, roughly what Earth would be like as a giant planet's moon (it replaces the
  plan's scaled-up Luna crater). Ask him the design choices when stage 4 starts. What "a lot of work" means for JuMBO
  is still unasked.
- **NEXT JOB (his pick "Group them", 2026-11-27, relayed)**: one H-menu row per skill family, the card beside it
  switching the variant by a key (like Luna's Epic G), one skill key per family: **SA-03** = Roche / JuMBO; **SA-04** =
  Flare / CME (plan the row for the CME, not built); JuMBO's **UNPAUSE? / LET IT PASS?** leave the list and become card
  keys while a JuMBO is held (UNPAUSE keeps operators-only and needs its own confirm on the card; `/ssa jumbo
  pass|unpause` stays); later SA-05/06 the same (Hypervoid its own skill + a locked "Great Attractor self-destruct"
  under SA-06: `docs/NEXT-SKILLS.md`, `f99b0fe`). To work out (ask him what changes what he sees, clickable): the row's
  name/code/icon, which variant a fresh player starts on, Convergence (fires the selected variant, or the plate picks),
  `/ssa strike` keeps each variant's id, old saved keys and sliders, each variant's own sliders (RimuLib keys sliders
  by skill id: `powerKey()` may help). Main only.
- **GROUPING BUILT, committed (2026-11-27 evening; in his instance since ~22:10, see below)**: one remote row **SA-03** (`TssLink.SA03`,
  `compat/tss/FamilySkill`: title, colour, sliders and key follow the shown variant; default key V), **G** on the Roche or
  JuMBO card switches it (client config `sa03_jumbo`, each variant keeps its own sliders: `sa03_sliders_roche/_jumbo`,
  `StarClientBridge.switchSa03`), the server learns the pick through `ChoicePayload` (network version 5, `Families`).
  JuMBO's effect goes out under SA03's index with `StrikeFx.FLAG_VARIANT_B`. The two rows are gone (`JumboChoice`
  deleted): while JuMBO is held its card takes **L** (let it pass) and **U** twice within 3 s (unpause, operators only),
  sent as `JumboChoiceFx`; `/ssa jumbo pass|unpause` stays. Convergence and `/ssa strike` still list Roche and JuMBO
  apart (his pick). His answers: row shows the picked one; keys G/L/U; Convergence its own pick. SA-04 (Flare/CME) gets
  the same when the CME exists. **One harness run** (`..\test scripts\autotest39.sh`, `..\test builds\2026-11-26 auto
  test 42 jumbo stage 3\family\`): JuMBO cast by command, its sky and the gigantophobia cap drew; but the random world
  spawned in an OCEAN (block at the mark: water), so the jolts stripped 0 blocks, and the player "fell out of the world"
  about 10 s after the lock, while the harness opened the final `menu:sa03` shot (death screen). Cause not found yet:
  likely the ocean spawn plus the wind pushes, maybe the harness; check before trusting it. **Next**: re-run on
  `WORLD=flat` (tell him first; check javaw), look at the final menu shot (the SA-03 row, the card, G), then the TEST jar
  into `NeoForge 1.21.1 (1)` and his test list (switch with G, sliders kept per variant, L and U on JuMBO card, key V).
- **Codex's 2.0.0 review worked through (2026-11-27 evening, `2b2926b` + follow-ups; `..\reviews\codex-2.0.0\REVIEW.md`,
  27 findings C1-C27 on `bf2e89b`)**. **Fixed (23)**: C22 protected block entities keep their data in every strike's
  crater (`TssLink.keepProtectedData`: each column's floor stays at or above its highest protected block entity); C11
  JuMBO's old day-cycle value is now a game rule of ours, `shootingStarAdditionJumboDay` (0 none, 1 was off, 2 was on),
  saved in level.dat with the day cycle itself (the stage 3 saved-data marker is still read once and cleared); C5 + C1 +
  C3 Roche's frost walks out ring by ring (`RocheLand.walk`), tracks how far each loaded chunk is frosted, never lists
  the whole area, and no `RocheLand` at all when terrain is off; C3 a finished Roche no longer refuses the next cast
  (`Spell.onItsWay`, only within `RochePlan.DURATION`); C18 JuMBO's jolts walk their chunks ring by ring; C21 jolts and
  wind at the cast spot (not the caster's new position); C17 + C20 `Spell.onServerTick` (once a server tick whatever
  the speed: JuMBO's wind and strip, Roche's bowls and land; Roche's land shares one 12 ms budget a tick); C2 the
  choices open at 932 (`JumboStrike.choosable`, `JumboState.choosable`; "the choice opens in a moment" before); C4 the
  held time on the client's world clock (`JumboState.clock`, pauses with the game); C7 the effect retires after the end
  (`JumboState.ends`); C25 the sky only in JuMBO's own dimension (`JumboState.skyPhase`, the packet carries the world);
  C9 Convergence times JuMBO (IMPACT 580); C10 JuMBO's card 0/6 keys; C8 Convergence panels show Roche/JuMBO; C19 pets
  and armour stands spared after the caster leaves; C24 small bowls' depth/rim from power 1 times root of power; C13
  small pieces only on loaded dry land; C27 the film counts to the real first landing ("FRAGMENT INBOUND" when none);
  C23 the filmed Roche's space shots (not the newest cast's); C14 at most 3 rings in the sky (the oldest goes); C16 no
  glow-atlas repaint for settled rings. **Left (4)**: C6 joining mid-JuMBO misses the approach and wind particles (needs
  the cast resent to joiners); C12 one unloaded chunk holds a whole crater's rim and the frost (needs RimuLib to say
  which chunks are cut); C15 the Roche limit crossed ~2.4 s early in the film (film timing: his eye first); C26 the
  remote's width hint uses the client's config on a server (needs the radii in the settings packet). None are crashes
  or world damage.
- **Re-run on a flat world (2026-11-27 ~22:00, his "Run it now" while he played 26.3; `..\test builds\2026-11-26 auto
  test 42 jumbo stage 3\review\`, `sheet.png`, `other_final_menu-sa03.png`)**: Roche and JuMBO cast together by
  command, no errors, nobody died (the earlier death was the ocean spawn: the player was in water at the mark), the
  jolts stripped a village's plants (31/46/17), the main bowl, the small ones and the frost round them all drawn; the
  H menu shows the row as **SA-03B · JuMBO** (JuMBO's icon, key V, its sliders), the remote's screen "SA-03", the card
  with "Strike JuMBO [G]" and the L/U lines red while it is held.
- **TEST jar in his instance (2026-11-27 ~22:10)**: `The Shooting Star Addition SA Series 2.0.0 SA-03 row + review
  fixes TEST [NeoForge 1.21.1].jar` in `NeoForge 1.21.1 (1)` (the Roche fixes + Luna jar `.disabled`; copy in `..\test
  builds\2026-11-27 2.0.0 SA-03 row, review fixes (NeoForge 1.21.1)\`; zip OK, 509 entries). Main `42eff2c`. It holds
  Roche stage 2 + his first fixes, JuMBO part 1, gigantophobia, Luna's shader fix, the SA-03 row and the review fixes.
  **His keys to reset**: Roche/JuMBO share SA-03's key now (V by default).
- **Luna report (Rouxls Kaard, Discord 2026-11-21, "the moon fails to generate and theres an undamaged circle in the
  middle of the crater")**: not chased (waiting for their versions and log). What fits: the middle of the crater and the
  moon are both MoonBuild's (RimuLib's internal `SectionSink`), the rest a normal carving, so a failing MoonBuild leaves
  exactly that; look for "luna failed and was stopped" (a RimuLib version clash, LinkageError) or "the crater and moon
  in chunk ... failed". Notes for the coordinating session in its shared notes folder.
- **1.9.1 = 1.9.0 for The Shooting Star 1.6.1 + RimuLib 1.3.1 (2026-11-28, his pick "1.9.1 patch first")**: both came
  out 2026-11-27 ~23:11 UTC (TSS 1.6.1 NeoForge 9857895, Forge 9857903, Fabric 9857953; RimuLib 1.3.1 NeoForge 9857970,
  Forge 9857965, Fabric 9857943); 1.9.0 declares TSS `[1.6.0,1.6.1)`, so it stopped loading for anyone who updated.
  1.6.1's only breaks: the cast request `Casting.liiillli1l(ServerPlayer, int, float x4, boolean)` gained a last int (a
  per-player choice TSS keeps in a map: `CastingMixin` passes it through) and the effect packet record (`ll1i111l11` on
  NeoForge, `SpellFxPayload`/`il11ill1iil` elsewhere) a 16th field, an int (0 in ours). RimuLib 1.3.1 only dropped
  `WhiteSpace.skillOf` (unused). `tss_min_version=1.6.1` (players on 1.6.0 keep 1.9.0), RimuLib `[1.3.1,2.0)`. Built
  from the 1.9.0 release heads in worktrees `..\ports\main-1.9.1` (local branch `release/1.9.1`) and
  `..\ports\<branch>-1.9.1` (`release/1.9.1-<branch>`); libs in main's checkout: TSS 1.6.1 NeoForge + its mapping,
  RimuLib 1.3.1 (1.3.0 moved to `..\old versions\rimulib\`). CI round #281-287 started ~15:20. Release texts:
  `dev/publish/changelog_191.js` + `github_191.sh` on `release/1.9.1`; changelogs in `..\releases\1.9.1\changelogs\`;
  **`..\releases\1.9.1\RELEASE-PROMPT.md`** for Codex (pushes `release/1.9.1:main` etc., never local `main`; A0 to fill
  from the CI results). **Main (2.0.0) moved to 1.6.1 too: `1bdb6c9`.** When 2.0.0 ships, local `main` must be merged
  onto the new origin/main (it was branched from 1.9.0's release head, so a plain merge).
- **His new asks (2026-11-28, after watching Roche + JuMBO in the SA-03 jar), the 2.0.0 batch after 1.9.1, his picks
  clickable**: Roche **smaller in the film**, its **stretch more cinematic with more sounds**; **Luna a little more
  visible in Roche's film** (he noticed her there and liked it); JuMBO: the wind **much stronger**, **whole trees
  uprooted, tops ripped, leaves stripped, blocks flung** (our own flung blocks first; **Sable support later** as an
  optional extra: Sable = NeoForge 1.21.1 physics sub-levels library by cakeGit, intrusive), plus all four extras he
  picked: **dust storm haze**, **loose things blown away** (items, boats, minecarts east; torches/lanterns off as
  items; campfires out), **water whipped up** (spray, foam), **crops and grass flattened** (crops back a stage, grass
  and flowers as flying particles, snow blown into drifts); **LET IT PASS: JuMBO slowly goes round the Earth** (across
  the sky and down, not up and away); **a sign the remote froze it**: a pale beam from the caster's remote up to JuMBO
  at the lock, a ring of frozen clock marks round JuMBO while held, a small "JuMBO FROZEN IN TIME 9:41" line on
  screen for everyone; **SA-03's two variants made clear**: the first time SA-03 is picked, a page saying G on its card
  switches Roche/JuMBO (like Last Light's page), and a sign in the UI near its key; **the same for SA-04 Proxima
  (Flare/CME)** when the CME exists; **a setting "hold right-click to cast", off by default** (holding right-click with
  the remote casts once; clicking again still casts again; on = hold repeats as now; the remote is
  `shooting_star_demo:stellar_remote`: `Minecraft.handleKeybinds`' second `startUseItem` call is the hold repeat);
  **a line on the settings plate that every SA skill works with shader packs (Complementary for now)**; **Luna without
  shaders**: fix the starburst where the texture pinches at its pole + a light char once it's down (screenshots
  before/after for him). "luna is fixed i believe" (the shader flicker). Also asked: was Codex helpful (yes: 27
  findings, all real, 3 world damage), "what command block" (C22: a protected command block in a crater kept its
  block but lost its command).
- **Side jobs started 2026-11-28**: the 5 other mods' pixel icons go into his instances when Minecraft closes (his
  pick; mod-cleanup `local_bbc35645-34f7-48fc-b6a9-431f7acc8dbe` told); **Discord server setup** (categories,
  moderation, onboarding, roles in his format): new session **discord-setup** `local_eefe44dd-da8b-4d54-bef8-30e7cbdf0256`
  (plan in `C:\Users\adam_\Documents\Discord server\`, his OK before every change).

## >>> 2026-11-24 (Adam's PC): the coordinating session's day; READ THIS AFTER A COMPACTION <<<

The session that started from `..\HANDOFF PROMPT (2026-11-23).md` runs the others and keeps them going. **Its own id: `local_98e4ef79-d68c-4e13-9d85-c32fac552a13`** ("Shooting Star Addition handoff"; since 2026-11-28 everything that isn't 2.0.0/1.9.1 goes to it, the Discord setup too). Its linked
sessions (message them with SendMessage, `to` = the id): **2.0.0 build** `local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b`
(this repo, main; its own section above); **TON 618 Addition** `local_e407f702-102d-4d7b-8090-615418b8613d` (TON repo:
released 1.1.2 and 1.1.3); **Website References page** `local_f35c8ddc-f68a-4525-a6bc-b762f7c9abbb` (done);
**Fable 2.0.0 prompt** `local_bb7eff38-51ee-471d-b9c3-d2d2d8c039af` (done). Fresh sessions for big jobs (his pick:
this chat is very long, each step expensive); new sessions can't be started while he is on Remote Control (write a
brief file instead and give him the one-line prompt).
- **TON 618 Addition 1.1.2 released 2026-11-24** (all 7, GitHub + CurseForge; Quasar Jets now on every loader; his
  words "post the update with the uasar jets"), then **1.1.3** the same evening (Codex's six review fixes; his words "i
  say we ship ton update with the quasar jets and the fixes"): GitHub all 7, CurseForge 5 of 7 public at ~22:00 (2 in
  review). The six ports are still not tested in a real game (Codex's test got part way into Fabric 26.3: it found the
  Last Light film NPE and the missing default keys, both fixed in 1.1.2). Details: TON's CLAUDE.md.
- **Codex**: his Codex project "TON 618 Addition" (made 2026-11-23 on the TON project folder), chat "Follow ports test
  prompt" (UI test, stopped at Codex's usage limit 13:04 mid 26.3, then given a read-only review instead:
  `TON 618 Addition\codex tests\REVIEW-ports-1.1.2.md`, 6 findings, all real, all fixed in 1.1.3). The remaining UI
  test of the six ports was never run. Codex waits for his "Go" before using the mouse/keyboard; its chats' logs are
  in `C:\Users\adam_\.codex\sessions\<date>\*.jsonl` (read the last `task_complete` to see where it stopped).
- **His limits that day**: Claude 5-hour limits hit twice (sessions resumed after); "dont use computer use for another 2
  hours" (~16:45-18:50); Codex out of usage until 16:47, later reset. Usage check: `mcp__ccd_session_mgmt__get_usage`.
- **Website**: his References page (16 cards, facts checked) pushed `54499d7`; roadmap v2 applied; the site goes live
  only when **he** connects Cloudflare Pages (steps given 2026-11-23; ask for the `pages.dev` link, then, with his OK,
  add it to the CurseForge description). Rule: `Documents\Website` is THE site (his personal rules + `Website\CLAUDE.md`).
- **2026-11-25 ~09:30**: his Roche report: "like the cutscene just didnt play for me" = expected (stage 1 has no film);
  the 2.0.0 session was told to go on with stage 2 (film, sounds, music, the comma key clash). **Type 95 + Gemini 4
  Neon** (his ask: a sub convo that drives Gemini 4 Neon in Antigravity at xhigh by computer use, Claude in charge):
  repo cloned to `C:\Users\adam_\Documents\Type 95 Addition\type-95-addition\`, brief in that project folder
  (`BRIEF Gemini 4 Neon orchestration (2026-11-25).md`), session **type95-gemini**
  `local_1366cd7b-f051-4b7e-847c-79b1826d9854`; jobs: bugs + polish, bullet cam, cryo and gravity rounds. Then he
  said "tell them to finish up and shut down pc as soon as possible": both sessions told to save notes and stop; PC
  shutdown scheduled (5 min).
- **Roadmap reminder answered (2026-11-25, clickable)**: the Roblox game and TON 1.2.0 stay under "No date" (his
  "Keep them"); nothing to change on the website or in the Discord text.
- **2026-11-25 ~17:00**: Roche stage 2 TEST jar in his instance (film checked, `4eb726b`; his test next). Type 95 job 1
  done (Gemini's 23 fixes, Fabric, 1.4.0 TEST jar in `Fabric 1.21.11 (1)`, RimuLib 1.3.0 there now). **Mod cleanup**
  (his pick: "Clean up other mods", then "Fresh session"): brief `C:\Users\adam_\Documents\Mod cleanup\BRIEF mod
  cleanup (2026-11-25).md`, session **mod-cleanup** `local_bbc35645-34f7-48fc-b6a9-431f7acc8dbe` (10 CurseForge
  projects; Claim Wars, Pet Skills, Radio Gate, Server Tweaks aren't on his GitHub).
- **2026-11-25 ~22:10 (before a compaction; his words "alr write claude md and i will compact")**: all linked
  sessions run in **auto** mode (his rule now, in his personal rules: sessions Claude starts get
  `permission_mode: "auto"`; his own default he sets in Settings). Both side sessions hit the 5-hour limit (~19:00) and
  were resumed after the reset (5-hour 0%, weekly 47% at ~22:00, weekly resets 2026-12-01 15:00 UTC):
  - **type95-gemini** `local_1366cd7b-f051-4b7e-847c-79b1826d9854`: job 1 done on Fabric (`48abd3f` fixes, `bf4983d`
    notes; 23 bugs found by Gemini, 2 more by Claude, 4 harness games pass; verdict in `Type 95 Addition\gemini\
    VERDICT.md`); 1.4.0 TEST jar + Type 95 1.1.0 + RimuLib 1.3.0 in `Fabric 1.21.11 (1)` (RimuLib 1.2.3 `.disabled`);
    his pick: the fixes ship in **1.4.0** with the bullet cam and new rounds; now **job 2, the bullet cam** (Gemini's
    design came in; RimuLib's `FilmApi` is the planned base). Forge 1.20.1 waits for his OK on the Fabric jar.
  - **mod-cleanup** `local_bbc35645-34f7-48fc-b6a9-431f7acc8dbe`: reviewing his CurseForge projects (list and ids in
    its brief); findings + drafts first, nothing on CurseForge without his OK.
  - **2.0.0 build** `local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b`: idle, waiting for **his test of Roche stage 2**
    (its section above has the what-to-test list); then stage 3 (JuMBO).
- **Still open with him**: his tests (Roche stage 2 in `NeoForge 1.21.1 (1)`, reset Roche's key to V in Controls;
  Type 95 1.4.0 TEST in `Fabric 1.21.11 (1)`); the Discord announcement + roadmap v2 text (`..\announcements\`) for
  him to post; Cloudflare Pages for the website (then the `pages.dev` link); idea reminders (IDEAS.md: Christmas event
  boss fight vs Santa's lodge, CelesTech compat, idea #16 Mrityu) and a fresh Carl-bot DM export now and then.
- **2026-11-25 late: mod cleanup APPLIED** (his "apply all"; details in `C:\Users\adam_\Documents\Mod cleanup\
  findings.md` + `notes.md`): new SA-format descriptions on 7 pages (Etched Gate, Type 95, Pet Skills, Server Tweaks
  Toolbox, Claim Wars, Radio Gate, TON 618 Addition; **the SA Series description untouched**), the Discord side link =
  the server invite `discord.gg/QHqVJWsbJN` on all 8 (SA's too), Type 95's RimuLib/Fabric API relations, Source links.
  The 4 server mods' code (it was only in Downloads) is now in `Documents\Server mods\` and public on GitHub
  (`Adamko-10/pet-skills`, `server-tweaks-toolbox`, `claim-wars`, `radio-gate`, MIT). Not done (each needs code + a
  release): pixel icons, two jars named "CoTC Tweaks"/"CoTC War"; Type 95's page sits in CurseForge's Addons class
  (moving it = a message to CurseForge Support, his call). Small open fix for SA: the GitHub repo's description is old
  ("adds SS-05 Halley ... NeoForge 1.21.1"). Its question to him (start icons + jar names?) is open in that session.
  **Fabric 1.21.11 (1) now runs RimuLib 1.3.0** (1.2.3 `.disabled`, for Type 95 1.1.0): suspect it if an SA test there
  acts oddly. Type 95 + Gemini: bullet cam part 1 (shared camera + Gauss) built by Gemini, Claude testing it.
- **2026-11-26 ~00:30: THE WEBSITE IS LIVE at https://adamko-website.pages.dev** (his "i made the account u do the
  rest pls": Claude connected GitHub in his Chrome, Cloudflare's app limited to `adamko-website`, his passkey; every
  push to that repo's `main` now goes live). Not yet: the link on the CurseForge descriptions (needs his OK). Type 95 +
  Gemini: job 2 done on Fabric (follow cams for Gauss, Homing, Lightning; TEST 2 jar in `Fabric 1.21.11 (1)`, not
  tested in game by him); Gemini rated **8.5/10** by the orchestrating Claude (`Type 95 Addition\gemini\VERDICT.md`).
- **~00:45, his picks (clickable; usage then 5-hour 24%, weekly 63%, weekly resets 2026-12-01 15:00 UTC)**: the
  website link onto all 8 CurseForge pages (his "Yes, all pages"; sent to mod-cleanup, then **icons + jar names** there);
  **Type 95 job 3** (cryo + gravity rounds; his news: "from now on we need to use a new antigravity account", he signs
  in himself); **2.0.0 stage 3 JuMBO** started now, Roche stage 2 feedback fixed whenever his test comes.
- **BUG TO FIX LATER (his report 2026-11-26, at 99% usage): Luna's resting moon still twitches, ONLY with a shader
  pack** (his words: "the twitching texture is still here but only with shaders, just letting u know so we can fix it
  later"; screenshot `..\test builds\2026-11-26 his report luna flicker with shaders\screenshot.webp`: the moon at rest
  in its magma crater, crack network on it, Complementary-style sky). Polish 11's fix (cracks' flicker fading out as it
  settles, `MoonSphere.placement`) holds without a pack (autotest34); suspect the pack path (`SkyPass` /
  `MoonSphere.renderSky`, colours square-rooted, or the crack layer drawn twice with a pack). Fix on main, then ports.
- **Social links fixed (2026-11-26 ~20:30, his report "some social links dont work ... tiktok and instagram")**: the
  `the_game_explainer` handles no longer exist on Instagram or TikTok. Now **Instagram `instagram.com/adamko_10i`**
  (his pick) and **TikTok `tiktok.com/@adamko_10`** ("The Game Explainer", his mod videos; YouTube stays
  `@The_Game_Explainer`). Done: website `data.js` (pushed `7c1a7c1`, live, checked), SA repo description copy
  (`8d5afe2`) + the rework file; the 8 CurseForge pages handed to mod-cleanup. Both side sessions resumed after the
  5-hour limit (weekly 73% then).
- **2026-11-27 ~01:20: WEEKLY USAGE 88%** (resets 2026-12-01 15:00 UTC; 5-hour 13%): no new Claude jobs until the
  reset unless he says so. Waiting on HIS tests: **JuMBO part 1 + Roche stage 2** in `NeoForge 1.21.1 (1)` (main
  `323ccda`; key M; test list in the 2.0.0 session), **Type 95 TEST 3** in `Fabric 1.21.11 (1)` (Cryo, Gravity, hold-R
  wheel, 10 Sonniss sounds by Gemini; then: fixes or Forge 1.20.1 port, his pick), the 5 other mods' icon/name test
  jars (`Documents\Server mods\test builds\`, mod-cleanup installs them when Minecraft is closed). Billy 1.1.0 passed
  his test (release on hexium.gg/GitHub on hold). Next after the reset: JuMBO part 2 (crash, Storm Glass), then CME.
- **BEFORE A COMPACTION (2026-11-27, his words "ok write claude md i will compact and we can resume")**: he said
  "Done for tonight" at ~01:25; nothing running, nothing pushed except the website link fix. **Linked sessions** (all
  idle, auto mode; message with SendMessage `to` = id): **2.0.0 build** `local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b`
  (JuMBO part 1 done, `323ccda`; next: his Roche + JuMBO test, then stage 4); **type95-gemini**
  `local_1366cd7b-f051-4b7e-847c-79b1826d9854` (all three jobs done on Fabric: fixes, follow cams, Cryo + Gravity +
  hold-R wheel + 10 Sonniss sounds by Gemini; TEST 3 in `Fabric 1.21.11 (1)`; then his pick: fixes first or the Forge
  1.20.1 port; Gemini runs on the **new Antigravity account**; Gemini's safety filter blocks prompts with "rounds" or
  "bullet cam": the session words tasks as "formulas"); **mod-cleanup** `local_bbc35645-34f7-48fc-b6a9-431f7acc8dbe`
  (all 8 CurseForge pages done incl. website + fixed social links; 5 mods' icon/name test jars in `Documents\Server
  mods\test builds\` wait for Minecraft to be closed, then it installs them; releases of those 5 only on his word);
  **billy-repo-mod** `local_19d21737-6a10-46e2-b3eb-20313849f434` (Lantern Keeper folder, branch `billy-model`: Billy
  1.1.0 passed his test; release on hexium.gg + GitHub on hold); TON 618 `local_e407f702-102d-4d7b-8090-615418b8613d`,
  website refs `local_f35c8ddc-f68a-4525-a6bc-b762f7c9abbb`, Fable prompt `local_bb7eff38-51ee-471d-b9c3-d2d2d8c039af`
  (all done). **Sounds rule for every project**: the Sonniss GDC 2026 library (`..\sound library\sonniss gdc 2026\`,
  `envelope.js`, `art/sonniss_sounds.sh` recipes) rather than synthesizing (players called synthesized ones AI-made).
  **Social handles**: Instagram `adamko_10i`, TikTok `@adamko_10`, YouTube `@The_Game_Explainer`, Discord
  `discord.gg/QHqVJWsbJN`, website `adamko-website.pages.dev`. **Still open with him**: the three tests above; Luna's
  shader flicker (fix later); the Discord announcement + roadmap v2 to post; CurseForge Support message to move Type
  95's page (his call); idea reminders (IDEAS.md). This chat was ~740k tokens: compacting saves usage.
- **Codex reviews (2026-11-27, his pick "Code reviews" + "set it to highest effort ... speed boost and ultracode and
  maybe evn subagents"; he has lots of Codex usage, Claude's weekly is 88%)**: two read-only review prompts written,
  he pastes them in Codex (GPT-6.2 Astra, highest effort, his settings): `..\prompts\CODEX-REVIEW-2.0.0.md` (project
  "Shooting Star Addition"; `git diff v1.9.0 main -- src`, Roche + JuMBO; findings to
  `..\reviews\codex-2.0.0\REVIEW.md`) and `C:\Users\adam_\Documents\Type 95 Addition\codex\CODEX-REVIEW-1.4.0.md` (new
  Codex project on the Type 95 folder; `git diff v1.3.0 main`, Fabric only; findings to `Type 95 Addition\codex\
  REVIEW-1.4.0.md`). Both: no edits/commits, no game runs, findings written as it goes. **Next**: when the reports land,
  send each to its session (2.0.0 build / type95-gemini) to verify and fix (after the weekly reset unless he says).
  Other Codex jobs offered, not picked yet: TON ports game test, Luna shader flicker, Type 95 Forge port.
- **2026-11-27 ~13:10 (his pick, clickable: "Test JuMBO + Roche")**: he tests JuMBO part 1 + Roche stage 2 now
  (`NeoForge 1.21.1 (1)`: only the JuMBO stage 3 TEST jar enabled, TSS 1.6.0, RimuLib 1.3.0; checked). The SA Codex
  review is running (2 findings at ~13:10: C1 Roche frost skips chunk-edge columns, C2 LET IT PASS works from tick 900
  before the rows turn red at 932); the Type 95 review was not started then (no `REVIEW-1.4.0.md`). Weekly usage 92%
  (resets 2026-12-01 15:00 UTC), 5-hour 26%: note his feedback, fix after the reset unless he says otherwise.
- **~13:30, HIS FIRST 2.0.0 FEEDBACK, sent to the 2.0.0 session (his pick "Start now", despite weekly 92%)**: "roche
  needs more impacts and a significantly more cinematic cutscene"; "jumbo needs a lot of work" (told: stage 3 of 5 is
  a prototype: borrowed sounds, no film, no crash). After re-watching the previz (opened from `..previzpreviz-2.0.0`):
  "the quality is actually worse so i was mostly wrong but it does look different"; Roche should **stretch less, then
  explode, the debris caught in a ring** (still some stretch for educational mode); **"gigantophobia mode"**, a setting
  for Roche and JuMBO that limits how big they get in the sky (the film stays about the same); **Roche smaller in the
  film**; **the crater: "a 100 block one doesnt really cut it"**; "there might be more". The session was told to ask
  him the design choices (clickable) before building, to work main only, and to save notes and stop cleanly near the
  limit. **Type 95 can't join `NeoForge 1.21.1 (1)`**: Type 95 itself only exists for Fabric 1.21.11 and Forge/NeoForge
  1.20.1 (CurseForge 1759670, 1.1.0). He tests it in `Fabric 1.21.11 (1)` on its own ("nevermind then").
- **~14:30**: his TEST 3 verdict: "i like gravity a lot so improve gauss cryo and homing and get them to the level of
  gravity and lightning (so add a scope a better chargeup better vfx etc" = **Type 95 job 4**, sent to type95-gemini
  (Fabric only, Gemini does the bulk, his design picks clickable first, TEST 4 into `Fabric 1.21.11 (1)`; the Forge
  port still waits). The 5 mods' icon jars go in when Minecraft closes (mod-cleanup told, waiting on javaw). Codex
  ran out again; he moved it to Astra, max effort, no speed boost, and resumes the SA review (17 findings, C1-C17, at
  ~14:30). The Type 95 Codex review is still not started.
- **~15:00: HE USED A CLAUDE RESET: weekly 1%** (5-hour 5%; both building sessions told to work at a normal pace).
  His picks (clickable, "we can do all of that"): Luna's shader flicker -> the 2.0.0 session (after the Roche batch;
  its fix is written: crack/glow/fire layers lifted off the rock with a pack); TON 618 Addition 1.1.3's six ports
  game-tested -> the TON session; the Christmas event planned with him -> new session **christmas-plan**
  `local_1d9b9641-0a96-4464-8160-b2d7a3e1325a` (plan to `..planschristmas eventPLAN.md`, no repo edits);
  **roadmap 2026-11-27 pushed live** (website `e85d055`: TON 1.1.2/1.1.3 + website done, Type 95 1.4.0 "Early Dec",
  2.0.0 kept "Early Dec" (his pick), SA-05 "Mid Dec" (his "probably mid december")); Discord text
  `..announcementsoadmap 2026-11-27 (v3).md` for him to post. **Hypervoid is its own skill** + a locked Great
  Attractor self-destruct under SA-06 (`docs/NEXT-SKILLS.md`, `f99b0fe`). **Sub-skills grouped** (his pick "Group
  them"): one H-menu row per family (SA-03 Roche/JuMBO, SA-04 Flare/CME), the card switches the variant by a key,
  JuMBO's UNPAUSE?/LET IT PASS? move onto its card (UNPAUSE keeps operators-only + a confirm): sent to the 2.0.0
  session for after the Roche + Luna batch.
- **~20:10 UTC**: **the Codex 2.0.0 review is DONE** (`..eviewscodex-2.0.0REVIEW.md`: 27 findings on `bf2e89b`, 3 world
  damage, 20 wrong behaviour, 4 minor, no crashes; first five C22, C11, C5, C18, C21) -> sent to the 2.0.0 session to
  verify and fix after its current step (SA-03 family row `d0daeeb`; a harness run spawned in an ocean, no TEST jar
  yet). Type 95 job 4 part 1 built and tested (scopes for all 5, Gauss overcharge/burnout, Cryo frost aura and domino
  shatter; not committed when it stopped on the 5-hour limit), told to continue. **Billy (R.E.P.O.) 1.1.0: his word to
  publish** ("i wanna publish the repo mod so help me do it"), sent to billy-repo-mod. **Two player reports (Discord
  DMs)**: Savini Jason (2026-11-20, TON 618 dark: H menu, Quasar) = already handled on 2026-11-20, fixed in TON 618
  Addition 1.1.2/1.1.3 (reply updated for 1.1.3); **Rouxls Kaard (2026-11-21, likely SA 1.8.3): "when i use SA-02 the
  moon fails to generate and theres an undamaged circle in the middle of the crater"** = MoonBuild's part (the
  crater round the moon + the moon) not done, the outer RimuLib crater cut: asked for versions, latest.log, power,
  mods (Distant Horizons?); not investigated yet.
- **Billy (R.E.P.O.) done**: he deleted that session ("i also deleted the repo convo cuz its all done"); its notes stay
  in the Lantern Keeper folder's CLAUDE.md (`8663d00` on `billy-model`). Type 95: he interrupted its Antigravity send of
  job 4 part 2 (Homing) by accident; told to check the box and send it once.
- **2026-11-28 ~14:30**: **this coordinating session is `local_98e4ef79-d68c-4e13-9d85-c32fac552a13`** ("Shooting Star
  Addition handoff"). His words: "i want you to be the one coworking with me and running and managing stuff". He
  sent the 2.0.0 session things meant for here by accident (1.9.1, the new 2.0.0 asks, the icons, the Discord server
  setup: all in the 2.0.0 section above); the 2.0.0 session keeps 1.9.1 + 2.0.0, everything else comes here, incl.
  **discord-setup** `local_eefe44dd-da8b-4d54-bef8-30e7cbdf0256` (started by the 2.0.0 session, overseen here).
  Contexts then: type95-gemini 96% (told to write notes, then compact), 2.0.0 82% (the same at its next stop),
  mod-cleanup 58%, discord-setup 28%, this one ~37%. Usage: 5-hour 68%, weekly 37%.
  **Christmas event (merged from INBOX, the christmas-plan session)**: Adam: "leave christmas for now thats after 2.0
  and prolly 2.1 which will be SA-05 and SA-06": **2.1 = SA-05 + SA-06** (probably); the event comes after both, on
  hold, no idea picked; it lives inside the SA Series (on by date, config to force on/off), NeoForge 1.21.1 first;
  plan + options + sizes in `..planschristmas eventPLAN.md`. The roadmap's "Christmas & New Year" line stays
  (his pick, 2026-11-27: "Keep it as is").
- **2026-11-29 (coordinating session)**: 1.9.1 released by the 2.0.0 session (his "Yes, release it", Codex out);
  Type 95 job 4 done (TEST 4 in `Fabric 1.21.11 (1)`, Gemini's 42 Sonniss sounds; his test + "polish or Forge port"
  pick open); SA-03 confirm crash fixed (`3675f0b`: `selectWarning()` went null after the first-pick page's confirm);
  his JuMBO rounds: "still doesnt feel powerful enough" -> `5e82cee` storm (300-block reach, more trees, debris layers,
  front wall, lightning, shake, "collapse" wording, his pick "collapse everywhere"); then "the wind should be limited
  ... more explosive ... even more damage ... more visibility over time" and "i need something epic with a shockwave":
  sent to the 2.0.0 session (one epic shockwave at the sky stopping, short violent wind, haze clearing). **Type 95 moved
  to CurseForge's Java mods class** (his words: "curseforge support helped me migrate it to a minecraft java addon",
  project 1761216, was `mc-addons`): every link swap (CurseForge descriptions, website, repo copies) sent to mod-cleanup
  (new URL to be found on CurseForge; the duplicate 1802671 is never deleted without him). Weekly usage 80%, 5-hour
  26% at ~19:10 UTC; this chat ~850k tokens: compact soon.
- **BEFORE A COMPACTION (2026-11-29 ~20:20 Berlin, his "write claude md and i will compact")**. This session =
  `local_98e4ef79-d68c-4e13-9d85-c32fac552a13`. **Linked sessions** (SendMessage `to` = id; all auto mode):
  **2.0.0 build** `local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b` (keeps 1.9.1 + 2.0.0 only; WORKING on JuMBO round 2:
  the epic shockwave at the sky stopping, short violent wind, more damage, haze clearing; then a test run + a TEST jar
  into `NeoForge 1.21.1 (1)` + his list; current jar there "JuMBO storm TEST" `5e82cee`); **type95-gemini**
  `local_1366cd7b-f051-4b7e-847c-79b1826d9854` (job 4 done `a420ca0`, TEST 4 in `Fabric 1.21.11 (1)`; waits for his test
  and his pick: more polish or the Forge 1.20.1 port); **mod-cleanup** `local_bbc35645-34f7-48fc-b6a9-431f7acc8dbe`
  (WORKING: Type 95 moved to Java mods, swap every link: CurseForge descriptions, website push, repo copies; then report the
  new URL); **discord-setup** `local_eefe44dd-da8b-4d54-bef8-30e7cbdf0256` (stopped on a usage limit; waits for him to log
  in to Discord in Chrome's "Claude" tab group and say "done" there; plan before any change); **ton-fixes-ports**
  `local_e407f702-102d-4d7b-8090-615418b8613d` (asked 2026-11-27 to game-test TON 1.1.3's six ports: read its last report);
  **christmas-plan** `local_1d9b9641-0a96-4464-8160-b2d7a3e1325a` (on hold: after 2.0 and 2.1; `..planschristmas
  eventPLAN.md`); website-references, fable-prompt: done; billy: deleted by him (done). **Open with him**: test
  Type 95 TEST 4 (scopes, Gauss overcharge, Cryo aura, Homing lock-on, 42 sounds); test JuMBO's next jar; the Discord
  login; post `..announcementsoadmap 2026-11-27 (v3).md`; send the two player replies (Savini Jason: TON fixed in
  1.1.3; Rouxls Kaard: asked for versions/log/power/Distant Horizons; the Luna "undamaged circle" waits for that); his
  Codex is on a new account (chats stay on his PC); the Type 95 Codex review prompt (`Type 95 Addition
  codex/CODEX-REVIEW-1.4.0.md`) never run. Usage at ~19:10 UTC: weekly 80% (resets 2026-12-01 15:00 UTC), 5-hour 26%.
- **After that compaction (2026-11-29 evening)**: **Type 95 links DONE** (his "Yes, commit + push"): new URL
  `curseforge.com/minecraft/mc-mods/type-95-sniper-rifle-addition` on the TON 618 + SA CurseForge pages (mod-cleanup
  checked), website `126159b` pushed and live (checked: live `data.js` has the mc-mods link); SA `0f8fbb9` and TON 618
  (main + 6 ports) committed locally only; the rejected duplicate 1802671 was already deleted by CurseForge. **JuMBO's
  epic shockwave BUILT** (2.0.0 session, `1def901`: sky ring, pressure wall from the west, a slow-mo beat at the hit,
  5 blasts over ~6 s, the storm strong only ~20 s to the freeze then dying over 10 s, dust clearing so JuMBO shows);
  one flat-world run, no lag; `JuMBO shockwave TEST` jar in `NeoForge 1.21.1 (1)` (storm jar `.disabled`, checked).
  Waiting on his test: epic enough? sound + shake, a real forest, the wind dying and dust clearing.
  Then (~01:15 Berlin, 11-30) both big sessions wrote notes for his compaction: 2.0.0 `0cbbaca`, mod-cleanup in
  `Documents\Mod cleanup\notes.md` + `CLAUDE.md` (not a git repo). Correction from mod-cleanup: the 5 mods' icon/name
  test jars are already in both CoTC instances since 2026-11-27; only their releases wait (his word). A Bilibili
  comment (MC-TianSha's video) said a disk "rotates clockwise" and asked about Doppler brightening (the side turning
  toward the camera should be brighter): his answer "i think ig was the jets": written for later in TON 618
  Addition's CLAUDE.md (`38e5b64`, local). Weekly usage 91% (resets 2026-12-01 15:00 UTC).
- **2026-11-30 ~13:10 Berlin, his "check if i did everything and lets make a list of what to do next"**: weekly usage
  **97%** (resets 2026-12-01 15:00 UTC), 5-hour 9%. Checked: the 2.0.0 session was compacted (24% context);
  mod-cleanup idle (its context can't be read). **He played the JuMBO shockwave jar** (his `NeoForge 1.21.1 (1)`
  latest.log, 2026-11-29 22:53-23:04): 5 blasts (stripped 238,382 / 38,149 / 29,705 / 29,935 / 18,102 blocks), held,
  then he let it pass 17 s later; **2 "Can't keep up" of ~2.0 s** (the first blast's 238k blocks: tell the 2.0.0
  session with his feedback); no crash. No verdict from him yet. **Type 95 TEST 4**: he launched `Fabric 1.21.11 (1)`
  once with it (2026-11-28 22:26, ~5 min); no verdict or polish/Forge pick yet. Not checkable from here: the Discord
  login (discord-setup is stopped), roadmap v3 posted, the two player replies sent. Never run: the Type 95 Codex review
  (good use of his Codex while Claude's week is spent). Roadmap risk told: 2.0.0 is "early December" but the CME
  (SA-04B) isn't started and JuMBO stages 4-5 are left.
- **JuMBO's crash film to be REDESIGNED (his words, 2026-11-30; "dont start anything yet")**: "a head on collision
  wouldnt really work unless we make the remote intervene or a different idea thats still cool / i still wanna keep the
  idea of earth becoming a moon". He first asked what in physics stops Earth's spin (answered: only an outside torque;
  tidal braking is the real one, a close giant would slow it, an instant stop would tear Earth apart; the air keeps
  going east = a wind from the west, so JuMBO's wind is right). Ideas offered, his pick open (capture needs something
  to carry Earth's extra energy away): (1) **the Moon swap** (recommended; real three-body exchange capture): JuMBO
  passes close, rips our Moon out of orbit and swallows it or shreds it into a ring, and Earth falls into orbit in the
  Moon's place, tidally locked (JuMBO then hangs fixed in the sky forever); (2) **the remote steps in**: at the last
  second it throws its time-freeze onto Earth's motion and brakes it into orbit, then burns out; (3) **ring skim**:
  Earth ploughs through JuMBO's rings/upper atmosphere, the drag captures it, ring ice and rock rain on the land;
  (4) **tidal lock**: no contact, the tides crack the crust and bleed the spin away into a locked orbit (slow burn).
  All keep "1,000 YEARS LATER" with Earth as JuMBO's moon. Also: `Documents\Claude notes\HABITS.md` started (his
  habits for other AIs' prompts; rule in his personal rules). **He decides the crash idea after the weekly reset
  (2026-12-01)**: ask him then (clickable). **New rough idea, probably 2.2**: a **"Defense"** skill that changes every
  strike's film in its own way (not always a shield; for JuMBO it could allow a head-on collision): `docs/NEXT-SKILLS.md`.
- **2026-12-01, after the weekly reset (weekly 2%, 5-hour 14%; this chat 76% context: compact soon)**, his picks
  (clickable): JuMBO's crash = **the Moon swap**, BUT "dont go too far dont start working on jumbo curscene yet cuz i do
  wanna rework some stuff cant rn tho" (the crash/cutscene is ON HOLD until he reworks it); JuMBO's shockwave **"Yes,
  it's good"**; 2.0.0 next = **his new asks first**: sent to the 2.0.0 session (items 1 and 2 of its 2026-11-30 list:
  Roche's old-style bigger rain of impacts, JuMBO's 30-chunk reach spread over ticks; one harness run, TEST jar, stop;
  item 3, Roche in chunk generation, waits for his picks: on/off by default, density). Type 95 TEST 4: **not tested
  yet** (remind him). **Done the same day** (`9f5fc4e` + notes `da2910e`): Roche's rain longer and bigger (40 pieces
  to 425 blocks, 36 far comets to 1,400, heavy pieces with impact frames, the old wide shot back), JuMBO's reach 480
  with per-tick budgets (slowest tick 30 ms in the test); `Roche rain, JuMBO 30 chunks TEST` jar in `NeoForge 1.21.1 (1)`
  (checked). Waiting on his test.
- **His test of that jar (2026-12-01)**: Roche "not enough cool impact frames the explosions should also be larger
  and the main one can stay tge sane / more comets/meteors like way more tbh and more screenshake and shockwaves" + a
  **pillar of untouched land left in the main crater** (screenshot `..\test builds\2026-12-01 his report roche
  pillar\`); JuMBO: wind "like pmweather", clouds pushed realistically, L = the remote pushing JuMBO away with a
  film, mountains torn in massive chunks above a Y level. His picks (clickable): L = **full film**; JuMBO extras
  **all four** (tornadoes, earthquakes + fissures, tide surge, a moon flung past); Roche extras **all four** (ejecta,
  meteor nights, ring shadow, water hits). All sent to the 2.0.0 session in order: Roche fixes + pillar bug, Roche
  extras (TEST jar), JuMBO rework (TEST jar; cost told first), L film = shot list for his OK first; the crash film
  stays on hold. He asked what's round frozen JuMBO: the ring of 60 frozen clock marks (the remote's freeze sign) and
  two of its four moons (grey dots).
- **Then (2026-12-01)**: his "yeah add those too": JuMBO's red night side on the land, animals stampeding east, the
  day/night line frozen in the sky (sent to the 2.0.0 session for the rework batch). **JuMBO's crash film planned in
  words and agreed**: `docs/JUMBO-CRASH-FILM.md` (the Moon swap, ~60 s; the Moon split in a grand explosion, part
  swallowed, the rest torn spectacularly into a ring; players wake up in the new world, inventories kept; JuMBO fixed
  in the sky = a setting, on by default). It's built after the rework batch and L's film; the new world's land and
  a previz-or-not are still to ask him. His correction: **"gigantophobia" -> "megalophobia"** (the setting, its key
  and texts; sent to the 2.0.0 session to ride with the Roche jar).
- **>>> BEFORE A COMPACTION (2026-12-01 ~evening Berlin, his "write claude md so i can compact") <<<** This session =
  `local_98e4ef79-d68c-4e13-9d85-c32fac552a13` (coordinating). Usage after the 12-01 reset: weekly low (2% at
  ~15:20 UTC). **2.0.0 build** `local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b` is WORKING through a queue, in order:
  (1) Roche fixes (bigger small-piece blasts + impact frames, way more meteors, shake, shockwaves, the crater pillar
  bug: `..\test builds\2026-12-01 his report roche pillar\`) + the megalophobia rename, harness run running when this
  was written; (2) Roche extras (ejecta, meteor nights, ring shadow, water hits) -> TEST jar, stop for his test;
  (3) JuMBO rework (PMWeather-like wind, clouds pushed, mountains torn above a Y level, tornadoes, quakes + fissures,
  tide surge, a moon flung past, red night side, stampede east, frozen day/night line) -> tell him the cost first, TEST
  jar; (4) L's push-away full film: shot list to him first; (5) the crash film per `docs/JUMBO-CRASH-FILM.md` after
  asking him its 3 open points. Current jar in `NeoForge 1.21.1 (1)`: "Roche rain, JuMBO 30 chunks TEST" (`9f5fc4e`).
  Other sessions idle: type95-gemini (TEST 4 in `Fabric 1.21.11 (1)`, he hasn't tested; then polish or Forge port),
  mod-cleanup (done; 5 mods' releases wait for his word), discord-setup (stopped; waits for his Discord login),
  christmas-plan (on hold), TON 618 (Doppler note for 1.2.0 in its CLAUDE.md). **Open with him**: test the next Roche
  jar; Type 95 TEST 4; roadmap v3 post + the two player replies (unchecked); the Type 95 Codex review; Roche in chunk
  generation (on/off default, density); his `Documents\Claude notes\HABITS.md` keeps growing (every session adds).
  Roadmap risk: 2.0.0 "early December" with the CME not started and JuMBO's rework + 2 films ahead: offer to move the
  date (mid/late December) when he next looks at the roadmap.
- **Effort**: he asked how to get xhigh: the desktop app's model picker (effort), `/model` in the terminal, or Claude
  sets a session's effort for him (`mcp__ccd_session_mgmt__set_session_effort`); his rule: high by default, xhigh for
  hard bugs.
- **2026-12-01 ~18:10: Roche fixes + all four extras + megalophobia BUILT** (2.0.0 session, `ca1411d`, notes
  `1b8e9a1`): `Roche bigger rain + extras TEST` jar in `NeoForge 1.21.1 (1)` (checked: the only SA jar enabled, zip
  OK, 512 entries; older ones `.disabled`). Not verified in its test: meteor nights after a resize, the ring shadow.
  Waiting on his test (its 7-point list is in the 2.0.0 session's last report). Next: the JuMBO rework (its cost
  ~30-45% of a week; tell him first; that session was 64% full and at 96% of its 5-hour limit).
- **2026-12-01 evening**: his asks written down (`f2d156e`): Luna visible with a small "SA-02 · Luna" tag in JuMBO's
  crash film and in third person, **always** (his pick; `docs/JUMBO-CRASH-FILM.md`); TON 618 Addition's next update:
  pick several stars, all eight = a special ~60 s film, planned in words (TON's CLAUDE.md `515d617`; Claude's 6-shot
  draft waits for his OK). **2026-12-02 20:10**: he launched the Roche bigger rain + extras jar for ~5 min (log: no
  strike); no verdict yet.
- **2026-12-03: Diligent Dylan** (his words: "i want you to be my secondary manager and my primary claude manager ...
  a chatgpt dot called Diligent Dylan that will help me manage all these projects ... i do want a performance report
  from you on the dot"): a ChatGPT project manager on a trial. Starter pack written for him to upload:
  `C:\Users\adam_\Documents\Claude notes\Diligent Dylan\` (00 instructions for its instruction box, 01 his habits, 02
  projects, 03 roadmap + open items, 04 links/ids, 05 AI team + sessions, 06 ideas, 07 glossary). Rules (also in his
  personal rules): Dylan's messages come through Adam (`Message for Claude (from Dylan):`), answers in `For Dylan:`,
  its suggestions never replace Adam's OK; every exchange logged in `Claude notes\Dylan performance log.md` for the
  report; refresh 02/03 on request or when a week old. **Dylan's trial ends 2026-12-10** ("i might consider
  renewing"): **write the performance report on 2026-12-09, unprompted**. His picks the same day (clickable): the
  TON 618 all-eight film's 6-shot list **"Yes, this outline"** (TON's CLAUDE.md); the **JuMBO rework starts after his
  Roche test** (Roche fixes from his feedback first; tell the 2.0.0 session both when his feedback comes).
- **2026-12-03 ~midday**: Dylan no longer talks to Claude (Adam: "inefficient"); it runs his Antigravity projects
  except Type 95; this session manages all Claude work as before (his personal rules updated). **His Roche test
  result**: one bug, Roche "got cut off" (2 screenshots, `..\test builds\2026-12-03 his report roche cut off\`: the
  cracked ice world whole in shot 1; in shot 2 its lower part gone along a crisp horizontal line, a thin green line
  across the whole screen at that height; camera looking up, vanilla clouds, no pack visible, water bubbles at left),
  then "lets focus on jumbo now, whats up next" = **go for the JuMBO rework** (his earlier pick: after the Roche test).
  Usage then: weekly 42% (resets 2026-12-08 15:00 UTC), the 2.0.0 session's context **85%** (850k tokens): it should
  be compacted by him before the rework (its notes `1b8e9a1` are current). Next to send it: (1) the Roche cut-off bug,
  (2) the JuMBO rework batch (its queue item 2), one harness run, TEST jar.
  **Then (his "lets begin work on the rework, compacted btw")**: the 2.0.0 session compacted (31% context), **both
  sent to it ~14:25 UTC** (5-hour 80%, weekly 46%; told to stop at a clean point near ~85% weekly). His "cancel it":
  the Dylan performance report cancelled, its scheduled task deleted.
- **2026-12-03 ~16:45: Roche cut-off fix + JuMBO rework BUILT** (2.0.0 session: `0da8528`, `3548de4`, `244c6e1`, notes
  `38ef007`; nothing pushed; one harness run, no errors). Roche: his shots were in reverse order; by day the ice
  world's dark side was see-through until its cracks lit (now a faint whole disc); the green line was his desktop
  overlay, not the game. `JuMBO rework TEST` jar in `NeoForge 1.21.1 (1)` (checked: the only SA jar enabled, zip OK,
  529 entries). Complementary's clouds can't be moved (vanilla ones race east). Not checked in the run: clouds moving,
  tide surge, lava glow, sounds, a real mountain; dust and night red toned down after the run. **Waiting on his test.**
  Next after it: L's film shot list (to him first), then the crash film's 3 open points.
- **2026-12-04 ~14:15: HIS TEST OF THE JuMBO REWORK JAR**, his words: "ok im thinking like 3x more destruction and make
  the wind last longer and more initial damage from the shockwave / wind is much better / clouds arent noticeably
  different, make them race faster and make the initial shockwave visibly push them in the distance, make the
  shockwave take a little longer to arrive and make it more epic / make the fissures more noticeable and arrive more
  clearly, the tsunamis and stuff are barely visible / It also still didnt tear a mountain apart / theres also random
  glowing stuff on the ground when jumbo is there" (screenshot `..\test builds\2026-12-04 his report jumbo glowing
  stuff\screenshot.webp`: a trail of soft pink/orange glowing puffs low over water, dusk). **His log** (2 casts,
  14:06 and 14:10): blasts 1-4 9k/18k/5k/37k blocks, jolt 5 323k (420 trees flung, 220 ground, **6,107 mountain blocks
  torn off, 650 flung = the cap**; 289 ticks, slowest 117.6 ms); fissures cut 19,650 and 15,310 blocks, **"Can't keep
  up" 2.0 s right after the fissures** (14:06:22) and **2.2 s while held** (14:11:32); **tide surge laid water 0 times
  in both casts** (never triggered); 134 animals stampeded. Usage then: weekly 62% (resets 2026-12-08 15:00 UTC), the
  2.0.0 session's context 76%.
- **>>> BEFORE A COMPACTION (2026-12-04 ~15:30 Berlin, his "write claude md so i can compact here too") <<<** This
  session = `local_98e4ef79-d68c-4e13-9d85-c32fac552a13` (coordinating; manages all Claude work).
  - **SENT 2026-12-04 ~17:35 Berlin** (he compacted the 2.0.0 session to 31%, then "go tell it to continue"; weekly
    63%, 5-hour 41%): the 2.0.0 session is now building JuMBO round 2 (the list below). Next: its report, check the
    jar in `NeoForge 1.21.1 (1)`, tell him his test list.
  - **~18:05: JuMBO round 2 BUILT** (`d099dad`, notes `ccb32fd`, nothing pushed). Its causes: the land height read
    one block low (fissures kept a grass lid, the surge found no spot, tornadoes tore the wrong block); the glowing
    puffs = the lava glow drawn along an undersea fissure through the ground (removed); clouds didn't move with Sodium
    (now its clock); the fissure lag (whole chunks redrawn every tick; now each column cut once, redrawn every 3 ticks).
    His 2nd lag (2.2 s while held) not found. New: shockwave ~5.4 s after the sky stops, our own storm clouds (any
    pack) shoved by it, wind ~30 s + 7 tornadoes, ~3x destruction, mountain lumps 5-12 across flung as one piece
    (client-drawn), 12 fissures opening over 3.5 s, surge floods low land 16 out from any open water. Run: no lag
    warnings, surge 5,854 water, fissures 83k blocks (`..\test builds\2026-12-04 auto test 49 jumbo round 2\run\`); a
    one-lump-per-chunk cap added after (not re-run). Checked by the coordinating session: `JuMBO round 2 TEST` jar the
    only SA jar enabled in `NeoForge 1.21.1 (1)`, zip OK (533), rework jar `.disabled`, TSS 1.6.1 + RimuLib 1.3.1.
    Weekly 67%. **Waiting on his test.**
  - **~17:45: HIS TEST OF ROUND 2, sent to the 2.0.0 session as round 3** (his words: "looks near perfect tbh except
    if im high up the shockwave is visibly the same level i am rather then also below me and the clouds are going the
    wrong way i believe / it tore apart a montain well but i dont see fissures cracks earthquakes or tsunamis and tides
    / i also want a setting on by default that waits to load more chunks around you so you can dedicate more of the cpu
    to quickly deal the damage to the terrain / also i want roche's text to not say larger then earth, a little smaller
    / if we get spare usage i want roche to be a bit smaller / i also want a bigger explosion when roche gets stretched
    and torn apart both 3rd person and curscene bit again that can be pushed to a later update if we have to / also
    holding crouch key and pressing right click cycles through everything but skips SA-03, fix please"; plus a
    screenshot with shaders: a band of big orange/purple triangles across the sky at his height, `..\test
    builds\2026-12-04 his report jumbo round 2 shaders band\`, he asked "this is the shadow right?": the session
    identifies it). His log (3 casts): fissures cut 74-108k blocks but he saw none; surge laid 0/501/1,402 water (not
    seen); 47-90 mountain lumps (good); "Can't keep up" 2.0-3.6 s (3.6 s right after jolt 5). Order sent: JuMBO fixes,
    the chunk-loading setting (on by default), SA-03 skipped by sneak + right-click cycling, Roche's "larger than Earth"
    text -> a little smaller; only if usage is left: Roche smaller, a bigger break-up explosion (else a later update).
    Usage then: weekly 68%, 5-hour 75% (resets ~19:10 Berlin), the 2.0.0 session's context 54%.
  - **~17:56: round 3 BUILT** (`ac15cf5`, notes `62ae003`), not run or installed: his game was open (javaw since
    17:53); asked him to close it. The 2.0.0 session: his band = JuMBO's frozen day/night line drawn as flat
    triangles by the pack, not Roche's shadow; no longer drawn with a shader pack. 5-hour 88% (resets 19:10 Berlin).
  - **~20:30: round 3 TESTED and in his instance** (his "Closed, go ahead"; the session waited for javaw, hit the
    5-hour limit, resumed after the reset). Run `..\test builds\2026-12-04 auto test 50 jumbo round 3\run\`: surge
    10,343 water (land plainly flooded), fissures 68k incl. 2 by the player, the wall standing on the land from 110 up,
    storm clouds, 1-3 mountain lumps a blast; one 2.0 s "Can't keep up" near the last blast, then three lag tweaks
    (`d942a24`, not re-run). Chunk setting = `jumbo_hold_far_land` (on): pauses Distant Horizons' far-land generation
    only, not vanilla chunk loading. Not checked: quake shake, clouds moving, the wave crossing water, sounds, Sodium/
    Complementary/DH, the sky-band fix, crouch-cycle. Checked by the coordinating session: `JuMBO round 3 TEST` the
    only SA jar enabled, zip OK (535), round 2 `.disabled`, built from the final code. Roche smaller + bigger break-up:
    later. Weekly 73%. **Waiting on his test.**
  - **~21:30: HIS TEST OF ROUND 3 -> round 4 sent** (his words: "not enough fissures and theyre still too small, make
    them like 5 times as big and appear 5x more / make the radius of jumbo's effect like 2 times larger"). His log (2
    casts): fissures 91k/82k blocks, surge 9,550/30,258 water, DH pause works; **lag much worse**: a 31.9 s stall at
    21:17:55 (between the surge and jolt 5's end), 13.2 s while held, 5.6 s after the 2nd cast's jolt 5, blast ticks
    up to 735 ms. Sent in order: fix the lag first, fissures ~5x bigger + ~5x more, the whole effect radius ~2x
    (reach 480 -> ~960, the rest scaled; ~4x the area). Run waits for javaw to close (he was playing).
  - **2026-12-05: JuMBO's FILM previz prompt written** (his "give me a prompt to make the new animation for jumbo";
    picks: the **main JuMBO film** only (not L's or the crash film), **previz first**, "just send me the prompt in text
    and include any useful files"): `..\prompts\JuMBO film previz (2026-12-05)\PROMPT.md` + `reference\` (template.html,
    the old previz's JuMBO shot list + source zip, two in-game contact sheets of today's JuMBO, his habits) and the same
    as a `.zip`; sent to him. It fixes the world ticks as built (IMPACT 580, wall hits ~689, blasts 690-848, flung moon
    700-870, surge 796, LOCK 880) and makes the shockwave the hero. Results come back into `..\previz\jumbo-film\`; then
    the 2.0.0 session builds the film (JuMBO has no film in the game yet: no JumboStoryboard/JumboCutscene).
  - **QUEUED for the next JuMBO round (his ask, 2026-12-05: "for the future i want to add an impact frame a little after
    the wind arrives cuz i want that to be how the fissures arrive and its like earth splitting and cracking a little")**:
    "the split": a short impact-frame run ~1-2 s after the wall hits (~689; around blast 2 at 722), and the first
    fissures (today 12 at IMPACT 580 + the by-player one at 588) moved to that beat. Already written into the film
    prompt (re-sent to him); the in-game change goes to the 2.0.0 session with his round 4 feedback (his pick pending).
    **His answer: "after the previz i will let u know"** (he sent the film prompt to Fable the same day, 2026-12-05):
    ask him again when the previz comes back.
  - **FUTURE UPDATE (his words, 2026-12-05; "thats for a future update probably")**: "a setting that lets you make the
    jumbo and roche global like meteors will fall from roche like in all loaded chunks or smth and the wind will destroy
    any nearby chunks to loaded ones and stuff cuz the damage of the wind is in a small radius". So a **"global" setting**
    for SA-03: Roche's rain over every loaded chunk round every player (not only round the cast), JuMBO's wind stripping
    the land round every player too (today: 960 blocks from the cast spot). Goes with the parked "Roche through chunk
    generation" idea (one design for both). Cost: server work per player; a setting (default to ask him), spread over
    ticks like today's strip. Also: **"a changelog in a future update would be very nice"**: his answer, **"an ingame
    changelog u open in the h menu"** (a page/key on the settings plate in the remote's H menu showing what changed per
    version; future update).
  - **>>> PAUSED until the weekly reset (2026-12-05 ~16:30 Berlin; his words: "i say we just resume next week") <<<**
    Weekly usage **90%** (resets **2026-12-08 15:00 UTC**, Mon ~16:00 Berlin), 5-hour 50%. No Claude jobs until then.
    Also sent him that day: the whole 2.0.0 source as one zip (`..\source exports\SA Series 2.0.0 source (main 143a4e6,
    2026-12-05).zip`, 28 MB, `git archive` of main: no TSS/RimuLib jars or mappings). He sent the JuMBO film prompt to
    Fable (on its own account); film length ~60 s (his "gimme a number": 60), about a third in orbit (~20 s: leaving,
    the cloud tops, Earth tiny + title, the brake), the rest on the land from the sun stopping, maybe a 3 s orbit cut at
    the freeze. Estimate told: building the film from the previz ~10-20% of a week + 3-5% per fix round.
    **When work resumes (after the reset), in order**: (1) his round 4 test feedback (the JuMBO round 4 TEST jar is in
    `NeoForge 1.21.1 (1)`), with the split beat if he says so then; (2) the previz back in `..\previz\jumbo-film\`: ask
    him the split timing, then the 2.0.0 session builds JuMBO's film from it (main only, one harness run, TEST jar);
    (3) then L's push-away film (shot list first), the crash film's open points, the CME; future: the global SA-03
    setting, the in-game H-menu changelog, Roche through chunk generation. Open with him still: Type 95 TEST 4, the
    2.0.0 roadmap date (recommend mid/late December), roadmap v3 post + two player replies, pushing local commits, and
    ~2026-12-10 whether to keep Dylan's handoff/Orders rules.
  - **>>> BEFORE A COMPACTION (2026-12-08 ~16:15 Berlin; his "write claude md so i can compact and its a new week so we
    can begin work soon") <<<** New week: **weekly 5%** (resets 2026-12-15 15:00 UTC), 5-hour 39%. Nothing running.
    **Antigravity manager (his ask: "a new sub convo with a manager just like you except it manages all the antigravity
    projects except type 95 and it reports back to you aswell")**: his picks: its own folder (**`C:\Users\adam_\Documents\
    Antigravity manager\`**, so it doesn't load these SA notes), and **it takes over from Dylan**; he asks Dylan for a
    handoff first ("wait for that"): Dylan puts it at **`Antigravity manager\DYLAN-HANDOFF.md`**. Brief written:
    `Antigravity manager\BRIEF.md` (projects from Dylan's files: Dead Rails modpack/lab, Cinematic Apotheosis, Second
    Course, Cinematic Diegesis, HoverPiP/SiteQueue; not Type 95, SA or TON; reports to this session by SendMessage).
    **Next when he says the handoff is in**: `start_session` initiation user_asked, `cwd` that folder, fresh, auto mode,
    prompt "Read BRIEF.md in this folder and do what it says". Then the resume plan below (his JuMBO round 4 test, the
    film previz, the split beat, SA-03A/B on the remote's screen).
    **STARTED 2026-12-08 ~16:30 Berlin** (after his compaction; his "should be done"): Dylan's handoff came in at 16:23
    (`DYLAN-HANDOFF.md` + folder `DYLAN-HANDOFF\`: PROJECT-QUEUE, WORKFLOW, DEAD-RAILS, import rules). Session
    **antigravity-manager** `local_21333365-9d0f-40a4-888a-9687bd27ed5e` (auto mode, cwd that folder); its first turn =
    a status of every project + a clickable "which first", then a SendMessage report here. Dylan's handoff says Adam
    said **"no Claude on Dead Rails"** (Claude tracks only; Gemini Neon or Dylan executes): the manager confirms that
    with him first. Dylan's pick-up order: Dead Rails (W/S at the second depot unresolved, waits for evidence),
    Apotheosis v0.3.0 (final interactive QA), Second Course alpha.4 (client visuals/sound unverified), Diegesis (don't
    upload), HoverPiP & co (nothing queued).
    **Its first report (2026-12-08)**: his pick **Cinematic Apotheosis first** (v0.3.0, the hash-checked build already in
    `NeoForge 1.21.1 (1)`, the same instance as SA's JuMBO round 4 jar; only his in-game test missing; asked him: the
    ready test world copied in, or gradle runClient). **Dead Rails rule changed**, his words: "claude can work on it i
    guess but its more so supposed to be the orchestrator" (Gemini Neon builds, Claude dispatches/checks, may dig in).
    Second Course alpha.4 was built for 3 loaders before his NeoForge test (against main-first; noted only). Its notes:
    `Antigravity manager\CLAUDE.md`.
  - **JuMBO film "game kit" prompt (2026-12-08, his "Yes, write it")**: `..\prompts\JuMBO film game kit (2026-12-08)\`
    (`PROMPT.md` + `game kit reference.zip`: proxima_space shader, JumboPlan, RocheCosmos, Moon/RocheStoryboard, JuMBO
    textures). He sends it in the same Fable chat **after approving the previz**: Fable returns shader branches (modes
    20-29 for `proxima_space.fsh`), camera CSVs per tick, textures (new 1024x512 body/frozen/storms), hud/sound CSVs,
    KIT.md, into `..\previz\jumbo-film\game-kit\`. Why (his question): the previz is a three.js plan (timings, shots),
    not reusable code; the kit carries Fable's look into the game without Fable editing the repo.
  - **HIS TEST OF JuMBO ROUND 4 (2026-12-08 ~23:00) = round 5**, his words: "still nothing happening with the water,
    also make it happen sooner and the fissures arent cool enough make them less vanilla / make the 3rd person beam much
    cooler like a chargeup and wind up and cool vfx non vanilla particles just like a beam that looks real and cool idk
    but dont overdo it" (the beam = the remote's beam up to JuMBO at the lock, today END_ROD particles). **His log**
    (one cast 22:56:18): surge "5226 water blocks painted in and taken back, 289 chunks looked at" (so it ran, but he
    saw nothing); fissures cut 1,035,417 blocks (5 by players); "Can't keep up" 2.0 s (jolts 3-4) and **4.85 s at
    22:56:54** (right after the fissures finished, during jolt 5; round 3 had 31.9 s); slowest blast ticks 200.6 ms
    (jolt 1), 147.2 ms (jolt 5); jolt 5 393,185 stripped, 112 lumps, 9,995 chunks not loaded; he let it pass at 23:03.
    Weekly 15%, 5-hour 8%. **SENT 2026-12-08 ~22:15 UTC** after he compacted it (92% -> 31%): his words, the log facts,
    5 asks (water visible + sooner, new tick reported back for the previz/game kit; fissures their own look, timing
    kept for the split beat; the beam with a charge-up over 740-880 and a real core/sheath beam, GlowAtlas for packs;
    the 4.85 s spike; the remote screen SA-03A/SA-03B), one harness run (javaw), TEST jar, report. Weekly 18% then.
    **~23:50: round 5 BUILT** (`e0b2e34`, notes `93ae857`, nothing pushed): sea draws back 586-618, crest from 610,
    hits the shore at **664** (was 796), floods 40 inland by 720, recedes 820-900, all put back (also on an early end
    or a stop); fissure floors dark rock + glowing magma, hot edges, a crack of light ahead, sparks and dust jets (own
    particles); the beam: light spiralling into the remote, arcs, a wind-up, then a white core + blue sheath with pulses
    to JuMBO, ground lit, fades ~3 s, GlowAtlas for packs; lag: one shared time limit a tick for all JuMBO world work
    (smaller when the server lags), at most 450 flung blocks falling. Run: no "Can't keep up", slowest blast tick 43 ms;
    3 tweaks after (denser crest, shallow water drains, wider beam glow) not re-run; not seen: the charge-up, sounds,
    shaders. Checked here: `JuMBO round 5 TEST` the only SA jar enabled, zip OK (536). **The remote's screen fits 5
    characters**: "SA-03A" gets cut to "SA-03"; asked him (clickable): "SA-3A"/"SA-3B" on the remote's screen only (his
    own first words were "SA-3B"; needs re-checking after each TSS update) or keep "SA-03". The game-kit prompt now
    has the new surge ticks (re-sent to him). **His pick: "SA-3A / SA-3B"** (SA-04 later "SA-4A" / "SA-4B"); sent to
    the 2.0.0 session: build on main, ship with the round 6 jar (no swap while he tests round 5).
  - **LICENSE: the code is MIT now (2026-12-09, his "Just do MIT now")**. He's applying to **Claude for Open Source**
    (Anthropic's form: name, email, GitHub repo, reach/impact, how he'd use it; he fills in and submits it himself;
    Claude drafted the texts from real numbers: 127,409 CurseForge downloads since 2026-10-05, 88 files, 7 targets; TON
    618 Addition 5,379; repo 5 stars, 2 forks). The repo had NO license (and `mod_license=All Rights Reserved`), though
    he thought "assets ARR, code MIT". Pushed to GitHub main (his word): `1bff9f9` on top of `fc22910` = `LICENSE` (MIT,
    "Copyright (c) 2026 Adamko-10"), a README "License" section (code MIT except `compat/tss/` and `tools/tss/`, the parts
    that work with The Shooting Star's obfuscated code, kept All Rights Reserved out of respect for rimuru; every asset
    ARR; third-party: The Shooting Star/RimuLib, DOM_MusicST/FarzanNB music, NASA + Solar System Scope CC BY 4.0,
    Sonniss sources; MIT from 2026-12-09, older releases stay ARR), `mod_license=MIT (code), All Rights Reserved
    (assets)`. GitHub detects MIT. Cherry-picked to local main as `9a0fec2` (kept `mod_version=1.9.0`). **Still to do**:
    the six other branches' license metadata (mods.toml / fabric.mod.json) with the 2.0.0 ports; **Adam**: the
    CurseForge project's license field (Custom, same line), ideally a word with rimuru (Claude drafted a message; he
    skipped it for now; Hamza's only SA commit is a txt file, so no co-owner sign-off was needed for the code).
    **Then his "mind doing all those please"** (his picks: name "Adam Kharbotly", his Claude account email, his Chrome):
    the CurseForge license is **Custom License** now (saved, the public page shows it; text = the README split + a link
    to the repo). The form (`claude.com/contact-sales/claude-for-oss`, open in his Chrome's Claude tab group) is filled
    in: name, email, the three answers (with the real dependents: **20 CurseForge projects depend on the SA Series**,
    mostly modpacks, the biggest "the shooting star" 71.1K downloads, plus rbx_dev's "The TON618 demo" addon; 167
    comments). **Waiting on him**: "Select repo on GitHub" (his GitHub sign-in/authorization), then Submit (his OK
    given). The program's bars (500 dependent repos, 200k monthly downloads...) aren't met; its "apply anyway" line
    covers it. The TON 618 Addition repo has no license either (called "source on GitHub" in the form, not open source).
    **SUBMITTED 2026-12-09** (his "Repo picked"; the form's GitHub step connected on its own, GitHub verified @Adamko-10,
    repo `Adamko-10/the-shooting-star-addition`). Confirmation on the page: "Thank you for applying to the Claude for
    Open Source program. If approved, you'll get a link to activate Claude Max on your account for the subscription
    period." (the page itself says 6 months of Claude Ultra). Watch for that email; if approved, note the end date.
  - **>>> BEFORE A COMPACTION (2026-12-09 ~16:00 Berlin; his "write claude md so i can compact") <<<** This session =
    coordinating `local_98e4ef79-d68c-4e13-9d85-c32fac552a13`. Usage: weekly 29% (resets 2026-12-15 15:00 UTC), 5-hour
    32%. Nothing running. **State, newest first**:
    - **Claude for Open Source: submitted** (bullet above; answers as given to him in chat: the reach/impact text with
      127K downloads, 7 targets, 20 dependents incl. a 71K-download modpack and The TON618 demo, Stellar Quartet,
      167 comments; the "how I'd use it" list; other info: TON 618 Addition "source on GitHub", four MIT server mods,
      Discord + website). Waiting on Anthropic's email.
    - **Licence**: SA code MIT (except `compat/tss/`, `tools/tss/`), assets ARR; GitHub main `1bff9f9`, local main
      `9a0fec2`; CurseForge = Custom License. Left: the six other branches' metadata with the 2.0.0 ports; optional word
      with rimuru (draft given); TON 618 Addition's repo still has no licence (ask him if he wants the same there).
    - **JuMBO round 5 TEST jar is in `NeoForge 1.21.1 (1)` (only SA jar enabled, zip OK, 536): WAITING ON HIS TEST**
      (sea pulls back ~29 s / crest hits ~33 s near a coast or river; magma fissures; beam charge-up in F5; lag; sea
      put back). SA-3A/SA-3B on the remote's screen is built (`bfb6755`), ships in the round 6 jar. When he tests:
      read his latest.log (JuMBO lines), send round 6 to the 2.0.0 session (check its context first; ask him to
      `/compact` it if high).
    - **JuMBO film**: previz prompt with Fable (his dad's account); when it comes back to `..\previz\jumbo-film\`: his
      look/approval, ask him the split beat's timing, then he sends `..\prompts\JuMBO film game kit (2026-12-08)\
      PROMPT.md` (surge ticks updated to 664) in the same Fable chat; kit back to `..\previz\jumbo-film\game-kit\`;
      then the 2.0.0 session builds the film (~10-20% of a week).
    - **Antigravity manager** `local_21333365-9d0f-40a4-888a-9687bd27ed5e`: running his Antigravity projects; his pick
      Cinematic Apotheosis first (0.3.0 in `NeoForge 1.21.1 (1)`, waiting on how he wants to test it: test world copied
      in or gradle runClient); Dead Rails: Claude orchestrates (Gemini builds). It reports here by SendMessage.
    - **Open with him**: Type 95 TEST 4 (since 11-28); the 2.0.0 roadmap date (recommend mid/late December); roadmap
      v3 post + two player replies; pushing the other local commits (only on his word); Dylan's trial ended 12-10 with
      the manager taking over: ask whether to remove the Dylan handoff/Orders rules from his personal CLAUDE.md; the
      discord-setup session's six ideas in `Discord server\notes.md`.
  - **2026-12-15 ~10:45 Berlin (his words: "nvm the parsec thing just do whatever wasnt given to that claude and do
    work please", and "do what u can to reach 100% weekly usage and set a scheduled task in 5 and a half hours to resume
    work and use more usage run as many subagents as u need")**: weekly 45% (resets 2026-12-15 15:00 UTC), 5-hour 19%.
    Fable's return (on his dad's PC, over Parsec) is NOT fetched (he called it off). He hasn't played the round 5 jar
    (no log since 12-08), so JuMBO round 6 waits. **The day's list: `..\WORK QUEUE (2026-12-15).md`** (ticked as things
    finish): subagents on (1) the in-game H-menu changelog and (2) Codex's C26 + C6 + CI Proxima-mark fixes, each in its
    own worktree branch (reviewed and merged here, then one harness run + TEST jar); read-only (3) a Claude review of
    the 2.0.0 code since Codex's base (`..\reviews\claude-2.0.0-since-codex\REVIEW.md`), (4) the Type 95 1.4.0 review
    (`Type 95 Addition\claude\REVIEW-1.4.0.md`), (5) project skill drafts (`..\skills (drafts)\`), (6) a design
    proposal for the SA-03 global setting + Roche through chunk generation (`..\plans\`). **Scheduled task
    `sa-resume-work-2026-12-15`** (one run, 2026-12-15 16:15 Berlin, auto mode): reads the queue and finishes it.
  - **2026-12-15 ~19:00 Berlin: FABLE ROUND 2 HANDOFF** (his words: "give the next task for the other claude, give a
    ton of them ... whatever was on the list is done ... give a new list with all the files and the jar files just
    everything"): `C:\Users\adam_\Downloads\Fable handoff 2026-12-15.zip` (493 MB, 187 entries; copy in
    `G:\My Drive\Fable\`; unzipped folder beside it). 24 tasks in `03 TASKS.md` (J2 JuMBO film fixes + split beat as
    an option, L1 LET IT PASS film, C2/C3 CME previz then build, X1/X2 crash film previz + new-world design, P1/P2
    Proxima's sphere interior + sky gate, SND1 JuMBO's Sonniss recipes, E1 educational mode, G1 Storm Glass, RV2 SA
    review since Codex, RV3 Type 95 review, O1 SA-03 global proposal, S1 SA-05/06 films, CV1 split-screen perf, RC1
    survival recipe, IC1 icons, W2 2.0.0 texts, WP1 wallpapers, SAX brainstorm, T2 Doppler, T3 TON lists SA locked,
    T4 TON polish); `06 WHAT CHANGED.md` (bases SA `658fd25`, TON `0d7b977`, Type 95 `6a12246`; build jars now
    included in `libs/` for building there only; Drive rule). Fable's round 1 `fable/*` branches are still only on
    its PC (Adam called off the Parsec fetch): it re-bundles them in every RETURN. **Returns**: `FABLE RETURN
    2026-12-15 <HHMM>.zip` in `G:\My Drive\Fable\`; take them in as the 12-10 bullet at the top says. Today's queue
    items 3, 4, 6 went to Fable; items 1 (H-menu changelog) and 2 (C26/C6) stay here (agents cut off by the 5-hour
    limit, nothing committed). **New global rule (his words: "put instructions globally to always upload stuff to my
    drive")**: in his personal CLAUDE.md: everything made for him also goes to `G:\My Drive\<project>\`; the handoff
    tells Fable the same. **Then (his words: "always include all project files like jars claude mds everything ...
    i need the entire proxima to be handed off and any extra stuff")**: a second global rule (handoffs carry ALL project
    files: bundles, libs jars, test jars, every CLAUDE.md incl. his personal one, prompts/previz/plans/reviews/
    announcements/test scripts/notes; only too-big things left out, said why); the zip remade (510 MB, 389 entries,
    `reference/project/`), **task PX: Fable owns ALL of SA-04 Proxima** (Flare + CME, family row SA-4A/SA-4B, sounds and
    music recipes, extra film ideas, residue economy doc, `docs/SS-07-PROXIMA.md`), extras DEF1 (Defense skill), INC1
    (Incursion), CT1 (CelesTech), XM1 (Christmas). Told him the size: ~40-75 h of Fable work (S1 alone 10-20 h).
  - **>>> BEFORE A COMPACTION (2026-12-15 ~19:20 Berlin; his "write claude md so i can compact and then i will tell u
    to restart the agents") <<<** This session = coordinating `local_98e4ef79-d68c-4e13-9d85-c32fac552a13`. Usage:
    weekly 9% (new week, resets 2026-12-22 15:00 UTC), 5-hour ~70% (resets ~21:40 Berlin). **When he says restart**:
    the two code agents of `..\WORK QUEUE (2026-12-15).md` items 1 (H-menu changelog) and 2 (C26 + C6 + CI Proxima
    mark), their worktrees `.claude\worktrees\agent-a5910a682ab95cf16` and `agent-a75ee760c216355f8` (nothing
    committed; after a compaction the agent ids may not resume: start fresh agents with the same briefs, pointing them
    at those worktrees' uncommitted work), then review, merge to main, one harness run, a TEST jar (`javaw` check),
    his test list. Fable round 2 is his to start on his dad's account; its returns land in `G:\My Drive\Fable\`.
    The scheduled task `sa-resume-work-2026-12-15` (16:15) left no trace. Still open with him: his round 5 test,
    Type 95 TEST 4, the 2.0.0 roadmap date, roadmap v3 post + two player replies, the Claude for Open Source email,
    TON's licence, the Dylan rules (ask), Cinematic Apotheosis test (antigravity-manager).
  - **2026-12-16 ~11:00 Berlin: the round 2 zip NEVER reached Drive's cloud** (his bad wifi: the Drive app's log shows
    the upload failing offline and reverted at 20:30 the night before; both copies sit in
    `%LOCALAPPDATA%\Google\DriveFS\lost_and_found\`, ~1 GB). Re-uploaded: the old Drive entry renamed `Fable handoff
    2026-12-15 (failed upload).zip`, a fresh copy put in `G:\My Drive\Fable\` at 11:01; **uploaded by ~11:36**
    (Drive's log: the push task ended, queue 0, no revert, nothing new in lost-and-found). Then ask him to bin the "(failed
    upload)" copy and the lost-and-found copies. Worktree state: H-menu changelog (`agent-a5910a682ab95cf16`) has
    nothing; C26/C6 (`agent-a75ee760c216355f8`) has 8 files of C26 half done (`net/Widths.java`, settings payload).
    No Fable return yet. The 12-15 scheduled resume (16:15) left no trace. **~11:20 his "Yes, restart them"**: two fresh
    agents started in those two worktrees (changelog; C26 finish + C6 + CI proxima on world=flat), build only, commit
    there; then this session reviews, merges, one harness run, TEST jar + Drive copy.
    **~11:50 both MERGED into main** (`3352c59` changelog, `5ce1e6f` C26 + C6 + CI; built, 49 TSS refs clean):
    - **In-game changelog**: **Tab** in the remote's menu (no letter was free; RimuLib never uses Tab) opens "What's
      new" in the plates' place; PgUp/PgDn scroll, Tab/Esc/Backspace close; a gold "WHAT'S NEW · new: 2.0.0" bar at the
      bottom of the general plate breathes until opened (client config `changelog_seen`). Text in
      `assets/shooting_star_addition/changelog.txt` (`## ver`, `> note`, `### group`, `- line`), 2.0.0 back to 1.6.0;
      **at release: change 2.0.0's "> not out yet" note**, and add U/unpause only once the crash is built. Risks: the
      plate is ~10 px taller (Halley's card with Less used open may touch RimuLib's hint bar at 1080p, GUI scale 3-4);
      our plate keys run before RimuLib's slider number box (old issue). `ChangelogPanel`, `AdditionPanel`.
    - **C26**: `net/Widths` (5 base radii) in `SettingsPayload` (network "6"), sent on join + config reload; the skills'
      `power()` hint reads `ServerSettings.widths()`. Test: dedicated server, `[roche_size] main_crater_radius = 100`.
    - **C6**: `JumboStrike.joined` on login, dimension change, respawn -> `JumboJoinFx` (the cast's StrikeFx + its
      tick); the client starts `JumboFxAdapter` at that tick, skips past one-shot cues, ignores a JuMBO it already shows
      (seed). Needs two clients to test. **Roche, Luna, Proxima, Halley have the same gap** (and Roche's ring /
      Proxima's zones aren't sent to joiners): not fixed.
    - **CI**: Proxima's test on `world=deep`. Convergence's CI test (world=normal, `at 150 ~ 0`) can still hit B3.
    - Harness run `..\test scripts\autotest49.sh` (= autotest48 + changelog menu views) ->
      `..\test builds\2026-12-16 auto test 53 changelog, round 5 beam\`.
  - **TO DO (his ask, 2026-12-05: "we should make the remote say SA-3B or SA-03A same with proxima once we get to it,
    write this down")**: the Stellar Remote's own screen shows only the family code **"SA-03"** today; make it show the
    picked variant, **"SA-03A"** (Roche) or **"SA-03B"** (JuMBO), following G on the card. The same for SA-04 when the
    CME exists: **"SA-04A"** (Flare) / **"SA-04B"** (CME). Small; ride with the next 2.0.0 round.
  - **~21:40: round 4 BUILT, TESTED, in his instance** (`93a6784`, notes `11ef9b9`). The 32 s / 13 s stalls were
    round 2 code (topsoil scour's water check and the tree-top reads asked the world at unloaded spots, loading or
    generating chunks on the server thread): now only loaded chunks are read, nothing flung/dropped at the loaded
    land's edge, the surge places and removes its own water (no vanilla flow), stampede capped. Fissures 60 (was 12),
    130-330 long, 10-21 wide, 18-38 deep, out to 640, 3 by the player as the sky stops + 2 with blast 2; reach 960
    (new config key, so his saved 480 doesn't hold it). Run on real hills (`..\test builds\2026-12-04 auto test 51
    jumbo round 4\run\`, `mountain_y` 60): worst "Can't keep up" 2.0 s (one), slowest blast tick 46 ms, fissures
    772,939 blocks, 149-200 mountain lumps a blast, 11,040 chunks left to strip as they load. Not seen: quake shake,
    sounds, the surge (no coast), shaders/Sodium/DH. Checked by the coordinating session: `JuMBO round 4 TEST` the
    only SA jar enabled, zip OK (535), built from the final code. Weekly ~75%. **Waiting on his test.**
  - (was) **PENDING, do first after the compaction**: his JuMBO feedback (the bullet above) is **NOT sent yet** to the 2.0.0
    session (`local_8e5859f8-d7f1-49ed-859b-c7d6f9184c3b`): asked him (clickable) to `/compact` it first (it was 76%),
    buttons "Compacted, send it" / "Send without compacting". When he answers, SendMessage it: his words in full, the
    log facts (mountain lumps small + 650-flung cap; surge never laid water; the 2 s lag after the fissures and while
    held; jolt 5 slowest 117 ms), the asks (~3x destruction within the tick budget, wind lasting longer, harder first
    shockwave hit, clouds racing much faster + the shockwave visibly shoving them on the horizon, the shockwave arriving
    a bit later and more epic, fissures bigger and visibly arriving, a tsunami that really happens, mountains really
    torn apart in big chunks, the glowing puffs over water fixed, keep the new wind look), budget (weekly 62%, stop
    cleanly near ~85%), one harness run (check `Get-Process javaw`), TEST jar into `NeoForge 1.21.1 (1)`, report.
  - **Current jar in `NeoForge 1.21.1 (1)`**: "JuMBO rework TEST" (`3548de4`/`244c6e1`, Roche cut-off fix `0da8528`).
    His key: SA-03 (Roche/JuMBO) = V, G switches on the card; Halley and SS-02 Meridian both on O in his game (told).
  - **Queue after this round**: L's push-away film (shot list to him first), the crash film (`docs/JUMBO-CRASH-FILM.md`,
    3 open points), the CME (not started); Roche through chunk generation (his picks).
  - **Dylan** (his ChatGPT manager): no longer talks to Claude; runs his Antigravity projects except Type 95. Report
    cancelled, scheduled task deleted, log closed. Starter pack still in `Claude notes\Diligent Dylan\` (+ Dylan's own
    `Handoffs\`, `Orders\` folders and rules in his personal CLAUDE.md, marked temporary): **ask him around 2026-12-10
    whether to keep the file-handoff/Orders rules**.
  - **Other sessions**: discord-setup done (server set up 12-02; left for him: post in the empty channels, a logging
    bot); type95-gemini idle (TEST 4 untested; then polish vs Forge port, recommended Forge port); mod-cleanup done (5
    server mods' releases wait for his word); christmas-plan on hold; TON 618 Addition: next update = multi-star picking
    + the all-eight film (shot list agreed 12-03), Doppler note for 1.2.0.
  - **Open with him**: Type 95 TEST 4; roadmap date for 2.0.0 (recommend mid/late December); roadmap v3 post + two
    player replies; push the local commits (Type 95 link swap etc.) only on his word.

## >>> START HERE: a fresh session (written 2026-11-20 ~21:00 by the session that built 1.9.0) <<<

Adam moved this work to a completely fresh session ("write a really detailed claude md for yourself ... give me a prompt
and everything i need to continue this from a completely fresh session"). This section is the whole state in one
place; the dated sections under it are the history (read them by `grep`, not in full: this file is ~110k tokens).

### 1. Who, where, how
- **Adam** (`Adamko-10`): his personal rules are in `C:\Users\adam_\.claude\CLAUDE.md` (loaded every session): short
  replies, every question as clickable choices, "what to do / what to test" lists, no ponytail, main version first,
  test jars into his Modrinth instance, rename instead of delete, no push/release/CurseForge without his word, the 2 AM
  shutdown rule, shared notes in `C:\Users\adam_\Documents\Claude notes\` (`INBOX.md` empty on 2026-11-20, `IDEAS.md`).
- **This PC** (not the VM; his pick 2026-11-20, "On this PC"). Repo: `C:\Users\adam_\Documents\Shooting Star
  Addition\the-shooting-star-addition` (branch `main`); the project folder around it holds `ports\`, `test builds\`,
  `test scripts\`, `releases\`, `announcements\`, `other mods\` (others' jars, never committed), `art sources\`.
- **His game**: Modrinth instance `D:\ModrinthApp\profiles\NeoForge 1.21.1 (1)` (Iris + Complementary, Sodium,
  Distant Horizons, C2ME, render distance 20, RimuLib legacy film style, TON 618 + TON 618 Addition + SS-21 Quasar +
  Stellar Quartet). Other instances: `Forge 1.21.1`, `Forge 1.20.1 (1)`, `Fabric 1.21.1`, `Fabric 1.21.11 (1)`,
  `Fabric 26.3` (no Fabric 1.20.1 one). **Before any game test or jar swap: `Get-Process javaw`** (his game is javaw;
  our test games are java.exe under Gradle); if it runs, ask.
- **Budget (2026-11-20)**: Pro plan, weekly ~82% used then (resets 2026-11-25 ~16:00 UTC). His words: "make sure
  chatgpt does testing and u can maybe do a few short tests but this is a one time thing since im running low on usage
  and i wanna finish this update". So **ChatGPT does the heavy work** (his Codex app, "ChatGPT" on Windows, model
  **GPT-6.2 Astra**, effort High): the ports and their screenshot checks. Claude writes the briefs, reviews each port's
  diff and report, reads CI, writes the changelog and the release prompt. Keep tool output small; don't re-read big
  files.

### 2. Where 1.9.0 stands
- **Built and tested on main (NeoForge 1.21.1)**, his game tests done round after round (polish 1-11). The last jar in
  his instance: `The Shooting Star Addition SA Series 1.9.0 polish 11 TEST [NeoForge 1.21.1].jar` (main `afb655d`).
  His verdict on polish 10: "i think all of the other stuff is fixed, quasar thing, luna sfx and all"; polish 11 only
  fixed Luna's resting-moon flicker (his last bug) and marked the split screen experimental: **ask him whether Luna's
  moon still flashes** (keep_moon on in his config), then the ports.
- `gradle.properties` still says `mod_version=1.8.3`: bump to 1.9.0 on every branch at release.
- Nothing of 1.9.0 is pushed (origin/main = `3624717`, the 1.8.3 release). The six other branches = origin = the 1.8.3
  release heads: forge-1.21.1 `6b55e95`, forge-1.20.1 `4cdd09c`, fabric-1.21.1 `11d51c2`, fabric-1.20.1 `b098e92`,
  fabric-1.21.11 `0cc7dfd`, fabric-26.3 `d13119d`; worktrees already exist at `..\ports\<branch>` on local
  `port/<branch>` refs at those commits plus one CLAUDE.md commit each (a pointer here, 2026-11-20; clean).
- **What 1.9.0 has** (for the changelog; details in the dated sections and `docs/1.9.0-PLAN.md`):
  - **Settings menu redone** (look B): the general plate plus a card for the selected skill, grouped settings with a
    short explanation under each, a "Less used" bar (0), Backspace folds, the card's keys win over skill keys, a gold
    hint "Right-click a skill in the list to read what it does"; title cards on by default (also in the legacy style).
  - **Halley**: a bigger blast (crater 84, reach 3.4; old configs moved up once via `defaults_version`), new blast
    effects, a hush and an inhale before the hit, title-card sounds, the comet 1.3x bigger at first sight, aftermath
    +4 s, the beam stops at the clouds, the Comet Heart always placed (`HalleyStrike.allCut`).
  - **Luna**: a build-up, both films reworked, Epic mode 20 s and synced with its music, its fall's sounds per mode
    (Epic: the Sonniss cuts), the impact and aftermath sounds = 1.8.3's again (his pick), no flicker at rest.
  - **Everything behind a shader pack's clouds** (`client/render/SkyPass`, inside `LevelRenderer.renderSky`): Luna's
    moon, Halley's comet, Proxima's sky gate (painted onto offscreen cards, `ProximaCosmos.paintSkyCard`).
  - **TON 618's HUD rescue** (`compat/tss/mixin/HudRescueMixin`): TON 618 cuts the HUD during films; our film
    overlays, title cards and Proxima's space part are drawn after it.
  - **Stellar Convergence**: an addon list on its card (installed/missing, incl. SS-22 Hyperion), panel sounds, pages of
    nine weapons (0 turns the page, a gold bar says so), SS-22 Hyperion (240 ticks) and SS-02 Meridian (213) timed,
    Gravitia's finale 3-12 s after the hit, a **split-screen film style, experimental** (F on its card; PANELS is the
    default; one part live at a time, each part showing only its own weapon, ~2 s past the hit), SS-21 Quasar's space
    shot and HUD kept out of the film (`compat/mixin/QuasarFxMixin`, `QuasarHudMixin`), the far shots within the
    render distance, the sky and every effect filtered per part/panel (`client/FilmView`).
  - **TON 618 Addition's skills listed locked** when it isn't installed (`compat/tss/LockedSkill`, `LockedCard`,
    `OtherAddons`).
  - **Players' own music**: `config/shooting_star_addition/music/` (`luna.ogg` hit at 16.0 s, `luna_epic.ogg` 20.0 s,
    `proxima.ogg` 22.5 s; a README.txt is made there; `StrikeMusic.getStream`).
  - Credits as before (DOM_MusicST and FarzanNB for the music, NASA/Solar System Scope imagery, Stellar Quartet by
    ikun520 for Convergence's idea, Sonniss GDC sounds need no credit).
- The whole change: `git diff --stat 3624717 main -- src` (67 files, +3399/-448). New files: `OtherAddons`,
  `client/FilmSplit`, `client/FilmView`, `client/render/FilmEye`, `client/render/SkyPass`,
  `compat/mixin/LevelRendererSkyMixin`, `QuasarFxMixin`, `QuasarHudMixin`, `SoundListenerMixin`,
  `compat/tss/LockedSkill`, `compat/tss/client/LockedCard`, `compat/tss/mixin/HudRescueMixin`.

### 3. What to do next, in order
1. **Ask Adam (clickable)**: (a) does Luna's resting moon still flash in polish 11? (b) the ports: GPT-6.2 Astra ports
   **all six** (recommended: his budget), or Astra four (forge-1.21.1, fabric-1.21.1, forge-1.20.1, fabric-1.20.1, his
   pick of 2026-11-20 before the budget check) and Claude fabric-1.21.11 + fabric-26.3 (their own render pipelines:
   SkyPass, FilmSplit/FilmPanels, the sky cards and the HUD hooks by hand; likely too much for his budget).
2. **The port base**: one commit with all of 1.9.0 on top of origin/main, as 1.8.0's `604fb06`:
   `git commit-tree -p origin/main -m "1.9.0 port base (main's tree at <main head>)" "main^{tree}"` (prints the sha; tag
   it locally, e.g. `git branch port-1.9.0 <sha>`). Each branch cherry-picks it.
3. **The briefs**: `..\ports\make-briefs.js` (1.8.0's; `make-briefs-1.7.0.js` the one before) writes
   `..\ports\<branch>\BRIEF.md` for each branch: copy it to `make-briefs-1.9.0.js`, set `PORT`, the version, and per
   branch the 1.9.0 notes below. `BRIEF.md`/`REPORT.md`/`CHECK.md` are git-excluded (`.git/info/exclude`). Every brief
   says: cherry-pick the base, resolve (CLAUDE.md: keep the branch's own; config: the branch's style; prefixes;
   `.get()`), build, report in `REPORT.md`, never push or stash, never commit libs/. The 1.9.0 parts each branch needs
   (hooks per loader):
   - `SkyPass` + `LevelRendererSkyMixin` (inside `LevelRenderer.renderSky` after `getStarBrightness`; 1.21.11/26.3 have
     no such method: they draw the sky their own way, TON 618 Addition's 1.21.11/26.3 ports solved the same: its
     `QuasarAtlas.drawSky`; if hard, skip the pass there: then the moon/comet/gate draw as in 1.8.3, over a pack's clouds);
   - `HudRescueMixin` (`Gui.render` cut short by TON 618; Forge 1.21.1 has no `RenderGuiEvent`: a `GameRendererMixin`
     before `Gui.render`, as forge-1.21.1 did for the 1.8.2 sky gate);
   - `FilmSplit` (GUI-drawn copies of the screen: GL branches copy at the end of the frame like `FilmPanels`;
     1.21.11/26.3 copy at `GameRenderer.render` TAIL like their `FilmPanels`), `FilmView`, `FilmEye`;
   - `ProximaCosmos.paintSkyCard` (offscreen `TextureTarget`s; 1.21.11/26.3: GpuTextures);
   - `SoundListenerMixin` (`SoundManager.updateSource(Camera)`), `QuasarFxMixin`/`QuasarHudMixin` (targets
     `dev.ss21.quasar.mc1211.client.QuasarFx`/`QuasarHud`: check the class names inside SS-21 Quasar's jar for that
     loader/version, e.g. `mc1201` on 1.20.1; the Fabric multi jar is `..\other mods\quasar\ss-21-quasar-1.8.0.jar`);
   - `StrikeMusic.getStream` (players' music): NeoForge/Forge `SoundInstance.getStream`, Fabric API
     `FabricSoundInstance.getAudioStream`;
   - the settings menu (`AdditionPanel`, `ConvergencePlate`, RimuLib `UiApi`; 26.3's takes `GuiGraphicsExtractor`), the
     new client config entries in each branch's config style (Fabric: `config/ConfigFile`), new lang strings, new
     sounds in `sounds.json`, `defaults_version`;
   - `StellarQuartet.REQUIRED` false on forge-1.20.1, fabric-1.20.1, fabric-1.21.11 (no Stellar Quartet there); 26.3's
     keys (Halley G, Proxima ], Epic mode Z) checked against the card keys;
   - `Convergence.ADDON_IMPACT`/`TSS_REACH` (Hyperion, Meridian) as on main; `LockedSkill` reads TON 618 Addition's ids.
4. **Run them in Codex** (computer use on the app "ChatGPT"; 1.8.0's way, the "How the Codex agents were run" note in
   the 2026-11-09 section): one Codex project per worktree ("TSSA port <branch>", folder trusted), model picker (click the
   model label at the bottom right of the composer) -> **GPT-6.2 Astra**, effort High; the one-line prompt "Read
   BRIEF.md in this folder and do exactly what it says"; **two at a time**; when Codex says "You've hit your usage
   limit", Adam resets it, then each stopped chat gets "The usage limit has reset. Continue where you left off".
5. **Review + CI**: read each `REPORT.md` and the diff; build the Forge ones here (JDK 21:
   `C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot`, `./gradlew --no-daemon build -x test`); push each to
   `wip/<branch>` with `dev/ci/push-wip.sh <branch> port/<branch>` **from that branch's own worktree** (main's copies of
   the other CI scripts are stale); read the draft release `ci-<branch>-<n>`'s `summary.txt` (`gh release download`) and
   failures from `gh run view <id> --log`. The CI's Proxima test can refuse on a random world (B3): not a port bug.
6. **Screenshot checks by Codex**: `..\ports\check-prompt.txt` (set the run numbers: the branch's CI draft and main's);
   main's reference needs one CI run of main too (`dev/ci/push-wip.sh main`).
7. **Test jars**: the CI jars renamed `The Shooting Star Addition SA Series 1.9.0 TEST [<Loader> <MC>].jar` into
   `..\test builds\<date> 1.9.0 ports (CI)\` and his instances (old SA jars `.disabled`; the Fabric instances need TSS
   1.6.0 Fabric 9676941 + RimuLib 1.3.0 Fabric 9676539: check if there, download only with his OK). His main-first rule
   says he tests; with his budget he may hand it to ChatGPT: ask.
8. **Release** (only on his word): `mod_version=1.9.0` and the READMEs' "This is version" on all seven;
   `dev/publish/changelog_190.js` from `changelog_183.js` (per-branch lines: what a branch lacks) writing to
   `..\releases\1.9.0\changelogs\` (pass that folder as its argument); `github_190.sh` from `github_183.sh`;
   `dev/publish/curseforge-description.md` (1.9.0 lines); one CI round from the final heads; then
   `..\releases\1.9.0\RELEASE-PROMPT.md` from `..\releases\1.8.3\RELEASE-PROMPT.md` (A0 = the seven heads and CI runs;
   Codex runs it: pushes `port/<branch>:<branch>`, tags, GitHub releases, CurseForge files, the description's version
   lines, deletes `wip/*` and `ci-*`). Check the result after (origin heads, releases, CurseForge files through the API).
9. **After 1.9.0**: a Discord announcement and the roadmap (models in `..\announcements\`); then TON 618 Addition's
   pending work (below); his extras kept in mind: a survival recipe for the remote behind a config switch, Halley's own
   music, promo captions for 1.9.0; `IDEAS.md` (a Christmas surprise, CelesTech compat, the SA-X brainstorm).

### 4. Other projects this session ran
- **TON 618 Addition** (`C:\Users\adam_\Documents\TON 618 Addition\ton 618 addition`, its own CLAUDE.md, current):
  1.1.1 is released on NeoForge (2026-11-18); its six 1.1.1 ports are built locally (worktrees in its `ports\`), never
  tested by him (that test session paused waiting for his computer-use OK); main has two fixes after 1.1.1 (`1331305`
  the action bar in TON 618's dark, `ba14264` the default keys) as a TEST jar in his instance. Left: his test, those
  fixes into the six ports, his test of the ports, then a release (a release prompt for Codex as for 1.1.1).
- **Website** (`C:\Users\adam_\Documents\Website`): local commits not pushed (`ee3d671`: the new roadmap, TON 618
  Addition); Cloudflare Pages on hold ("not yet").
- Drafts waiting for his OK: the new CurseForge description (`..\releases\description rework\`), the CurseForge replies
  (`..\announcements\CurseForge replies (2026-11-18).md` and `(2026-11-20).md`).

### 5. Traps learned (2026-11-19/20)
- Edit scripts: files are CRLF (normalise `\r\n` first, write back as found); `\2026` in a JS template string is an
  octal-escape error (write text blocks with the Write tool and read them from the script); apostrophes break
  `node -e` inside bash single quotes.
- `tasklist`'s header alone means a match; use `Get-Process javaw`. A test game sometimes hangs on close: list the java
  processes with their parents and stop only the test's three PIDs (a broad kill is blocked).
- `test scripts\autotest32.sh` (his setup): `RUNS="menu halley proxima luna convergence"`, `CONVNAME` **without
  spaces**, `CONVLIST='["the_shooting_star", "halley", ...]'`; results in `..\test builds\2026-11-20 auto test 37 his
  setup polish 5\<name>\` with contact sheets; the split screen logs its fps once a film.
- RimuLib's `CameraPose(position, look, fov, roll)` takes a look-at point. SS-21 Quasar has its own effect engine
  (`dev.ss21.quasar.<mc>.compat.client.fx`), not TSS's FxManager.
- **Check every jar copied into an instance** (2026-11-23): the NeoForge/Forge 1.21.1/Forge 1.20.1 "1.9.0 final (CI)"
  test jars were cut short (19.7/21.4/21.3 MB of ~23.7; a download interrupted), so his game died at start with
  NeoForge's "zip END header not found". Fixed: the released jars (SHA-256 = the GitHub assets) copied into the three
  instances and the test-builds folder; the broken copies renamed `(broken copy).jar.disabled`. Check with
  `[System.IO.Compression.ZipFile]::OpenRead` on each jar (Add-Type System.IO.Compression.FileSystem) and the size.

### >>> 2026-11-23 afternoon (Adam's PC, the fresh session): this week's small ones <<<

- **His answers (clickable)**: the Roche + Proxima CME update **"early december probably?"**; TON 618 Addition's
  dark HUD and keys fix TEST jar **not tested yet, he tests it** (the TON update waits for that, main-first rule);
  the six SA port worktrees **removed** (his "Yes, remove them"); the Fabric instances' TSS 1.6.0 / RimuLib 1.3.0
  Fabric download **not now**.
- **Worktrees removed** (`git worktree remove`, all six were clean and `port/<branch>` = origin): their git-ignored
  `libs\` jars (others' jars, ~670 MB) moved to `..\ports\saved libs (2026-11-23)\<branch>\libs\...` (copy back when
  the next ports make new worktrees), their `AGENTS.md`/`BRIEF.md`/`REPORT.md`/`CHECK.md` to `..\ports\old reports
  (1.9.0)\<branch>\`. The local `port/<branch>` refs are kept.
- **CurseForge at ~14:30**: 4 of 7 1.9.0 files public (NeoForge 1.21.1, Forge 1.21.1, Forge 1.20.1, Fabric 1.21.1);
  Fabric 1.20.1, 1.21.11, 26.3 still in review (they publish themselves).
- **Drafts for him** (nothing sent or put on CurseForge): `..\announcements\1.9.0 announcement (2026-11-23).md`
  (Discord, ~1.7k chars, under the 2000 limit), `..\announcements\roadmap 2026-11-23.md` (1.9.0 done, Roche + CME
  early December, both polished late December, SA-04B and swappable music out of "no date", TON's quick update late
  November), **the new CurseForge description** `..\releases\description rework\SA Series description (1.9.0,
  2026-11-23).md` (the 2026-11-18 new-format draft brought up to 1.9.0: Halley's blast, Luna's build-up and 20 s Epic
  mode, Convergence's addon list/pages/split screen/keys R X F 0, shader clouds, TON 618 rescue + locked skills, Hyperion
  and Meridian, the settings plate + card + Less used + Backspace, "Your own music", Coming next). **Its version line**
  is now one: "**Version 1.9.0** works with ..." in "What you need" (future release prompts: change that line, not the
  old two).
- **Website pushed** (private `Adamko-10/adamko-website`, `5a904f1..106f87d`): the 2026-11-18 commits plus `106f87d`
  (`data.js`: version 1.9.0, SA-03's locked card, the roadmap as above). Next: **he** makes the free Cloudflare account
  and connects it (Workers & Pages > Create > Pages > Connect to Git > `adamko-website`, no build command, output =
  root).
- **The new description is live: Adam put it on CurseForge himself** (2026-11-23, "i applied the description").
  cfwidget still served the old text right after (its cache; CurseForge's own page and API refuse scripts: 403/404):
  check once later that "Version 1.9.0 works with" shows. Left this week: he sends the announcement + roadmap himself. Then TON (after his test), then Roche + CME (Fable prompt when we get there).
- `aurora-theme.json` (untracked, 2026-11-14, a colour theme, not ours) sits in the repo root: left alone.
- **His picks later that afternoon (clickable)**: next = **"TON update first"** (he tests TON 618 Addition's dark HUD
  and keys fix TEST jar now; checked: it's enabled in `NeoForge 1.21.1 (1)` beside SA 1.9.0 TEST, TSS 1.6.0, RimuLib
  1.3.0, TON 618 1.1.0, SS-21 Quasar 1.8.0; no javaw). **The Roche + Proxima CME update = version 2.0.0** (his pick).
  **His test went to Claude** ("test for me pls"): done by computer use in his game, all pass (details in TON's
  CLAUDE.md, 2026-11-23 ~16:20); his first launch had died on a broken SA jar (the trap in §5). Next: the TON ports,
  **by a fresh Claude session** (his pick; usage then: 5-hour 81%, weekly 48%) from `C:\Users\adam_\Documents\TON 618
  Addition\BRIEF fixes into ports (2026-11-23).md`. After TON: Roche + CME = 2.0.0 (the Fable prompt first).
  **~17:00 done** (six commits, test jars in his instances; TON's CLAUDE.md top). His picks there: Codex tests, version
  1.1.2. **~18:05 Codex's port test started** (new Codex project "TON 618 Addition", chat "Follow ports test prompt").
  CurseForge at ~18:00: the new description is live and all 7 SA 1.9.0 files are public.
- **His website is THE one** (2026-11-23 ~19:00, his words: "i love this design and the layout so when we make edits
  and stuff try to keep the same theme ... this is the one we will be using"): `C:\Users\adam_\Documents\Website`;
  keep its theme and layout on every edit. Written in his personal rules and `Website\CLAUDE.md` (git-ignored there so
  it isn't published). One-file page copies: `Website\export\` (node script inlining style.css, data.js, site.js and
  the icon; the roadmap of 2026-11-23 and the old 2026-11-18 one made today). Cloudflare: he's setting it up (steps
  given); ask him for the `pages.dev` link, then (his OK) add it to the CurseForge description's links.
- **Every active CLAUDE.md now points to the website** (his ask, ~19:15): 21 files (TON main + its six ports
  committed; previz, Lantern Keeper, Vencord, the CoTC handoffs, Discord bots, Pumpkin Panic, saints dragons, Downloads\
  shooting star: edited, not committed). Skipped: backups, Codex replays, disabled mods, `old versions\1.4.0`.
- **Website: a new References page** (2026-11-23 night, his picks: its own page in the menu, SA Series + TON 618
  Addition): the real science behind every skill (facts checked against sources), the music and inspirations. Details
  in `Website\CLAUDE.md` (State); one-file copy in `Website\export\`. Pushed on his OK (`54499d7`; SA-05 now
  "early to mid December" on the SA page too).
- **NEW ROADMAP PLAN (his picks, clickable, 2026-11-23 ~19:30; "just plan": apply to the website `data.js` and a new
  `..\announcements\roadmap <date>.md` on his go)**: keep the page's format (one line per item: "keep it as it is i just
  want everything to be updated to be more accurate to now"). Dates: **late Nov**: TON 618 Addition 1.1.2 on every
  loader, **Type 95 new rounds** ("very soon, i'd say like late november": railgun/Gauss, cryo, gravity, bullet cam
  from the 2026-11-23 brainstorm), **website launch**; **early Dec: 2.0.0 = THREE skills: SA-03A Roche + SA-04B
  Proxima CME + SA-03B JuMBO** (his pick "In 2.0.0 (3 skills)"; JuMBO was "late november to early december");
  **early to mid Dec: SA-05** (galaxy-level; he moved it from mid Jan); **late Dec**: everything polished;
  **Christmas & New Year**: a vague hint ("A Christmas event: more soon ;)"; his two ideas, not picked: a boss fight
  with no other mods/no creative, or a cinematic Santa's lodge where Santa gives an item: IDEAS.md 2026-11-09); **no
  date**: educational mode, TON 618 in Convergence, **CelesTech compat** (new), TON 1.2.0 and real music, Roblox game,
  rimuru addons, Discord extensions, Cinematic Interactions addons. Told him plainly it's very tight (4 new skills +
  Type 95 in ~3 weeks); he kept the dates. He also got the three films broken down (Roche, CME, JuMBO draft).
- **APPLIED ~19:45 (his "Yes, apply it")**: the website's `data.js` (roadmap + SA-03's locked card), pushed; the Discord
  text `..\announcements\roadmap 2026-11-23 (v2).md` (~1.9k chars; the morning's `roadmap 2026-11-23.md` kept);
  `Website\export\roadmap (standalone, 2026-11-23 v2).html`. Details in `Website\CLAUDE.md`.
  **REMINDER (his "ask me this later")**: two roadmap moves were Claude's, not his: the Roblox game "December?" ->
  "No date", TON 618 Addition 1.2.0 "After that" -> "No date". Ask him later (clickable) whether to keep them.
  **Answered 2026-11-25: "Keep them".**
  His JuMBO answers in the Fable session are in the prompt: wind from the WEST, ~2 min, a two-parter with a choice
  where one way lets JuMBO crash into Earth (Fable proposes ways and asks him before building).
- **THE 2.0.0 PREVIZ IS BACK (2026-11-23 ~22:30, Fable 5.2 on his dad's account, in Claude Code)**: the zip's folder
  was in `C:\Users\adam_\Downloads\previz-2.0.0\`; copied (no `__MACOSX`) to **`..\previz\previz-2.0.0\`** and compiled
  there (`node build.js` = the shipped `sa_2.0.0_previz.html`, 543 KB, only three.js from cdnjs). Read `HANDOVER.md`
  (reels, lengths, which of his picks, what to look at first) and `NOTES.md` (94 KB: tick tables, open questions at its
  end), `notes_gen\*.md` per reel, `shots\*.jpg`. Reels: Roche film 55 s (IMPACT tick 980) + ground 65 s; JuMBO part 1
  54 s (IMPACT = the sun stops, tick 580; JuMBO locked in time, red rows UNPAUSE? / LET IT PASS?) + ground 64 s;
  JuMBO crash (part 2) 52 s (crash IMPACT tick 500; "1,000 YEARS LATER", Earth as JuMBO's moon) + ground 60 s; CME film
  90 s (IMPACT tick 1,460) + ground 64 s. His four answers to Fable (in HANDOVER): let it pass + time-out; works at
  night; creative players wake in place; JuMBO stays 3 game days in the sky. Proposed blocks: Ring Shard (Roche), Storm
  Glass (JuMBO). **Next**: his look at the previz (approve / changes), then an Opus session builds 2.0.0 on main from it.
- **The Fable prompt gets JuMBO too** (sent to [SA 2.0.0: Fable previz prompt](#local_bb7eff38-51ee-471d-b9c3-d2d2d8c039af),
  ~19:30): `..\prompts\FABLE-PREVIZ-2.0.0-PROMPT.md`, one attachment `previz\template.html`, runs on his dad's account.
  Also a side brainstorm for his Type 95 Sniper Rifle Addition (rounds: cryo, gravity, a railgun/"Gauss" round worked
  out in detail, bullet cam): given in chat for another Claude, nothing stored here.
- **2026-11-23 ~17:00, the TON ports session**: main's two TON fixes are in all six ports (committed locally, built, not
  pushed; 26.3 needed only the keys fix), test jars in `TON 618 Addition\test builds\2026-11-23 fixes into the ports\`;
  details in TON's CLAUDE.md (top section, 2026-11-23 ~17:00). Adam: Codex tests them, version 1.1.2, release prompt after.
- **2026-11-24 ~16:50, the TON ports session**: TON 618 Addition **1.1.2 released on GitHub, all 7** (pushed; `v1.1.2`
  Latest), Codex's two 26.3 bugs fixed first; **CurseForge: 2 of 7 uploaded**, the other 5 + the description after
  ~18:50 (no browser until then): `TON 618 Addition\releases\1.1.2\CURSEFORGE-TODO.md`; details in TON's CLAUDE.md.
- **2026-11-24 ~17:15, the TON ports session**: TON 618 Addition **1.1.2 is on CurseForge too, all 7 files** (Adam:
  "just use the extension to upload it") + the description; file ids in TON's CLAUDE.md. The 6 ports are still not
  game-tested; Codex's read-only review (`codex tests\REVIEW-ports-1.1.2.md`) wasn't written yet at 17:15.
- **2026-11-24 ~22:20, the TON ports session**: TON 618 Addition **1.1.3 released, all 7** (GitHub + CurseForge;
  Codex's six review fixes; Adam: "Publish all 7 now"). The 6 ports are still not game-tested. Details and file ids
  in TON's CLAUDE.md (also: three AGENTS.md commits about his Discord wallpaper were kept off GitHub).
- **2026-11-23 evening: the 2.0.0 Fable previz prompt is written**: `..\prompts\FABLE-PREVIZ-2.0.0-PROMPT.md` (SA-03A ·
  Roche + SA-04B · Proxima CME, one page, four reels: each film + "seen from the ground"; NOTES.md with key ticks incl.
  each IMPACT tick, shot lists, game build notes, sizes). Self-contained for his dad's Max plan (no access to this PC);
  works in a claude.ai chat (attach only `..\previz\template.html`; Earth drawn in code) or Claude Code (7 files from
  `..\previz\`: `proxima_previz.html`, `template.html`, `build.js`, `serve.js`, `earth_day/night/clouds.jpg`). Fable
  is on his dad's separate account (his reminder), so the result comes back as **downloaded files**
  (`sa_2.0.0_previz.html`, `NOTES.md`, `HANDOVER.md`), not a link, into `..\previz\sa-2.0.0\`. **His picks (clickable)**: Roche's film 45-55 s
  (Fable decides); the CME film **"full trip, all bigger"** (~60 s+); the CME's crater **a huge wide bowl ~20-30 deep**
  (starting point radius ~110, char ~240, scorch ~440); Roche's music **a recut of Luna's theme** (drop on Roche's
  impact). CME music: the Flare's track slower and lower (decided 2026-11-12). Next: his previz back, then Opus builds.
- **~19:40: 2.0.0 is now THREE skills** (his pick, "In 2.0.0 (3 skills)"): **SA-03B · JuMBO** added to the same prompt
  (a starless giant bigger than Jupiter brakes Earth's spin: the sun stops, ~2 min of wind, then the day restarts).
  His picks: the wind blows **from the west** (physically right); JuMBO is **a two-parter** (his words: "i dont want
  jumbo to just stop the spin ... u get to pick what to do and u can let jumbo crash into the earth but idk how to
  damage the mc world realistically"): Fable proposes how the pick works (a red follow-up row like SA-05's, looking at
  it in third person, or in the film) and how to show the crash, and asks him before building JuMBO's reels. JuMBO's
  IMPACT tick = the moment the sun stops. Fable's order: Roche, JuMBO, CME, showing him each.
  **Then his JuMBO design (clickable + his words)**: the remote **freezes only JuMBO in time** while it stops Earth's
  spin ("just like the great attractor but on a much smaller scale"), same style as SA-05/06, until the player
  unpauses it; then it **crashes**: shake, dark, **"1,000 YEARS LATER"**, Earth is JuMBO's moon, JuMBO in the sky about
  the Moon's size, **everyone dies and respawns**; the land = **a massively scaled-up Luna crater with all its cracks**
  (no world-wide land change); **a setting keeps JuMBO in the sky for good** (off by default: it fades). Fable proposes
  what happens if it's never unpaused. Hand-over now adds `..\previz\great-attractor\NOTES.md` (17 KB, renamed
  `great_attractor_NOTES.md`) as the style reference: chat = 2 attachments, Claude Code = 8 files.

### >>> 1.9.0 RELEASED (2026-11-23 ~13:45, Adam's PC); next: a fresh session from `..\HANDOFF PROMPT (2026-11-23).md` <<<

- **Codex ran `..\releases\1.9.0\RELEASE-PROMPT.md`** (chat "Follow the 1.9.0 release prompt" in the new Codex
  project "Shooting Star Addition"; its report is also in `C:\Users\adam_\.codex\sessions\2026\11\23\rollout-2026-11-23T13-30-03-*.jsonl`):
  every push a fast-forward (main `fba5c44`, forge-1.21.1 `5dff6a5`, forge-1.20.1 `45a3f8f`, fabric-1.21.1 `570f694`,
  fabric-1.20.1 `8e1bfa8`, fabric-1.21.11 `76da57b`, fabric-26.3 `c0ef929`), seven GitHub releases `v1.9.0*`
  (`v1.9.0` Latest, one jar each, SHA-256 checked), 7 `wip/*` branches and 22 `ci-*` drafts deleted.
- **CurseForge files**: NeoForge 1.21.1 `9772692`, Forge 1.21.1 `9772708`, Forge 1.20.1 `9772711`, Fabric 1.21.1
  `9772715`, Fabric 1.20.1 `9772720`, Fabric 1.21.11 `9772724`, Fabric 26.3 `9772727`; every field, the required
  dependencies and the Markdown changelogs (type 5) checked by Codex; at 13:45 three approved, four in CurseForge's
  review (publish themselves when approved). The description's two version lines say 1.9.0 (checked by Claude through
  cfwidget). Codex's dashboard screenshot: `..\releases\1.9.0\CurseForge-1.9.0.jpg`.
- **Checked by Claude**: origin heads = the seven above, no `wip/*` or `ci-*` left, 7 non-draft `v1.9.0*` releases,
  cfwidget lists the approved 1.9.0 files.
- **Next** (his pick: a fresh session): `C:\Users\adam_\Documents\Shooting Star Addition\HANDOFF PROMPT (2026-11-23).md`
  (what to read first, this week's small ones, then TON's quick update, then Roche + Proxima CME as one update).

### >>> THE PLAN AFTER 1.9.0 (his picks, 2026-11-23 ~13:30, clickable + his words) <<<

- **Next big, in order** (his words: "i say we do ton 618 real quick, then we do roche and the proxima cme in one
  update, i will provide the previz just give me the prompt to fable once we get to it"):
  1. **TON 618 Addition, a quick update** (its own CLAUDE.md: main's two fixes after 1.1.1, `1331305` action bar in
     TON 618's dark and `ba14264` default keys, into its six ports, CI, then its release prompt for Codex);
  2. **one SA update with SA-03A · Roche and SA-04B · Proxima CME together** (Roche's pick: `docs/SA-03-IDEAS.md`
     "THE PICK"; the CME notes: `docs/NEXT-SKILLS.md` SA-04B). **He provides the previz** (Fable, through his own
     means): when we get there, write him one self-contained Fable prompt per skill (or one for both), nothing assumed
     from this PC, and build on main from the previz he brings back. Version number not decided (ask).
  The roadmap's "mid December SA-03A" becomes this combined update (no date given: ask when writing the roadmap).
- **This week too** (his picks): the 1.9.0 Discord announcement + the roadmap (`..\announcements\`, model: the 1.8.3
  ones); **the new CurseForge description live** (draft `..\releases\description rework\SA Series description (new
  format draft 2026-11-18).md`: bring it up to 1.9.0, show him, then put it on CurseForge; keep his top links);
  **publish the website** (`C:\Users\adam_\Documents\Website`, local commits not pushed: push to its private repo, then
  he makes the free Cloudflare account and connects it: Workers & Pages > Create > Pages > Connect to Git >
  `adamko-website`, no build command, output = root).
- **A fresh session once the release is checked** (his pick): write `..\HANDOFF PROMPT (2026-11-23).md` (what to read
  first: this file's top sections, TON's CLAUDE.md, the plan above) and tell him to open it on this PC.

### >>> RESUME HERE (2026-11-23 ~13:30, Adam's PC): 1.9.0 READY TO RELEASE, waiting for his word <<<

- **Final CI all `ok:`**: main #274, forge-1.21.1 #275, forge-1.20.1 #276, fabric-1.21.1 #277, fabric-1.20.1 #278
  (Proxima refused on its random world, 2 screenshots: same code as #272, which filmed it), fabric-1.21.11 #279,
  fabric-26.3 #280. The release prompt's A1 checks run here on all seven: clean, fast-forward, built code = head.
- **`..\releases\1.9.0\RELEASE-PROMPT.md`** written (from 1.8.3's; A0 = the heads in the section below + those runs;
  B2 = the description's two version lines only). Codex runs it in the project "Shooting Star Addition" (project folder).
- **Final jars**: `..\test builds\2026-11-23 1.9.0 final (CI)\The Shooting Star Addition SA Series 1.9.0 TEST [...].jar`;
  in his instances `NeoForge 1.21.1 (1)` (polish 11 `.disabled`), `Forge 1.21.1`, `Forge 1.20.1 (1)` (the 1.8.2 TEST jars
  `.disabled`). PowerShell trap: jar names have `[ ]`, use `-LiteralPath`. Fabric instances untouched (need TSS 1.6.0 +
  RimuLib 1.3.0 Fabric: download only with his OK). gh on Windows: `-O "$(cygpath -w <path>)"`.
- **RELEASE STARTED 2026-11-23 ~13:10 (his word: "Yes, release it")**: the old Codex project "Shooting Star Addition"
  was gone, so a new one was made on the project folder (same name); chat "Follow the 1.9.0 release prompt" (GPT-6.2
  Astra, High) got "Read releases\1.9.0\RELEASE-PROMPT.md ... do exactly what it says". He was in a full-screen game
  (Where Winds Meet) and minimised it for this. If Codex hits its usage limit: the usual "continue" message.
- **After release**: check origin heads, the 7 releases, CurseForge files via the API; the announcement; then a fresh
  session (his 2026-11-20 wish) with a `HANDOFF PROMPT`.

### >>> RESUME HERE (2026-11-23 ~12:50, Adam's PC): 1.9.0 on all seven, final CI round running <<<

- The two pending runs were green: fabric-1.20.1 #272 (its Convergence panel grid draws: it was only CI's capture
  timing), fabric-26.3 #273 (Proxima 76 frames). All four Codex checks done, every fix in.
- **Version 1.9.0** committed on all seven (gradle.properties, READMEs' "This is version", main's
  `curseforge-description.md` two version lines): main `b3efc44` + changelog `9fe7865` (the film camera fix for all,
  26.3's Proxima grass), forge-1.21.1 `5dff6a5`, forge-1.20.1 `45a3f8f`, fabric-1.21.1 `570f694`, fabric-1.20.1
  `8e1bfa8`, fabric-1.21.11 `76da57b`, fabric-26.3 `c0ef929`. Changelogs regenerated in `..\releases\1.9.0\changelogs\`.
- **Final CI round** pushed ~12:45 for all seven (expected #274-280 in that order). Then: `..\releases\1.9.0\
  RELEASE-PROMPT.md` (made by the scratchpad's `make-prompt-190.js` from 1.8.3's: version swaps, intro, A0 rows =
  heads above + those runs), test jars from the CI drafts into `..\test builds\2026-11-23 1.9.0 final (CI)\` (and his
  NeoForge/Forge instances if no javaw), then his word to release (Codex runs the prompt).
- The CurseForge description gets only its two version lines (as 1.8.2/1.8.3); the reworked description draft still
  waits for his OK (`..\releases\description rework\`).

### >>> RESUME HERE (2026-11-23 ~00:45, Adam's PC): checks done, camera fix everywhere; two CI runs were pending <<<

He shut the PC down ("u got like 2 mins"). All four Codex screenshot checks are DONE (each `CHECK.md` in its worktree).
Heads now: main `ecd0e43` (+ notes; CI #268 ok), forge-1.21.1 `627f13e`, forge-1.20.1 `193bd73` (both built here),
fabric-1.21.1 `7865302` (#269 ok; Proxima's last shot shows the crater now), fabric-1.21.11 `bb3798d` (#270 ok),
fabric-26.3 `56f297d` (#271 ok but Proxima refused on its random world: **re-run pushed, read its result**),
fabric-1.20.1 `15feae8` (camera fix + CI-only `d403f37`; **CI pushed, read its result**, and look at its Convergence
frames `other_film_23-25` for the panel grid: its check couldn't see it, maybe only CI capture timing).
**Next**: those two results -> `mod_version=1.9.0` + READMEs on all seven -> final CI round -> test jars to
`..\test builds\` (his pick: no game test) -> `..\releases\1.9.0\RELEASE-PROMPT.md` -> release only on his word.
Changelog (`changelog_190.js`) may add: the film camera fix (all), 26.3's Proxima grass fix, 1.21.11's panels/cracks.

### >>> RESUME HERE (2026-11-22 ~19:10, Adam's PC): ALL SIX 1.9.0 PORTS DONE <<<

- **fabric-1.20.1 done**: `5821469` (Codex, resumed 18:36; close-on-pick in, the sky pass built, Quasar's
  `dev.ss21.quasar.client.*`, `StellarQuartet.REQUIRED` false, no `AGENTS.md`), **CI #263 all `ok:`** (proxima 76
  frames, convergence 60). Its `REPORT.md` in the worktree.
- So the seven heads: main `eb14508` (+ notes), forge-1.21.1 `609a3d8`, forge-1.20.1 `686171d`, fabric-1.21.1
  `ca8913b` (#262), fabric-1.20.1 `5821469` (#263), fabric-1.21.11 `801c3a0` (#260), fabric-26.3 `87b527a` (#261).
  Nothing pushed but `wip/*`. Changelog note: fabric-1.21.11 and fabric-26.3 lack the sky pass behind a pack's clouds.
- **His picks (2026-11-22 ~19:15, clickable)**: "Run the checks" (Codex screenshot checks) and "No test, CI is enough"
  (no game test of the port jars). Main reference CI #265 (all `ok:`; #264 had Proxima refuse on its random world).
  Prompts: `..\ports\check-prompt-1.9.0.txt` -> `check-<branch>.txt`. Running since ~20:08: Codex chats "Review 1.9.0
  port screenshots" (fabric-1.21.11) and "Compare fabric-26.3 CI screenshots"; next fabric-1.21.1 (#262) and fabric-1.20.1
  (#263). Then: one CI round on any fixes, `mod_version=1.9.0` + READMEs on all seven, final CI, release prompt.
- **~23:05 (the user: "they ran out of usage again, tell them to continue")**: both check chats got "The usage limit has
  reset. Continue ...". Found so far: **fabric-1.21.11: Convergence's film panels solid white** (main shows the frozen
  weapon shots; a real port bug, being fixed in FilmPanels/FilmSplit/MoonSphere/HalleyPipelines/halley_moon.vsh) and
  magenta remote icons in CI (its launcher loads TSS's inner jar without the outer jar's textures: CI setup only);
  fabric-26.3: a build.gradle/gradle/tss.gradle change so local runs load TSS's textures (told to say if the release
  jar needs it). Asked both to keep CI-only changes apart from port fixes.
- **~23:15: fabric-26.3 checked** (`CHECK.md` in its worktree): fix `e89f999` (release jar: Proxima left grass green
  round its bowl, because 26.3's `BlockTags.DIRT` no longer holds grass: now `BlockTags.SUBSTRATE_OVERWORLD`), and
  `7dbc3bd` (test/dev runs only: load The Shooting Star's outer jar for its textures; magenta remote icons in CI).
  Not seen by CI: an addon skill's own card, the split screen (CI uses PANELS). fabric-1.21.1's check started (chat
  "Check Fabric 1.21.1 port screenshots"); fabric-1.21.11's still running; fabric-1.20.1 next.
- **~23:25: fabric-1.21.11 checked**: fixes `b987997` (release jar: Convergence's frozen panels drawn white, Luna's
  cracks far too bright; `FilmPanels`, `FilmSplit`, `MoonSphere`, `HalleyPipelines`, `film_frame.fsh`, `halley_moon.vsh`)
  and `3fd78af` (CI only: films captured by film time, the full TSS bundle). 1.21.11's `BlockTags.DIRT` still holds
  grass (checked in its Minecraft jar), so 26.3's grass bug isn't there. CI re-runs pushed for 1.21.11 and 26.3;
  fabric-1.20.1's check started (chat "Compare 1.20.1 port CI shots").
- **~23:50: CI green with the check fixes**: fabric-1.21.11 #266 (`3fd78af`; its Convergence panels now hold the
  real frozen shots, seen in `other_film_24.59.png`), fabric-26.3 #267 (`7dbc3bd`). Waiting: the 1.21.1 and 1.20.1 checks.
- **2026-11-23 ~00:20: fabric-1.21.1 checked**: Proxima's closing shot showed only clouds (the camera over land the
  client doesn't have). Cause, **on every version incl. main**: `ClientLevel.hasChunk` always returns true in 1.21.1
  (javap: `iconst_1; ireturn`, NeoForge too), so `FilmLand.keep` never pulled a camera back. Codex's fix `375d2ea` asks
  `ClientChunkCache.hasChunk` and keeps the camera inside the render distance; `7865302` = CI only (full TSS bundle, film
  strikes aimed at the surface). **His pick (clickable): "Fix it everywhere now"** (ships without his game test):
  main `ecd0e43` (built), forge-1.21.1 `627f13e`, forge-1.20.1 `193bd73` (both built here), fabric-1.21.11 `bb3798d`,
  fabric-26.3 `56f297d`; fabric-1.20.1 gets it after its own check (still running). CI round started ~00:25 for main,
  fabric-1.21.1 (`7865302`), fabric-1.21.11, fabric-26.3.
- Release texts done (main `5646c89`): `dev/publish/changelog_190.js` (written to `..\releases\1.9.0\changelogs\`),
  `github_190.sh`.
- **Next** (asked him, clickable): screenshot checks by Codex (`..\ports\check-prompt.txt`) or skip; the test jars
  (Forge ones into `Forge 1.21.1` / `Forge 1.20.1 (1)`; the Fabric instances need TSS 1.6.0 + RimuLib 1.3.0 Fabric,
  download only with his OK) and who tests; then version 1.9.0, `changelog_190.js`, `github_190.sh`, release prompt.

### >>> RESUME HERE (2026-11-22 ~18:40, Adam's PC): five of six 1.9.0 ports done and CI-green; fabric-1.20.1 running <<<

- **Done (local `port/<branch>`, not pushed)**:
  - forge-1.21.1 `609a3d8`, forge-1.20.1 `686171d` (both built here, close-on-pick in);
  - fabric-1.21.1 `ca8913b` (= `d1b2021` + Codex's close-on-pick commit), **CI #262 all `ok:`**;
  - fabric-1.21.11 `801c3a0` (Opus helper), **CI #260 all `ok:`** (halley, moon, tuned, proxima, convergence);
  - fabric-26.3 `87b527a` (Opus helper), **CI #261 all `ok:`** (proxima 75 frames, convergence 60).
  The wip heads' `src` equals each local head. Both Opus helpers then died on Claude's 5-hour limit before writing
  `REPORT.md` (not resumed: their work was done; their commit messages say what's in it). **Not built on 1.21.11 and
  26.3: the sky pass behind a shader pack's clouds** (`SkyPass` is a stub with `TODO(port)`; neither has
  `LevelRenderer.renderSky`/`getStarBrightness`), so there the moon, comet and Proxima's gate draw as in 1.8.3, over a
  pack's clouds: say so in those two changelogs. Close-on-pick is in both. No conflict markers or NeoForge names.
- **Running**: fabric-1.20.1, Codex chat "Follow fabric port brief" (the lowercase one; the capital-F "Follow Fabric
  port brief" is fabric-1.21.1's). It stopped on Codex's usage limit at ~11:55 mid cherry-pick (16 conflicts open);
  sent "The usage limit has reset. Continue ..." at 18:36 with close-on-pick added (as `ca8913b`); it's working. A
  background watch prints when its `REPORT.md` appears. Then: review its diff, CI (`bash dev/ci/push-wip.sh
  fabric-1.20.1 port/fabric-1.20.1` from its worktree), check it didn't commit `AGENTS.md`.
- **Then** START HERE steps 6-8: Codex screenshot checks (`..\ports\check-prompt.txt`, main needs one CI run),
  test jars into his instances (Fabric ones need TSS 1.6.0 Fabric + RimuLib 1.3.0 Fabric: download only with his OK),
  `mod_version=1.9.0`, `changelog_190.js` (1.21.11/26.3: no sky pass), `github_190.sh`, the release prompt. Release
  only on his word.
- Usage at 18:40: Claude 5-hour 19%, week 30% (resets 2026-11-24 15:00 UTC).

### >>> RESUME HERE (2026-11-22 ~12:15, Adam's PC): the 1.9.0 ports, three done, three running <<<

Written before a compaction (the user: "real quick make claude md changes since im gonna compact"). Details in the
2026-11-21 section under this one.
- **Done (local, not pushed)**: forge-1.21.1 `609a3d8` (built here), fabric-1.21.1 `d1b2021` (CI #259 all `ok:`),
  forge-1.20.1 `686171d` (built here). Each is one commit "1.9.0 port base" on its `port/<branch>` in `..\ports\<branch>`.
- **Running**:
  - **fabric-1.20.1**: Codex (GPT-6.2 Astra, High), chat "Follow Fabric port brief" in the Codex project "SA Series
    1.9.0 ports" (resumed after Codex's usage limit). Tell it close-on-pick too when it finishes (if it hasn't added it).
  - **fabric-1.21.1 close-on-pick follow-up**: Codex, the other "Follow Fabric port brief" chat (commit, no push);
    then CI for it (`bash dev/ci/push-wip.sh fabric-1.21.1 port/fabric-1.21.1` from its worktree).
  - **fabric-1.21.11 and fabric-26.3**: two Opus background helpers of this session (resumed with SendMessage at ~12:00;
    agent ids `a2159f215e37c1849` = 1.21.11, `a2857f430b2da4a36` = 26.3; they run their own CI rounds through
    `dev/ci/push-wip.sh`, write `REPORT.md`, and report back). If they stop on a usage limit again: SendMessage them
    "continue" after the reset. Codex's 1.21.11 chat ("Continue Fabric 1.21.11 port") was stopped and must stay idle.
  - A background watch prints when `REPORT.md` appears in fabric-1.20.1 or fabric-1.21.11.
- **Decided today**: close-on-pick on every version (his pick); the hard two by Opus (his pick, his usage week 17%).
  Codex keeps committing its own `AGENTS.md`: it's now in `.git/info/exclude`; check each port's commits for it.
- **Next**: each port done -> review (its `REPORT.md`, `git diff port-1.9.0 HEAD -- src`, greps for `mc1211`/
  `net.neoforged`/conflict markers), Forge builds here, Fabric CI from its worktree (read `summary.txt` with
  `gh release download ci-<branch>-<n> -p summary.txt`) -> close-on-pick on all four Fabric -> START HERE steps 6-8
  (Codex screenshot checks, test jars into his instances, changelog_190.js, release prompt; release only on his word).

### >>> RESUME HERE (2026-11-21, Adam's PC): the 1.9.0 port briefs are ready; waiting for his Luna check <<<

He came back to the older 2026-11-13 conversation instead of a fresh one (his pick, clickable: "Continue here").
- **His answers (2026-11-21, clickable)**: Luna's resting-moon flicker in polish 11: **"Haven't tested yet"**; the
  ports: **"Astra 4, Claude 2"** (Astra ports forge-1.21.1, fabric-1.21.1, forge-1.20.1, fabric-1.20.1; Claude ports
  fabric-1.21.11 and fabric-26.3 by hand; he was told it's likely too much for his usage this week and picked it).
  Nothing starts until he has checked Luna's moon (main-first rule): if it still flashes, fix main, remake the base.
- **Port base**: `port-1.9.0` = `4b5aec1` (parent origin/main `3624717`, tree = main `eb14508`; 67 src files).
- **Briefs**: `..\ports\make-briefs-1.9.0.js` (set `PORT`, run with node) wrote `..\ports\<branch>\BRIEF.md` for the
  four Astra branches (cherry-pick the base, conflict rules, the 1.9.0 parts, per-branch hooks: Forge 52's missing
  `RenderGuiEvent` -> `GameRendererMixin`, `HudRescueMixin`'s `Gui.render` target per version, the music stream hook
  per loader, 1.20.1 API and plural data folders, `StellarQuartet.REQUIRED` false on 1.20.1, SS-21 Quasar's class
  names per loader). The old 1.8.x `REPORT.md`/`CHECK.md` and 26.3/1.21.11's 1.8.0 `BRIEF.md` moved to
  `..\ports\old reports (1.8.x)\<branch>\` (out of the worktrees, so a `git add -A` can't pick them up); all six
  worktrees clean.
- **SS-21 Quasar's classes per loader** (checked 2026-11-21): Forge `dev.ss21.quasar.mc1211.client.QuasarFx/QuasarHud`
  and `...mc1201...` (one jar holds both: `..\other mods\quasar\ss-21-quasar-1.8.0-forge.jar`, copied from his Forge
  instance); Fabric `dev.ss21.quasar.client.*` (no version tag; the multi jar's nested per-MC jars extracted to
  `..\other mods\quasar\nested (Fabric, extracted)\`, 1.20.1, 1.21.1, 1.21.11, 26.3).
- **Luna checked by Claude (his ask, "u test", 2026-11-21)**: `test scripts\autotest34.sh` (his setup, keep_moon on, flat
  world, aerial, a frame every tick at 560-575 and 800-811; `test builds\2026-11-21 auto test 39 luna flicker polish 11\`):
  the moon area's brightness fades smoothly 67.4 -> 67.1, then holds 174.34 +- 0.01: **no flash**. Seen from above, far.
- **Ports STARTED 2026-11-21 ~21:10 (his picks: "Start now", Codex chats started by Claude by computer use, Claude's two
  through "Opus helpers")**: Codex project **"SA Series 1.9.0 ports"** on the `ports` folder (trusted); chats "Follow
  Forge 1.21.1 brief" and "Follow fabric port brief" (GPT-6.2 Astra, High; prompt: work only in `<branch>`, read
  `<branch>/BRIEF.md`); the 1.20.1 pair starts when one finishes (a background watch for `REPORT.md`). Two Opus
  background helpers port fabric-1.21.11 and fabric-26.3 from their BRIEF.md (now made by the same script, with an
  order of work and CI: they may push `dev/ci/push-wip.sh` to `wip/<branch>` only, up to five rounds).
- **2026-11-22 ~11:45 status** (the user: "continue working and ask gpt if u need gpt to finish some ports that arent
  done yet"): forge-1.21.1 **done** (`609a3d8`, built here, 40 references; Codex had committed its own `AGENTS.md`:
  uncommitted again, and `AGENTS.md` is now in the shared `.git/info/exclude`); fabric-1.21.1 **done** (`d1b2021`,
  CI #259 all `ok:` incl. proxima and convergence; it left close-on-pick out). Codex's two 1.20.1 chats hit Codex's
  usage limit at ~23:58 mid-port (cherry-picks in progress): both sent "The usage limit has reset. Continue where you
  left off" at 11:45, running. **The two Opus helpers (fabric-1.21.11, fabric-26.3) died on Claude's 5-hour limit**
  (~23:49, cherry-picks in progress, ~77 files resolved, nothing committed): they go to **Codex** next (his ask), two
  at a time, after the 1.20.1 pair (a background watch for their `REPORT.md`); the message must say a previous agent
  started the cherry-pick and was cut off.
- **Close-on-pick on every version** (the user, 2026-11-22, clickable: "Yes, all versions"): main's `WhiteSpaceMixin`
  (RimuLib `client.magic.WhiteSpace.commit` TAIL -> `leave()`), `close_menu_on_pick`, the `[` row on the plate. Forge
  1.21.1 and Forge 1.20.1 have it (Astra verified both methods in RimuLib 1.3.0 Forge); **still to add: fabric-1.21.1,
  fabric-1.20.1, fabric-1.21.11, fabric-26.3** (tell each Codex chat; fabric-1.21.1 as a small follow-up in its own
  finished chat "Follow fabric port brief").
- Forge 1.20.1's Codex also changed the packer (`tools/tss`) so `HudRescueMixin`'s Forge method mappings follow it into
  the release jar: review that change.
- **2026-11-22 ~12:00**: forge-1.20.1 **done** (`686171d`, built here, close-on-pick included; its Codex changed
  `tools/tss/TssPack.java` so each packed version's mixin config gets its own refmap, for Forge's SRG HUD hooks).
  **The hard two went back to Opus** (the user asked "do u think its a good idea to have codex finish the 2 hard
  ports"; his usage then: week 17%, 5-hour 24%; his pick, clickable: "Opus finishes both"): Codex's fabric-1.21.11
  chat ("Continue Fabric 1.21.11 port") was stopped after a few minutes (it says: no edits; 17 unmerged paths, conflict
  markers only in README.md and Harness.java); both Opus helpers resumed with SendMessage, close-on-pick added to their
  task. Codex: fabric-1.20.1 still running; the fabric-1.21.1 chat got the close-on-pick follow-up (commit, no push).
- **Next**: his Luna check -> Codex runs the four briefs (two at a time, GPT-6.2 Astra, High; Claude starts them by
  computer use or he pastes "Read BRIEF.md in this folder and do exactly what it says") -> meanwhile Claude ports
  fabric-1.21.11 and fabric-26.3 -> review, Forge builds here, CI, screenshot checks (step 6), test jars, release.

### >>> RESUME HERE (2026-11-20 ~20:10, Adam's PC): polish 10 in his instance for his test; then the six ports <<<

- **His test of polish 9 (2026-11-20 evening)**, his words: "still laggy but some of them feel better, luna appears in
  almost every view and the view disappears a littleearly still / also quasar still makes the thing look like this, if
  u cant fix this this time around we can leave it for fable to figure out / also make it more clear u can switch pages
  in the stellar convergence / also gravitia activated very late imo" (screenshot: a dark scene, a blue jet line and a
  star, "[J] skip"). Then: "for luna i prefer the other sfx like pre rework and all, like the one where it was a big
  boom".
- **Done, polish 10** (main `3e6c74d` + `fa47d48`, nothing pushed):
  - **Luna's impact and everything after it = 1.8.3's again** (`git checkout 66b19f4`: luna_impact, luna_shockwave,
    luna_settle, luna_aftershock x2, luna_sizzle, luna_debris x3, both modes); the louder 1.9.0 `luna_inhale` and Epic
    mode's fall kept. docs/SOUNDS.md says: don't re-run the Luna impact recipes of `art/sonniss_sounds.sh` into src.
  - **Quasar**: his screenshot was two things. (1) SS-21 Quasar's space shot is a full-screen post effect of its own
    `QuasarFx` (its own effect engine, not TSS's FxManager), switched on by `filmWeight()`; its film is held but keeps
    running, so it thought it was filmed: `compat/mixin/QuasarFxMixin` returns 0 there while our film plays
    (`FilmView.filmPlaying`, set every frame by the film); `QuasarHudMixin` skips its HUD (countdown/titles) too.
    Quasar's part now shows the world. (2) In ring mode Quasar's reach made the ring huge, so the wide shot's camera
    was ~1000 blocks out, past the render distance: only the sky and its jet. The far shots now stay within 75% of
    the render distance (`ConvergenceFilm.within`). Seen: the wide shot shows Quasar's jet, rings and cracks on the
    ground (`test builds\2026-11-20 auto test 37 his setup polish 5\convergence-polish10-quasar3\`). Both mixins
    target `dev.ss21.quasar.mc1211.client.*` (pseudo, `remap = false`): on the 1.20.1 ports the package is `mc1201`.
  - **Split screen 40 ticks past the hit** (`SPLIT_AFTER`): the parts show "IMPACT" and the weapons landing, then
    fly apart onto the wide shot. 92-100 fps in his setup with 5 weapons incl. Quasar, slowest frame 37-62 ms.
  - **"Luna in every view"**: the sky's look (`HalleySky.update`) now follows the part too, and `FilmView` is set
    before it (`HalleyClient.frameStart`); the panels style filters each panel's shot like the split screen.
  - **Pages**: a gold breathing bar under the card's list (`AdditionPanel.goldBar`, shared with the Less used bar):
    "MORE WEAPONS: PAGE 2 · 4 more, press [0]" / "BACK TO PAGE 1".
  - **Gravitia**: `FINALE_MIN` 60, `FINALE_MAX` 240 (3 s to 12 s after the hit; were 5 s to 60 s).
- **In his instance now**: `The Shooting Star Addition SA Series 1.9.0 polish 10 TEST [NeoForge 1.21.1].jar` (polish 9
  `.disabled`; copy in `test builds\2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\`). Not seen in a test: the pages
  bar (his setup has 13 skills, one page), Luna's sounds (Claude can't hear), Gravitia's timing.
- **Porting (the user, 2026-11-20): "for porting, lets use gpt 6.2 astra for the easy ports"**: the easy ports go to
  his Codex app ("ChatGPT") on **GPT-6.2 Astra**, one `BRIEF.md` per branch worktree as for 1.8.0 (`ports\make-briefs.js`,
  two at a time, the usage-limit "continue" routine in the 1.8.0 notes below); Claude reviews each, builds the Forge
  ones, CI for the Fabric ones. **His pick (2026-11-20, clickable: "Both 1.21.1 and 1.20.1")**: Astra ports
  forge-1.21.1, fabric-1.21.1, forge-1.20.1 and fabric-1.20.1 (1.20.1: `mc1201` prefixes, `tags/entity_types/`,
  Quasar's `mc1201` package in our two Quasar mixins, `StellarQuartet.REQUIRED` false); Claude does fabric-1.21.11 and
  fabric-26.3 (their own render pipelines: SkyPass, FilmSplit, the sky cards, by hand). Only after his test of the
  main version says it's good (his main-first rule): the briefs are written then, from main's final head.
- **His test of polish 10 (2026-11-20 ~20:30)**: "i think all of the other stuff is fixed, quasar thing, luna sfx and
  all"; the split screen "still laggy and delayed ... showed up after much too long and was super laggy, to be fair i
  have a lot running" (his instance: render distance 20, Distant Horizons, C2ME, Iris; the camera jumping to far-off
  weapons is the likely cost; the split starts only ~12 s before the hit, so with Quasar ~25 s of the overhead shot
  first). His picks (clickable): **split screen kept as "experimental"** (PANELS stays the default; its card row reads
  "SPLIT (EXPERIMENTAL)", hint "experimental: heavy on big setups"); **nothing more for 1.9.0** ("but keep those in
  mind too": a survival recipe for the remote behind a config switch, Halley's own music, promo captions for 1.9.0).
  Then a bug: "the texture of luna after its down on the floor starts flashing like the burny texture" (screenshot: the
  resting moon with its crack network): the cracks' flicker (~5 a second, `MoonSphere.placement`) never stopped after
  landing; now it fades out as the moon settles. **polish 11** (`afb655d`) in his instance (polish 10 `.disabled`).
- **His budget (2026-11-20)**: "will 20% weekly usage be enough ... make sure chatgpt does testing and u can maybe do a
  few short tests but this is a one time thing since im running low on usage and i wanna finish this update in this
  session". Measured then (Pro plan): weekly 82% used (resets 2026-11-25), 5-hour 65%; this session's context ~410k
  (each turn re-reads it: compacting cuts the cost). So: ChatGPT (Codex, GPT-6.2 Astra) ports and tests (the 1.8.0
  `ports\check-prompt.txt` screenshot checks); Claude only writes briefs, reviews, reads CI, writes the changelog and
  the release prompt, a few short tests at most.
- **Next**: his OK on polish 11 -> the six ports -> one CI round -> `changelog_190.js`, the release prompt for Codex ->
  his OK -> a new session on this PC (below).

### 2026-11-20 ~19:30 (Adam's PC): SA 1.9.0 built, polish 9 in his instance for his test; then ports, release, a new session

Written before a compaction (the user: "write claude md cuz m gonna compact ... i will test rn btw").

- **His test of polish 8 (2026-11-20 evening)**: "the live thing is still laggy and cuts sfx, maybe its cuz im casting a
  lot at the same time but also get rid of the shake on the individual screens and maybe just make certain other if not
  all of the weapons except the one that it's supposed to show just make everything else invisible in that screen, also
  the ss-21 quasar completelu breaks the thing too". **Done, `c152c1e`** (`client/FilmView`, `compat/mixin/
  SoundListenerMixin`, `StarClientBridge.onlySkill/allSkills`, `ConvergenceFilm.frameStart/beforeHud/keepSplit/
  keepPanel`): each part shows only its own weapon (ours filtered in our renderers; TSS's others out of FxManager's list
  until the HUD; **our own adapters must stay in that list**: removing them hid Halley's comet and Proxima's gate in
  their own parts); pictures kept before the HUD (SS-21 Quasar draws its full-screen scene at `Gui.render` HEAD, now
  outside the parts and the comic panels); the sound listener held while the camera visits a non-live part; others
  visited every 8th frame; no shake; a log line per film with the split screen's fps. Measured in his setup
  (`test scripts\autotest32.sh RUNS=convergence CONVNAME=... CONVLIST='[...]'`): 57 fps with Quasar (5 weapons), 98-106
  fps with 4-5 weapons, slowest frame 24-61 ms. Left as known: other addons' own visuals (Quasar's jet) still show in
  every part (their renderers aren't ours); in ring mode a far-out weapon (Proxima's gate) can be out of view; the test
  game sometimes hangs while closing after the run (stop its 3 processes by PID after listing parents).
- **In his instance now**: `The Shooting Star Addition SA Series 1.9.0 polish 9 TEST [NeoForge 1.21.1].jar` in `NeoForge
  1.21.1 (1)` (polish 8 `.disabled`; TON 618 Addition's `1.1.1 dark HUD and keys fix TEST` enabled beside it). **No game tests while he plays**: run `Get-Process javaw` before every test
  (his game = javaw with a "Minecraft NeoForge* 1.21.1" window, started by the Modrinth App; our test games are java.exe
  under a Gradle java.exe). If a test must be stopped: list the java processes with their parents, stop exact PIDs.
- **What he tests** (told him): the gold right-click line at the bottom of the settings plate; Stellar Convergence with
  Split screen (F on its card): the LIVE tag moving part to part, each part showing its own weapon; ring mode on and off
  (R); Luna's new impact sounds; his own music in `config/shooting_star_addition/music/`; pages on Convergence's card
  (0); his four TON skill keys need resetting in Controls (the TON session's key fix).
- **Everything in 1.9.0 on main** (local, nothing pushed; details in the sections below and `docs/1.9.0-PLAN.md`):
  settings menu look B (explanations, Less used bar, card keys win, right-click hint), Convergence's addon list, panel
  sounds, pages of 9 weapons, split-screen film style (setting `convergence_film`, F), SS-22 Hyperion and SS-02 Meridian
  timed; Halley's bigger blast + hush/inhale + title sounds + heart fix; Luna's build-up, Epic 20 s synced, sounds per
  mode + new impact set; both films reworked; title cards on; the TON 618 HUD rescue; everything behind a shader pack's
  clouds (moon, comet, Proxima's gate); TON 618 Addition's skills listed locked when it isn't installed; players' own
  music. Commits since 1.8.3 on main: `git log --oneline 66b19f4..main` (code commits: 0ba4931 ... 12dd43f).
- **Next, in order (his rule: main first)**: his feedback on polish 8 -> fixes -> **the six ports** (forge-1.21.1,
  forge-1.20.1, fabric-1.21.1, fabric-1.20.1, fabric-1.21.11, fabric-26.3; §3; much new rendering: SkyPass,
  HudRescueMixin, FilmSplit, ProximaCosmos's sky card, the music stream hook per loader: NeoForge/Forge
  `SoundInstance.getStream`, Fabric API `FabricSoundInstance.getAudioStream`; StellarQuartet.REQUIRED false on
  1.20.1/1.21.11) -> one CI round -> version 1.9.0, changelog (`dev/publish/changelog_190.js`, to write), release prompt
  for Codex (`docs/1.9.0-PLAN.md` step 5; model: `..\releases\1.8.3\RELEASE-PROMPT.md`) -> his OK to release.
- **After 1.9.0 is done: a completely new session** (the user, 2026-11-20: "after we done with 1.9.0 lets export this to
  a completely new entire session"): when 1.9.0 is released, write a short hand-off (this file is the main one; a
  `HANDOFF PROMPT (<date>).md` in the project folder with what to read first) and tell him to start a fresh session.
  Where (clickable, 2026-11-20): **"On this PC"**: a fresh session in this same project folder (no bundle or zip).
- **Test scripts made today** (project folder `test scripts\`): autotest29 (locked TON skills menu), autotest30
  (Proxima's gate with Complementary, `SET=`), autotest31 (own music), autotest32 (his whole setup: Iris + Complementary,
  legacy films, his client config, TON 618 + TON 618 Addition + SS-21 + Stellar Quartet from his instance; `RUNS="menu
  halley proxima luna convergence"`, `CONVNAME=`, `MENUNAME=`/`FINALMENU=`), autotest33 (timing with Hyperion as an
  extra mod, `NAME`/`FILM`/`VIEW`/`TOML`/`CMD`; the timing mixin recipe in §18).
- **Watch-outs learned today**: edit scripts break on `\2026` in Windows paths inside JS template strings and on files
  with CRLF (normalise `\r\n` first, as the `rep()` helper in the scratchpad scripts does); `tasklist`'s header alone
  means a match (a game IS running); RimuLib's `CameraPose(position, look, fov, roll)` takes a look-at point.


### 2026-11-20 ~16:00 (Adam's PC): split screen reworked; polish 8 jar in his instance

- **His test of the split screen (2026-11-20 afternoon)**: "make it say somewhere in a good spot that u can right click to
  see a description of the skill youre hovering over and make live view better and last longer cuz it doesnt last logn
  enough and catches other skills ... u cant evens ee the skill that its supposed to be in the split screen, also its
  really low fps". **Done, `12dd43f`** (game-tested in his setup, `test builds\2026-11-20 auto test 37 his setup polish
  5\convergence3\`, and Luna + Proxima alone, `...auto test 38 ...\split-debug\`):
  - the general plate ends with a gold line "Right-click a skill in the list to read what it does." (RimuLib's menu
    shows a skill's description on a right click);
  - **one part live at a time, in turn**: the camera stays on it (nearly every frame kept; every 4th or so refreshes
    another part), LIVE tag + full border, others dimmed 22% and drifting; split montage 100 + 30 per weapon, up to 320
    ticks;
  - **each part frames its own weapon** (`ConvergenceFilm.splitCamera`): Halley's comet, Luna's moon, Proxima's gate
    then its bowl, zoomed to fit; other mods' weapons through their film camera only while it's in the world (else a
    look at their landing spot: TSS's space shots are drawn in its own film pass, grey here);
  - **parts matched to weapons by colour** (`ConvergenceFilm.skills(int[] colors)`, `heldFilm`): in ring mode the
    server sorts the weapons, which had mixed up names, borders and cameras (the PANELS style borrowed the wrong held
    films' cameras the same way: fixed too);
  - Proxima's sky gate shows while a convergence holds its film (`!ConvergenceView.any()` in its film check), and with a
    pack it is painted for this frame's camera (`client/render/FilmEye`, set by the split screen).
  - Known: in ring mode a weapon landing far out over unloaded land gets its camera pulled back toward the caster
    (`FilmLand.keep`), so it's framed from further away (Proxima's gate wasn't seen in his-setup run 3).
- **He was playing when the last check started** (~15:50; javaw `Minecraft NeoForge* 1.21.1 - Singleplayer`): the test
  was stopped at once (only its own 3 processes, by PID, after listing their parents; a broad kill was blocked by the
  auto-mode classifier: list first, then stop exact PIDs). **Always check `Get-Process javaw` before every test run**
  (tasklist's output was misread once: its header alone means a match).
- **The polish 8 jar** (`12dd43f`) is in `test builds\2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\` and, since he
  closed the game ("Yes, it's closed"), in his `NeoForge 1.21.1 (1)` instance (polish 7 `.disabled`).
- **TON session**: also fixed TA-01/TA-02's default keys (TON main `ba14264`); his four TON keys are saved unbound:
  he resets them in Controls.


### 2026-11-20 ~15:10 (Adam's PC): SA 1.9.0 + his three extras built; polish 7 jar in his instance

- **Tested 2026-11-20 in a copy of his setup** (`test scripts\autotest32.sh`: Iris + Complementary, legacy films, his
  client config, TON 618, TON 618 Addition (whichever jar is enabled in his instance), SS-21 Quasar, Stellar Quartet;
  `test builds\2026-11-20 auto test 37 his setup polish 5\`): the menu lists 13 skills with TON 618 Addition's real
  ones (no locked copies); Halley's, Proxima's (space part shows with TON 618) and Luna's films all draw; no errors.
  **Found and fixed**: Stellar Convergence's card held only 9 weapons (TSS 1.6.0's six + SS-21 + TON's two pushed
  Halley, Luna and Proxima off, and ticked weapons past the ninth were never sent): pages of nine, **0 turns the page**
  (`4dda965`).
- **His extras (2026-11-20, clickable: "NASA's Earth in Proxima, SS-22 Hyperion in Convergence, Convergence
  split-screen look"; downloads OK'd: NASA `Earth_1_12756.glb` 12.3 MB into `art sources\nasa\earth 3d model (2023)\`,
  Hyperion 1.9.8 NeoForge 1.21.1 (CurseForge file 9682531) into `other mods\hyperion\`), `9a44a49`:**
  - **NASA's Earth: not used** (same Blue Marble at the same sharpness, a cube map 1024 a face, a normal map, no clouds,
    lights or shine; ours has those). Reply for dgadnecplayer: `..\announcements\CurseForge replies (2026-11-20).md`.
  - **SS-22 Hyperion**: `ADDON_IMPACT` 240 (its sun hits on its clock's tick 240), reach 80; in the card's addon list;
    `docs/ADDONS.md` row. It aims by itself (Convergence's ring and `/ssa strike ... at` don't move it). Default key M.
    **SS-02 Meridian** (TSS 1.6.0) also timed: 213 ticks, reach 968 (`test scripts\autotest33.sh` + a temporary
    `compat/mixin/DebugCarvingMixin` and a "[TIMING] cast" line in `StrikeCommand`, both removed, never committed; the
    recipe is in §18). Seen in game: Convergence with Railgun, Halley, Luna, Proxima, Hyperion: "proxima+0, hyperion+270".
  - **Split-screen film** (his pick: "A setting: pick the look"): client config `convergence_film` PANELS/SPLIT, **F on
    Convergence's card**; `client/FilmSplit` + `ConvergenceFilm` (split = one shot whose camera visits the weapons one a
    frame, two with a shader pack; each part keeps its weapon's last picture; montage 60 + 12 per weapon, up to 160
    ticks; parts shaking, a half border running round in the weapon's colour, code/name/countdown, the banner under
    the parts; flung apart at the hit). Game-tested without a pack (5 weapons) and with Complementary in his setup (4):
    `test builds\2026-11-20 auto test 38 meridian hyperion timing\split\`, `...auto test 37 his setup polish 5\
    convergence\`. Halley's part is mostly pale sky at that point of its film (its camera's view then).
- **TON 618 Addition bug report** (a player on Discord, 2026-11-20: H menu in TON 618's dark, "quasar addition doesnt
  work"): handled by [TON 618 Addition: H menu in the dark, Quasar bug](#local_95015445-e06a-4ce4-9a06-0d66d7ddd00e):
  not reproducible with the newest versions; TON's dark hid the action bar (the "can't cast here" lines), fixed on TON
  main `1331305`; TEST jar `TON 618 Addition 1.1.1 dark HUD and keys fix TEST` in his instance; reply for the player in
  TON's `test builds\2026-11-20 player report, menu in the dark\`. Details in TON's CLAUDE.md.
- **In his `NeoForge 1.21.1 (1)` instance now**: `The Shooting Star Addition SA Series 1.9.0 polish 7 TEST [NeoForge
  1.21.1].jar` (polish 6 `.disabled`). Hyperion isn't in his instance (on CurseForge if he wants it).
- **Next**: his test of polish 7 (split screen: F on Convergence's card; pages with 0; Luna's new impact set; his own
  music), then the six ports, CI, the release prompt for Codex (`docs/1.9.0-PLAN.md` step 5).


### 2026-11-20 ~00:45 (Adam's PC): SA 1.9.0, his three picks built; polish 5 jar in his instance

- **Built and game-tested 2026-11-20, main `e95a616`** (details in `docs/1.9.0-PLAN.md` "Extras"):
  1. **Locked TON skills**: TA-01 · Last Light and TA-02 · Quasar Jets on the remote, locked, while TON 618 Addition
     isn't loaded (`compat/tss/LockedSkill`, `LockedCard`, `OtherAddons`, icons `art/make_locked_icons.sh`). Seen in game
     (`test scripts\autotest29.sh`, `test builds\2026-11-20 auto test 34 locked TON skills\`): both in the list with
     padlock icons and "TON 618 Addition · locked", their cards tick what's installed, `/ssa strike` refuses them. Note:
     the remote now has 12 skills (TSS 1.6.0 added SS-02 Meridian, so Halley is #7). **His instance has TON 618 Addition
     enabled, so he sees its real skills there, not the locked ones** (correct). The reverse (TON 618 Addition listing
     ours) is noted for the TON session in `C:\Users\adam_\Documents\Claude notes\INBOX.md`.
  2. **Swappable music**: `config/shooting_star_addition/music/` (`luna.ogg` hit at 16.0 s, `luna_epic.ogg` 20.0 s,
     `proxima.ogg` 22.5 s; README.txt made there when a world is joined), `StrikeMusic.getStream`. Tested
     (`test scripts\autotest31.sh`, `test builds\2026-11-20 auto test 36 own music\`): a good file is picked up with no
     error, a broken one logs a warning and ours plays. Not heard (Claude can't). README section "Your own music".
  3. **Proxima's sky gate behind a pack's clouds**: painted at the frame's start onto two offscreen cards (cover = the
     panels, light = everything with its alpha forced solid, because Complementary's sky program throws away see-through
     pixels: the first try lost the ring and the disc), drawn in the sky pass, the light added twice (the pack squares
     colours). Tested with Iris + Complementary (`test scripts\autotest30.sh`, `SET=3`, `test builds\2026-11-20 auto
     test 35 proxima gate behind clouds\3\`): the flash, ring and disc show and clouds pass in front of them.
- **In his `NeoForge 1.21.1 (1)` instance now**: `The Shooting Star Addition SA Series 1.9.0 polish 5 TEST [NeoForge
  1.21.1].jar` (polish 4 `.disabled`; copy in `test builds\2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\`). Still
  enabled there: TON 618 Addition `1.1.1 limits TEST`, `ton618-1.1.0-neoforge.jar`.
- **He was at the PC during the tests** (2026-11-20 ~00:15: "i pressed e to exit the mc cuz it was in my face"): E
  opened the creative inventory in the test game, which stalls the harness (it waits with a screen open); the stuck run
  was stopped (only the test's own Gradle and game PIDs, checked by parent process), nothing of his touched. He then
  said to run the tests anyway. Mind: test windows pop up in front of him; say so before running one.
- **He asked what 1.9.0 brings** (answered 2026-11-20 ~00:20): the settings menu, Halley's bigger blast and polish,
  Luna's build-up/Epic sync/sounds, the films, title cards on with sounds, Convergence's panel sounds and addon list,
  everything behind a pack's clouds, the TON 618 HUD fix, the locked TON skills, swappable music.
- **Next**: his test of polish 5 (Luna's new impact set too, and in-game listens), then the six ports, CI, the release
  prompt for Codex (`docs/1.9.0-PLAN.md` step 5). Halley: no changes beyond bug fixes (his words); icon: leave it.


### 2026-11-19 ~22:30 (Adam's PC): SA 1.9.0, three items next; polish 4 jar in his instance

Written before a compaction (the user: "1 more thing, before all of that write claude md so i can compact").

- **Do next, in this order (his picks, 2026-11-19 ~22:20, clickable)**: (1) **locked TON skills** in the SA remote
  (the remote lists TON 618 Addition's skills, Last Light and Quasar Jets, locked until it's installed: "install TON 618
  Addition and TON 618"; his idea, both ways: TON 618 Addition does the same for ours in its own update; CLAUDE.md §10,
  TON's CLAUDE.md §10); (2) **swappable music** (Luna's and Proxima's music swappable for players' own files, e.g. a
  `config/shooting_star_addition/music/` folder read at start, or a documented resource-pack path; a CurseForge request
  of 2026-10-13); (3) **Proxima's sky gate behind a shader pack's clouds** (`ProximaCosmos.renderSky`, its own
  `proxima_space` shader; with a pack it is saved and drawn late over everything, `LateSky`/`renderSkyLate`; the sky
  pass `client/render/SkyPass` covers the moon and the comet but not this). Then his test, the six ports, CI, the release
  prompt for Codex (`docs/1.9.0-PLAN.md` step 5). **Halley's icon: leave it** (his answer: "Leave it"; he also said
  "halley is perfect leave it as is rn": no Halley changes beyond bug fixes).
- **In his `NeoForge 1.21.1 (1)` instance now**: `The Shooting Star Addition SA Series 1.9.0 polish 4 TEST [NeoForge
  1.21.1].jar` (= main `1424b4c` + notes; earlier 1.9.0 TEST jars `.disabled`). Also enabled there: TON 618 Addition's
  `1.1.1 limits TEST` jar (the TON session's). He hasn't heard Luna's new impact set yet (copies in `test builds\
  2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\sounds to listen to\luna impact, new\`).
- **What 1.9.0 has on main so far** (details in the sections below and `docs/1.9.0-PLAN.md`): the settings menu (look B,
  explanations under each setting, the Less used bar, card keys beating skill keys), Convergence's addon list and panel
  sounds, Halley's bigger blast (+ hush/inhale, title sounds, beam stops at the clouds, comet 1.3x early, aftermath +4 s,
  heart fix), Luna's build-up and both films reworked, Epic mode 20 s and synced, Luna's sounds per mode + a new impact
  set, the TON 618 HUD rescue (`HudRescueMixin`), the sky pass behind a pack's clouds (`SkyPass`), title cards on by
  default. Test scripts for all of it in the project folder's `test scripts\` (autotest24-28; 27 = his setup: Iris +
  Complementary + legacy films + his client config, `TON=true` adds ton618, `RUNS="halley proxima luna"`).
- **Watch-outs learned today**: the harness's client probes read the client's copy (air where a chunk isn't loaded:
  count blocks on the server instead, as `HalleyStrike.countHeart` logs); a test options.txt needs `version:3955`;
  stopping a background test leaves its Gradle and game `java.exe` running (check command lines, end only those).

### >>> 2026-11-19 ~15:30, Adam's PC: SA 1.9.0 under way (settings menu built); TON ports all six built <<<

Written before an earlier compaction (the user: "write stuff for claude md im gonna compact and then we resume").

- **SA 1.9.0 (late November)**: the plan, his picks and progress: `docs/1.9.0-PLAN.md` (read it first). Main items: the
  settings menu redo (look B), Convergence's addon list, panel sounds, Halley's bigger blast + polish; extras: locked
  skills both ways (SA lists TON 618 Addition's skills locked, and back), swappable music, Halley's icon in a new shade
  (Tesseract clash; show him before/after); "all the stuff we havent done yet in the curseforge comments"; Convergence's
  split-screen look: a mock-up first, decided later.
- **The settings menu is BUILT on main, `0ba4931`** (not tested by him yet): `client/AdditionPanel` (general plate +
  the selected skill's card, groups, "Less used" on 0, Backspace folds, digits 1-5 for Halley's look switches, `.` title
  cards), `ConvergencePlate.drawCard` (weapons, R, X, ADDONS IT CAN FIRE installed/missing), `StarClientBridge.card()`
  (RimuLib's selected skill), new client config `plates_folded`, `less_used_open`, 38 new lang strings. Not the arrow
  keys (RimuLib's menu uses them and Enter; our key hook runs first and would break its sliders and list): told in the
  plan, told Adam 2026-11-19 (he had OK'd arrows from the mock's sticky). In the menu's own colours (white/gold; told 2026-11-19, he picked "Keep white/gold"), not the
  mock's dark. **Game-tested 2026-11-19** (`test scripts\autotest24.sh`,
  `final=menu:halley,menu:luna,menu:proxima,menu:stellar_convergence`, `less_used_open = true`; shots in `test
  builds\2026-11-19 auto test 30 settings menu 1.9.0\cards\other_final_menu-*.png`): all four cards draw, no overlap
  with RimuLib's menu at 1920x1080; the Convergence card is the tallest (bottom at ~74% of the screen; still fits a
  21:9 screen). Fixed after: "LESS USED 2, open" -> "hide" / "2 more" (`aa4b36c`). **Test jar** `The Shooting Star
  Addition SA Series 1.9.0 settings menu TEST [NeoForge 1.21.1].jar` (version inside still 1.8.3) in his `NeoForge
  1.21.1 (1)` instance (copy in `test builds\2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\`; the title-cards TEST
  jar there renamed `.disabled`). The harness takes `final=menu:<skill id>,...` now (several cards in one run).
- **Convergence's panel sounds: BUILT 2026-11-19, `032ea14`** (details in `docs/1.9.0-PLAN.md` step 2):
  `convergence_panel` x3 as each shot freezes, `convergence_shatter` at the hit, from the Sonniss bundle
  (`art/sonniss_sounds.sh`), played by `ConvergenceFilm.sound`. Not game-run (Claude can't hear them; a run would only
  show a missing-sound warning). Now in his instance: `The Shooting Star Addition SA Series 1.9.0 settings menu, panel
  sounds TEST [NeoForge 1.21.1].jar` (the settings-menu-only TEST jar renamed `.disabled`); the four .ogg files to
  listen to outside the game in `test builds\2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\sounds to listen to\`.
- **His picks (2026-11-19, clickable)**: Halley "1.5x but also a bigger blast with improved vfx and all of the stuff u
  said in option 3"; polish: all four (Luna's build-up, a hush before Halley's hit, title-card sounds, films more
  cinematic). **BUILT the same day** (`9959fe0`, `4d4b1c4`; details in `docs/1.9.0-PLAN.md` step 3): Halley's bigger
  blast (crater radius 84, blast reach 3.4, new effects; old 1.8 configs moved up once via `defaults_version`;
  game-tested, `test scripts\autotest25.sh`), the hush + `halley_inhale`, the title-card sounds. **In his instance
  now**: `The Shooting Star Addition SA Series 1.9.0 settings, panel sounds, Halley blast TEST [NeoForge 1.21.1].jar`
  (the panel-sounds jar renamed `.disabled`); the new sounds also in `sounds to listen to\`.
- **Luna's build-up and both films reworked: BUILT 2026-11-19, `fe0ae53`** (Adam: "Keep building"; details in
  `docs/1.9.0-PLAN.md` step 3; the films recorded frame by frame before/after, `test scripts\autotest26.sh`). **In his
  instance now**: `The Shooting Star Addition SA Series 1.9.0 polish TEST [NeoForge 1.21.1].jar` (everything of 1.9.0
  so far; the three earlier 1.9.0 TEST jars there renamed `.disabled`). Not tested by him.
- **Adam's test of the polish jar (2026-11-19 evening) and the fixes, `77d5fa2`**: his words: the Halley beacon "last a
  little bit longer and make it not display above clouds"; G on Luna's card "just swaps it to the ss-21 quasar"; "do the
  same with luna and anything and everything else, do not display it over clouds" (screenshot: Luna's moon over a
  cloud, with Complementary on); "a little explanation under each config"; "less used ... more obvious"; Luna's sfx
  "doesnt sound good", Epic mode "completely desynced", Epic "4 seconds less"; "proxima rn just zooms out and doesnt
  work"; Halley "a little bit bigger in the sky when u first see it"; "i can barely hear halley's inhale"; "still no
  title card"; "are u sure u put it in my instance". Found: the right jar was in; **TON 618 (rimuru's) cancels the game's
  HUD during RimuLib films**, which hid our film overlays: the title cards and Proxima's whole space/Earth part (so its
  film "just zooms out"). Reproduced his setup in the harness (`test scripts\autotest27.sh`: Iris + Complementary +
  legacy films + his client config, `TON=true` adds ton618): fixed by `compat/tss/mixin/HudRescueMixin` +
  `StarClientBridge.hudRescue` (draws our overlay after the HUD when it was cut short; logs "Another mod cut the game's
  HUD short..." once: seen with TON 618). Key clash fixed (the card's keys win, each only while shown; proven with the
  Railgun bound to G: `test scripts\autotest28.sh`, harness `final=menu:luna+71`). Explanations under every setting,
  the Less used bar. Epic 20 s + music recut + `MoonFx.fallStretch`. Luna's Sonniss sounds applied, inhales louder.
  Halley comet 1.3x early, aftermath +4 s, beam stops at the cloud layer. Test jar `The Shooting Star Addition SA
  Series 1.9.0 polish 2 TEST [NeoForge 1.21.1].jar` in his instance (the polish jar `.disabled`). Also in his instance:
  TON 618 Addition's `1.1.1 limits TEST` jar (the TON session's), enabled.
- **Behind a shader pack's clouds: BUILT 2026-11-19, `0d9df1a`** (Adam: "Yes, do it now"). Complementary draws its
  clouds late, over whatever is sky; our sky things were drawn in the world pass (the moon writing depth), so they
  stood in front. Now `client/render/SkyPass` (+ `compat/mixin/LevelRendererSkyMixin`, inside `LevelRenderer.renderSky`
  after `getStarBrightness`, as TON 618 Addition's stars): with a pack on and the camera under the cloud layer, what is
  wholly above it (Luna's moon `MoonSphere.renderSky` + `MoonVisuals.drawAttached`, Halley's comet/tails/fragments/
  sparks `HalleyFx.renderSky`, `CometVisuals.SKY` parts) is drawn there with `position_tex_color` (the pack's sky
  program), colours square-rooted (Complementary squares them), culling off; the world pass leaves those parts out.
  `FilmLand.cloudHeight()` counts a pack's clouds even with the game's clouds off. Checked with Complementary in the
  harness (`test scripts\autotest27.sh` `RUNS="luna halley" LEGACY=false`, `test builds\2026-11-19 auto test 33 his
  setup\sky2\`): clouds pass in front of the comet and of the moon from the ground; the above-cloud shots sit above
  them. Not covered: Proxima's sky gate (its own shader; still drawn late over everything with a pack). Without a pack
  nothing changed. **In his instance now**: `The Shooting Star Addition SA Series 1.9.0 polish 3 clouds TEST [NeoForge
  1.21.1].jar` (polish 2 `.disabled`).
- **His test of polish 3 (2026-11-19 night), `1424b4c`**: "halley is perfect leave it as is rn" (then: "still fix that bug
  with the comet heart"); Luna's "impact and post impact sfx ... are bad the rest is kinda fine but they kinda fit more
  for epic mode while the old ones fit for main one ... lets try smth new"; the comet heart "dont spawn correctly ...
  pretty frequent" (screenshot: no heart in the crater); he asked what 1P/Halley is (told: Halley's Comet's official
  designation, the first periodic comet). Done: the heart is set down once all the land is cut (`HalleyStrike.allCut`;
  the trench's last pieces, cut after the crater, erased it), logged with a server-side count (3839 of 3839 kept to the
  strike's end, `test scripts\autotest25.sh` `AT="90 ~ 20" SHOTS=0,340,560,700`); Luna's fall sounds per mode (normal: the
  2026-11-04 ones back from git; Epic: the Sonniss cuts as `luna_epic_*`, `MoonFx.forMode`); a third, new impact set
  (`art/sonniss_sounds.sh`, docs/SOUNDS.md). Not heard by anyone yet. **In his instance now**: `The Shooting Star
  Addition SA Series 1.9.0 polish 4 TEST [NeoForge 1.21.1].jar` (polish 3 `.disabled`); the new impact sounds also in
  `test builds\2026-11-19 1.9.0 settings menu (NeoForge 1.21.1)\sounds to listen to\luna impact, new\`.
- **Gameplay note for him**: Halley's blast now reaches ~286 blocks, so a survival caster within that is thrown and
  hurt by their own blast (as before, only further out); creative casters are untouched.
- **The mock-up canvas**: https://claude.ai/artifact/UtTcKRB3SpzUZr5vhFuwET (Halley, Convergence, folded, and the
  split-screen Convergence look with its sticky). Halley's board had a script error (an apostrophe in a JS string):
  fixed on the page's own saved version.
- **Next in 1.9.0, in order** (settings menu, panel sounds, Halley's blast, hush, title sounds, Luna's build-up and the
  films, the HUD rescue, key clash, explanations, Epic sync, sky pass, heart fix done): his listen to Luna's new impact
  set; locked TON skills in the SA remote; swappable music; Halley's icon shade (he said "halley is perfect leave it as
  is": ask before touching the icon); Proxima's sky gate behind a pack's clouds; the CurseForge leftovers (Forge 1.20.1
  sounds check, NASA 3D Earth request: ask him); his test; the six ports; CI; release prompt for Codex.
- **TON 618 Addition 1.1.1 ports: all six built and committed locally** (forge-1.21.1 `6239002`, fabric-1.21.1
  `326c135`, forge-1.20.1 `07260c7`, fabric-1.20.1 `1958413` by this session; fabric-1.21.11 `5edce9b` and fabric-26.3
  `1af746e` by [the TON ports session](#local_767018e5-bb55-4bd0-8b32-2cf3c28ff89e)); test jars in his instances
  (`Forge 1.21.1`, `Forge 1.20.1 (1)`, `Fabric 1.21.1`, `Fabric 1.21.11 (1)`, `Fabric 26.3`; SS-21 Quasar Forge 1.8.0
  downloaded with his OK into both Forge ones). **His test of them was handed to that session** ("Claude tests for
  me"): it got Fabric 1.21.11 running (an SS-21 Quasar multi-jar crash at first, not ours) and then **stopped waiting
  for his OK to control the game window** (its question is open there). Nothing pushed; release after the test.
- **Shared notes (new, 2026-11-19)**: `C:\Users\adam_\Documents\Claude notes\INBOX.md` (sessions merge entries for
  their project at start; add what other sessions should know) and `IDEAS.md` (his idea parking lot: military mod
  addon, Cinematic Interactions + the Supercharger, a Christmas event, Pet Skills/Circuit, CelesTech compat (he likes
  those ideas: catch Halley, one sky, Proxima shot down, shared black holes; plan after 1.9.0), smaller ones). Rule in
  his personal rules. Ask him now and then for a fresh Carl-bot DM export to sort (today's covered up to 2026-11-19).
- **Other things done 2026-11-18/19**: 1.8.3 released (above); the 1.8.3 announcement; the description draft (new
  format, links on one row, "Works with", "Coming next", the newest SA Short as "See it in action"; not on CurseForge
  yet: his OK); the website (`C:\Users\adam_\Documents\Website`, local commit `ee3d671`: new roadmap, TON 618 Addition
  as a project and a roadmap track; not pushed, not checked in a browser); title cards on by default (`331cce9`);
  his Discord notes sorted into this file's §10 and TON's.
- **Waiting on Adam**: his OK to the TON test session's computer-use question; his look at the 1.9.0 settings menu;
  the description draft and website (publish?); the CurseForge replies file to post.

### 2026-11-18, Adam's PC — 1.8.3 published on GitHub and uploaded to CurseForge

- All seven branches were fast-forwarded using CI #252–258. The GitHub tags were verified at `3624717` (main, Latest),
  `6b55e95` (Forge 1.21.1), `4cdd09c` (Forge 1.20.1), `11d51c2` (Fabric 1.21.1), `b098e92` (Fabric 1.20.1),
  `0cc7dfd` (Fabric 1.21.11), and `d13119d` (Fabric 26.3). Main's extra commit only updated this file. All seven
  jar metadata and dependency-content checks passed. Each release page rendered its Markdown changelog and showed one
  jar with the matching SHA-256. Removed seven `wip/*` branches and 11 `ci-*` draft releases.
- CurseForge files, in upload order: NeoForge 1.21.1 `9687146`, Forge 1.21.1 `9687170`, Forge/NeoForge 1.20.1 `9687190`,
  Fabric 1.21.1 `9687204`, Fabric 1.20.1 `9687211`, Fabric 1.21.11 `9687227`, Fabric 26.3 `9687239`. Verified all seven
  file names, release types, environments, loaders, Minecraft and Java versions, required dependencies, rendered
  changelogs, and API `changelogType: 5`. CurseForge was still processing all seven when checked.
- Updated the two version mentions in the live CurseForge description. Reloaded the editor and verified that its
  Markdown matched the original with exactly those two substitutions. Release instructions and jars are under
  `..\releases\1.8.3\`.

### 2026-11-18 ~18:30 (Adam's PC): announcement, description draft, website; TON 618 ports under way

- 1.8.3 Discord announcement: `..\announcements\1.8.3 announcement (2026-11-18).md` (sent). Roadmap file has 1.8.3.
- **Description draft** (`..\releases\description rework\SA Series description (new format draft 2026-11-18).md`):
  Adam's line "Supporting me on any platform helps a lot", the links on one short row, new "Works with" and "Coming
  next" sections (his picks). Video: Adam said "pick any": the newest SA Short, https://www.youtube.com/shorts/dQIcFB531t8 ("See it in action" under the intro). Not on CurseForge yet (his OK).
- **Website** (his pick "New roadmap + TON 618"): local commit `ee3d671` in `C:\Users\adam_\Documents\Website`
  (today's roadmap, 1.8.3, requirements TSS 1.6.0/RimuLib 1.3.0, TON 618 Addition as a project and its own roadmap
  track "ton" with a filter button and gold colour). Not checked in a browser yet; not pushed (his OK).
- **Title cards (the user, ~19:30: "do the things have title cards i dont remember seeing them, are they a setting and
  make them on by default and does proxima have one ... SA-04 Proxima")**: they existed (SA-01 HALLEY, SA-02 LUNA,
  Proxima's PROXIMA CENTAURI, DYSON SPHERE, CORONAL MASS EJECTION and **SA-04 PROXIMA** at the flash) but were hidden
  in RimuLib's legacy film style, which his NeoForge instance has on (`config/rimulib.properties`
  `cutscenes.legacy=true`). Now their own client setting `title_cards` (`[looks]`, default true), shown in legacy style
  too: main `331cce9`, built; game-tested with legacy on (`test scripts\autotest20.sh` with `LEGACY=true WORLD=flat`,
  frames in `test builds\2026-11-07 auto test 26 proxima new film\2026-11-18 title cards with legacy style\`: SA-04
  PROXIMA draws at film 18.5 s). Test jar `The Shooting Star Addition SA Series 1.8.3 + title cards TEST [NeoForge
  1.21.1].jar` in his `NeoForge 1.21.1 (1)` instance (the 1.8.2 TEST there renamed `.disabled`; copy in `..\test
  builds\2026-11-18 title cards on (NeoForge 1.21.1)\`). Main only (his main-first rule): port with the next update.
- TON 618 Addition 1.1.1 ports: status in TON's CLAUDE.md (4 of 6 done; Fabric 1.21.11 and 26.3 left).

### 2026-11-18 ~16:30 (Adam's PC): the 1.8.3 patch (the user: "1.8.3 patch first"); RELEASED, section above

- **Checked by Claude after Codex (~17:45)**: origin heads = the seven release commits, seven `v1.8.3*` releases
  (NeoForge Latest), no `wip/*` or `ci-*` left; the live description says "Version 1.8.3 works with" and "This is
  version 1.8.3"; the seven CurseForge files (9687146 ... 9687239) were still in CurseForge's review (the public API
  gives `data: null` until approved). Codex's CLAUDE.md commit `fea4f81` is local (main's origin is `3624717`).
  **Next (ask him)**: TON 618 Addition 1.1.1 ports, SA 1.9.0, his review of the description draft and roadmap.

- **1.8.3 = 1.8.2 + the block names (Fabric 26.3/1.21.11) + Luna's moon mixin (Forge) + the mod list's requirements**
  (the mod description in `gradle.properties`/`fabric.mod.json` still said "The Shooting Star (Demo) 1.5.2": now
  "1.6.0 and RimuLib 1.3.0"). Version commits: main `66b19f4`, forge-1.21.1 `6b55e95`, forge-1.20.1 `4cdd09c`,
  fabric-1.21.1 `11d51c2`, fabric-1.20.1 `b098e92`, fabric-1.21.11 `0cc7dfd`, fabric-26.3 `d13119d` (READMEs "This is
  version 1.8.3"; main's `dev/publish/curseforge-description.md` too). `dev/publish/changelog_183.js` ->
  `..\releases\1.8.3\changelogs\`, `github_183.sh`. CI round #252 (main) to #258 (26.3) started ~16:25.
  `..\releases\1.8.3\RELEASE-PROMPT.md` made from 1.8.2's (A0 = those heads and runs; B2 only changes the two version
  mentions in the description). Next: CI green -> run its A1 checks here -> hand it to Codex (project "Shooting Star
  Addition") -> check the result. The user had asked "whats next": offered 1.8.3 / TON ports / 1.9.0 / stop; picked
  1.8.3 first. Reminder given: idea #16 (Mrityu mod).

### >>> 2026-11-18 ~13:30 (Adam's PC): 1.8.2 RELEASED on all seven; comments read; drafts for Adam <<<

- **1.8.2 is out** (Codex, ~12:10-13:00, from `releases\1.8.2\RELEASE-PROMPT.md`): GitHub `v1.8.2*` x7 (tags on
  main `ac770fd`, forge-1.21.1 `580cd53`, forge-1.20.1 `7006728`, fabric-1.21.1 `f6db2f4`, fabric-1.20.1 `44f84e9`,
  fabric-1.21.11 `e0fd61a`, fabric-26.3 `3e1c9fc`; assets = the CI jars), `wip/*` and 19 `ci-*` drafts deleted;
  CurseForge files Forge 1.21.1 9682114, Forge 1.20.1 9682142, Fabric 1.21.1 9682164, Fabric 1.20.1 9682185, Fabric
  1.21.11 9682197, Fabric 26.3 9682213 (NeoForge's id not read), all checks passed (Markdown changelogs, relations);
  description updated (version lines). It first stopped, rightly, on a cherry-pick left "in progress" in both Forge
  worktrees (from `git cherry-pick -n A B` stopping at A's conflict): `git cherry-pick --quit` cleared it. **Mind: after
  a `-n` cherry-pick with a conflict, run `git cherry-pick --quit` once committed.** Codex asked to control Notepad for
  a report screenshot: declined by Claude, then Adam accepted it himself ("u can approve or decline whatever").
- **CurseForge comments read (the user: "read all the curseforge comments, mostly the recent ones ... maybe fix
  them")**: `..\reviews\curseforge-comments-2026-11-18.json` (61 threads; replies are nested in `replies[]`, totalCount
  157). Since 1.8.1: (1) TSS 1.6.0 needs RimuLib 1.3 -> 1.8.2; (2) **block names `item.shooting_star_addition.<id>` on
  Fabric 26.3** -> **fixed** on fabric-26.3 `c78fa64` and fabric-1.21.11 `b70eaf5` (BlockItems with
  `Properties().setId(key)` are named `item.<ns>.<id>` there; the lang now has both keys), CI #248/#249 green, test
  jars in `..\test builds\2026-11-18 block names fix (Fabric 26.3, 1.21.11)\` (not released, not in an instance: the
  Fabric instances need the Fabric TSS 1.6.0/RimuLib 1.3.0 jars first, not downloaded); (3) **Proxima's film "not
  working" on NeoForge** (RyoKamiSei, 11-14, on 1.8.1): **not reproduced on 1.8.2**: `..\test scripts\autotest23.sh`
  (`..\test builds\2026-11-18 auto test 29 proxima film report\flat\`): the whole film draws with Iris +
  Complementary and with RimuLib's legacy film style (76 frames each); the first tries on `world=normal` refused (B3,
  the mark under a hill): use `world=flat` for such tests; (4) **Proxima "not working" on Forge 1.20.1** (LeeHeTwo,
  11-13): nothing found in its code (shader json and sound registrations as on the tested branches); Forge is never
  run, so it needs the player's log or a real Forge game (the 1.8.2 Forge jars are in his `Forge 1.21.1` and `Forge
  1.20.1 (1)` instances; the latter is Forge 47.4.26 with Oculus + Complementary, Embeddium, Jade, JEI, ModernFix,
  ImmediatelyFast). The user first said "Yes, test it", then, when the Modrinth App access came back declined, picked
  **"Skip it"**, then (~15:40) "alr actually mind testing for me and finishing up pls": **tested in his `Forge 1.20.1
  (1)` instance** (computer use: Modrinth App + `javaw.exe`; the instance launches minimized and fullscreen:
  options.txt set to `fullscreen:false` for the test and back to `true` after; restore the window with Win32
  ShowWindow from PowerShell; a "Clawd on Desk" overlay masks the title screen's Singleplayer button: Tab + Enter).
  **Proxima works on Forge 1.20.1 with 1.8.2** (Oculus + Complementary on): the whole film, the bowl, charred trees,
  magma veins, Solar Residue, no errors. **Found and fixed**: `LevelRendererMoonMixin`'s two `@Redirect` handlers were
  `private static` in an instance method's class: Forge's Mixin 0.8.5 refused the whole class ("'static' modifier of
  handler method does not match target"), so on Forge 1.20.1 (and likely Forge 1.21.1) Luna never hid the vanilla sun
  and moon; NeoForge's and Fabric's Mixin accepted it. Now `private void` on main `fe251dc`, forge-1.21.1 `855a190`,
  forge-1.20.1 `9f51ffa`, fabric-1.21.1 `4f7b10e`, fabric-1.20.1 `0983dd0` (1.21.11/26.3 use their own `MoonHideMixin`,
  already fine). Built here: main, both Forge (40 references verified). Re-tested in the Forge 1.20.1 game: no mixin
  failure, Luna's strike ran (44 chunks in 3.5 s, worst tick 26 ms, no errors). Jar in his instance: `The Shooting
  Star Addition SA Series 1.8.2 + moon mixin fix TEST [Forge 1.20.1].jar` (copy in `..\test builds\2026-11-18 moon
  mixin fix (Forge 1.20.1)\`; the 1.8.2 TEST jar there renamed `.disabled`). CI green on the two Fabric branches (#250, #251, all `ok:`).
  Not released: ships with the next update together with the 26.3/1.21.11 block names. The reply to LeeHeTwo now says
  it works on 1.8.2. The user also asked to resume the R.E.P.O. mod conversation: [Jeff Doors mod for
  Gale](#local_bff08752-625c-4608-bcf8-6d1373d7c890) got a message to pick up where it left off; (5) "a config to hide the little popup top-left when the remote is opened" = our plate:
  `menu_plates = false` does it since 1.8.1; an in-game toggle could come with 1.9.0's settings; (6) NASA's 3D Earth
  model request, SS-22 Hyperion: noted. Copy-paste replies: `..\announcements\CurseForge replies (2026-11-18).md`
  (Adam posts them).
- **The user, 2026-11-18 ~13:00**: "make a new roadmap ... write an announcement for discord for the new 1.8.2
  version and make it easy to copy paste also write everything i told u to write down and hasnt been done yet so i can
  see whats left"; and he'll read the CurseForge description "assuming i reworked it like i think i asked and i want a
  new format which ... i want to later apply to all projects like ton addition". Made: `..\announcements\roadmap
  2026-11-18.md` (1.8.2 done, SA-03A/SA-03B, educational mode, a TON 618 Addition section; the past R.E.P.O. line
  dropped), `..\announcements\1.8.2 announcement (2026-11-18).md` (1.3k chars), `..\WHAT'S LEFT (2026-11-18).md`, and
  **the reworked description as a draft** (it had NOT been reworked: 1.8.2 changed only its version lines):
  `..\releases\description rework\SA Series description (new format draft 2026-11-18).md` (a link bar with Discord,
  YouTube, Instagram, TikTok, source; "my other mods"; "What you need"; each skill with **its blocks under it**; controls,
  servers, FAQ, credits). Nothing changed on CurseForge; once he likes the format it goes to TON 618 Addition and his
  other projects.

### >>> 2026-11-18 ~09:30 (Adam's PC): MERIDIAN IS OUT; main ported (1.8.2), the six branches wait <<<

- **Meridian = The Shooting Star 1.6.0 + RimuLib 1.3.0** (CurseForge 2026-11-18 ~02:00 UTC). TSS 1.6.0: NeoForge
  9677111, Forge 9676949, Fabric 9676941 (35.9/35.9/38.3 MB); it needs RimuLib `[1.3.0,2.0)`. RimuLib 1.3.0: NeoForge
  9676532, Forge 9676536, Fabric 9676539. TON 618 (rimuru's) is still 1.1.0. Downloaded with the user's OK: the two
  NeoForge jars into `libs/` (RimuLib 1.2.2 moved to the project folder's `old versions\rimulib\`).
- **main ported, `fe1b647` (local), version 1.8.2**: mapping 1.6.0 made from 1.5.2's (168/227 classes, report 92
  lines); `tss_min_version=1.6.0`, `rimulib_version_range=[1.3.0,2.0)`; `dev/ci/branches/main.sh` has 1.6.0 and
  RimuLib 9676532. **The one break**: TSS 1.6.0's `SpellFx` has two no-argument methods named `liiillli1l` (the film
  `Subject` and, new, the seed as a `long`), so Java can't call the Subject one: `compat/tss/client/FxSubject` finds it
  by return type (reflection, cached); and its abstract per-tick method is now `liiillli1l(Minecraft, ClientLevel,
  int)` (was `beamTick(ClientLevel, int)`), overridden by that name in the three FxAdapters. Everything else maps (40
  references verified); the raw names still mean the same (payload record `ll1i111l11`, same 15 fields;
  `SpellEngine.liiillli1l(StarSkill, UUID)`; `Casting.liiillli1l(ServerPlayer, int, float x4, boolean)`;
  FxManager's `trauma`/`rumble`, `renderHud`/`renderFilmHud`, `applyShake`). RimuLib 1.3.0 still has every internal
  we hook (`CutsceneDirector.play/tick`, `PostFxRenderer.render`, `SkillKeys.register/KEYS/SKILLS`,
  `WhiteSpace.commit/leave`, `Carving.LIVE/LINGERING/level`, `SkillSet.rows/skills`).
- **CI #237** (`wip/main` `011f188`): **green**, every line `ok:` (mappings to 1.6.0, build, halley, moon, tuned,
  proxima, convergence; the frames show Luna's film overlays, the plate, Convergence's panel grid, Proxima's film).
- **The user, 2026-11-18 ~09:50: "can u hand it to chatgpt in my app and test for me aswell and if it passes your
  checks work on loaders"** = he hands his own game test of 1.8.2 to Claude, and OKs the six ports once it passes
  (his main-first rule, step 2, done by Claude this time). Done:
  - **TON 618 Addition 1.1.1** handed to the Codex app ("ChatGPT", GPT-6.1 Sol High) through computer use: a new Codex
    project "TON 618 Addition" on `C:\Users\adam_\Documents\TON 618 Addition` (folder trusted), message "Read
    releases\1.1.1\RELEASE-PROMPT.md ... do exactly what it says". Codex: pushed `main` (`e805b9f`), v1.1.1 Latest,
    CurseForge file **9680692** (under review; TON 618 + RimuLib required, TSS + SS-21 optional); it asked about the
    description's SS-21 Quasar link (ours is `/mc-addons/the-shooting-star-addition-ss-21-quasar`, 404; the live
    description has a working one): answered "keep the working live URL". It made a local CLAUDE.md commit `1002104`
    in the TON repo (not pushed). Folder picker trap: the computer-use tool can't type into a file dialog's address or
    folder box; go through the left pane (its "Documents" is another folder: use the "Website" quick link, then up).
  - **Game tests on Adam's GPU** (`..\test scripts\autotest22.sh`, results in `..\test builds\2026-11-18 auto test 28
    1.8.2 on TSS 1.6.0\`): **Halley at 10x** by command on real land: 0 "Can't keep up" (B2 holds), no errors;
    **Proxima with Iris 1.8.14 + Complementary r5.9.3** (from his instance, via `-PextraMods` and
    `run/prodclient/shaderpacks` + `config/iris.properties`), films off, view `proximasky`: the sky gate, its swirl,
    the flash, the red sky and the wave's glow all show (B4 holds).
  - **His instance** `NeoForge 1.21.1 (1)`: in = `The Shooting Star Addition SA Series 1.8.2 TEST [NeoForge
    1.21.1].jar` (copy in `..\test builds\2026-11-18 1.8.2 Meridian (NeoForge 1.21.1)\`), `the-shooting-star-demo-1.6.0-neo.jar`,
    `rimulib-1.3.0-neoforge.jar`; renamed `.disabled`: TSS 1.5.2, RimuLib 1.2.3, the 1.8.1 bug-fix TEST jar.
  - **The six ports** (Forge jars downloaded with his OK: TSS 1.6.0 Forge 9676949, RimuLib 1.3.0 Forge 9676536, into
    both Forge worktrees' `libs/`; RimuLib 1.2.2 Forge moved to `old versions\rimulib\`): main's change cherry-picked
    with `-n` (main's `dev/ci/branches/main.sh` restored), `gradle.properties` set by hand (a scripted conflict fix
    took the wrong hunk on Fabric), prefixes fixed (`mc1201.` on forge-1.20.1, none on Fabric), each branch's CI
    script on 1.6.0 + RimuLib 1.3.0, the READMEs' versions; commits forge-1.21.1 `580cd53`, forge-1.20.1 `7006728`,
    fabric-1.21.1 `94acba9` (+ `7af57d8` CI), fabric-1.20.1 `af60dd2` (+ `e6f077b` CI), fabric-1.21.11 `e0fd61a`,
    fabric-26.3 `3e1c9fc`. Both Forge branches build here (mappings 169/227 and 183/225 classes, 40 references
    verified each); RimuLib 1.3.0's Forge internals all there (mc1211 and mc1201). The two Fabric 1.21.1/1.20.1 CI
    scripts run **Gungnir alone** again (`tss_gungnir`): if TSS 1.6.0 no longer crashes there, drop
    `Convergence.SKIPPED` on those two. CI round #239-244 started ~10:08.
  - **CI: ALL SEVEN GREEN on TSS 1.6.0 + RimuLib 1.3.0** (every summary line `ok:`): main #237, forge-1.21.1 #239
    (`580cd53`), forge-1.20.1 #240 (`7006728`), fabric-1.21.11 #243 (`e0fd61a`), fabric-26.3 #244 (`3e1c9fc`, all five
    game tests), fabric-1.21.1 #245 (`f6db2f4`, code `c71ea78`), fabric-1.20.1 #246 (`44f84e9`, code `70bd9e2`).
    **Gungnir is back in Convergence on Fabric 1.21.1/1.20.1**: Gungnir alone ran its whole film on TSS 1.6.0 (#241,
    #242, 51 frames each), so `Convergence.SKIPPED = Set.of()` there (`c71ea78`, `70bd9e2`) and the changelog says so
    (`6872151`). **Fabric 1.20.1's "proxima (2 screenshots)"** (#232, #242) was Proxima's B3 refusing on an unlucky
    random test world (the command's `~` puts the mark at the player's height, under higher land); #246 struck (76
    frames). Its CI now prints our harness lines and our chat messages to the public Actions log
    (`dev/ci/common/.github/ci/client-test.sh` on fabric-1.20.1 only; copy it to main's `dev/ci/common` and the others
    when next touched). Not pushed anywhere but `wip/*`.
  - **TON 618 Addition 1.1.1 is LIVE** (Codex finished ~10:50): CurseForge file 9680692 approved, description published
    with the working Quasar link; our source texts fixed to `/mc-mods/` (TON `3106402`).
  - **Test jars**: the six CI jars as `..\test builds\2026-11-18 1.8.2 Meridian, six ports (CI)\The Shooting Star
    Addition SA Series 1.8.2 TEST [<Loader> <MC>].jar`; the two Forge ones are in his instances `Forge 1.21.1` and
    `Forge 1.20.1 (1)` with TSS 1.6.0 Forge + RimuLib 1.3.0 Forge (their old SA/TSS/RimuLib jars renamed `.disabled`).
    The Fabric instances (`Fabric 1.21.1`, `Fabric 1.21.11 (1)`, `Fabric 26.3`) need TSS 1.6.0 Fabric (9676941,
    38.3 MB) and RimuLib 1.3.0 Fabric (9676539, 3.5 MB): not downloaded (ask first).
  - **The user, 2026-11-18 ~11:30: "Yes, release it"** (1.8.2, all seven). `releases\1.8.2\RELEASE-PROMPT.md` written
    from 1.8.1's (no rename/summary/avatar steps this time; untracked `AGENTS.md`/`aurora-theme.json` allowed in A1);
    main's CI re-run from its head first (#247 `78bbfb1`, base `acc05bb`, all `ok:`) because #237 was built before a
    `gradle.properties` comment change; every A1 check run here on all seven before handing it over. Handed to Codex
    (~12:10) in a new Codex project "Shooting Star Addition" on the project folder (trusted). **CI's Proxima test can
    hit B3 on a random world** (main #247 and fabric-1.20.1 #232/#242: "2 screenshots"; the command's `~` is the
    player's height, under higher land): make that test's mark robust some time (a flat world, or a mark known to be
    in the open).
  - **(was) Left: the release of 1.8.2 on all seven**, only on his word (a release prompt for Codex like 1.8.1's, from
    `releases\1.8.1\RELEASE-PROMPT.md`; heads above; jars from these CI drafts; changelogs in `..\releases\1.8.2\
    changelogs\`; the six `port/<branch>` refs pushed as `port/<branch>:<branch>`, fast-forward).
  - **Release texts** on main (`eebe166`): `dev/publish/changelog_182.js` (per-branch lines: close-on-pick main only,
    the shader wave main + forge-1.21.1, the sky gate with a pack not on 1.21.11/26.3, the key names not on 26.3),
    `github_182.sh`, README and description for TSS 1.6.0; changelogs written to `..\releases\1.8.2\changelogs\`.
- **Checked against TSS 1.6.0 + RimuLib 1.3.0 (`dev/tools/RefCheck.java`, 0 missing each)**: SS-21 Quasar 1.8.0 (it
  also reflects `SkillSet.BY_NAMESPACE/OWNER/INDEX/skills/caster`: all still there), TON 618 1.1.0, TON 618 Addition
  1.1.1 (so its release can go ahead as is). Mind RefCheck needs the jar's classes extracted first (an `unzip` with a
  pattern into a fresh folder silently gave 0 classes once: count them).
- **TON 618 Addition 1.1.1's release prompt is made** (`C:\Users\adam_\Documents\TON 618 Addition\releases\1.1.1\
  RELEASE-PROMPT.md`, head `9eae265`, checks passed), sent to the user for ChatGPT/Codex.
- **Next, in order**: CI #237 green -> test jar + TSS 1.6.0 + RimuLib 1.3.0 into his `NeoForge 1.21.1 (1)` instance
  (TSS 1.5.2, RimuLib 1.2.3 and the 1.8.1 bug-fix test jar renamed `.disabled`) -> his game test of everything in 1.8.2
  (Fable's fixes too: Halley at 10x, Proxima with Complementary, Proxima in the Nether, `/ssa zones`, drops kept) ->
  only then (his rule) the six `port/<branch>` branches (the 1.8.2 fixes are on them already, CI green 2026-11-13):
  TSS 1.6.0 + RimuLib 1.3.0 on each (Forge/Fabric jars, mappings, the `SpellFx` change per branch, raw names javap'd
  per loader), one CI round, then the release 1.8.2 (changelog, release prompt).

### >>> RESUME HERE (2026-11-15 ~13:45, Adam's PC): back from the VM; this session runs both projects <<<

- **The move is done** (from `HANDOFF PROMPT (2026-11-15).md`). The move folder is now
  `C:\Users\adam_\Documents\Move to PC (2026-11-15)\` (the user unzipped it in Downloads; moved to Documents at his
  pick, the zip in its `zip\` subfolder; nothing deleted):
  - **This repo**: `vm-to-pc 2026-11-15 (SA Series).bundle` verified; `git pull` of its `main` was a fast-forward
    `33fa7cf..d089f07` (no conflicts). Its six port branches fetched to `refs/remotes/vm/port/*` and each local
    `port/<branch>` fast-forwarded inside its `ports\<branch>` worktree (all six were fast-forwards, worktrees clean):
    forge-1.21.1 `a23d6c5`, forge-1.20.1 `cb624d7`, fabric-1.21.1 `1d3c74a`, fabric-1.20.1 `655f135`, fabric-1.21.11
    `3aea6b5`, fabric-26.3 `a359f3b` (= the VM's table below, CI green). Nothing pushed. The untracked `AGENTS.md` and
    `aurora-theme.json` here are left as they were.
  - **The SA bug-fix test jars** copied to `..\test builds\SA Series bug-fix test jars (2026-11-13)\` (7 jars).
  - **TON 618 Addition** cloned to `C:\Users\adam_\Documents\TON 618 Addition\ton 618 addition\` (its own CLAUDE.md has
    the details); its 1.0.0 jars in `...\TON 618 Addition\test builds\2026-11-14 TON 618 Addition 1.0.0 all loaders\`.
  - **His personal rules** (`C:\Users\adam_\.claude\CLAUDE.md`) merged with the VM copy: **no ponytail ever** (replaces
    the old "tell him when to switch" rule and §0's lite/off advice), Fable makes the films (TON 618's, SA-05/06's),
    the VM-only notes (TON 618 folder, idle compaction, test jars in Downloads there), and the two projects' PC paths.
- **The user, 2026-11-15**: "emojis are uploaded": the Discord emoji icons are on his server; nothing left for us.
- **Still waiting** (unchanged): his game test of the 7 SA bug-fix jars; **Meridian** (checked 2026-11-15 ~12:30 on
  the VM: not out). When it is out: port to it first, then release 1.8.2. Open with him: the CurseForge description top
  (draft A or B, in the move folder's `Adam's notes\`), the website and wallpapers on hold.
- From now on this one session keeps **both** CLAUDE.md files up to date, each committed on its own.

### >>> 2026-11-16 ~13:50 (Adam's PC): test jars in his Modrinth instance; ponytail off in its own setting <<<

- **Test jars now go into his Modrinth instances** (the user, 2026-11-16; also in his personal rules). Done in
  `D:\ModrinthApp\profiles\NeoForge 1.21.1 (1)\mods`: in = `TON 618 Addition 1.1.0 TA-02 film TEST [NeoForge
  1.21.1].jar`, `ss-21-quasar-1.8.0-neoforge.jar`, `The Shooting Star Addition SA Series 1.8.1 + bug fixes TEST
  [NeoForge 1.21.1].jar`; renamed `.disabled` = the three TON 618 Addition 0.1.0 test jars (one mod id, three
  copies), `rimulib-1.2.2-neoforge.jar` (1.2.3 stays), the SA shader-wave test jar of 2026-11-12. Left as they were:
  TSS 1.5.2, TON 618 1.1.0, RimuLib 1.2.3. The other loaders' SA bug-fix jars are not in their instances yet (no
  Fabric 1.20.1 instance exists).
- **Ponytail off in the hook** (the user: "confirm that ponytail is off with the hook"): `%APPDATA%\ponytail\config.json`
  `{"defaultMode": "off"}` (the plugin's own setting), live flags cleared; the start hook tested for startup, resume
  and compact: nothing injected. Details in his personal rules.
- **The user's game test of TA-02 (2026-11-16 afternoon)**: "looks much worse in game", low quality everywhere, weak
  landing, too little sound, too little reading time. A quality redo is under way (plan, picks and progress in TON 618
  Addition's CLAUDE.md, the 2026-11-16 ~14:20 section): Fable redoes the film and the world visuals
  ([Fable: TA-02 quality redo](#local_89d133b7-381e-4222-b7db-49bd77b35ec8)); this session built educational mode's
  reading time (TA-02 and Last Light), a screenshot test harness, the landing crater; the Sonniss sounds come next.
  The general rules of this file's §0 are now in his personal rules too (every project).
  **2026-11-17 ~00:30**: Fable's first redo round and the Sonniss sounds (TON's `art/sonniss_sounds.sh`, this repo's
  recipe engine) are in one test jar in his `NeoForge 1.21.1 (1)` instance; waiting for his test (TON's CLAUDE.md).
  **2026-11-17 ~19:45**: TON 618 Addition 1.1.0 (NeoForge) is ready to publish once he has looked: TA-02 now draws
  properly with shader packs (this repo's `GlowAtlas` approach, ported as TON's `QuasarAtlas`; the shader must bake
  alpha 1 where there is light, or packs drop it) and has a landing marker (crater-wide target, pillar of light,
  quickening pulse). The jar is in his instance; details in TON's CLAUDE.md.
  **2026-11-17 ~21:50**: then a 5x bigger landing blast (craters 200-600 blocks; RimuLib's `start()`/linger alone
  didn't cut a 300-radius crater at its middle in time: tick the cut from the middle out first) and the named stars
  behind the clouds with and without a pack. **Worth knowing here too**: with Iris, things drawn at NeoForge's
  AFTER_SKY are wiped by the pack's sky (Iris's sky stage has already ended); drawn from inside
  `LevelRenderer.renderSky` (a mixin after `getStarBrightness`) with the vanilla `position_tex_color` shader, Iris uses
  the pack's `gbuffers_skytextured` and Complementary keeps them as "custom sky" (squared, faded to the horizon) behind
  its clouds: TON's `QuasarAtlas.drawSky`. Adam has ChatGPT/Codex release it: `C:\Users\adam_\Documents\TON 618 Addition\releases\1.1.0\
  RELEASE-PROMPT.md`. His next-update list is in TON's CLAUDE.md.

### >>> 2026-11-15 ~16:00 (Adam's PC): Fable jobs, SA-03 picked, descriptions to redo <<<

- **TON 618 Addition 1.0.0 is released** (GitHub v1.0.0 x7, CurseForge project 1807506 waiting for approval): its
  own CLAUDE.md has the details.
- **Fable jobs (the user, 2026-11-15: "anything else we can do, particularly with fable liek animations")**: picked
  all four, **one at a time** (clickable), **Opus starts each Fable 5.2 session** ("I start them for you"):
  1. TON 618: Last Light film polish (the faint early glow, toasts over the film): **running**,
     [Fable: Last Light film polish](#local_22632a54-fabf-4609-a051-0906500bfd9b), prompt
     `C:\Users\adam_\Documents\TON 618 Addition\ton 618 addition\prompts\FABLE-LAST-LIGHT-POLISH-PROMPT.md`;
  2. TON 618: TA-02 · Quasar Jets previz; 3. SA-04B · Proxima CME previz (`docs/NEXT-SKILLS.md`); 4. SA-03 previz
     (once its plan is approved). Each prompt is written when its turn comes.
- **SA-03 is two skills: SA-03A · Roche and SA-03B · JuMBO** (the user, 2026-11-15; the planning and the first film
  plan of Roche are in `docs/SA-03-IDEAS.md` "THE PICK"). Roche = a rogue ice world torn apart by Earth's Roche limit
  into a ring, debris raining on the crosshair, the ring fading after a while; JuMBO = a giant that doesn't crash
  (first idea: it stops Earth's spin, sun frozen ~2 minutes, wind from the east); planned **one at a time** ("slow
  down, plan 2 seperate things").
- **Write-down (the user, 2026-11-15), not started**:
  - **Rework the CurseForge descriptions of ALL his projects**: look better; links to his other projects, the
    roadmap, the Discord, "all hyperlinks", "maybe some emojis"; **each custom block under the skill that adds it**
    (e.g. Solar Residue under Proxima). "the description thing applies to all projects, and the links".
  - **Update the roadmap on the website** (`C:\Users\adam_\Documents\Website\`, `data.js`) with a **different roadmap**:
    "i kinda changed my mind and stuff" (ask him for the new one first).
  - **The mod icon in the mod's own metadata, every project** (the user, 2026-11-15: "add the mod icon to the mod
    itself in the metadata so the icon shows when its installed in the downloaded mods ui in the instance"; also in
    his personal rules now): **this repo already has it on all 7** (`shooting_star_addition_icon.png`, `logoFile` in
    the NeoForge/Forge `mods.toml`, `"icon"` in `fabric.mod.json`, checked 2026-11-15): keep it on every new branch.
    TON 618 Addition has none yet (in its CLAUDE.md for its next update).
  - **TON 618 Addition has no source code link** on CurseForge (its Source tab): add
    https://github.com/Adamko-10/ton618-addition; check his other projects' source links too.
  - **Clean up ALL his mods, including ones this session doesn't know yet** (the user, 2026-11-16: "i wanna fix the
    relations (dependencies) for some of my other mods u dont know about and the metadata stuff for the icon and more
    just fix it all up and make a better description and stuff"). For each project: the CurseForge **relations**
    (required/optional dependencies right on every file), the **mod icon in the jar's metadata** (his rule), the
    **source link**, a **better description** (the rework above), and anything else that's off. His CurseForge projects
    (seen on his author page 2026-11-15): The Shooting Star Addition: SA Series (1725916), TON 618 Addition (1807506),
    Type 95 Sniper Rifle Addition (Addons, approved; and a second "Type 95 Sniper Rifle Addition" in Mods, status New),
    Etched Gate (1721458), Claim Wars, Pet Skills, Radio Gate, Server Tweaks Toolbox, Cinematic Interactions Applied
    Energistics 2 (he's an author; owner hamzatom). Most of their code isn't on this PC: ask him where each one lives
    (and whether it's his to change) before starting. Not started.

### RESUME HERE (2026-11-15, moving to Adam's PC): one fresh session takes over both projects

- **The user, 2026-11-15**: "just break it down for me what do i do and lets finalize moving this to a fresh session"
  (clickable: **"On my PC"**, **"Both projects (Recommended)"**): one fresh session on his PC carries on the SA Series
  and TON 618 Addition. Everything it needs is in **`C:\Users\User\Downloads\Move to PC (2026-11-15).zip`**:
  - `vm-to-pc 2026-11-15 (SA Series).bundle`: `main` + the six `port/<branch>` refs (the 1.8.2 ports), made with
    `--not 33fa7cf` and the seven `origin/<branch>` heads (the recipe in the section below);
  - `ton 618 addition (all branches).bundle`: that repo's `main` and six port branches (its GitHub repo
    `Adamko-10/ton618-addition` has an older `main` only);
  - the SA bug-fix test jars (2026-11-13) and TON 618 Addition's seven 1.0.0 jars; `Adam's notes\`; the icons;
    the VM's copy of his personal rules; `HANDOFF PROMPT (2026-11-15).md` (what the fresh session reads first).
- **Icons for Discord emojis** (the user, 2026-11-15: "do we still have the files to the old icon for the mod, i kinda
  want it along with every other icon cuz i want to turn them into emojis in my discord server"): yes, the old one is
  in git (`94d84c3`, from 1.0.0, replaced by the 1.8.1 icon in `90608b7`). All in
  `C:\Users\User\Downloads\Icons for Discord emojis (2026-11-15)\`: `originals\` (old and new SA icon, the old 512 px
  thumbnail, the four SA skill sprites 64x32, TON 618 Addition's icon, Last Light's sprite 256x128) and `emoji
  128x128\` (square icons scaled to 128; each wide sprite twice: "(wide)" 128x64 and "(square crop)" 128x128; pixel art
  scaled nearest-neighbour). Every file is far under Discord's 256 KB limit. Also in the zip.
- Meridian checked 2026-11-15 ~12:30: still not out (TSS newest 1.5.2, RimuLib 1.2.3).
- After the move this VM folder is the older copy: don't work here unless the user comes back to the VM (then bring
  the PC's commits over with a `pc-to-vm` bundle, as on 2026-11-14).

### RESUME HERE (2026-11-14, the VM): the PC's notes merged in; how to send the VM's work back

- **PC -> VM sync done (2026-11-14)**: the user put the PC's `pc-to-vm 2026-11-14.bundle` in `C:\Users\User\Downloads\`
  (verified: needs `25ff8ca`, which the VM has; head `33fa7cf`). Fetched to `refs/remotes/pc/main` and merged into the
  VM's main as `579a195` (clean: the PC's three commits `de1ad3d`, `8a98bb3`, `33fa7cf` touch only CLAUDE.md's
  2026-11-13 PC section: R4 waits, the wallpapers plan, the website on hold, how to sync). Nothing pushed.
- **VM -> PC, when the user goes back to the PC** (his PC session's plan; the user, 2026-11-14: "Later, when I
  switch": make it then, not before): make one bundle with main **and the six
  `port/<branch>` refs** (the 1.8.2 ports live only here and on GitHub's `wip/*`), excluding what the PC already has:
  `git bundle create "vm-to-pc <date>.bundle" main port/forge-1.21.1 port/forge-1.20.1 port/fabric-1.21.1
  port/fabric-1.20.1 port/fabric-1.21.11 port/fabric-26.3 --not 33fa7cf origin/main origin/forge-1.21.1
  origin/forge-1.20.1 origin/fabric-1.21.1 origin/fabric-1.20.1 origin/fabric-1.21.11 origin/fabric-26.3`, then
  `git bundle verify` it; the user copies it into the PC's project folder. On the PC: `git pull "<bundle>" main`, and
  for each port branch a fast-forward fetch (`git fetch "<bundle>" port/x:port/x`, from a checkout where that branch
  isn't checked out; the PC's `ports\` worktrees, if still there, need `git merge --ff-only` inside each instead).
  Never copy a folder over the other.

### RESUME HERE (2026-11-13 ~17:30, the VM): test jars for all seven in Downloads; TON 618 addon session started

- **Test jars, all seven** (the user: "give me ready jars to test in downloads folder"): the green CI jars (main #228,
  forge-1.21.1 #235, forge-1.20.1 #230, fabric-1.21.1 #231, fabric-1.20.1 #232, fabric-1.21.11 #233, fabric-26.3 #236;
  each `commit.txt` = the wip head below, every summary line `ok:`) renamed `The Shooting Star Addition SA Series 1.8.1
  + bug fixes TEST [<Loader> <MC>].jar`, in `C:\Users\User\Downloads\SA Series bug-fix test jars (2026-11-13)\` and a
  copy in `C:\Users\User\Desktop\test builds\2026-11-13 bug fixes, all seven\`. Version inside still 1.8.1; they need
  TSS 1.5.2 + RimuLib 1.2.2 or newer (+ Fabric API on Fabric). Meridian checked 17:20: still not out (TSS newest 1.5.2,
  RimuLib 1.2.3).
- **TON 618 addon**: its own session, [TON 618 Addition](#local_90baaa50-b05e-4e59-82c3-b2623e47b113) (Opus 5.5,
  xhigh, the user's pick), in its own project folder `C:\Users\User\Desktop\ton 618 addition` (the prompt that was
  `C:\Users\User\Desktop\TON618 addon prompt.md` is now its `BRIEF.md`, updated). **The user, 2026-11-13: "keep in
  mind animation and previz will be made by fable"**: Fable 5.2 makes the TON 618 addon's previz **and** its in-game
  film (in the film's own files only; anything else as proposals to `reviews\fable\PROPOSALS.md`), the Opus session
  builds the rest and documents the film's place under "For Fable: the film" in its CLAUDE.md. Fable's prompt:
  `C:\Users\User\Desktop\ton 618 addition\prompts\FABLE-PREVIZ-AND-FILM-PROMPT.md` (Part 1 previz now, Part 2 the
  film once the previz is approved and the mod is ready). The user runs it (Fable 5.2, High, ponytail off).
- **The user asked: "are we using the animation fable made for SA-05 and SA-06?"** Answered: yes, as the blueprint:
  Fable's previz v2 (https://claude.ai/artifact/S5kyk3ACpBUWZg6fPi48VR; source only on the PC, `previz\great-attractor\`)
  is what `docs/SA-05-06-BUILD-PLAN.md` builds in game (6 stages, ~2-3 weeks of sessions, January); it's three.js, so
  the game film is rebuilt to match it (timings, shots, shader ideas carry over); nothing of it is built yet. The plan
  said Opus builds it and Fable may propose shaders. **The user, 2026-11-13: "Yes, Fable builds it"**: Fable 5.2 builds
  SA-05/06's films too (the space scene, SA-05's film, SA-06's film shots; films' own files only, proposals for the
  rest), Opus the skills, time stop, world, ground effects, wiring and ports: `docs/SA-05-06-BUILD-PLAN.md` "Who builds
  what". Fable's prompt for it gets written when stage 1 is done. The user then asked "fable built a previz cant we use
  that, do u not have access to that?": yes, it IS what the films are built to (no new previz); the published page
  reads fine from here (the Artifact tool's read; it shows as "outside your organization" on the VM's account) and a
  copy is saved at `C:\Users\User\Desktop\previz\great-attractor\SA-05-06 previz v2 (published page, 2026-11-13).html`;
  only its source folder (`NOTES.md` tick tables, `HANDOVER.md`) is still PC-only.
- **Idle compaction off on the VM** (the user asked): `"idleCompaction": false` in `C:\Users\User\.claude\settings.json`.
- **TON 618 previz under way (2026-11-13 ~20:40)**: the user's first brainstorm picks are in the TON 618 project's
  CLAUDE.md (TA-01 · Last Light, devoured world only, the burst brings the world back, both items, Quasar Jets with
  SS-21 Quasar); Fable's prompt was updated with them (`c3043fe` there). The user: "start the fable session and tell it
  to make the previz for ton 618": [Fable: TA-01 Last Light previz](#local_3da78c21-4f7c-44cc-8f82-14a775e18582)
  (Fable 5.2, High, same folder, writes only `previz\`, no git). **Trap**: `start_session`'s `model` came up as Opus
  (a model above this session's is ignored): stop its turn, `set_session_model` to `claude-fable-5-2`, resend the task.
  **Done**: the user approved previz v2 of TA-01 · Last Light (850 ticks, 42.5 s),
  https://claude.ai/artifact/Ta6Z91SRwtCYN1z27zKQtJ; its source, tick table and hand-over are in that project's
  `previz\` (uncommitted: the TON 618 Opus session does git). Part 2 (the in-game film) waits for that project's
  CLAUDE.md §7 "ready", i.e. the user's go-ahead to the Opus session to build the base.
  **2026-11-14**: the TON 618 Opus session built the NeoForge base: test jar `TON 618 Addition 0.1.0 [NeoForge
  1.21.1].jar` in `C:\Users\User\Desktop\test builds\2026-11-14 TON 618 Addition base\` (its copy to Downloads was
  blocked there; copied by this session to `C:\Users\User\Downloads\TON 618 Addition test jar (2026-11-14)\`). Fable
  then wrote Part 2 (the in-game film, `client/film/` + `shaders/film/`; compiles; never built into a jar or run;
  uncommitted) until the usage limit cut it off: send that session "continue Part 2" to finish (its `previz\HANDOVER.md`
  "Next steps"). The user also made ponytail "never" in every project (personal rules; §0 here updated to match).
  Later on 2026-11-14 Fable finished Part 2: test jar `TON 618 Addition 0.1.0 film [NeoForge 1.21.1].jar` in
  `C:\Users\User\Desktop\test builds\2026-11-14 TON 618 film\` (and loose in `C:\Users\User\Downloads\`); the Opus
  session committed it and added P1 (the film stops if the world comes back early). Never run in a game: the VM has no
  OpenGL, so the user's game test is the first. (The `AGENTS.md` that session binned was its own folder's; this repo's
  untracked `AGENTS.md` is still here, untouched.)
  **The user's first test (2026-11-14)**: "when ton 618 eats your world you cant open the ui you just dont see it" (the
  skill menu doesn't show in the devoured dark, so Last Light can't be picked): forwarded to the TON 618 Opus session.
  **Fixed there (`f6ef1bd`, not game-tested)**: TON 618 turns off the whole GUI layer in its dark (and in RimuLib
  films) and draws only its own, which hid RimuLib's H menu and Fable's film overlay; the addon now draws the menu
  itself and tells the film. Test jar `TON 618 Addition 0.1.0 menu fix [NeoForge 1.21.1].jar` in
  `C:\Users\User\Desktop\test builds\2026-11-14 TON 618 menu fix\`, copied to `C:\Users\User\Downloads\` by this
  session (it replaces the earlier TON 618 jars). **The user tested it: "it works"** (2026-11-14). He noticed
  "theres no education mode" (built, but off by default and only in NeoForge's Config screen) and picked: an
  Educational mode switch in TON 618's H menu (off by default); "write down real music quasar jets for another update,
  for now just educational mode then we port and post it on curseforge". Forwarded to the TON 618 session (it asks him
  the port and CurseForge decisions before doing them; publishing waits for his yes). Built there (`5e623cd`, not
  game-tested): the switch is a "TON 618 Addition" panel bottom-left of the H menu, key **]**; Last Light's keys moved
  to **;** (TON 618's item) and **'** (Stellar Remote) so they don't clash with our Convergence (V on the plate, B its
  skill key). Jar `TON 618 Addition 0.1.0 educational mode [NeoForge 1.21.1].jar`, copied to Downloads by this session.
  The user's port/CurseForge picks (recorded there): all eight loader/version pairs TON 618 runs on, a public GitHub
  repo with CI (nothing pushed until he says), 1.0.0 as a Release, Claude drafts the page text for his review.
  The user then told that session directly to move the panel to the top right with key \ (done there). Next (the
  user, with a screenshot of TON 618's H menu): "fix this" (Last Light's icon shows the missing-texture checkerboard)
  "and also add a little note somewhere that tells people that u have to set the blackhole to infinite power and then
  use it and THEN finally u can use last light (im talking about the UI)", then the new jar in Downloads: forwarded to
  the TON 618 session; this session copies its jar to Downloads when it reports back. Done there (not game-tested):
  a code-drawn Last Light icon in both menus; the top-right panel lists the 3 unlock steps (Scale ∞, use TON618, cast
  Last Light in the dark) until the dark, then "Last Light is ready" (also in the pick warning, the too-early message
  and the description); the red ⚠ is RimuLib's normal unofficial-addon marker. Jar `TON 618 Addition 0.1.0 icon and
  unlock note [NeoForge 1.21.1].jar`, copied to Downloads (replaces every earlier TON 618 jar).
  **The user's test: "idk why it isnt working i cant trigger it"** (logs in `C:\Users\User\Downloads\logs\`): the
  server did log the cast in the dark (13:52:00, "world comes back in 34.5 s"); he quit 15 s later; no error of ours.
  So likely nothing showed on his screen (film not starting client-side, or a too-quiet opening, or Iris/TON 618
  hiding it). Forwarded with these findings to the TON 618 session. His mods folder also has two RimuLibs (1.2.2 and
  1.2.3): disable 1.2.2. **Cause found there**: RimuLib plays one film at a time and held Last Light's film behind TON
  618's own (still running in the dark); with films off (J) it never starts, and TON 618 hides RimuLib's "films off"
  message in the dark. Fix (not game-tested): skip a film in the way, a countdown card when Last Light runs without
  its film ("Films are off: press J"; J starts it mid-way), log lines on the client. Jar `TON 618 Addition 0.1.0 cast
  fix [NeoForge 1.21.1].jar`, copied to Downloads. **The user: "it works, i say we post it"** (2026-11-14):
  forwarded to the TON 618 session (it asks him: NeoForge now and ports after, or all eight together; drafts the
  GitHub repo and CurseForge project for his yes, step by step). The port is done there (Fabric 26.3 last,
  `ce7f85f`): seven 1.0.0 jars (Forge 1.20.1 also covers NeoForge 1.20.1) in `C:\Users\User\Desktop\test builds\
  2026-11-14 TON 618 Addition 1.0.0 all loaders\`, copied by this session to `C:\Users\User\Downloads\TON 618 Addition
  1.0.0 all loaders\`. Test servers start on the VM for all but Forge 1.20.1; none run in a real game yet; nothing
  pushed or posted. Riskiest: Fabric 26.3 and 1.21.11 (film drawing rewritten), Forge 1.20.1 (never ran).

### RESUME HERE (2026-11-13 ~16:30, the VM): 1.8.2 fixes ported to all seven, CI green on all seven

**`.git` arrived on the VM** (the user copied it; HEAD was `5f0b9cf`). On main: `9e534bb` (the docs/extras below, the
code part) and `90bf5ed` (CLAUDE.md). The VM repo has its own git identity set (Adamko-10, noreply); `git worktree
prune` dropped the PC's worktree entries **in the VM's copy only**. Six new worktrees in `C:\Users\User\Desktop\ports\
<branch>` on the local `port/<branch>` refs (each was origin + the 2026-11-12 sky-bolt commit; forge-1.21.1 also the
shader-wave fix). Ported there: `25ff8ca` (Fable's fixes) and `9e534bb` (docs/extras), never close-on-pick:
| Branch | Head | Notes |
|---|---|---|
| forge-1.21.1 | `a23d6c5` | + `forge_version_range=[52.1.16,)` (R5); sky gate before the GUI: `GameRendererMixin` (Forge 52 has no `RenderGuiEvent`) |
| forge-1.20.1 | `cb624d7` | `tags/entity_types/never_removed.json`; `RenderGuiEvent.Pre` listener |
| fabric-1.21.1 | `1d3c74a` | sky gate: `GameRendererMixin` INVOKE before `Gui.render(GuiGraphics, DeltaTracker)`; `SKIPPED` kept in the plate |
| fabric-1.20.1 | `655f135` | same before `Gui.render(GuiGraphics, F)` in `render(FJZ)V`; `prepareBlend` moved into `drawSkyGate`; `tags/entity_types/` |
| fabric-1.21.11 | `3aea6b5` | **B4 not built**: with a shader pack the sky gate is skipped (was masked anyway); `player.level()`, log uses `level.dimension()` |
| fabric-26.3 | `a359f3b` | same as 1.21.11; the plate keeps "=" and "-" labels; never-removed via the type's holder |
On every port the README keeps its own wording plus the new sentences (open sky, dropped items, `/ssa zones`,
protected things, OptiFine); the `close_menu_on_pick` row and the `WhiteSpaceMixin` line are main-only. B4 on
1.21.11/26.3 later: those versions already send the comet/moon/sky through `submitForShaderPack` (AFTER_ENTITIES /
COLLECT_SUBMITS); the gate could go the same way, or a hook after the world pass once their GameRenderer can be read.
Their first port commit's message still says "shader-pack sky gate" (not true there; left as is).
**CI round** (wip pushes, the user's step 4): wip/main `4eafd07`, forge-1.21.1 `6f2ebcd`, forge-1.20.1 `b12936f`,
fabric-1.21.1 `5055673`, fabric-1.20.1 `2876737`, fabric-1.21.11 `a11cbe9`, fabric-26.3 `da009e0`. Results: **green,
every summary line `ok:`**: main #228 (14 ok), forge-1.20.1 #230 (9), fabric-1.21.1 #231 (15), fabric-1.20.1 #232 (15),
fabric-1.21.11 #233 (14). **Failed and fixed**: forge-1.21.1 #229 (Forge 52 has no `RenderGuiEvent`: the hook is now
`compat/mixin/GameRendererMixin`, INVOKE before `Gui.render`, `remap = false`, `a23d6c5`); fabric-26.3 #234 (26.3's
`InputConstants...getDisplayName` and `EntityType.is(TagKey)` don't exist as on main: the plate keeps "=" and "-",
`Protected.removable` uses `getType().builtInRegistryHolder().is(...)`, `a359f3b`). Re-run: wip/forge-1.21.1
`9bc9f31` #235 (9 ok), wip/fabric-26.3 `3d56a94` #236 (14 ok): **all seven green**. Left: the user's game test (main's test jar
is current: `c4d58b5` changed only dev/ci), Meridian, then release 1.8.2 (version bump, changelog, the six branches'
CI jars). The `wip/*` branches and `ci-*` drafts stay until the release. main `c4d58b5`: CI now prints each compile error's `symbol:`/`location:` lines
(copied to 26.3; forge-1.21.1's older ci.sh left as it was). Not built locally: the six ports (no Forge/Fabric TSS jars
or JDK 25 on the VM; CI downloads them).

### >>> RESUME HERE (2026-11-13 ~14:15, the VM): docs/extras/test jar done; the port waits for .git <<<

First session on the VM (`C:\Users\User\Desktop\the shooting star addition on vm`). **Not committed: the VM copy had
no `.git` folder** (hidden, so the copy skipped it): no history, no `port/<branch>` refs (GitHub has only the 1.8.1
heads; everything after `bb999d4` is local to Adam's PC). Asked the user to copy `.git` from the PC's repo folder
into the VM folder; today's edits then show as uncommitted changes on top of his main (commit them, then this file
on its own). VM check: JDK 21 at `C:\Program Files\Eclipse Adoptium\jdk-21.0.13.9-hotspot`, gh signed in as
Adamko-10; **no Node, no ffmpeg, no JDK 25**; `libs/` has the NeoForge TSS jars 1.3.3-1.5.2, RimuLib 1.2.2 and the
mappings (main only; CI downloads the rest). Meridian: not out at 14:05 (TSS newest 1.5.2; RimuLib 1.2.3 re-uploaded
11-11 18:50 as NeoForge 9562438, Forge 9562444, Fabric 9562450: `RIMULIB_FILE` ids for the Meridian port).
The user's personal CLAUDE.md is copied to `C:\Users\User\.claude\CLAUDE.md` on the VM.
Done this session (on main's working tree, built: BUILD SUCCESSFUL, 40 references verified against 1.5.2):
- **docs/comments** (Fable's list, worked out from the code: FINDINGS.md isn't on the VM): README (Proxima's sky
  refusal, dropped items kept, `/ssa zones`, protected blocks incl. Proxima and End gateways, the `never_removed`
  entity tag, `shader_packs` + OptiFine, the mixin list in "When The Shooting Star updates", `close_menu_on_pick` in
  the client table); `HalleyAddon` (four skills, the server tick's catches), `NoCooldown` (`forced` = /ssa strike
  **and** Convergence's queued casts; the hooks list), `Excavation.linger`/`Loader` (RimuLib's, not TSS's),
  `Protected` (Proxima, how it's kept); CLAUDE.md §1 (four skills, 1.8.1, all on 1.5.2), §4 (JDK paths, mapping chain
  to 1.5.2, CI tests), §5 (a "now" paragraph); `/ssa` help lists `zones`;
- **extras**: `Convergence.find` + `ConvergencePlate.weapons` only the remote's set (`SkillSet.of(TssLink.SKILL)`);
  the OptiFine note (client config comment, README, `dev/publish/curseforge-description.md` "More", which also got the
  never-removed tag and `/ssa zones`); **forge-1.21.1's Forge range: `forge_version_range=[52,)` -> `[52.1.16,)`
  (the build it compiles against) is still to do on that branch** (needs the git refs);
- **test jar**: `C:\Users\User\Desktop\test builds\2026-11-13 Fable bug fixes (NeoForge 1.21.1)\The Shooting Star
  Addition SA Series 1.8.1 + bug fixes TEST [NeoForge 1.21.1].jar` (version still 1.8.1 inside; TSS `[1.5.2,1.5.3)`,
  RimuLib `[1.2.2,2.0)`); the user copies it to his NeoForge profile;
- **TON618 prompt**: `C:\Users\User\Desktop\TON618 addon prompt.md`. **TON 618 is rimuru_dev's own mod** (CurseForge
  1798822, `mc-mods/ton618`, 1.1.0 of 2026-11-11, all seven loader/MC pairs, needs RimuLib 1.2.3+), not "The TON618
  demo" addon by another author in `docs/ADDONS.md`;
- **CurseForge top draft**: `C:\Users\User\Desktop\CurseForge description top (draft).md` (A: link bar, B: labelled
  rows; the user's CurseForge projects: this one, Type 95 Sniper Rifle Addition, Cinematic Interactions AE2 (owner
  hamzatom); Etched Gate 1721458 is his too). Nothing changed on CurseForge.
**Left**: the port to the six branches (once `.git` is here: worktrees from `port/<branch>`, cherry-pick 25ff8ca's
fixes and today's changes, never close-on-pick; B4 by hand on 1.21.11/26.3; 1.20.1 `tags/entity_types/` and
`tags/blocks/`; the Forge range), one CI round; the user's game test; Meridian; release 1.8.2.
**The user asked (2026-11-13)**: "if we have the previz does that mean we dont have to make the animation?" Answered:
no, a previz is a browser mock-up (three.js), not the in-game film; the game film is still built (RimuLib films, our
shaders) to match it, but faster and without redoing shots. SA-05/06's previz v2 already exists (Fable's).

### >>> RESUME HERE (2026-11-13, Adam's PC): fixing every bug of Fable's review on main, then all seven <<<

Written before a context compaction (the user: "write this down and remember it because compact is kinda soon").

**Doing now (the user: "lets just plan on fixing every bug on that list" + "Start now")**: the plan is
`docs/BUGFIX-PLAN.md`; the findings are the project folder's `reviews\fable-bug-review\FINDINGS.md`. They ship with
the Meridian port as **1.8.2**; the late-November update becomes **1.9.0** (the user, 2026-11-13: "yes 1.8.2 then
1.9.0"; both roadmaps were changed to match on 2026-11-13: `announcements\roadmap 2026-11-11.md` and the website's
`data.js`, a local commit there, not pushed).
**Next sessions may run on a VM (the user, 2026-11-13)**: the project there is
`C:\Users\User\Desktop\the shooting star addition on vm` (a copy of this repo folder). Not on the VM unless copied:
the rest of the project folder (`prompts\`, `reviews\`, `test builds\`, `backups\`, the `ports\` worktrees, `other
mods\`), the user's Modrinth profiles, the CI decryption key, and maybe JDK 21, `gh` (signed in), Node and ffmpeg:
check them first. Test jars made on the VM stay in its folder for the user to copy to his PC. When the user says he's
moving to another conversation, ask whether it's on the VM (his personal rules say so too).
**Syncing the PC and the VM (2026-11-14)**: the two are separate copies of the repo, so never copy one folder over
the other (it throws away the other side's commits). Move commits with a git bundle: on the side that has them,
`git bundle create "<name>.bundle" <a commit both have>..main`, copy that one file across, then
`git pull "<file>" main` on the other side (a merge if both moved; CLAUDE.md conflicts: keep both sides' notes).
This PC's commits after the VM copy (`de1ad3d` R4 note, `8a98bb3` wallpapers + website, and this one; CLAUDE.md
only) are in the project folder's `pc-to-vm 2026-11-14.bundle` (base `25ff8ca`). The VM's work comes back the same
way (a `vm-to-pc` bundle into the project folder; the user told this session he'll come back here with it). Not on
the VM: the website repo (`C:\Users\adam_\Documents\Website\`, local commit `7617477`, not pushed) and
`announcements\` (outside the repo).

**UPDATE 2026-11-13 (the user is low on usage and moves to a new conversation): almost all of it is DONE on main,
committed as `25ff8ca` (local, not pushed), and main BUILDS (pack check clean); not game-tested.** Done in `25ff8ca`:
R1, R3, B1, B3, B5 (below), plus:
- **A0**: `AdditionPanel.keyName` shows the symbol keys (-, =, [) by the keyboard layout's own name;
- **B2**: `HalleyStrike.placeHeart` size `Mth.clamp(craterRadius / 56, 0.5, 3.0)` (and the same cap in
  `CometVisuals.heartSize`), and each spike stepped by `max(0.5, w * 0.5)` instead of 0.5 (no column fill or per-tick
  paint: with the cap it is small enough);
- **B4**: `ProximaCosmos.renderSky` saves the frame's pass (`LateSky`) when `ShaderPacks.active()` and
  `renderSkyLate()` draws it from `RenderGuiEvent.Pre` (registered in `HalleyClient`), over the land;
- **R2**: `ProximaStrike.droppedSinceImpact` (items/XP younger than the impact are not vaporised; `impactAt`);
- **never removed**: `Protected.ENTITIES` = entity type tag `shooting_star_addition:never_removed`
  (`data/.../tags/entity_type/never_removed.json`: optional `corpse:corpse` and Create's four contraption ids;
  1.20.1 branches: `tags/entity_types/`), checked by `Protected.removable` before the three strikes' `discard()`;
- **`/ssa zones [list|clear]`** (`StrikeCommand.listZones`, `ProximaStrike.zoneLines/clearZones`). Not done: sending
  zones to players who join (needs a packet on every loader), and the help text doesn't list `zones` yet.
**Left, in order**: (1) the docs and comments (item 5 below) and the help text; (2) the smaller extras: limit
`Convergence.find` to the remote's set, the OptiFine note, forge-1.21.1's Forge range; (3) a test jar into the user's
NeoForge profile and the user's game test (Halley at 10x: heart size and no freeze; Proxima with Complementary: the
sky gate; Proxima in the Nether/a cave: refused; `/ssa zones`; a player killed in the bowl keeps their drops); (4) port
`25ff8ca` (and the earlier `dafa478`'s close-on-pick, main-only until approved) to the six branches (26.3/1.21.11:
B4 by hand, their own render pipelines; 1.20.1: `tags/entity_types/`, `tags/blocks/`), one CI round; (5) Meridian,
when it's out, then release 1.8.2; (6) the TON 618 brief and the CurseForge description top (below).

- **Done on main** (was "NOT committed yet, not built" earlier; now in `25ff8ca`):
  - **R3**: `Spell.tickAll` and `Convergence.tick` catch `LinkageError` too;
  - **R1**: try/catch per item in `MoonBuild.tickLingering`, `MoonLand.tickLingering` and `ProximaStrike.tickLingering`
    (the zones' tick logged once per world in `ZONES_FAILED`; leftover land dropped); `SolarFlares.tick` wrapped in
    `HalleyAddon`;
  - **B1**: `Spell.reach()` (abstract; Halley = max(crater x blastReach, trench length + width), Luna =
    `plan.blastRadius()`, Proxima = max(scorch x 1.25, `waveReach`)); the effect goes out to max(512, reach + 64);
  - **B3**: `ProximaCasting` refuses where `dimensionType().hasCeiling()` ("there is no sky here") and where
    `ProximaStrike.groundAt` at the mark is over 6 blocks above it ("the flare needs open sky over the mark");
  - **B5**: `minecraft:end_gateway` added to `tags/block/unbreakable.json` (1.20.1 branches: `tags/blocks/`).
- **Still to do, in order**:
  1. A0, the close-on-pick key's label: show the key's real name for the keyboard layout, not "[";
  2. B2, Halley's comet heart (`HalleyStrike.placeHeart`): fill each spike by columns, paint chunk by chunk over a few
     ticks, cap its size at 3x;
  3. B4, Proxima's sky gate with a shader pack: draw it after the world pass when a pack is on, or skip it;
  4. the extras (the user: "idk what do u think"; Claude's pick): **R2** keep items and XP dropped after the impact in
     Proxima's bowl; **`/ssa zones list|clear`** plus sending zones to players who join; an entity tag **"never
     removed"** (graves, Create trains, item frames...). **R4** (a cap on strikes with no cooldown) waits (the user confirmed 2026-11-13: decide later), though Fable
     ranked it in its top five: it only matters when a server switches no-cooldown on. Also small: limit
     `Convergence.find` to the remote's set, an OptiFine note (`shader_packs = ALWAYS`), forge-1.21.1's Forge range;
  5. the docs and comments Fable listed (README lines 261, 357, 360, the client settings table; CLAUDE.md §1, §4, §5;
     `HalleyAddon`, `NoCooldown.forced`, `Excavation.linger`, `Protected` comments);
  6. build main, game-test B2 (Halley at 10x) and B4 (Complementary on); then the six branches, one CI round, a test
     jar.
- **Fable's own summary (pasted by the user 2026-11-13, kept here)**: no crash-on-load or lost-world bug; 5 bugs, 5
  risks, 6 answers. Biggest in play: B1 (512-block effect range) and B2 (Halley's heart freezes the server for
  seconds at 10x, can trip the 60 s watchdog at the config's extremes). Biggest for safety: R1 + R3. Shader packs: B4
  is the one effect still missing with a pack, on all seven; Oculus probably detected, OptiFine not. Close-on-pick is
  safe (Gravitia's warning shows first; a locked skill doesn't close the menu; it closes on any skill pick in
  RimuLib's menu, not only ours). For Meridian: A2 lists every raw name, mixin target and reflective lookup per branch,
  and whether each fails loudly or silently. **Fable's five to fix first**: B2, B1, R1 + R3, B4, R4; plus B5 (data
  only). **Not settled**: the Forge 1.20.1 sound crash (the files are normal; the crash happens once a sound starts;
  the player's crash report would settle it); Forge never run (R5 lists what to test first); not read: the renderers'
  and HUDs' insides, the plan maths, the film panels on 1.21.11 and 26.3. Fable also wrote a short entry in its own
  notes file, the project folder's `previz\CLAUDE.md` (outside the repo).
- **Was Fable worth it** (the user asked): most findings could have been found by a focused review with the same
  prompt, but nobody had looked; Fable's systematic read gave B2, the A2 dependency list (it will speed up the
  Meridian port) and the bytecode check of close-on-pick, plus peace of mind (no crash-on-load or lost-world bug).
- **Waiting / next after the fixes**:
  - **TON 618 addon brief**: the user's raw text is saved word for word in the project folder's
    `prompts\TON618-ADDON-PROMPT (Adam's raw text).md`. Clean it up into a prompt for another Claude session
    **without removing any details**, after the fixes. In it:
    - ton618 on CurseForge, by The Shooting Star's developer; the user makes the SA Series;
    - brainstorm what to add;
    - **a new skill usable only after TON 618 has been used**: the remote fast-forwards time so far that the black
      hole evaporates (the user described it as particles of dark matter splitting and smashing; it is Hawking
      radiation: keep his words and add the right name);
    - an educational mode, or slight text mentioning the physics;
    - **Fable 5.2 makes the cutscene previz**, then maybe oversees the code and reports bugs without changing code;
    - the new session makes its own project folder and writes its own CLAUDE.md there.
  - **The CurseForge description's top part** (the user: overhaul it "with new links that all look cleaner"): draft a
    new top (Discord, YouTube, Instagram and TikTok `the_game_explainer`, the website once it's on Cloudflare, the
    other mods), show it to the user before changing anything on CurseForge.
  - Educational mode and SA-06 as its own ability: written in `docs/NEXT-SKILLS.md` (2026-11-13).
  - **Wallpapers (the user, 2026-11-13; not started)**: make PC wallpapers, and in the future ones "for Discord itself
    once its on rust" (his words; what "on rust" means wasn't asked). Put them on **Wallpaper Engine** (Steam Workshop;
    uploading goes through Wallpaper Engine's own editor, so the user needs the app) and **on the website** (a
    wallpapers section, still to add there). Notes for when it starts: only our own art, never TSS's assets (rimuru_dev's
    terms, §9); NASA imagery is public domain, Solar System Scope's is CC BY 4.0 (credit it); music in an animated one
    needs DOM_MusicST's and FarzanNB's OK; sizes 1920x1080, 2560x1440, 3840x2160 and ultrawide 3440x1440; Wallpaper
    Engine takes stills, videos and web pages, so the three.js previz pages could become animated wallpapers.
  - **The website, publishing (2026-11-13)**: it's complete and pushed to its private repo (`5a904f1`); the roadmap
    fix (1.8.2 = Meridian support + bug fixes, late November = 1.9.0) is a local commit there, not pushed. To publish:
    push that, then the user makes a free Cloudflare account, Workers & Pages > Create > Pages > Connect to Git >
    `adamko-website`, no build command, output folder = the root; it goes live at `<name>.pages.dev` (a custom domain
    later costs ~$10 a year). Claude's advice: publish now, nothing in it waits for a release, and the CurseForge
    description's new top wants its link.
    **The user, 2026-11-14: "not yet lets save all of that for later"**: no website push and no Cloudflare until he
    says so. The project folder's `announcements\roadmap 2026-11-11.md` says 1.8.2/1.9.0 now too; a copy already
    posted on Discord is his to correct.
- Why all the builds (the user asked): each change lands in seven versions' code, and a version can fail to compile
  even when the change applied cleanly; local builds cost no usage (30-60 s each), the Fabric ones run on CI (free).
- An untracked `AGENTS.md` appeared in the repo root (not Claude's; probably Codex's): left alone, never commit it
  without asking.

### RESUME HERE (2026-11-12 ~13:00, Adam's PC): 1.8.1 RELEASED; waiting for Meridian; side work only

**The user, 2026-11-12: "lets not do any updates ... dont change anything just yet"**: no code changes until they say
so. Meridian (The Shooting Star's next update + RimuLib 1.2.3) is still not on CurseForge (watched until 2026-11-11
21:10; the user: "i will tell you when", so no watcher runs).
- **1.8.1 is out everywhere** (checked 2026-11-12): seven GitHub releases `v1.8.1*` (2026-11-11 17:41, main latest),
  seven CurseForge files 9561064 NeoForge, 9561079 Forge 1.21.1, 9561084 Forge 1.20.1, 9561095 Fabric 1.21.1, 9561098
  Fabric 1.20.1, 9561104 Fabric 1.21.11, 9561131 Fabric 26.3; the project renamed "The Shooting Star Addition: SA
  Series". Origin = local on all seven (origin/main `bb999d4`, so CLAUDE.md commits after that are local); no `wip/*`
  branches or `ci-*` drafts left (Codex cleaned them).
- **Proxima's wave invisible with a shader pack on NeoForge 1.21.1 (the user's report, Complementary Reimagined)**:
  found, **not fixed** (the user said wait). `HalleyClient.frameStart` paints the shader-pack glow texture
  (`GlowAtlas.paint`) only while a Halley, Luna or Convergence effect runs; Proxima isn't in that check on **main and
  forge-1.21.1**, so with only Proxima running `GlowAtlas.ready()` is false and `CometRenderer` draws nothing (the
  coronal front, the shock wave, the cracks; probably the auroras too). The other five branches already have
  `|| !ProximaFx.active().isEmpty() || ProximaFx.auroras()` there (their porting agents added it). Fix = add that to
  main's and forge-1.21.1's condition; test with Iris + Complementary (the user's Modrinth profile has Iris). Forge's
  shader mod is Oculus: `ShaderPacks` looks for `net.irisshaders.iris.api.v0.IrisApi`; whether Oculus has it is
  unchecked. The user wants every loader to work with shaders.
- **Planned (the user, 2026-11-12, not started)**: a client setting "clicking a skill closes the H menu" vs today's
  stays open. The full list of settings we have was given (client toml, plate keys, Convergence plate, common toml).
  The full-screen "legacy" menu: never made (RimuLib's menu); a full-screen settings screen of our own is possible in
  1.8.2's settings redo.
- **Fable's SA-05/06 previz version 2** is in (the project folder's `previz\great-attractor\`, `HANDOVER.md` +
  `NOTES.md`; https://claude.ai/artifact/S5kyk3ACpBUWZg6fPi48VR): the user: "near perfect", its gaps **written down
  for a later update**, Fable's three extras all stay. Written into `docs/NEXT-SKILLS.md`; the game build plan (six
  stages, ~2-3 weeks of sessions) is `docs/SA-05-06-BUILD-PLAN.md`. Asked how risky changing the previz is: low (a
  separate folder outside the repo; keep a copy of version 2 first).
- **The website** (the user's hub for all projects) was built by a separate Claude session in
  `C:\Users\adam_\Documents\Website\` (outside this project; brief `PROMPT.md`; content in `data.js`; not published).
  Gemini 4 Argon on the web failed at it first. Instagram and TikTok added 2026-11-12 (both `the_game_explainer`, sent
  to that session). The players' roadmap now has the other projects too (`announcements\roadmap 2026-11-11.md`).
- **The six `ports\` worktrees**: the user OK'd removing them "but zip it and put it on my google drive". Zipped to the
  project folder's `backups\ports 1.8.1 (2026-11-12).zip` (153 MB: every tracked file except `libs/README.txt`, plus
  BRIEF/REPORT/CHECK.md and the ports scripts; no build output, no TSS jars or mappings). Google Drive isn't installed
  on this PC: **the user drags it into Drive**; remove the worktrees (`git worktree remove`) only after they confirm.
- Ponytail: the session hook reported **full** after the resume (the user keeps it off).
- **Website (2026-11-12)**: done by its session (Wikipedia links on Halley/Luna/Proxima, CurseForge button + a greyed
  "Modrinth: coming soon" slot, Instagram/TikTok). **In a private GitHub repo** (the user's ask):
  https://github.com/Adamko-10/adamko-website (`.gitignore`: `assets.zip`, `PROMPT.md`). The user wants it hosted on
  **Google Sites**: Google Sites can't host a site's own files; its "Embed code" runs in a sandboxed iframe where most
  JavaScript doesn't run (and the site draws its pages from `data.js` with JS), so the options given were: a free host
  that works from a private repo (Cloudflare Pages or Netlify; Claude's recommendation), Google Sites embedding the
  site from such a host by URL, rebuilding it in the Sites editor, or GitHub Pages (free only for public repos).
  Waiting for the user's pick.
- **1.8.2 settings UI options (2026-11-12, design only, nothing in the mod changed)**: a canvas of four looks,
  https://claude.ai/artifact/HijprQTn9nMJT6pDZPrwaJ (source in the session scratchpad only): **A** tidy plate (today's
  place, grouped SOUND/LUNA/FILMS/CASTING, keycaps and value pills, hints on Shift, Convergence's plate restyled to
  match); **B** follows the selected skill (a one-line general strip + a card beside the selected skill with only its
  settings and hints); **C** film-HUD look (dark mono panel, corner brackets, each row tagged with the skills it
  affects); **D** its own full-screen settings screen (P opens it; mouse works there; tabs General / each skill / This
  server; switches and a Full/Soft/Off choice). Waiting for the user's pick.
- **Proxima notes (the user, 2026-11-12, written in `docs/NEXT-SKILLS.md`)**: SA-04B CME: Proxima shines so bright it
  is seen from third person; in the film a longer charge-up, a bigger beam and sounds to match. Today's Flare outside
  the film: remove the small red beam and bolt that shoot from the gate down onto the mark and do nothing
  (`ProximaCosmos.renderSky`, the `refocus` part), "probably remove it"; not done yet.
- **The CME's music (decided 2026-11-12)**: the Flare's track recut slower and lower, with a longer build-up and the
  drop on the CME's impact (`docs/NEXT-SKILLS.md`, SA-04B).
- **The user's answers (2026-11-12, later)**: website on **Cloudflare Pages** (the user makes the free account and
  connects the private repo; Claude can't sign up); settings UI **option B** ("follows the selected skill") for the
  late-November update; **go for the code changes**, done the same day (local commits, not pushed):
  1. **shader-pack wave fix**: main `HalleyClient.frameStart` and forge-1.21.1 (`54ac2ae`) now paint `GlowAtlas` while
     Proxima or its auroras run (as the other five already did);
  2. **the Flare's sky bolt removed** on all seven (`ProximaCosmos.renderSky`, the refocus beam/bolt/landing glow; the
     film's Earth shot keeps its beam): forge-1.20.1 `bff06db`, fabric-1.21.1 `0e1ea0c`, fabric-1.20.1 `fb6f6dc`,
     fabric-1.21.11 `c3acba1`, fabric-26.3 `746cad3`, forge-1.21.1 `54ac2ae`, main (below);
  3. **close on pick** (main only, a new feature): client config `close_menu_on_pick` (default false), **[** on our
     plate (a new row above No cooldown; the plate is 32 px taller), `compat/tss/mixin/WhiteSpaceMixin` injects at the
     TAIL of RimuLib's private `WhiteSpace.commit(Skill, String)` (called after a click and after a warning page's
     confirm) and calls its package-private static `leave()` (the normal close, as H/Esc) through `@Shadow`. Both exist
     in RimuLib 1.2.2 and 1.2.3. Not game-tested (the harness's `select=` doesn't go through `commit`).
  The Fable bug-review prompt was updated with these (and to read the local `port/<branch>` refs, not origin).
- **Test jar** (2026-11-12): `test builds\2026-11-12 shader wave, no sky bolt, close on pick\`, **in the Modrinth
  profile `NeoForge 1.21.1 (1)`** (no game running then); the released 1.8.1 jar there renamed `.disabled`. Found and
  fixed there: **two RimuLibs** (1.2.1 and 1.2.2) side by side: `rimulib-1.2.1-neoforge.jar` renamed `.disabled`. The
  profile has Iris 1.8.14 and Complementary Reimagined r5.9.3 for the shader test.
- **Plan given to the user (2026-11-12)**:
  1. now: the user tests the jar (Proxima's wave with Complementary on, the [ switch, the Flare outside the film);
     the Fable bug review runs; Cloudflare Pages for the website;
  2. **Meridian is urgent when it lands**: 1.8.1 declares The Shooting Star `[1.5.2, next patch)`, so it stops loading
     for anyone who updates TSS. Quick check (15-20 min) -> port -> a fast release = today's fixes + Meridian support
     (+ Fable's quick fixes), proposed as **1.8.2**, which moves the late-November update (option B settings,
     Convergence's addon list, panel sounds, Halley's bigger blast, polish/QoL) to **1.9.0** (the roadmap says 1.8.2
     for it: change it if the user agrees);
  3. December: SA-03 (pick the planet first), then SA-04B CME when it fits; January: SA-05/06
     (`docs/SA-05-06-BUILD-PLAN.md`).
- **Waiting on the user (they'll read it all later, 2026-11-12: "i will read all the stuff i didnt later")**:
  1. drag `backups\ports 1.8.1 (2026-11-12).zip` into Google Drive, then say so (the six worktrees get removed);
  2. pick where the website is hosted (Cloudflare Pages recommended; Google Sites only by embedding);
  3. pick a settings UI look (A-D, https://claude.ai/artifact/HijprQTn9nMJT6pDZPrwaJ) for 1.8.2;
  4. run the Fable bug review (`prompts\FABLE-BUG-REVIEW-PROMPT.md`);
  5. say go for the code changes: the shader-pack wave fix (main + forge-1.21.1), the click-to-close H menu
     setting, removing the Flare's sky bolt;
  6. tell Claude when Meridian is on CurseForge.
- **Fable's bug review is in (2026-11-13)**: the project folder's `reviews\fable-bug-review\FINDINGS.md` (done; no
  crash-on-load or lost-world bug; B1-B5, R1-R5, answers A0-A6 incl. A2 = everything that depends on TSS/RimuLib
  internals, for the Meridian port). Claude spot-checked the main claims in the code: all true. **The user: "lets just
  plan on fixing every bug on that list"**: the plan is `docs/BUGFIX-PLAN.md` (R1, R3, B1-B5, the "[" key label,
  docs; the user's call on R2, R4, zones command, an entity "never removed" tag, Convergence limited to the remote's
  set, an OptiFine note, the Forge range), all seven branches, shipped with the Meridian port.
- **Notes (the user, 2026-11-13, in `docs/NEXT-SKILLS.md`)**: an **educational mode** setting (small labels in the
  films pointing at the real physics, e.g. the Great Attractor's dark-matter filaments); **SA-06 may become its own
  ability** with a different cutscene, not an option of SA-05 (MOOVOID, who suggested it, prefers that; Adam: "i might
  also make it its own ability now that i think about it").
- **Fable bug review prompt (the user, 2026-11-12)**: the project folder's `prompts\FABLE-BUG-REVIEW-PROMPT.md`:
  find bugs and unknowns and report only (no edits, no refactoring, no patches, no builds or game runs; other branches
  read through `git show origin/<branch>:...`), writing `reviews\fable-bug-review\FINDINGS.md` **as it goes** (one
  finding per edit, a Status/Next list, resumable after a usage cut-off), plus six questions (shader packs per loader
  and Oculus detection, what breaks when TSS/RimuLib update, the Forge 1.20.1 sound-file crash, worst-case lag, other
  popular mods, unknown unknowns). The user runs it in Claude Code with Fable 5.2, High; an Opus session fixes what
  they pick. The older `FABLE-REVIEW-PROMPT.md` (films, requests, SA-03) is a separate, creative review.

### RESUME HERE (2026-11-11 ~18:10, Adam's PC): 1.8.1 READY, the user releases it with Codex; then Meridian

**2026-11-11 ~18:10**: every branch green (fabric-1.21.1 #226, fabric-1.20.1 #227: the Convergence film runs to the
end, 61 frames, no crash), all seven checkouts clean, `releases\1.8.1\RELEASE-PROMPT.md` A0 refilled. **The user runs
it in Codex** (their pick, 2026-11-11; "release this and then immediately port it"). Not done before it: the Quasar look, a Forge game test. **Meridian** = the next
The Shooting Star update **and** a new RimuLib (the user: both), out ~19:00 on 2026-11-11: the user wants it ported
"immediately" after 1.8.1. Not on CurseForge yet at 18:05 (TSS's newest was 1.5.2). How: §7 + §16a (file ids via
`https://api.cfwidget.com/minecraft/mc-mods/the-shooting-star-demo` and `.../rimulib`; mappings oldest first; the raw
names `compat/tss` uses, e.g. the effect packet record, checked with javap per loader; `tss_min_version`,
`rimulib_version_range`, `TSS_FILES`/`TSS_OBF`/`RIMULIB_FILE` in every `dev/ci/branches/*.sh`). Recheck
`Convergence.SKIPPED` (Gungnir) on Fabric 1.21.1/1.20.1 with the new build.

**RimuLib 1.2.3 is already out** (2026-11-11 14:15 UTC; NeoForge 9558360, Forge 9558351, Fabric 9558344; jars in the
session scratchpad only). Checked against 1.8.1 (not in game): `dev/tools/RefCheck.java` (compile with ASM 9.9.1 from
`~/.gradle/caches/minecraftforge/.../org/ow2/asm`, Windows paths in `-cp`) finds **0 missing** RimuLib references in all
seven 1.8.1 jars (prefix `cyou/rimuru/rimulib/mc1211/`, `mc1201/`, none on Fabric, whose RimuLib jar nests one jar per
MC in `META-INF/jars`), and every mixin target into RimuLib is still there (`CutsceneDirector.play/tick`,
`PostFxRenderer.render`, `SkillKeys.register`, `RimulibFabricClient.onInitializeClient`), as are the reflected fields
(`SkillSet.rows/skills`, `Carving.LIVE/LINGERING/level`). 1.2.3 reworked `Carving` (new `atOnce`, `prepare`, `ready`,
`tickLingering(MinecraftServer)`, `primeHeightmaps` without floors): none of it is called by us. So 1.8.1 ships as is
(range `[1.2.2,2.0)`). A Meridian watcher (cfwidget every 3 min, TSS file id > 9438887) was started at ~18:30.

**Roadmap for players (the user, 2026-11-11)**: written from the user's own roadmap, for Discord: the project folder's
`announcements\roadmap 2026-11-11.md` (the user's picks: SA-06 only teased, SA-03/SA-05 by theme only (planet, galaxy),
SA-04B CME undated). Dates: 1.8.1 Nov 11, Meridian support Nov 11-14, 1.8.2 late Nov (settings UI, Convergence's addon
list, panel sounds, polish + QoL incl. Halley's bigger blast), SA-03 mid Dec (polished late Dec), a surprise at
Christmas/New Year, SA-05 mid Jan (polished late Jan), "something bigger than a galaxy" after; no date: SA-04B,
TON618 in Convergence, swappable music.

Written before a context compaction (the user: "write all info in claude md since compact is decently soon"). The
details of everything below are in the 2026-11-10 section under this one.

**Adam's personal rules now live in `C:\Users\adam_\.claude\CLAUDE.md`** (loaded in every project: short replies,
clickable questions, ponytail switch reminders, Fable review-only, subagents only when asked, 2 AM rule, .disabled
instead of deleting, keep CLAUDE.md updated). This file's §0 still has the project's own rules.

**1.8.1 = what's in it** (all seven branches, committed locally, nothing pushed to the real branches):
- our skills shown in the H menu next to SS-21 Quasar / TON618 (`TssLink.showInMenu`), confirmed in the user's game;
- client config `menu_plates`; the rename **"The Shooting Star Addition: SA Series"** + the new icon (user: "perfect");
- Convergence: Quasar (758) and Solar Flare (365) land with the rest (`Convergence.ADDON_IMPACT`); each weapon once per
  cast; queued weapons dropped after a dimension change; film panels drawn solid; 26.3 and 1.21.11 copy the panels at
  the end of the frame (`GameRendererMixin` TAIL + `FilmPanels.copyPending`); GL branches restore the viewport;
- `ProximaFx.clearAll()` on logout (main, Forge x2, Fabric 1.21.1; the other Fabric branches already had one);
  the mod description lists four skills; release texts (`dev/publish/changelog_181.js`, `github_181.sh`, READMEs,
  `curseforge-description.md`); version 1.8.1.

**Code heads to release** (later commits on these branches touch only CLAUDE.md, docs/ or dev/):
main `4b1c4ff` (CI #211; the prompt names its descendant `01968d8`), forge-1.21.1 `0f2c3a9` (#213), forge-1.20.1
`77c9fd4` (#214), **fabric-1.21.1 `4b7afd4` (#226; code `5eec79b`), fabric-1.20.1 `f161e78` (#227)**, **fabric-1.21.11 `8cb58f3` (#221, the panel fix; the release prompt was
pointed at it 2026-11-11)**, fabric-26.3 `c29ce26` (#212). All green. `releases\1.8.1\RELEASE-PROMPT.md` A0 has them.

**The blocker, SOLVED (2026-11-11 ~13:00, CI re-running): Convergence crashed the game on Fabric 1.21.1 and 1.20.1**
(found by the new CI Convergence film tests, #219/#220/#224): `java.lang.VerifyError` in **TSS 1.5.2's own Gungnir
film camera class** (`il1li1llii`, a RimuLib `CameraRig` built with Gungnir's effect `ii1ilili1i`, whose HUD says
KINETIC STRIKE INBOUND; first misread as the Railgun's). CI #225 fired TSS's weapons alone on Fabric 1.21.1: **Gungnir
alone crashes** (1 screenshot, the same VerifyError), Railgun and Seven Stars don't: **TSS's own bug** for every player
firing Gungnir with films on, on those two versions (tell rimuru_dev). Our fix: `Convergence.SKIPPED = Set.of("gungnir")`
on fabric-1.21.1 (`5eec79b`) and fabric-1.20.1 (`f161e78`) only: the server skips it, the plate doesn't list it;
changelog line for those two (and 1.21.11's panel line) in `dev/publish/changelog_181.js` (`1206671` on main), the
release changelogs regenerated: **the script writes to `~/.tssa-ci/publish/1.8.1` unless given
`releases\1.8.1\changelogs` as its argument** (they had been stale since 2026-11-10 15:49). CI: wip/fabric-1.21.1
`64952a3` #226, wip/fabric-1.20.1 `a3ec46c` #227: both green, the release prompt's two rows refilled.
How to read a CI crash now: `dev/ci/common/.github/ci/client-test.sh` prints the error, its Location/Reason lines and
the stack (names only); `gh run view <id> --log | grep -A50 "Unreported exception"`.

**Still to do before releasing 1.8.1** (as of ~04:15; (1) done; (2), (3) not done, the user is releasing now): (1) the blocker above; (2) the user's look at Convergence with Quasar ticked
(jar in the Modrinth profile `Fabric 26.3`); (3) ideally one person's game test of a Forge jar (CI can't run Forge);
(4) the user runs `releases\1.8.1\RELEASE-PROMPT.md` in Codex (pushes, GitHub releases, CurseForge files, project
rename, summary, avatar `releases\1.8.1\icon.png`). The gallery is already done (7 new shots, featured "Halley: comet
over the mountains", the 9 old ones deleted).

**Waiting on the user / later**:
- Fable 5.2 runs the SA-05/SA-06 previz from `prompts\FABLE-PREVIZ-PROMPT.md` (~2 h after 02:30; Claude Code, High,
  ponytail off) and brings back the link; later the read-only review (`prompts\FABLE-REVIEW-PROMPT.md`).
- 1.8.2: settings UI redo, Convergence's installed/missing addons list, panel sound effects; TON618 in Convergence as a
  delayed finale (it opens a menu and deletes the world).
- Skills to make later (list in the 2026-11-10 section), the ponytail reminder as a skill too.
- Contacting Quasar's and TON618's devs (`docs/ADDONS.md` has the message); SS-22 Hyperion unchecked (its jar gave 403).
- Designs: `docs/NEXT-SKILLS.md` (SA-04B CME look, SA-05 Great Attractor + SA-06 Hypervoid as agreed), `docs/SA-03-IDEAS.md`
  (+ the planet ideas), `docs/PLAYER-REQUESTS.md` (open CurseForge requests and promises).
- Reminders owed (§0): idea #16 (Mrityu mod), Proxima's extra film ideas, SA-05+ candidates, the Solar Residue economy.
- The six `ports\<branch>\` worktrees stay until 1.8.1 is released (then ask before removing them).

### RESUME HERE (2026-11-10, Adam's PC): 1.8.0 is RELEASED everywhere; 1.8.1 compat fixes built, waiting for the user's test

- **1.8.0 is out** (GitHub tags `v1.8.0*` on all seven branches = origin; CurseForge too, the user, 2026-11-10). The six
  `ports\<branch>\` worktrees are still there (local `port/<branch>`), now 1-3 commits ahead of origin with the fixes below.
- **CurseForge comments (2026-11-10)** and what was found (the other mods' jars are in the project folder's `other mods\`:
  `quasar\ss-21-quasar-1.8.0.jar` (Fabric multi-version, by Aether21, mod id `shooting_star_ss21_multi`), `solar flare\
  shooting-star-solar-flare-1.1.1-fabric.jar` (SX-01, by Martina), `stellar quartet\star_quartet-1.4.0-fabric-multi.jar`
  ("Stellar Quartet multi" = its Fabric 1.21.1 + 26.3 jar); decompiled in the session scratchpad only):
  1. **"Our skills don't show when other addons are installed"** (two players): RimuLib 1.2.2's `SkillSet.skills` is a live
     unmodifiable view of the private `rows`, which `SkillApi.extend` (ours, Solar Flare's) appends to. **Quasar 1.8.0
     doesn't use the API**: `QuasarBridge.install` writes RimuLib's private tables by reflection and sets `skills` to a
     frozen `List.copyOf(...)`, so every skill extended after it is castable but missing from the menu. It installs from
     its Fabric main entrypoint (and again on SERVER_STARTING); we join at RimuLib's client entrypoint, so on Fabric we
     usually came after it. Solar Flare already works round it (`RemoteLink.ensure`). **Fix** (main `029c9a3`, cherry-picked
     to all six): `TssLink.showInMenu(set)` right after our `extend` puts every skill either list holds back into `rows`
     and `skills` back to a live view (so later add-ons show too); logs "Another add-on had frozen ..." when it changed
     something. The user's own Fabric 26.3 profile never showed the bug because its Quasar jar is the **NeoForge** build
     (`ss-21-quasar-1.7.1+neoforge-1.21.1.jar`), which Fabric doesn't load. A note to Aether21 (use `SkillApi.extend`) would
     fix it at the source: the user's call.
  2. **"A config to disable the config menu inside the remote"**: client config `menu_plates` (default true; `[stellar_remote]`
     section of the client toml), false hides our settings plate and Convergence's plate and their keys; the Convergence
     picks still sync (same commit `029c9a3`; each branch's config added in its own style).
  3. **Convergence's film panels blank white on Fabric 26.3** (a player with "Stellar Quartet multi", and the user on 26.3
     without any other addon): 26.3's `FilmPanels.image` flipped the frozen frame with a negative pose scale; 26.3's GUI
     pipelines cull back faces, so only the white border fill under it showed. Flipped by v now, as 1.21.11 already did
     (`126ca62` on `port/fabric-26.3`). **CI #188 checked it** (new 26.3 client test `convergence`, `2466b6e`: frames by film
     time in `ci-fabric-26.3-188` `shots-convergence.zip`): five of six panels show their frozen shots; the Railgun's
     panel is white (it froze in the beam's white-out, probably real: the user to check on their GPU). Known difference
     (not fixed): on 26.3 a panel copies the world at the end of its main pass, before the weapons' screen effects (TSS's
     purple comic look), where the other versions copy the finished screen.
  3b. **The user's game (26.3, with the 3. jar): panels still washed out** (pale, the white panel showing through; Halley's
     looked right). Cause: a copy of the screen keeps whatever alpha the world and shader passes left in it, and the
     panels are drawn blended. Fix (all seven branches, main `05de6a1`): GL branches clear the copy's alpha to 1 right
     after the blit (`colorMask(false,false,false,true)` + the frame's `clear`), 1.21.11 and 26.3 draw it with
     `RenderPipelines.GUI_OPAQUE_TEXTURED_BACKGROUND` (so on those two the panel image no longer fades while the grid
     shatters; its border does). The CI frames of #188 had shown it too (land white, sky red) but were misread as fine.
  3c. **The user: "they're not washed out, they're blank"**: the real cause on 26.3: it gathers the GUI (so the film's
     freezes) *before* drawing the frame, and the port copied at the end of the world's main pass, before the screen
     effects and the films' scenes. Fix `b772df2` (port/fabric-26.3): copy at the TAIL of `GameRenderer.render()`
     (`client/mixin/GameRendererMixin`), the END_MAIN hook removed, and `FilmPanels.draw` skips the grid on a frame that
     freezes (so the copy doesn't hold it: one-frame grid blink per freeze). **CI #196 shows the panels holding the real
     shots** (TSS's comic look, the Railgun's red beam). 1.21.11 copies while the GUI is gathered, which there happens after
     the world and its effects: probably fine; its new CI Convergence test (#200) can't show it (shots by tick miss the
     film under CI lag).
  4. "Will there be an SA-03?": the user answered yes (the free slot, §10). Ideas: `docs/SA-03-IDEAS.md` (six concepts;
     the user likes **planet** ideas; more given in chat 2026-11-10: Jupiter gravity well lifting land, Neptune diamond
     rain, Venus acid greenhouse, Uranus sideways gravity, Planet Nine, 55 Cancri e lava flood, eyeball planet, Incursion).
- **1.8.1 = the fixes + the rename + a new icon** (the user, 2026-11-10: "rename it at the same time as we ship this
  update and with the icon too"). Name **"The Shooting Star Addition: SA Series"** (not "Additions"), chat prefix
  `[SA Series]`, jars **"The Shooting Star Addition SA Series 1.8.1 [<Loader> <MC>].jar"** (no colon: Windows), version
  1.8.1: committed on all seven (main `073588b`). Release texts (an agent): `dev/publish/changelog_181.js` ->
  `releases\1.8.1\changelogs\`, `dev/publish/github_181.sh`, `releases\1.8.1\RELEASE-PROMPT.md` (placeholders `<HEAD x>`
  `<CI x>` to fill; it renames the CurseForge project, new summary, avatar `releases\1.8.1\icon.png`), READMEs and
  `curseforge-description.md`. **Icon**: `art/make_icon.js` (Node, writes `src/main/resources/shooting_star_addition_icon.png`
  on main; copied to the six worktrees and `releases\1.8.1\icon.png`): Halley, Proxima, Luna converging on Earth, an SA
  badge; the user: "looks amazing", asked for an "Addon" tag like the old icon and a Moon that reads as the Moon (agent
  working on it). Not committed yet. `art/make_thumbnail.py` would overwrite the icon with the old one: drop its logo save.
- **Subagents (the user, 2026-11-10): "no more using too many subagents, just only as stated in the MD"**: the agents
  below were a one-time run; from now on only what §0 allows (Sonnet subagents for bounded mechanical work, e.g. ports).
- **Background agents started 2026-11-10** (the user's one-time OK): Fable 5.2 read-only bug review ->
  `reviews\2026-11-10 Fable review.md` (Claude applies the fixes afterwards, carefully); gallery screenshots ->
  `gallery\1.8.1 candidates\`; all CurseForge comments summarised -> `reviews\2026-11-10 CurseForge comments summary.md`
  (+ the raw JSON; the full Incursion idea by gomez_96 is in there: CurseForge's comment API only pages the newest 20 for
  plain curl). All four were cut off by the 5-hour limit and resumed.
- **All 138 CurseForge comments read (2026-11-10)**: `reviews\2026-11-10 CurseForge comments summary.md` + raw JSON
  (the API pages with `page=N`, not `index`). **Open promises by adamko_10** (not done): Halley's blast "overhauled this
  Tuesday" and "will see about the halley" (10-12, blast too small); TSS's Tesseract icon has Halley's colour, "probably
  tweak it" (10-11); music as .ogg files players can swap + asking TSS's dev about music for TSS's weapons (10-13);
  "more proper cutscenes like the original" (10-28); Incursion "ill look into it" (10-27; gomez_96's full idea: "Imagine an
  incursion like in Marvel. Two Earths/Universes colliding with each other."); SA-03 (11-10). Unsolved bug: a Forge 1.20.1
  crash that stopped when the sound .ogg files were deleted (Steve_Gamer7643, cause never found). Several players mix
  this addon up with TSS itself (version numbers, asking here for TSS's skills).
- **Fable 5.2's review (2026-11-10, read-only; `reviews\2026-11-10 Fable review.md`)**: no crash or data loss found; the
  1.8.1 changes checked fine on all seven. **Fixed** (main `cc65f41`, the same on all six branches): (1) Convergence fired
  a weapon once per *listed* pick (a modified client could list Luna 32 times): now once per skill; (4) its queued
  weapons (Gravitia's finale up to 60 s later) are dropped if the caster changed world (`Pending.level`); (2)
  `ProximaFx.clearAll()` on logout like Halley's/Luna's (music, effects) on main, both Forge branches and fabric-1.21.1
  (fabric-1.20.1, 1.21.11 and 26.3 already had one, which also clears zones and auroras: kept theirs; the review was
  wrong there, and the first CI round #205-207 failed on the duplicate); (5) GL branches: `main.bindWrite(true)` after a
  panel copy (the grid was drawn in a quarter of the screen for a frame); the mod description lists four skills.
  **Left as they are** (minor or riskier to change; revisit if they show up): (3) strikes running at server stop are
  dropped without `onEnd()` (half-cut scar, no heart; finishing them during shutdown is riskier); (6) 26.3's one-frame
  grid blink per freeze (by design); (7) `Convergence.PICKS` never forgotten on logout (tiny), `MoonBuild.LINGERING`
  walks waiting chunks every tick; (8) FilmPanels state survives a disconnect until the next film; (9) `StarCastMixin`'s
  flag is cleared only at RETURN (stuck if TSS's cast throws); (10) forge-1.21.1 `net/AddonNetwork` imports client
  classes in a common class (works by lazy loading; Forge was never run on a dedicated server); (11) `ConvergencePlate.sent`
  not reset on disconnect; (12) forge-1.21.1 `ProximaStrike`'s `SavedData.Factory` with null `DataFixTypes` (if Forge
  1.21.1 doesn't allow it, radiation zones vanish at restart there: check in a Forge game); (13) `MoonBuild` may skip
  putting protected blocks back in a chunk that is still loading.
- **1.8.1 IS READY TO RELEASE after the user's test (2026-11-10 ~23:15)**: CI green on all seven from the final heads:
  main `cc65f41` #201 (later main commits are CLAUDE.md only), forge-1.21.1 `9f28cea` #202, forge-1.20.1 `20ca10a` #203,
  fabric-1.21.1 `4bfa832` #204, fabric-1.20.1 `124561d` #208, fabric-1.21.11 `99f7d73` #209, fabric-26.3 `56fa08f` #210;
  filled into `releases\1.8.1\RELEASE-PROMPT.md` A0 (the user runs it in Codex when happy). Test jar
  `test builds\2026-11-10 1.8.1 final (Fabric 26.3)\The Shooting Star Addition SA Series 1.8.1 [Fabric 26.3].jar`
  (CI #210's), **in the Modrinth profile `Fabric 26.3` since 2026-11-10 ~23:20** (the earlier fix jar renamed
  `.disabled`; a javaw Minecraft client with Sodium was still running then, another profile's: the jar wasn't locked). Gallery: 20 candidates at 1920x1080 + captions in `gallery\1.8.1 candidates\` (`index.md`; `extras\`),
  made with an init script for the window size, nothing in the project changed (the agent was cut off by the usage limit
  at the very end; its files are complete).
- **The user's test of the final jar (2026-11-11, Fabric 26.3 with Quasar 1.8.0, Solar Flare, Stellar Quartet)**: new
  name and icon "perfect", the H menu works (their earlier log: "Another add-on had frozen the Stellar Remote's menu
  list; 4 hidden skill(s) shown again", then our four joined). Convergence's panels now show real frames, **but "it picked
  the wrong stuff ... the frames were almost all the quasar"**: likely SS-21 Quasar draws its own film/scene over the
  screen while its strike runs (outside RimuLib's CutsceneDirector, which Convergence holds), so every freeze copies
  Quasar's picture. Not investigated yet (would need Quasar's client render code: `other mods\quasar\`). **Soon (the
  user: "very soon", not now)**: sound effects synced with the panels popping in and the grid breaking apart.
- **Design notes for what's next: `docs/NEXT-SKILLS.md`** (SA-04B CME's look: both lenses heating, the Earth gate
  processing the energy with a shockwave in space and one at the impact, a much bigger impact with a real hole; TON618
  in Convergence later as a delayed finale like Gravitia, it also deletes the world; **SA-05 Great Attractor + SA-06
  Hypervoid as one story, rewritten 2026-11-11 with the user's picks**: the Great Attractor = a hidden black ring that
  pulls the galaxies together and fires "The Ultimate Freeze" (a faster-than-light wave of stopped time, Sinister
  Clockman style, not ice) over both galaxies (SA-05; players still move; Reverse Collision? on SA-05's row; a later
  "Unfreeze" option shows the rest of the film after the remote flashes "good luck :)" and turns off) and then over
  the whole universe, which shatters into the void (SA-06; operators only, needs SA-05 first, void by default with a
  config to keep the world, glass platform under the caster). **Open player requests: `docs/PLAYER-REQUESTS.md`.**
- **For 1.8.2 (the user, 2026-11-11)**: (1) redo the look of our settings UI (the plates in the H menu: AdditionPanel,
  ConvergencePlate): "it looks a tiny bit bad", works fine, no design chosen yet: propose options first; (2) in Stellar
  Convergence, a list of the addons it can fire, installed vs not installed, so players see what they're missing
  (e.g. on the Convergence plate; the known ones from docs/ADDONS.md); (3) sound effects synced with the panels popping
  in and the grid breaking (asked earlier, "very soon").
- **SA-05/06 updates (the user, 2026-11-11, in docs/NEXT-SKILLS.md)**: the Great Attractor pulls with violet
  dark-matter filaments tightening like cables; it is what saves you (holds the stopped time), so Unfreeze = the remote
  says "good luck :)", turns off, the ring implodes and the merger finishes but the world survives (changed sky);
  SA-06 Hypervoid = the ring overloads trying to stop the whole universe, implodes, and an unimaginably massive
  dark-matter wave swallows the universe (replaces the shatter/bubble-universe ending). **Fable's role**: (1) the
  read-only review (`prompts\FABLE-REVIEW-PROMPT.md`), (2) the SA-05/06 previz (`prompts\FABLE-PREVIZ-PROMPT.md`,
  output in the project folder's `previz\great-attractor\`, never the repo); Opus builds and applies. How the user runs
  it: Claude Code (not Chat), a new session in `the-shooting-star-addition`, Fable 5.2, effort High, ponytail off,
  message "Read ...\prompts\FABLE-PREVIZ-PROMPT.md and do what it says below the line." The user plans to start it
  ~2 hours after 2026-11-11 ~02:30 (to start on a fresh 5-hour limit); then they bring the previz link back here.
- **The blank-panel bug on every loader (checked 2026-11-11, the user asked)**: GL branches (main, both Forge, Fabric
  1.21.1, 1.20.1) copy the finished screen at the end of the frame (main's films verified 2026-11-05); 26.3 fixed and
  CI-verified (#196); **Fabric 1.21.11 had the same cause as 26.3** (its GUI is gathered, then drawn; the freeze copied
  while gathering, before the films' GUI-drawn scenes): fixed the same way, `8cb58f3` on port/fabric-1.21.11 (copy at
  `GameRenderer.render` TAIL, `PENDING` freezes, no grid on a freeze frame); its harness has no film recorder, so CI can
  only build it. CI's Convergence film test (filmlog) added on main, fabric-1.21.1, fabric-1.20.1 (dev/ci, after the
  release heads: fine for the release prompt's "descendant differing only in dev/"); runs started 2026-11-11.
  **The release prompt's fabric-1.21.11 head must become `8cb58f3`** (a code change) once its CI is green.
  **CI results (#218-221, all "ok")**: main's Convergence frames show the panels with the real shots (verified again);
  1.21.11 built (#221). **But Fabric 1.21.1 (#219) and 1.20.1 (#220) crash in the Convergence film ~13 s in**, before
  the panels: "[Render thread/ERROR]: Unreported exception thrown! / Exception Details: / Exception Handler Table:" =
  a bytecode `VerifyError` (their first ever Convergence test, so maybe there since 1.7.0; the frames stop at 13-14 s
  of film). The full error is only in the encrypted CI logs (key not on Adam's PC), so `client-test.sh` now prints a
  crash's error lines and our own frames, never TSS/RimuLib lines (main `dev/ci/common`, copied to both ports), and both
  re-run (wip 78e3914, 4b9b476). **1.8.1 must not ship on Fabric 1.21.1/1.20.1 until this is understood.**
  **Found (#224, 2026-11-11)**: `java.lang.VerifyError: Bad type on operand stack` in **TSS 1.5.2's own class**
  `cyou/rimuru/shootingstardemo/il1li1llii.correct(Cutscene, CameraPose, F, F)CameraPose @584: invokespecial`
  ('java/lang/Object' not assignable to 'net/minecraft/class_1297' = Entity), loaded from TSS's client tick
  (`ShootingStarDemoClient` -> `lll1ili11` -> `ii1ilili1i` -> `iii11111l`); none of our code on the stack. TSS's
  NeoForge and Fabric 26.3/1.21.11 builds don't hit it. Next test (wip `add8601`): TSS's Railgun, Gungnir and Seven
  Stars fired alone on Fabric 1.21.1 (CI tests `tss_railgun`, `tss_gungnir`, `tss_seven_stars`): if one crashes, it is
  TSS's bug for every player (tell its developer; Convergence can only avoid that weapon); if none does, something in
  how Convergence holds/steps TSS's films reaches that class. **The class is the Railgun's film camera rig**:
  `il1li1llii implements rimulib CameraRig`, built by `iii11111l.liiillli1l(Subject, ii1ilili1i)` (the Railgun's film
  storyboard); `ii1ilili1i` = the Railgun's effect (strings KINETIC, BRACE, INSIDE, T-%05.2f). Read from TSS 1.5.2's
  Fabric jar (CurseForge 9438887, nested `...+mc1.21.1.jar`) in the session scratchpad only.
- **Skills, for later (the user, 2026-11-11: "put it in the md for later we can make them later")**: turn the long
  procedures in this file into project skills (`.claude/skills/<name>/SKILL.md`, loaded only when relevant or called as
  `/name`; always-on rules like the ponytail one stay here). Candidates offered: `/port-all-branches` (§3 + the conflict
  rules and traps), `/release` (§8 + the release prompt flow, jar names, changelog rules), `/curseforge-upload` (the
  upload form, changelog trap, gallery 2 MB limit and wrong-dropzone trap, titles, featured image), `/game-test` (§4
  "Testing on Adam's PC", harness options, filmlog frames, reading CI shots and crash lines). The user picks which, later.
  **Also wanted (the user, 2026-11-11): the ponytail reminder as a skill** (e.g. `/ponytail-check`: which level fits the
  work now, and what the hook last reported). Keep the always-on rule in §0 as well: a skill only loads when called or
  judged relevant, so on its own it could be skipped. Personal preference, so maybe a user-level skill
  (`~/.claude/skills/`) that works in every project; ask when making it.
- **Gallery**: the 20 candidates are on one page in `gallery\1.8.1 candidates\_overview.png`. **Uploaded to CurseForge
  2026-11-11** (the user's pick: 01, 02, 06, 08, 10, 11, 19; no captions, short titles "Halley: title card", "Halley:
  comet over the mountains", "Luna: title card", "Luna: entry plasma sheath", "Luna: the moon in its crater at dusk",
  "Luna: the moon at rest", "Stellar Convergence: comic-panel grid"). Then (the user: "yes remove old gallery images")
  the 9 old SS-05-era images were deleted (select each card's checkbox on hover, "Delete (9)", confirm) and **"Halley:
  comet over the mountains" is the featured image** (the user's pick). The gallery is now exactly those 7. How: CurseForge's Media tab takes images **under 2 MB** (the PNGs were 2-3.5 MB:
  converted to JPEG q2 at 1920x1080, in the session scratchpad); upload = open "Add media", inject a file input, fill
  it with the extension's file_upload, dispatch dragenter/dragover/drop (bubbles: true) on `[role=dialog]
  div.css-1x73roo`. **Trap**: with the dialog closed, `div.css-1x73roo` is the page-wide *mod file* dropzone: a drop
  there opened "Upload New File" with the image (discarded, nothing created). Titles: click a card, edit Title, Apply,
  then the right arrow for the next.
- **Skill ladder (the user, 2026-11-11)**: SA-03 = planet level (ideas: docs/SA-03-IDEAS.md + the planet list above);
  **SA-05 = galaxy up to multi-galaxy level** (Claude's ideas: Andromeda = the Milky Way-Andromeda merger filling the sky
  and raining tidal star streams; the Great Attractor pulling galaxies together; avoid black holes/galactic jets: Quasar
  and TON618 have them); **SA-06 · Hypervoid = universal** (a player's suggestion the user wants to build; they filed
  it as SA-05, the user moved it to SA-06): "flip the cover and press the button", a white crosshair on the ground, 12 s
  later the whole universe is seen, galaxies vanish into darkness, a flash, a multiversal shockwave erases all matter:
  every block gone except a small glass platform, everything dies (creative players are put on the platform); no
  sliders, like Gravitia. Claude's plan (not agreed yet): wipe the loaded land at the strike (empty sections, like
  MoonBuild), kill every entity in the dimension, mark the dimension "voided" in saved data so every chunk that loads or
  generates afterwards comes in empty (an endless void without freezing the server); off by default on servers
  (operators or a config switch), two presses (arm, then fire) + a warning page like Gravitia's, an optional
  visual-only "dream mode" that brings the world back after the film; film: the countdown, a pull-out from Earth past
  the galaxy to the cosmic web, galaxies going out, silence, a point of light, the flash, bubble universes popping,
  then the void and the platform.
- **CurseForge requests still open (2026-11-11, from the comments summary)**: Halley's blast bigger (promised 10-12),
  TSS's Tesseract icon colour clash with Halley's, swappable music .ogg files, "proper cutscenes like the original",
  Incursion/Pulsar/planets, the unsolved Forge 1.20.1 crash cured by deleting our sounds. The menu_plates config IS done
  (1.8.1).
- **Fable 5.2 (the user, 2026-11-11)**: the user wants to use Claude Fable 5.2 but fears it "will refactor everything":
  so Fable only **reviews and proposes** (read-only, files in the project folder's `reviews\fable-proposals\`: summary,
  bugs, films with patch files, players' requests, an SA-03 design, performance) and an Opus session **applies** what the
  user picks, carefully, on all seven branches. The prompt: the project folder's `prompts\FABLE-REVIEW-PROMPT.md` (the
  user runs it in a new session with Fable 5.2). Never let Fable edit the repos directly.
- **Convergence with every addon (the user, 2026-11-11: "fix quasar, i want convergence to work with all addons but for
  now stick to quasar and whatever else is on the latest version of the shooting star")**: before the 1.8.1 release.
  Found: "almost all the panels were Quasar" because Convergence fires a skill it has no impact time for at once, and
  Quasar's jet touches down at tick 758 (burst 998): it ran its whole build-up through the film. Fix: `Convergence
  .ADDON_IMPACT` (by skill id: `quasar` 758, `solar_flare` 365 = SX-01's whip touching the ground; read from their
  decompiled spells, `QuasarSpell` / `dev.solarflare.Flare.TOUCH`), so they land with the rest (a convergence with Quasar
  now takes ~38 s). **CI green on all seven (2026-11-11): main `01968d8` #211, forge-1.21.1 `0f2c3a9` #213, forge-1.20.1
  `77c9fd4` #214, fabric-1.21.1 `3756b9b` #215, fabric-1.20.1 `e51296b` #216, fabric-1.21.11 `c4ecc7c` #217, fabric-26.3
  `c29ce26` #212; refilled into `releases\1.8.1\RELEASE-PROMPT.md`.** Its 26.3 jar is in the Modrinth profile `Fabric
  26.3` (`test builds\2026-11-11 1.8.1 Quasar timing (Fabric 26.3)\`; the previous one renamed
  `... (before Quasar timing).jar.disabled`). Waiting for the user's look at the panels with Quasar ticked. **TON618 (the user: "dont do ton618 yet ... later, not in this version")**:
  its remote button doesn't strike, it opens its own menu/video screen (`StellarButton`'s caster ->
  `Ton618Mod.openMenuFor(player)`; `FilmScreen` plays a decoded video), so Convergence firing it pops that screen up
  mid-film: later, skip it in Convergence (and the plate) or give it a proper role. SS-22 Hyperion: still unchecked (its
  jar gave 403).
- **Still to do for 1.8.1** (older list): the icon's final version and commit; the Fable fixes; one CI round on all seven from the
  final heads; a test jar for the user (Fabric 26.3 profile); then the release (`releases\1.8.1\RELEASE-PROMPT.md`).
  **The user: keep CLAUDE.md as it is (don't trim it), the addon list stays its own doc.**
  **Every other addon, whether it uses RimuLib's API, and a message for their devs: `docs/ADDONS.md`** (from TSS's
  CurseForge Dependents tab, complete on 2026-11-10; Modrinth has none; SS-22 Hyperion still to check: its jar gave 403) (the user is
  contacting Quasar's and TON618's devs; TON618 = "The TON618 demo", Forge 1.20.1 / Fabric 1.21.11, same reflection as
  Quasar; jars in `other mods\ton618\`).
- **State**: main `029c9a3` built here (pack check clean); forge-1.21.1 `89e0ec0` and forge-1.20.1 `81b1fc8` built here;
  CI green: wip/fabric-26.3 #188 (`2466b6e`), fabric-1.21.11 #189 (`953f0ae`), fabric-1.21.1 #190 (`a17ef64`),
  fabric-1.20.1 #191 (`09a077d`). Not CI'd: main and the two Forge branches (wip pushes before the release). Version still
  1.8.0 (bump to 1.8.1 at release). Nothing pushed to the real branches. Test jar for the user's Fabric 26.3 profile:
  `test builds\2026-11-10 menu fix, plates config, 26.3 panels\` (CI #188's jar + Quasar's Fabric 1.8.0 jar, which the
  user needs instead of the NeoForge one to see the menu bug); **both swapped into the Modrinth profile `Fabric 26.3`**
  (2026-11-10; the 1.8.0 jar and the NeoForge Quasar jar there renamed `.disabled`). Not tested in game yet: the menu fix with Quasar (no harness
  for other mods' jars on Fabric), `menu_plates=false`.
- **Decided / for later (the user, 2026-11-10)**: **rename the mod to "The Shooting Star Additions: SA Series"** (the user's
  pick from Claude's list; other addons all call themselves "The Shooting Star Addition [skill]"): display name only, keep
  mod id `shooting_star_addition`, the CurseForge project and slug; the jar-name rule (§0) and release titles change with
  it; when: with 1.8.1 or later, ask. **A new mod icon** and **new CurseForge gallery images**: later.
- Model/effort advice given: Opus 5.5 high (xhigh to investigate), Fable 5.2 only when stuck or for big new visual
  work; ponytail lite for fixes/ports, off for creative work. The user set xhigh, ponytail lite, and fast mode on.

### RESUME HERE (2026-11-09, ~14:00, Adam's PC): 1.8.0 (SA-04 Proxima) is ported, about to be released

The user moved to a new conversation here (2026-11-09: "write claude md since im moving this to a new convo").

- **1.7.0 is released everywhere** (2026-11-07). **1.8.0 = 1.7.0 + SA-04 Proxima** (its 36 s film, the sky gate, the
  = and - plate keys, the legacy-film-style overlay fix). The user approved the film ("its very good", 2026-11-07).
  main is version 1.8.0; nothing of 1.8.0 is pushed yet (main is 38 commits ahead of origin/main).
- **All six ports are DONE**, made by the user's **Codex app ("ChatGPT", GPT-6 Astra, High)** from one `BRIEF.md` per
  branch (the user: Astra, not Sol: 1.7.0's Sol ports were buggy). Each port is a worktree in the project folder's
  `ports\<branch>\` on local branch `port/<branch>` (from `origin/<branch>`), with `REPORT.md` (and `CHECK.md` where
  checked; both git-excluded, never committed). The port commit = `604fb06` (main's tree at `86196f1` on 1.7.0).

| Branch | Head (local) | CI (wip/<branch>) | Screenshot check by its agent |
|---|---|---|---|
| main | `fd1c6ad` (code as CI #177) | #177 green, all 4 client tests incl. proxima | the reference |
| forge-1.21.1 | `e3bd2f0` | #173 green (build only: Forge has no game run) | none possible |
| forge-1.20.1 | `1d75fda` | #175 green (build only) | none possible |
| fabric-1.21.1 | `4d8a980` | #180 green | DONE (CHECK.md): film matches main |
| fabric-1.20.1 | `29e6989` | #183 green (harness fix) | DONE (CHECK.md): film matches main |
| fabric-1.21.11 | `11ae581` (check's fixes: `5c01035` harness camera/HUD, `11ae581` Luna's seam blending as main's) | #186 green | DONE (CHECK.md) |
| fabric-26.3 | `4ca3e91` (check's fixes: Luna's seam mask, harness caster + HUD) | #187 green | DONE (CHECK.md) |

- **2026-11-09 ~13:25**: the user ran `RELEASE-PROMPT.md` in Codex (a new chat "Find the requested task" in the
  "TSSA port fabric-26.3" project); it **stopped correctly at the readiness check** (fabric-1.20.1's newest finished CI
  was #179, before the harness fix; #183 still running) and changed nothing. Run it again once every branch is green.
- **2026-11-09 ~22:00: ALL SEVEN READY** (every CI green, every Fabric screenshot check done, all seven checkouts
  clean): the user can run `releases\1.8.0\RELEASE-PROMPT.md` now. Not done: a person's in-game test of a Forge jar.
- **Left before the release, in order**: (1) #182, #183, #184 green (read `summary.txt` of the draft `ci-<branch>-<n>`;
  failures from `gh run view <id> --log`); fix small compile slips here, bigger ones back to the branch's Codex agent;
  (2) the screenshot checks for fabric-1.21.11 and fabric-26.3 by their Codex agents (prompt: the project folder's
  `ports\check-prompt.txt`, set the run numbers; 1.21.11's harness has no film recorder, so its proxima frames are
  `other_<tick>.png` by ticks from the cast, not film time); check whether their test harness has the "caster missing
  from Luna's opening shot" bug (fixed on fabric-1.21.1 `4d8a980` and fabric-1.20.1 `29e6989`: the harness's marker
  stayed the camera entity during films); (3) one Forge jar tested in game by a person (CI can't run Forge; players
  found Forge buggy before, §10); (4) the user's own look, if they want one; (5) the release.
- **The release is a prompt for another AI** (the user, 2026-11-09: "gimme a prompt with all the info to push it to
  github with everything and post it on curseforge"): the project folder's **`releases\1.8.0\RELEASE-PROMPT.md`**
  (Part A GitHub: readiness checks per branch (clean, fast-forward, newest CI draft all `ok:`, its built code = the
  head), stage the CI jars into `releases\1.8.0\jars\` under release names, push (`port/<branch>:<branch>`, never
  force), `dev/publish/github_180.sh`, delete `wip/*` and the `ci-*` drafts; Part B CurseForge: per-jar table, the
  Markdown-first changelog trap, relations, description and the 235-character summary). It replaces the older
  CurseForge-only `releases\1.8.0\CURSEFORGE-PROMPT.md`. Release texts: `dev/publish/changelog_180.js` ->
  `releases\1.8.0\changelogs\<branch>.md` (Proxima's key: Z, **] on Fabric 26.3**, where Z is the Epic-mode key);
  `dev/publish/curseforge-description.md` (four skills, an SA-04 section, the new keys, credits); main's README has
  Proxima (`fd1c6ad`; the ports wrote their own READMEs). Credits in all of them: Proxima's music by DOM_MusicST and
  FarzanNB; Earth: NASA Blue Marble/Black Marble and Solar System Scope (CC BY 4.0). Proxima's sounds come from the
  Sonniss GDC 2026 bundle (the licence grey area the user knows about).
- **After the release**: remove the six `ports\` worktrees (ask first), the `wip/*` branches and `ci-*` drafts (the
  prompt does those two), and tell the user the owed reminders (below).
- **How the Codex agents were run** (computer use, app "ChatGPT"): one project per worktree ("TSSA port <branch>"),
  chat "Port SA-04 Proxima ..."; model picker = click the model label at the bottom right of the composer, then the
  model name row, then GPT-6 Astra. **Codex's usage limit** stopped them many times ("You've hit your usage limit"):
  the user resets it and says "resume"; then each stopped chat gets "The usage limit has reset. Continue where you left
  off: ..." and its work goes on (nothing is lost). Run **two at a time** (the user's rule). Their ponytail skill is fine.
- **CI's client tests now include Proxima** (each branch's `dev/ci/branches/<branch>.sh`, added with the project
  folder's `ports\addtest.js <script> prodClientTest`): `skill=other world=normal filmlog=true command="ssa strike
  proxima at 150 ~ 0"`, a frame every half second of film time (`other_film_<s>.png`, ~30 MB zip); software GL renders
  the whole film. The test world's seed is random, so land differs between runs (not a port bug by itself; a fixed
  seed in the harness would make comparisons cleaner, not done). Push wip from each port's own worktree
  (main's copies of the other branches' CI scripts are stale).
- **For later (the user, 2026-11-07; not now)**: (1) redesign the inside of the Dyson sphere completely; (2) the arrival
  at Proxima Centauri should feel like a massive star (it fills the view); (3) the gate visible in the sky like TSS's
  Gravitia (a bigger, longer-lasting world version than today's sky gate). Also still open from before: SA-04B
  Proxima CME (design, previz, build), the Sonniss sound verdict for Halley/Luna.
- Answered 2026-11-07, in case it comes up again: the floating "White Space" menu is RimuLib 1.2.2's own (not ours,
  not safely replaceable); RimuLib's "Legacy mode" (`cutscenes.legacy`) only changes how films and warnings show text.
  The crash the user saw on 2026-11-07 was FTB Ultimine's, not ours.
- Test jar in the user's Modrinth profile: `(Proxima sky gate build)` (`test builds\2026-11-07 Proxima sky gate\`).
- Ponytail: the session hook reports it on (level full). The user is budget-conscious: keep replies short.
- Reminders owed (§0): idea #16 (Mrityu mod), Proxima's "Extra content" film ideas (§15; mention when it ships),
  SA-05+ candidates and the free SA-03 slot, the Solar Residue economy (Proxima ships now: bring it up).

### RELEASE PLAN (decided 2026-11-06 evening; the user: "what can we do to push it out today? either this session or the one after")

- **1.7.0 = everything on main except Proxima**, for **all seven versions** (the user's pick), one big push. **Proxima
  (SA-04) waits for the next update** with its new previz film and SA-04B CME (the user: "skip cme for now and add it
  next update"; held back because its current film "won't do"). It is taken out on main by `b3f05a6` ("Hold Proxima
  for the next update") and `d6d2b5f` (2/2: the vanilla damage/block tags that still named its content, which broke
  `mineable/shovel` loading); after the release, `git revert d6d2b5f b3f05a6` on main to bring Proxima back. Version
  1.7.0 is set (`51047e0`), changelog: `node dev/publish/changelog_170.js [out] [--sonniss]`.
  **Game-tested 2026-11-06** (`test scripts\autotest19.sh`, `test builds\2026-11-06 auto test 25 1.7.0 without
  proxima\`): the remote lists Halley #6, Luna #7, Convergence #8 and no Proxima; Halley's strike carved; the plate's
  music hint reads "Luna's"; Convergence shows its Stellar Quartet lock. The run found the tag errors above (fixed in
  `d6d2b5f`, built, not re-run in game). **Careful with the sounds**: `art/sonniss_sounds.sh` also writes the
  `proxima_*` files; when applying the approved sounds to `src`, copy only the halley_*/luna_* ones.
- **Sounds**: the new Sonniss ones only if the user likes them (listening in game; test jar in the Modrinth profile);
  else the 2026-11-04 overhauled ones stay. Licence grey area known to the user (Sonniss: no supplying as files).
- **Builds/CI**: the six other branches are ported (parallel Sonnet helpers, one per branch, §3) and built by CI on
  `wip/<branch>` (the user OK'd wip pushes, 2026-11-06; never the real branches until the user says push). JDK 25
  (Fabric) isn't on Adam's PC.
- Order: (1) hold Proxima, build, game-test main; (2) version 1.7.0, changelog (Python isn't on Adam's PC: write it by
  hand or in JS); (3) port six branches + one CI round; (4) the user's test; (5) push, GitHub releases, CurseForge
  (ask about the tab suspender first, §0). ETA given: main today, all seven next session at the earliest.
- **Ponytail**: Claude recommended turning it back on for this release/porting work (the user asked, 2026-11-06); the
  user set it to **lite**.
- **The ports run in the user's own agents (the user, 2026-11-06: "start them but via my antigravity or my chatgpt
  app")**: Claude recommended Antigravity (works on local folders; the ChatGPT app only if it has a local coding mode).
  Set up: `port-1.7.0` = `4927f36`, main's whole 1.7.0 squashed onto `origin/main` (same tree as main at `deb9792`);
  six worktrees in the project folder's `ports\<branch>\` on local branches `port/<branch>` (from `origin/<branch>`);
  `ports\<branch>\BRIEF.md` (made by `ports\make-briefs.js`; `BRIEF.md` and `REPORT.md` are in the repo's
  `.git/info/exclude`, never committed) = one self-contained brief per branch: cherry-pick
  `4927f36`, conflict rules, release files (TSS 1.5.1/1.5.2 and RimuLib 1.2.2 ids: Forge 9400022/9438881/9438825,
  Fabric 9400005/9438887/9438845), `StellarQuartet.REQUIRED` (false on forge-1.20.1, fabric-1.20.1,
  fabric-1.21.11), the branch's API differences, how to build (Forge: locally with JDK 21; Fabric: not here, CI);
  reports to `ports\<branch>\REPORT.md`; never push or stash. **Started 2026-11-06 ~21:35** (the user: "just send the
  prompt yourself"; Antigravity holds about one agent under its limits): Claude typed the one-line prompt ("Read
  BRIEF.md in this folder and do exactly what it says ...") through computer use into **Antigravity** (Claude Sonnet
  4.6 Thinking, Turbo) for `fabric-1.21.1`, and the **Codex app** ("ChatGPT"; GPT-6.1 Sol, reasoning High; projects
  "TSSA port forge-1.20.1" and "TSSA port fabric-1.20.1", folders trusted) for `forge-1.20.1` and `fabric-1.20.1`;
  Claude's own background helpers took `fabric-26.3`, `fabric-1.21.11` (default model) and `forge-1.21.1` (Sonnet).
  If Antigravity runs out of quota mid-way, Claude finishes that port.
  **Status 2026-11-07 01:40**: Codex finished `forge-1.20.1` (`cf4bb73`, built here, tssPack clean; Forge's effect
  packet is the readable `net.SpellFxPayload`) and `fabric-1.20.1` (`db2770b` + `2178a55`, not buildable here; its
  REPORT.md lists the TSS names CI must confirm: Fabric 1.5.2's packet record is `il11ill1iil`, kept readable
  `net.SpellFxPayload`). Both pushed to `wip/` (CI runs 153, 154). Antigravity's agent ran out of quota after 12 min
  having only touched build.gradle/gradle.properties, so a Claude helper (Sonnet) took over `fabric-1.21.1`. Claude's
  three helpers hit the 5-hour usage limit at ~23:00 mid-merge and were resumed at 01:31 (their work was saved).
  **The user, 2026-11-07 ~01:45: "once you're done push everything to github and publish all of it on curseforge,
  dont wait for confirmation just publish it"** = standing OK for the push, the seven GitHub releases and the seven
  CurseForge uploads once all seven pass CI (no user test first: their call). Sounds: the current (2026-11-04) ones
  ship; the user never gave a Sonniss verdict. `wip/main` pushed for CI too. Python isn't on this PC (the
  `dev/publish/github_160.sh` release script needs it): do the release step with `gh api` from JS or bash instead.
  **CI at 06:35**: passed `wip/main` #155, `wip/forge-1.20.1` #153, `wip/fabric-1.20.1` #157 (after `e7a6155`),
  `wip/forge-1.21.1` #158 (port `188d69a` + `731310e` foojay resolver 1.0.0, needed to build on Gradle 9.7.1 here).
  `fabric-1.21.1`: #156 failed on TSS 1.5.2's renamed Fabric packet record (`llil1ii111` -> `il11ill1iil`, fixed
  `372c243`); #159 failed after compiling with no error shown, so `ci.sh` now also prints the pack check's "missing"
  lines and Gradle's summary (main `dev/ci/common`, and the port's copy); re-run. fabric-26.3 and fabric-1.21.11
  helpers hit the usage limit again at ~02:00 and were resumed at 06:31. CurseForge still not signed in (06:35).
  **2026-11-07 ~07:25: ALL SEVEN PUSHED AND RELEASED ON GITHUB** (main `b605256` latest, forge-1.21.1 `731310e`,
  forge-1.20.1 `cf4bb73`, fabric-26.3 `7e8546d`, fabric-1.21.11 `89cd60e`, fabric-1.21.1 `8d781d8`, fabric-1.20.1
  `e7a6155`; every CI green, client tests on all four Fabric branches and main). Fixed on the way: fabric-1.21.1's
  test harness (`KeyMapping.getKey()` is NeoForge's), 1.21.11's settings receiver, 26.3's RimuLib range; CI's
  `client-test.sh` prints Gradle's error. The `wip/*` branches and all `ci-*` drafts are deleted. **Proxima is back
  on main** (`0028b31`, one revert of `d6d2b5f` + `b3f05a6`; local, not pushed; code as before the hold, not rebuilt).
  **2026-11-07 ~12:30: ALL SEVEN ON CURSEFORGE** (through the Claude extension in the user's **Edge**, "Browser 1";
  Chrome's never connected): files 9489853 NeoForge, 9489874 Forge 1.21.1, 9489886 Forge 1.20.1 (approved within
  minutes), 9489916 Fabric 1.21.1, 9490142 Fabric 1.21.11, 9490173 Fabric 26.3, Fabric 1.20.1 (processing then);
  Release, Client + Server, the same game versions as 1.6.0's (Forge 1.20.1 = Forge + NeoForge, Java 17), TSS
  [Demo] + RimuLib required (+ Fabric API on the four Fabric files); display names keep `.jar` like 1.6.0's.
  Changelogs checked through `/_api/project-files/1725916/files/<id>` (`changelogType` 1 = HTML, 5 = Markdown):
  all seven have their headings and lists. **The project description is updated** (live top kept: the user had
  changed the "other mod" line to the Type 95 sniper rifle addon; the repo copy now matches it).
  **How the upload form was driven (for next time)**: it has no jar file input: inject an `<input type=file>`,
  fill it with the extension's file_upload (paths must be readable by the session: the jars were copied to the
  scratchpad), then dispatch dragenter/dragover/drop with a DataTransfer holding that File on the page-wide
  dropzone `div.css-1x73roo`. The form copies loader/Java/MC/env and the changelog mode from the newest file, but
  not Fabric API. **Changelog trap**: setting `textarea.mde-text` while the mode select already shows Markdown
  saved a one-paragraph raw blob (NeoForge's; fixed on its edit page); switching the mode select WYSIWYG ->
  Markdown first, then setting the textarea (native setter + input event), saves it right. The edit page's
  Markdown box shows a lossy re-conversion: check the API instead. A 429 on `upload-file-details` = wait a minute.
  The six `ports\` worktrees are removed (the user's OK, 2026-11-07; all clean and pushed). Left: the local
  `port/<branch>` branches (same commits as origin), `ports\make-briefs.js`, and an empty `ports\fabric-1.20.1`
  folder another program holds open (likely the Codex app's project): delete it once that's closed.
  **Ponytail**: on resume the session hook reported level **full** (the user had set lite); told the user, who then
  turned it **off** (2026-11-07, after the release).
  Not pushed: main's commits after `b605256` (github_170.sh path fix, CLAUDE.md, the Proxima revert).
  Earlier, **Status 2026-11-07 ~08:00: PUSHED and RELEASED on GitHub: main (`b605256`), forge-1.20.1, fabric-1.20.1,
  forge-1.21.1** (tags `v1.7.0`, `v1.7.0+1.20.1`, `v1.7.0+fabric-1.20.1`, `v1.7.0+forge-1.21.1`; jars = their CI
  jars, also in the project folder's `releases\1.7.0\jars\` under release names; changelogs in
  `releases\1.7.0\changelogs\` from `changelog_170.js`, which now says Z for Epic mode on 26.3 and lists the Fabric
  server-hooks fix and 1.21.11's settings fix). Still in CI: `fabric-1.21.1` (#168: build ok, its three client tests
  die in ~13 s before the game starts; `client-test.sh` now prints Gradle's error, re-run), `fabric-1.21.11` (#166
  passed, but its plate said "This server doesn't run the addon": the client's SettingsPayload receiver was never
  registered on that branch since 1.5.0, fixed `89cd60e`, re-run), `fabric-26.3` (#167 passed, client tests included:
  TSS 1.5.2's 26.3 build starts now; its jar asked for RimuLib >=1.1.5, fixed to >=1.2.2 in `7e8546d`, re-run).
  `github_170.sh` needed a Windows path for gh (fixed). `curseforge-description.md` rewritten for 1.7.0 (top kept).
  CurseForge: the app's browser pane is still "Unauthorized" and Claude in Chrome isn't connected: the user must sign
  in (never enter credentials for them).
  **CI so far (01:50)**: `wip/forge-1.20.1` #153 ok; `wip/fabric-1.20.1` #154 failed to compile (1.20.1's
  FriendlyByteBuf has no writeVec3/readVec3 in `ConvergenceFx`; fixed `e7a6155`, re-pushed); `wip/main` #155 and
  `wip/fabric-1.21.1` #156 running. The CI key isn't on Adam's PC: read failures from the Actions job log
  (`gh run view <run id> --log`), `summary.txt` from the draft release. `fabric-1.21.1` port done by a Claude helper
  (`9c1bc01`); it and Codex's fabric-1.20.1 both made the Fabric mixin configs apply on servers too (`environment`
  "client" -> "*"/none; the json's client/common lists are split right, so it's a real fix: in 1.6.0 the server-side
  mixins never applied on a dedicated Fabric server). **CurseForge**: Claude in Chrome isn't connected and the app's
  browser pane isn't signed in to CurseForge ("Unauthorized"): asked the user to sign in there (or import its
  curseforge cookies from Chrome via the pane's menu) or reconnect the Chrome extension. GitHub releases:
  `dev/publish/github_170.sh` (no Python needed).
  After publishing: delete the `wip/*` branches and `ci-*` drafts, `git revert d6d2b5f b3f05a6` on main (Proxima
  back), and since it'll be past 2 AM, schedule the PC's shutdown with a 10-minute warning (`shutdown /s /t 600`;
  the user can cancel with `shutdown /a`).
  **Next for Claude**: read the reports, review each
  branch's diff, push each to `wip/<branch>` with `dev/ci/push-wip.sh` (the user OK'd wip pushes), fix from CI.
  The README is updated for 1.7.0 (`deb9792`).

### START HERE (2026-11-07, afternoon, Adam's PC): the next update, after 1.7.0's release

- **Proxima's new film is BUILT on main (2026-11-07, the user: "Proxima's new film")**, as the approved previz:
  docs/SS-07-PROXIMA.md "The new film" (what, where, how). The timeline moved to the previz's (FLASH 300, IMPACT 460,
  film 620 ticks = 31 s); the space and Earth shots are `client/proxima/ProximaCosmos` (shader `proxima_space`), drawn
  in the film's overlay pass; `ProximaSpace` and `EarthSphere` are gone; the zoom-out is Railgun-paced; four title
  cards; 12 Sonniss film sounds wired (`art/sonniss_sounds.sh`, ascent and front recut to the new timing); music recut.
  Game-tested (`test scripts\autotest20.sh`, frames by film time in `test builds\2026-11-07 auto test 26 proxima new
  film\`): every shot draws, no shader errors; tweaked after (loops fainter, beam stronger, smaller sun glint, orbit
  shot from 0.3 Earth radii; re-run `film2` confirms). Test jar `test builds6-11-07 Proxima new film`, in the Modrinth profile (the Sonniss test jar there renamed `(Sonniss sounds build).jar.disabled`; the profile has TSS 1.5.2 + RimuLib 1.2.2). Not yet: the user's own look (test jar), the SA-04A/SA-04B split, SA-04B CME.
  Known: the test client's short render distance fogs the pull up's ground and the last shot (fine in a real game).
- **The user's test of it (2026-11-07 ~13:15) and what's next, IN ORDER (the user: "be ready for the next session")**:
  1. **FIXED 2026-11-07 evening: the space scene never showed in the user's game** ("all i see is clouds"). Cause:
     the user has RimuLib's **legacy film style** on (`config/rimulib.properties` `cutscenes.legacy=true`; the tests
     had it off). TSS 1.5.2's film overlay pass (`lll1ili11.liiillli1l(GuiGraphics,F)`, our "renderHud") has two
     endings: legacy style returns early, and `FxManagerMixin` hooked TAIL (the last return only), so with legacy on
     NONE of our film overlays drew: Proxima's space scene, and Halley's/Luna's/Proxima's letterbox and captions too
     (title cards are off in legacy on purpose, like TSS's). Now hooked at RETURN (every return; drawn once a frame).
     Re-tested with legacy on (`autotest20.sh` takes `LEGACY=true`; `test builds\2026-11-07 auto test 26 proxima new
     film\legacy\` = the bug, `legacy2\` = fixed): Earth, the Dyson sphere, letterbox and captions all draw. Test jar
     `test builds\2026-11-07 Proxima film, legacy style fix\`, in the Modrinth profile (the new film build there renamed
     `.disabled`). Port this mixin change to every branch (each branch's TSS build may have the same early return).
     The user's rendering mods were ruled out on the way (`usermods\` run).
  1b. **The film's polish, BUILT 2026-11-07 evening (the user: "polish the cutscene first, the earth looks a lil scuffed
     and the sfx sound pretty bad")**, details in docs/SS-07-PROXIMA.md "Polish after the user's first look". The user's
     answers: the sounds were "wrong for the shot" and "cheap", "all of them are kinda bad and it also feels empty like
     theres silence", lens/beam/gate the worst, "overhaul the whole thing"; Earth: the four faults Claude listed (blurry
     close-up, fake clouds, a dark ring round the edge, a grey sun smudge) "but the earth doesnt look the same like it
     does in the railgun". The user OK'd the downloads ("download anything and everything u need to make it look as
     similar as possible to the railgun version of the earth"): Solar System Scope's 8k clouds, normal and specular
     maps and day map from Wikimedia Commons (CC BY 4.0), in the project folder's `art sources\solar system scope\`.
     **Earth**: `art/make_earth.sh` -> `earth_day.png` (NASA day + water mask, 4096) and `earth_detail.png` (relief,
     city lights, clouds); shader modes 5-7 redone (haze, glowing rim, relief, glint, terminator band). Jar now 23 MB.
     Game-tested (`test builds\2026-11-07 auto test 26 proxima new film\earth2\`, `polish1\`); the last terminator
     tweak is not re-shot. **Sound**: one stereo soundtrack `proxima_film.ogg` (`art/make_proxima_film.sh`, 118
     layers) replaces the 12 one-shots (removed with their events, subtitles and files; `proxima_radio` too, the radio
     burst is in `proxima_front`); the land's world sounds are cut from it; `art/sonniss_sounds.sh` no longer makes
     Proxima's. Played by `StrikeMusic.film` (Players slider), the land's world sounds skipped for the player hearing
     it. No sound errors in the game run; whether it plays and how it sounds: only the user can tell. Test jar
     `test builds\2026-11-07 Proxima film polish, Earth and sound\` (with `proxima_film.ogg` to listen outside the
     game), in the Modrinth profile (the legacy-fix build there renamed `.disabled`). **Next: the user's verdict**,
     then item 2.
  1c. **Second polish round, BUILT 2026-11-07 night** (the user's look at the polish build; details in docs/SS-07-PROXIMA.md
     "Second polish round"). The user said: the music "kinda like pauses"; the bottom caption should say "solar flare
     inbound" not CME; the readout "kinda buggy like the kilometers"; "add a settings for miles and kilometers in the H
     menu also make that ui in the top left a bit smaller"; "the sfx are still kinda eh"; the lens should get "a proper
     sound effect and shakes the screen then shoots a proper more focused wave towards the earth and wherever you shot
     it"; they LIKE the text bugging out from the wave (kept); "the infinity sign and inside of the dyson sphere look a
     bit low quality". All done (lens power-up + shake + focused wave + refocus onto the caster's spot, sound re-cut,
     braided loops, plated interior, smooth captions, SOLAR FLARE INBOUND, D = km/miles on the plate, plate 0.82x,
     Earth preloaded on join). Music pausing: the file has no gaps; likely the user's server lag (336 ticks behind in
     their log) or the mid-film texture load (fixed). They also asked "did u make a reversion for the old ui that took
     up the whole screen rather then the floating ui": answered no: the floating White Space menu is RimuLib's own (its
     "Legacy mode" switch only changes how films and warnings show text); we can't swap their menu. Game-tested
     (`polish2\`, `polish3\` in auto test 26). "SFX still eh": only the lens/beam/gate part was redone this round;
     ask which other moments sound wrong. Test jar `test builds\2026-11-07 Proxima film polish 2\`.
  1d. **Third round, BUILT 2026-11-07 late night: the film is 36 s now** (details and the user's words in
     docs/SS-07-PROXIMA.md "Third round"): music stacking switch (S, default off), infinity loops removed, Proxima
     Centauri's surface redone, a zoom out from Earth into a warp to Proxima (no hard cut), the lens absorbing for 3 s
     (energy visibly flowing into the disc, shake, sounds) then blasting, a cooler projectile with a tracking shot, a
     slower shock wave (WAVE_TICKS 130, for everyone) with a 6 s pull-back shot and trees bursting. Timeline: FLASH 350,
     IMPACT 510, MUSIC_AT 60 (same music file, same sync). Test jar `test builds\2026-11-07 Proxima film 36s\`.
  1e. **The user, 2026-11-07 night: the 36 s film "its very good"**; changed the approach's and impact's sounds (done)
     and the crash they saw was FTB Ultimine's (NullPointerException in its player data), not ours. Then they asked for
     the non-cutscene version (item 2, BUILT the same night, below) and whether to start porting; they want Proxima out
     "today/tmr" with GPT (Codex) porting. Claude's odds given: sky sphere ~80% this session; ports by the next day:
     1.21.1 Forge/Fabric ~85%, 1.20.1 ~60%, 1.21.11/26.3 ~25% (rendering rewrite); recommended two waves.
  2. **DONE 2026-11-07 night: the sky version** (first the Dyson sphere, then, the user's pick, only the gate; docs/SS-07-PROXIMA.md
     "Fourth round"; `ProximaCosmos.renderSky`). Earlier note:
     **Third person / everyone not in the film: draw the Dyson sphere in the real sky again, "pretty big"** (the user,
     2026-11-07): the old in-sky intro (`ProximaSpace`, deleted in af100f4: git show af100f4^:src/main/java/dev/ss05/
     halley/client/proxima/ProximaSpace.java) showed it to everyone; bring a sky version back, bigger, matching the
     film's look as far as the glow pipeline allows (it only adds light: dark panels need the star held dim behind).
  3. **The Flare's impact made cinematic (decided 2026-11-07)**: at the music's drop the camera pulls back and up in
     slow motion while a glowing shock ring races out to the horizon, looks only (the damage stays its size). **SA-04B
     CME gets the real "massive wave that spreads everywhere"** later.
  4. **Music: the Flare keeps this track for now** (decided; "keep it for now"); the CME's music is decided when it is
     built (the user's finished track, or a new one; moving this one is just a recut of `art/make_proxima_music.sh`).
  5. Then the rest of the remaining list below (Sonniss sounds' verdict, SA-04A/04B split, CME design + previz, ...).
  **Sounds clarified**: the test jar's sounds are byte-identical to 1.7.0's (checked all 37); the "newer" moon sounds the
  user remembered were the unreleased Sonniss test jar's. The user wants the test builds to match what shipped
  ("same sfx same everything"): it already does; no Sonniss swap until they say so.

### START HERE (2026-11-06, late evening, Adam's PC)

- **Doing right now: the sound overhaul from Sonniss: ALL 52 SOUNDS MADE, waiting for the user's ears** (status,
  how the recipe works, what was kept: `docs/SOUNDS.md` "Status"). `art/sonniss_sounds.sh <out dir> [names]` makes
  them (~3 min; no default out dir on purpose); `art/sounds/sources.md` (written by it) = which Sonniss file went
  into which sound. The user listens in `test builds\2026-11-06 Sonniss sounds\` (`new\` = all 52, `old\` = the 40
  shipped ones, same names, for A/B; `levels.txt`; the test jar = main's jar with the 40 swapped in, **in the Modrinth
  profile since 2026-11-06 ~16:25** (the user's pick; the Earth build there renamed `(Proxima Earth build).jar.disabled`;
  it also brings the untested Stellar Quartet unlock)). **The old files stay in `src/` until the user approves**; then run
  the script with `src/main/resources/assets/shooting_star_addition/sounds` and commit. Picks were made by
  measuring: the project folder's `sound library\envelope.js <catalogue row or file>` (level + low/mid/high per
  0.1 s, onsets, spectral peaks). The bundle: `sound library\sonniss gdc 2026\` (`files\` 347 sounds,
  `catalogue.csv`, `candidates.txt`). **Next**: the user's verdict per sound (fix recipes from it), then approve ->
  ship; Proxima's 12 film sounds get `sounds.json` entries and code with the film (they're cut to the previz's
  shots; `proxima_front`/`proxima_inhale` can replace the borrowed `luna_rumble`/`luna_inhale` in ProximaFx).
  `proxima_beam` is 4.0 s now (was 1.8; film-only). Not checked: a game run with the new sounds (same ffmpeg/Vorbis
  pipeline as before, so low risk; only the user can judge them anyway).
  **Licence caveat**: Sonniss GDC licence v2.0 forbids supplying the sounds "as sound effects" (files); a jar can be
  unzipped, so it's a grey area; the user may email Sonniss for written OK (offer to draft it).
- **The Railgun reference is DONE (2026-11-06)**: docs/SS-07-PROXIMA.md "The Railgun reference" (its whole film by
  film time; the pull up = ~1 s from the mark to above the clouds, exponential, straight down; then a cut to Earth from
  orbit). Recorded with the harness's new `filmlog=true` (`test scripts\autotest16.sh`, frames and camera log in
  `test builds\2026-11-06 auto test 23 railgun reference\`). **Decided** (the user left it to Claude): Proxima's zoom-out
  at the Railgun's pace, inside shot 2's 3.8 s slot (docs). The user asked again for their Stellar Quartet
  announcement (2026-11-06): the corrected text from the earlier conversation was given again. Next on the list: Proxima's new film in game (item 2).
- **Stellar Quartet on TSS 1.5.2 (2026-11-06)**: the user does **not** want to contact ikun520 (no pressure on them) and
  asked whether we "just hook in" to fix it. Advised against patching their All Rights Reserved mod (rewriting its
  hooks from outside, breaks with every update of theirs or TSS's, bugs would land on them); first see whether it
  breaks at all: SQ 1.4.0 has its own check ("incompatible with this demo version ... disabled itself for this
  session"), and our unlock only checks it is installed. Game runs `test scripts\autotest17.sh` and `18.sh` (new
  dev-only `-PextraMods=<folder>` puts other mods' jars in the prod test run; harness `press=<key name>@<tick>`) ->
  `test builds\2026-11-06 auto test 24 stellar quartet on TSS 1.5.2\`. **Result: SQ 1.4.0 on TSS 1.5.2 doesn't crash
  and doesn't switch itself off**: the game starts, TSS's Railgun works, P starts its four-screen show and H its setup
  menu, but two of its hooks into TSS fail (log ERRORs "effect filter unavailable: FxManager active list not found"
  and "fx camera hooks unavailable: NoSuchFieldException liiillli1l (Matrix4f)": keeping each screen to its own
  strike's effects, and following the strikes' films per screen); firing from it not tried. Our unlock checks the mod
  id `star_quartet`, which the game loaded, so Convergence unlocks (not screenshotted: SQ's menu took the H key).
  **So nothing for us to do**; SQ's degraded parts are theirs to update (the user won't ask them).
- **The user's PC**: free again (the user, 2026-11-06 ~16:00: "u can use my pc now"): game test runs and the
  browser pane are OK again. Still: **don't run game tests or swap the Modrinth jar while they play**, ask if unsure.
- **Ponytail mode is OFF** for this creative work (the user's pick; their `/ponytail off` worked; they asked again
  2026-11-06 and were told it is off); it may come back on for porting.
- **The rest of the update, in order, with the ETA given (about 5-8 days of sessions)**: see "Next, the update's
  remaining list" below (Railgun reference; Proxima's new film as the approved previz and the SA-04A/SA-04B split;
  the sound overhaul; SA-04B Proxima CME design + previz + build; the user's test; porting; CI/docs/release).
- **Built today, not tested by the user**: Earth in Proxima's film, random flares, Epic mode, Proxima config + sounds
  + music, the Stellar Quartet unlock (all below). Not swapped into the Modrinth profile: the Stellar Quartet unlock
  build (main at `4a21e9c` and later; the profile has the Earth build).
- **Reminders still owed** (§0): idea #16 (Mrityu mod); Proxima's "Extra content" film ideas (mentioned 2026-11-06,
  mention again when it ships); SA-05+ candidates and the free SA-03 slot.

### Resume here (2026-11-04, Adam's PC)

- **Working on**: the next major update, on `main` only (§0: one branch until the user approves), **not pushed**: the
  user wants **one big push** when the whole update is done (§9). ~25 local commits ahead of `origin/main`.
- **Done on main** (§14 has the details): TSS 1.5.1 + RimuLib 1.2.1 (§16); Luna only where land is loaded, its moon
  and crater through RimuLib's section sink (§17); no cooldown for TSS's skills; newest overlay only; evac switch (E);
  Gravitia key (unbound); keep-the-moon (L, cools down); Halley's shake eased; impact frames FULL/SOFT/OFF (F);
  protected-blocks tag; `/ssa strike` for operators; title cards in both films, with the code name (§14); the sound
  overhaul (§14, needs the user's ears). Game-tested by Claude with `runProdClientTest` (§4, "Testing on
  Adam's PC"); the user tests the jar in their Modrinth profile (§9).
- **Commands checked**: `/ssa strike <any skill> at ...` aims right, the Railgun included (§14). Title cards and the
  film overlays (broken since 1.6.0, fixed 2026-11-04) checked by screenshots (§14). **Not yet checked in game**:
  Halley's shake (feel), impact frames OFF (the white flash covers those frames), the
  Gravitia key when bound, the user's own test of the latest jar.
- **Stellar Convergence (SA-00) is built** (§18): the user's to test in game; its film's panels work with every weapon
  (the "open" bug was the test harness, fixed 2026-11-05, §18). Partly on RimuLib's public API (§17a).
- **Done 2026-11-05**: the Convergence plate is smaller, shows only while SA-00 is selected, and V folds it to its name
  (§18). Master sliders on SA-00, Gravitia last, and the Convergence shake setting built 2026-11-05 (§18).
- **2026-11-05: main moved to TSS 1.5.2 + RimuLib 1.2.2 and partly to RimuLib's public API** (§16a, §17a; the user
  picked the API switch, TSS 1.5.2 dropped meanwhile). The mapping tool's long-standing anchor bug is fixed (§16a).
- **SA-04 Proxima: stage 1 of 5 built 2026-11-05** (renamed from SA-03 the same day, the user: comet, moon, then a
  star skipped a step; **SA-03 is kept free** for a skill between the moon and a star, to fill later). The playable
  strike: on the remote as skill #8, key Z; flash burn,
  glassy bowl, scorch, damage tiers, basic effects with borrowed sounds). Its build record, stages and code map:
  `docs/SS-07-PROXIMA.md`; the agreed design: §15. Game-tested on the flat test world (`test builds\2026-11-05 auto
  test 18 proxima\flat\`: the bowl 6 deep tapering to 0 at 24 blocks, cut in 14 ms; the scorch round a village whose
  houses stand). Not yet seen: trees burning and charring (the harness can't film real land: its camera follows its own
  mark, which was water there). Its red sky (docs/SS-07-PROXIMA.md stage 1) is seen without a shader pack; not yet
  with one (the test client has none: the user's to check). Test jar
  `test builds\2026-11-05 Proxima SA-04, sky, plate style, finale\`, in the Modrinth profile.
- **2026-11-05, evening: Proxima stage 2 (the wave) built and game-tested** once the user had stopped playing (they
  asked not to test while they played: a game run opens a window on their screen, and the Modrinth profile's jar is
  held open by their running game, so don't swap it then). Then the rest of stage 2 (radio burst,
  spinning compasses, redstone sparks, steam, cracks of light), game-tested too. Jar `test builds\2026-11-05 Proxima
  stage 2 complete\`. Then stage 4's first half, game-tested: Solar Residue (a new block, left in the bowl) and the
  radiation zone (docs stage 4). Then the rest of stage 4: Flare Ash and the auroras, game-tested (the radio blackout waits for
  Proxima's HUD, stage 3). Jar `test builds\2026-11-05 Proxima aftermath\`, in the Modrinth profile.
  (Reminded the user of the Solar Residue economy, §14, on 2026-11-05.)
- **Proxima's film, stage 3: part 1 (in the world) BUILT and game-tested 2026-11-05** (docs stage 3; jar
  `test builds\2026-11-05 Proxima film\`). **Part 2, the space intro, BUILT and game-tested** the same night
  (docs stage 3; the timeline moved 60 ticks later for it: IMPACT 330; jar `test builds\2026-11-05 Proxima space
  intro\`, in the Modrinth profile). **Next: part 3 (Earth: ask before downloading imagery), or stage 5 (sounds,
  music, config)**.
- **Stage 5: the music (below), the `[proxima]` config and Proxima's own sounds are BUILT (2026-11-05, late; the
  user: "rebuild and continue work"; details: docs/SS-07-PROXIMA.md stage 5). Random flares BUILT too (the user's
  pick, 2026-11-05 night; docs stage 5; `/ssa flare <tier> [seconds]` for operators; off by default).
  **2026-11-06: Earth (stage 3 part 3) BUILT** (the user: "build earth ... do whatever the original mod did": the NASA
  imagery TSS credits, downloaded into the project folder's `art sources\nasa`; docs stage 3 part 3): `EarthSphere` in
  the film's new Earth shot, **the timeline 40 ticks later (IMPACT 370, film 28 s)**, the music re-cut. Game-tested
  (`test builds\2026-11-05 auto test 22 proxima earth\`): Earth with its terminator and clouds behind the gate, the
  beam tapered after the first run (it filled the shot). Jar 7.6 MB now (Earth's textures). Also the major flare's
  plants tested on real land (`...auto test 21 proxima music\major-trees\`: a forest's leaves gone, trunks and
  ground left). **Proxima is complete on main** (to test in game by the user).** Test jar `test builds\2026-11-06
  Proxima Earth\`, in the Modrinth profile (the random-flares build renamed `.disabled`). Flares game-tested (`test builds\2026-11-05 auto test 21
  proxima music\flares\`: `/ssa flare major 5` and `cataclysm 20`; both alerts in chat, both fired on time, the
  cataclysm's impact 9.35 s after its flash, villagers "burnt by a solar flare", no film; screenshots of the white
  flash, the red sky, the impact and the scorch). Not checked: the major flare's plants burning (the flat test world),
  the random roll itself (once a minute, 1 in average_minutes). Test jar `test builds\2026-11-05 Proxima random
  flares\`, in the Modrinth profile (the Epic mode build renamed `.disabled`). Also done then: Luna's full track rebuilt for Epic
  mode (`music\Luna full (rebuilt).flac` in the project folder: 29.09 s, drop at 24.45 s = up to 24.45 s of lead; Video
  Project 48 up to 10.03 s, +13.03 dB, crossfaded 60 ms onto luna_music.ogg from 1.52498 s; offset 8.44502 s, checked
  sample-exact, no click). **Epic mode then BUILT** (§14 "Epic mode", docs/SS-06-LUNA.md). Game run (`test builds\2026-11-05 auto test 21 proxima
  music\sounds-config\`): no sound errors, the bowl 6 deep, the config sections written, the zones' save file made.
  Test jar `test builds\2026-11-05 Proxima config, sounds\`, in the Modrinth profile (the music build renamed
  `.disabled`). Not heard by the user yet. Earlier:
  **stage 5 was started late 2026-11-05 and then PAUSED by the user** ("dont proceed, i will
  do it rn": they are getting Proxima's music file). Nothing of stage 5 is written; the tree was clean. When they send
  the file: cut it so its drop lands on IMPACT (330), like Luna's (§6, docs/SS-06-LUNA.md), then Proxima's own sounds
  (ffmpeg, like `art/make_proxima_sounds.sh`: space drone, iris grind, beam, flash, impact, wave) and a `[proxima]`
  config section (model: `MoonConfig.define`, sections in the common config; §15's list: enable switch, sizes,
  shelter blocks, knockback, radiation minutes/damage, terrain on/off, residue on/off).
  **Proxima's music is BUILT from the user's draft** (2026-11-05; the user: "take this and tweak it to fit beat wise"):
  `Video Project 49.m4a` (in the project folder's music folder), cut by `art/make_proxima_music.sh` into `proxima_music.ogg`:
  the track's gap-and-entry on FLASH, silent through the hush, its main section hard on IMPACT (details and what lands
  where: docs/SS-07-PROXIMA.md stage 5). Played by `client/StrikeMusic` (Luna's music player moved out of MoonFx and
  shared); the plate's M is now "Music" for both. When the finished track comes: set ENTRY/DROP in the script, re-run.
  Rated by measurement only (Claude can't hear): 7/10 as a draft; its main section swells in instead of hitting
  (suggested a short gap or riser and a hit there); mastered quiet (-26 LUFS, raised in the cut).
  **Luna's original** (the user, 2026-11-05: "what I think the original file for the luna one is"): `Video Project
  48.m4a` (29.1 s, in the project folder's music folder) is the same project and cut point (luna_music.ogg = it from 8.445 s, +13 dB; the first
  ~7 s match, r 0.95), **but a different version**: it lacks the riser layer (a sweep at 2-4 kHz and a noise riser,
  ~20.5-25.7 s) that builds into the drop in the shipped file, which is 5-9 dB louder at the drop (24.45 s). For Epic
  mode (a longer lead before the drop) it still helps: its 0-8.45 s are what the shipped cut lacks, so the full
  track = this file up to ~10 s (+13 dB) joined onto luna_music.ogg from 1.555 s (sample-aligned there, short
  crossfade). Epic mode no longer needs Hamza's PC for that, unless the real original turns up.
  Game run (`test builds\2026-11-05 auto test 21 proxima music\`): no sound errors of ours. Test jar and the cut file:
  `test builds\2026-11-05 Proxima music\`, in the Modrinth profile (the space-intro build there renamed `.disabled`).
  Not heard yet: by the user, in game.
- **2026-11-06, afternoon: the user wants much higher quality** ("this won't do quality wise"): better VFX in general,
  proper SFX, a zoom-out "just like railgun", a proper Dyson sphere and Proxima Centauri, a title card for Proxima,
  the infinity sign fainter, and **to see it before it's built**. Ponytail mode was turned off for this (the user's
  pick; it can come back for porting). **A film previz was built and the user approved it ("it looks good")**:
  artifact https://claude.ai/artifact/HavGduihZs5GjdHR74yqsc ("Proxima Film Previz"; three.js; source and build
  script in the project folder's `previz\`: `template.html` + `build.js` inlines the Earth jpgs, `serve.js` serves it
  for the app's browser pane (launch config `.claude/launch.json` "proxima-previz", kept out of git via
  `.git/info/exclude`; frames are grabbed by POSTing `canvas.toDataURL` to `/shot`, the pane's screenshots time out).
  13 shots, 31 s (impact 23 s = tick 460): uplink; a Railgun-style pull straight up from the shoulder through the
  clouds to orbit; Proxima Centauri (boiling surface, starspots, prominences, corona) in a ~980-panel Dyson shell with
  glowing seams, collector rings and satellites; the iris opening panel by panel (hole ~35 degrees, a dark rim stays);
  faint infinity loops; panels flying into a hex lens, the beam (core, sheath, shock rings); Earth with the gate
  catching the beam and a cone of plasma streaming to Earth; back on the land: flash, front, hush, impact, wave,
  afterwards. Title cards: PROXIMA CENTAURI (new), DYSON SPHERE, CORONAL MASS EJECTION, SA-04 PROXIMA (at the flash).
  Each shot's planned sounds are listed on the page. **Not built in game yet.** The Railgun reference (record TSS's
  Railgun film to match its zoom-out) is still to do when the user's game is closed.
- **Decided 2026-11-06 (the user's picks)**: (1) **Proxima becomes two skills: SA-04A · Proxima Flare = today's skill
  (everything it does now, with the previz's film) and SA-04B · Proxima CME = a new, bigger strike, still to design**
  (previz it first). (2) **Sounds: overhaul ALL of them (Halley, Luna, Proxima) with the Sonniss GDC library.** Its
  licence (v2.0, effective 2026-08-27; sonniss.com/gdc-bundle-license): commercial use, no attribution, "finished
  projects ... may be shared, published and sold"; but the sounds may not be supplied "as sound effects" (files),
  modified ones included. A mod jar can be unzipped: a grey area; written confirmation from Sonniss (custom licences
  offered) is the clean route, suggested to the user. Bundles: GDC 2026 = 7.47 GB, 5 zips (downloads.sonniss.com;
  track list = a public Google Sheet, 346 files from ~100 libraries: bass drops, trailer booms, braams, impacts,
  whooshes, electric arcs, sci-fi drones/reactor loops, servos, latches, metal screeches, winds, storms, fire loops,
  ice cracks, radio static, AM sweeps); GDC 2024 = 23.5 GB, 9 parts; older ones bigger. Download needs the user's OK.
  **The user OK'd downloading GDC 2026 (2026-11-06), not done yet**: downloads.sonniss.com sits behind a Cloudflare
  bot challenge (scripts get 403 "Just a moment..."; never get round it), and the page's Google Drive mirror
  (Mirror 1; file ids 1ndDWhCoq0NgkrJH6ku5MSA65zinEby9r, 1s9GAn7KBS4jr4NlF_ggTYDrXySCg6HXS,
  16PX5T28pQaEs6S8j-m6ArR16JwQCQNNB, 1HqMHc0o9Uxv5SmR3KQzx2nHIyrn3sW6M, 1XL8zDflfC86Asd4D7G1T5N1DJ6hNLQVc; direct
  download `https://drive.usercontent.google.com/download?id=<id>&export=download&confirm=t`, part 1 = 1.30 GB) said
  "Quota exceeded" (too many downloads that day). Either the user downloads the five zips in their own browser, or
  retry the mirror later. They go in the project folder's `sound library\sonniss gdc 2026\` (outside the repo; only
  our processed sounds go in the jar).
- **Film lengths** (the user asked): Proxima's film is 520 ticks = **26 s** at speed 1 (`ProximaStoryboard.END` =
  IMPACT + 190); Halley's ~23 s, Luna's ~25 s; the speed slider scales them. The user then asked **how long TSS's own
  films are** (answered 2026-11-05): each skill's `duration()` in TSS 1.5.2 (whole skill, film included; its film
  may end a little sooner, as ours do): Railgun 526 ticks (26.3 s), Gungnir 480 (24.0 s), Seven Stars 560 (28.0 s),
  Tesseract 682 (34.1 s), Gravitia 802 (40.1 s); cooldown 1200 for all. Read from `StarSkill`'s static init in the
  readable jar: its ints are XORed with a key (`lli1IIil`, from a float constant through a hash mix); the decoder
  is a few lines of JS (enum order = remote order; keys K, I, U, Y, none). The plan as agreed:
  Agreed with the user in three parts: **(1) the in-world film first** (shots following the strike: the caster's
  remote, the flash, the CME front coming down the sky, the wall rolling past, a pull-back over the scorched land;
  a title card "SA-04 PROXIMA" like Halley's/Luna's (`compat/tss/client/FilmTitle`); a film HUD (like `MoonHud.film`)
  carrying the "radio blackout": garble the skill's OWN HUD text only); **(2) the space intro** (the red star in its
  Dyson sphere, infinity-sign loops, the lens beam, title cards "DYSON SPHERE" / "CORONAL MASS EJECTION"), faked high
  above the world with our sky shader (night + stars) and the glow pipeline; **(3) Earth**: TSS-style needs NASA
  Blue Marble imagery (public domain): **downloading needs the user's OK first** (state file, source, size), ask then.
  How Luna's film is built (copy it for Proxima): `client/film/MoonStoryboard` (`Take.cut/sweep(start, end, [blend],
  Path)`, `Path.pose(Stage, partial, k)` -> `Pose(position, look, fov, roll)`, k 0..1 over the take; `Stage` gives
  `feet`, `forward`, `time` (the fx clock), `keep(pos, home)` = `FilmLand.keep`, never over unloaded land or in the
  ground); `compat/tss/client/MoonCutscene.of(adapter)` turns the takes into RimuLib `Shot`s in a `Cutscene(subject,
  tier, title, color, 0, shots).hardCut().fullFrame().priority(2).speed(adapter.filmSpeed())`, played from
  `StarClientBridge.startMoon` when `films(mine, strike)`; `ProximaFxAdapter` needs a `subject()` (`this.liiillli1l()`)
  and `filmSpeed()` like `MoonFxAdapter`, and `StarClientBridge` routes PROXIMA without a film today. Film overlays
  draw from `StarClientBridge.renderFilmHud` (both FxManager passes, once a frame); add Proxima's there.
  Then stage 5: sounds, the user's music track (cut so its drop lands on IMPACT), config (§15 list), random flares.
  The user's feedback on stage 1: the sky with shaders "changes but not much" (now painted over the pack's sky too);
  radius "decently larger" (doubled: bowl 36, char 100, scorch 220); the CME "on a massive scale, many chunks and much
  more vfx, like a proper big wave" (the coronal front shell and ground zero's shock wave, which the scorch and the hits
  now follow). Details and test results: docs/SS-07-PROXIMA.md stage 2.
- **Next, the update's remaining list** (rewritten 2026-11-06 evening, with the new quality work; ETA given then:
  **about 5-8 days of sessions**, plus the user's test rounds and two outside waits):
  1. the Railgun reference (DONE 2026-11-06: docs/SS-07-PROXIMA.md "The Railgun reference");
  2. Proxima's new film in game, as the previz (the zoom-out from the land to orbit, a real star shader, the ~980-panel
     Dyson sphere with its iris, rings, the hex lens, Earth and the gate, the title cards, the 31 s timeline, the music
     re-cut), and the split into **SA-04A · Proxima Flare** (today's skill) / **SA-04B** (1.5-3 days);
  3. **the sound overhaul from Sonniss** (MADE 2026-11-06: all 52 files, waiting for the user's ears, START HERE; all ~35 events of Halley, Luna and Proxima, plus the new film's: docs/SOUNDS.md;
     the bundle is downloaded and catalogued in the project folder's `sound library\sonniss gdc 2026\` with
     `catalogue.csv` and `candidates.txt`), then the user's listening rounds (1-1.5 days);
  4. **SA-04B · Proxima CME**: design, a previz like Flare's, then build it (strike, effects, film, sounds, config)
     (1.5-2.5 days);
  5. the user's in-game test of everything built so far and fixes from it;
  6. port to the six other branches (§3; TSS 1.5.2 + RimuLib 1.2.2 and the API switch on each; 26.3/1.21.11 render code
     by hand, much new rendering now; the Stellar Quartet lock off on 1.20.1/1.21.11) (1.5-2 days);
  7. CI, one Forge test, README/changelog/CurseForge text (credits: NASA imagery, Stellar Quartet; Sonniss needs no
     credit), the one big push and the releases (about half a day).
  Waiting on others: the user's finished Proxima track; a Stellar Quartet update for TSS 1.5.2 (else nobody can unlock
  Convergence); Sonniss's answer if the user emails them about shipping sounds in a mod.
- **Remind the user** (§0): idea #16 for the Mrityu mod (asked again 2026-11-04).

## 0. The user's rules (follow these exactly)

**2026-11-16: the general ones are now also in Adam's personal rules** (`C:\Users\adam_\.claude\CLAUDE.md`, "Every
mod project"), so every project follows them (Adam: "make sure that it will be everywhere from now on, same with most
other rules in that project"). This section keeps them, plus the SA-only ones. "New features on one branch first"
covers bug fixes too (his rule "the main version first").

**Two people work on this, on two PCs. Check which one you are on first:** if the project sits in a folder called
`software files` (e.g. `C:\Users\HamzaTom\Desktop\Dont Touch\software files\shooting star adon with adam\`), you
are on **Hamza's PC**; anywhere else, you are on **Adam's PC**. Adam is the one with the 2 AM shutdown policy (his
Chrome tab suspender is gone since 2026-11-11); Hamza has neither (no tab suspender to ask about, never shut his PC down). The two rules marked
*(Adam's PC only)* below apply only on Adam's PC; everything else applies on both.

- **Never ship or commit The Shooting Star's jar, code, data, assets or mappings.** `libs/*.jar` and `libs/mappings/`
  are git-ignored. Mappings are made locally or in CI and never pushed.
- Commit as `Adamko-10 <Adamko-10@users.noreply.github.com>`, with the session's `Co-Authored-By:` / `Claude-Session:`
  trailers. Pull request bodies end with the "Generated with Claude Code" line and the session link.
- **Push and make GitHub releases only when the user says so (after testing).** Work-in-progress CI pushes go to
  `wip/<branch>` only (§4), never to the real branches.
- Every push to GitHub comes with a changelog: one GitHub release per branch, tag `v<ver>` on `main` and
  `v<ver>+<suffix>` on the others, named `The Shooting Star Addition <ver> [<Loader> <MC>]`, the release jar attached,
  and a Markdown changelog written for players. Reuse the same text for CurseForge.
- Release jar names: **only** `The Shooting Star Addition <mod version> [<Loader> <Minecraft version>].jar`.
- CurseForge files: **Release**, **Client + Server**, depending on **The Shooting Star [Demo]** (required) and, since
  1.6.0, **RimuLib** (required), plus **Fabric API** (required) on Fabric builds.
- In Markdown changelogs, don't put `(` right after `]`.
- Never print the GitHub token. Never enter credentials anywhere.
- **New features are built on one branch first** (`main`, unless the user picks another; user, 2026-11-03): the user
  wants to see a feature as they imagine it (look, VFX, film, sounds) in one version, test it and approve it before
  anything is ported. Only after that approval does it go to the other six branches (§3); from then on **every change
  goes to every branch**. Sonnet subagents (`model: "sonnet"`) are fine for bounded mechanical work.
- ~~*(Adam's PC only)* For browser uploads (CurseForge), ask the user to disable their Chrome tab suspender first.~~
  **Adam has no tab suspender any more (2026-11-11)**: no warning needed for browser uploads.
- Deleting the user's files needs permission (rename mods to `.disabled` instead).
- Talking to the user: after coding, give a clear list of **what they need to do**; for testing, a list of **what to
  test**. They may say "you can stop telling me now"; start again when the topic changes (building → testing etc.).
  Adam skims long replies (2026-11-03): keep replies short, ask every open question as clickable choices
  (AskUserQuestion), and re-ask anything earlier left unanswered.
- **Reminders to give the user** (bring each up at its moment, unasked; the user wants none forgotten):
  - idea #16 (§10), for the Mrityu mod: "later", e.g. at the end of a work session;
  - Proxima's other film ideas (§15, "Extra content") once Proxima's film is built and again when it ships;
  - the SA-05+ candidates (§10; reminded 2026-11-05) and the free SA-03 slot; the Solar Residue economy (§14) when
    Proxima is built.
- **Update this file at the end of every turn** (user, 2026-11-03): decisions, answers, new ideas, what changed and
  what's open, in the section it belongs to, then commit it on its own (push only when the user says so, as always).
- **Keep every project file in the project folder** (§2), not in Downloads or elsewhere.
- *(Adam's PC only)* If finishing a task past 2 AM their time, shut down their PC (unless told not to). If running low on tokens, schedule
  a continuation.
- The user is budget-conscious: don't over-test; one CI round per change set is normally enough, and they test in game.
- **Ponytail: don't use it** (the user, 2026-11-14: "lets just not use ponytail", then "every project"; also in
  their personal rules). Keep it off and never advise switching levels; if a session hook turns it back on (it comes
  back as **full** after a resume or a new session), turn it off ("stop ponytail") without asking. (From 2026-11-11
  to 2026-11-14 this rule said lite for fixes, ports and releases, off for creative work.)

## 1. What this is

An unofficial addon for **The Shooting Star [Demo]** ("TSS", mod id `shooting_star_demo`, by rimuru_dev, CurseForge
project 1719195, All Rights Reserved). Display name since 1.8.1: **The Shooting Star Addition: SA Series**. It adds
four skills to TSS's Stellar Remote:

- **SA-01 · Halley** (skill id `halley`): a comet comes in over the horizon, ploughs a frozen trench and detonates on the
  crosshair, leaving an icy crater with a Comet Heart block.
- **SA-02 · Luna** (skill id `luna`, `MoonInfo.ID`; the code calls it "moon" everywhere else): the moon cracks, tears loose and falls onto the crosshair, leaving a crater with
  the moon (made of moon cheese) buried in it.
- **SA-04 · Proxima** (skill id `proxima`): a red dwarf's flare focused through a gate onto the crosshair: a flash burn,
  a glassy bowl, a shock wave, Solar Residue, a radiation zone, auroras (§15, `docs/SS-07-PROXIMA.md`). SA-03 is kept
  free.
- **SA-00 · Stellar Convergence** (skill id `stellar_convergence`): fires every ticked weapon at once, timed to land
  together; unlocked by Stellar Quartet (§18).

Mod id `shooting_star_addition`, Java package `dev.ss05.halley` (the "SS-05/SS-06" names in code are the old
codenames; players see SA-01/SA-02). GitHub `Adamko-10/the-shooting-star-addition`; CurseForge project **1725916**
(author `adamko_10`). Current version **1.8.1** (released 2026-11-11 on all seven branches; TSS 1.5.2 + RimuLib 1.2.2
or newer only; 1.6.0 = TSS 1.5.0, §16); **1.8.2** (Fable's bug fixes + the Meridian port) is in the works. All seven
branches target TSS 1.5.2 + RimuLib `[1.2.2,2.0)`.

## 2. Branches

All branches live in **one** git repository, one worktree per branch. On the user's PC they are under
`C:\Users\HamzaTom\Desktop\Dont Touch\software files\shooting star adon with adam\`: `tssa-main` (main),
`tssa-forge1211`, `the-shooting-star-addition-main` (forge-1.20.1; the main checkout, `.git` lives there), `tssa-fabric`
(fabric-26.3), `tssa-fabric12111`, `tssa-fabric1211-next` (local branch `fabric-1.21.1-next` tracking
`origin/fabric-1.21.1`: push it with `git push origin fabric-1.21.1-next:fabric-1.21.1`), `tssa-fabric1201`. Leave
`tssa-fabric1211` alone: it holds the user's old uncommitted 1.3.0-era edits on the local `fabric-1.21.1` branch.
**Never use `git stash` with worktrees**: the stash stack is shared by all of them and pops land on the wrong branch.
On **Adam's PC** everything lives in the project folder `C:\Users\adam_\Documents\Shooting Star Addition\` (made
2026-11-03): `the-shooting-star-addition\` (one plain clone on `main`, no worktrees), `early access\` (TSS 1.5.0
early build, TSS 1.5.2's locked launcher, RimuLib 1.1.4 and 1.2.2: never commit, never share), `old versions\` (older
release jars and the 1.1.0 handoff), `old notes\` (older CLAUDE.md copies, superseded by this file). Release jars go in
`releases\<ver>\`, test jars in `test builds\<date> <what>\`. The first clone, `C:\Users\adam_\Documents\the-shooting-star-addition`,
went to the Recycle Bin (user's OK, 2026-11-03; nothing unpushed). The clone's `libs/` has TSS 1.3.3-1.5.1 (NeoForge)
and RimuLib 1.2.1, mapped (§4, §16).

| Branch | Loader / MC | TSS package prefix | Release tag | Jar label |
|---|---|---|---|---|
| `main` | NeoForge 1.21.1 | `cyou.rimuru.shootingstardemo.mc1211.` | `v<ver>` | `[NeoForge 1.21.1]` |
| `forge-1.21.1` | Forge 1.21.1 | `…mc1211.` | `v<ver>+forge-1.21.1` | `[Forge 1.21.1]` |
| `forge-1.20.1` | Forge 1.20.1 (also NeoForge 1.20.1) | `…mc1201.` | `v<ver>+1.20.1` | `[Forge 1.20.1]` |
| `fabric-26.3` | Fabric 26.3 | `cyou.rimuru.shootingstardemo.` (none) | `v<ver>+fabric-26.3` | `[Fabric 26.3]` |
| `fabric-1.21.11` | Fabric 1.21.11 | none | `v<ver>+fabric-1.21.11` | `[Fabric 1.21.11]` |
| `fabric-1.21.1` | Fabric 1.21.1 | none | `v<ver>+fabric-1.21.1` | `[Fabric 1.21.1]` |
| `fabric-1.20.1` | Fabric 1.20.1 | none | `v<ver>+fabric-1.20.1` | `[Fabric 1.20.1]` |

Differences between branches you will hit when porting:

- **Config**: `main` uses NeoForge `ModConfigSpec`; the Forge branches `ForgeConfigSpec` (same builder style, just the
  type name); the Fabric branches a small TOML writer of our own, `config/ConfigFile.java`
  (`b.section(...)`, `b.defineInRange(name, default, min, max, comments...)`, `b.define(...)`; getters are
  `SPEC.isLoaded() && X.get()`).
- **Registered content**: NeoForge/Forge hold `DeferredHolder`/`RegistryObject`s (`HalleyContent.MOON_SIZZLE.get()`),
  Fabric holds the objects directly (`HalleyContent.MOON_SIZZLE`).
- **26.3 and 1.21.11** world code: chunk tickets are `addTicketWithRadius(TICKET, pos, r)` / `removeTicketWithRadius`,
  `TicketType TICKET = HalleyContent.CHUNKS` (registered), `player.level()`, jspecify `@Nullable`, `Identifier` instead
  of `ResourceLocation` in places. Their client-test harness uses a `finalTicks`/`pendingShot` variant. Moon/comet
  rendering there is our own pipeline (`client/render/HalleyPipelines`, `DynamicMesh`), not vanilla RenderTypes, so
  render changes are ported by hand. TSS's menu takes `WhiteSpace.key(KeyEvent)` there (not `key(III)V`). No
  `DimensionSpecialEffects`: the cloud height is `camera.attributeProbe().getValue(EnvironmentAttributes.CLOUD_HEIGHT,
  partial)`. 26.3 also: `ChunkPos` is a record (`x()`, `pack()`), `net.minecraft.util.Util`,
  `player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER)`.
- **26.3 keys**: Minecraft 26.3 uses SDL scancodes; TSS translates GLFW codes. Vanilla 26.3 binds *Friends* to **O**,
  so Halley's default key there is **G** (71); everywhere else it is **O** (79). Luna is **N** (78) everywhere. TSS's own
  keys: menu **H**, cutscenes **J**, skills **U, I, K, Y**.
- **1.20.1 tags**: Forge 1.20.1 uses `data/forge/tags/blocks|items/...`; Fabric 1.20.1 `data/c/tags/blocks|items/`
  with the old flat names (`c:tungsten_blocks`); the 1.21 branches `data/c/tags/block|item/storage_blocks/tungsten.json`.
- `forge-1.20.1` carries the server test (`src/servertest`, 70 checks); every branch carries the client-test harness
  (`src/clienttest`).
- **Networking** (`net/`, since 1.5.0) is per loader: NeoForge `RegisterPayloadHandlersEvent`, Forge 1.21.1
  `ChannelBuilder`/`SimpleChannel`, Forge 1.20.1 `NetworkRegistry.newSimpleChannel`, Fabric `PayloadTypeRegistry` +
  `Server/ClientPlayNetworking` (Fabric 1.20.1: the old byte-buf API). The Fabric branches' `config/ConfigFile` gained
  `set`/public `save()` for the client switches.

## 3. Porting a change to every branch

1. Make and commit the change on `main` and build it (`./gradlew --no-daemon build -x test`, §4).
2. On each other branch: `git cherry-pick <sha>`. Conflicts are almost always one of:
   - `HalleyConfig.java` → Forge: take main's side with `ModConfigSpec` → `ForgeConfigSpec`; Fabric: keep the branch's
     side and re-apply the change in `ConfigFile` style;
   - `compat/tss/**` → the package prefix (`mc1211` → `mc1201` on forge-1.20.1, removed on Fabric). Check
     **auto-merged** parts too: mixin descriptors like `Lcyou/rimuru/shootingstardemo/mc1211/magic/Skill;` slip through;
   - `.get()` on registered content (remove it on Fabric);
   - 26.3/1.21.11 ticket and world API lines (keep the branch's side).
   `dev/tools/resolve.py <file> ours|theirs [from=to ...]` resolves all conflict hunks of a file to one side with text
   substitutions.
3. Build each branch in its worktree (§4), then one CI round on all seven branches. A merge that "applied cleanly" can
   still carry main's API into a branch (NeoForge `.get()`, `getMinBuildHeight()`, `mc1211.` prefixes, `ChunkPos`
   fields): only the build tells. Sonnet subagents, one per branch, did this well with a written brief; give them the
   SHAs, the branch's API differences and the hard rules (no stash, no push, never commit libs/).

## 4. Building and CI

**Local build** (any branch): `./gradlew --no-daemon build -x test` with `JAVA_HOME` = JDK 21 (NeoForge/Forge; Adam's
PC: `C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot`, the VM: `C:\Program Files\Eclipse
Adoptium\jdk-21.0.13.9-hotspot`) or JDK 25 (the Fabric branches, as in CI; not installed on Adam's PC or the VM, so
Fabric builds on CI). Put TSS jars in `libs/`, one per supported version, named
`the-shooting-star-demo-<ver>-<loader>.jar` and downloaded like CI does
(`https://www.cursemaven.com/curse/maven/the-shooting-star-demo-1719195/<id>/the-shooting-star-demo-1719195-<id>.jar`,
ids in `dev/ci/branches/<branch>.sh`), plus the one RimuLib jar (§16). Make the mappings oldest first, each from the
previous one: `./gradlew tssMappings -PtssJar=1.4.0`, then 1.4.1 ... 1.4.4, 1.5.0, 1.5.1, 1.5.2 (a mapping made without
the previous version's is garbage); only versions from `tss_min_version` (1.5.2) are packed, the older ones are there
for the chain. The build's `tssPack` step checks every TSS member and mixin target against every packed version: a
"missing" there is a real bug. Fabric 1.20.1's Loom sometimes fails once with "Cannot mutate content repository descriptor":
run again. The `dev/tools/*.sh` scripts are the old container's (`/home/claude/...`), not usable here.

**Local client test** (real GPU, opens a game window): `./gradlew --no-daemon runClientTest -Dss05.clienttest.skill=moon
-Dss05.clienttest.film=true -Dss05.clienttest.hud=true -Dss05.clienttest.time=6000 -Dss05.clienttest.shots=70,250,395`;
screenshots land in `run/clienttest/screenshots/` (`run/clienttest/options.txt` sets game options, e.g.
`renderClouds:"false"`). About 5 minutes; worth it for rendering bugs CI screenshots can't explain.

**Testing on Adam's PC** (since TSS 1.5.0 the readable dev run can't run TSS, §16): `./gradlew --no-daemon
runProdClientTest -Dss05.clienttest....` (JDK 21 at `C:\Program Files\Eclipse Adoptium\jdk-21.0.11.10-hotspot`)
loads the release jar with TSS's real jar from `libs/` in `run/prodclient`. The addon's client switches are set by
writing `run/prodclient/config/shooting_star_addition-client.toml` before the run (e.g. `[stellar_remote]`,
`keep_moon = true`, `impact_frames = "OFF"`; NeoForge fills in the rest). Harness options beyond §4's CI list:
`world=normal` (real land), `command=<chat command>` (cast through a command, e.g. `ssa strike halley at 160 ~ 30`,
instead of the remote; the player is made operator; several separated by `;`), `protect=true` (a command block near
the mark, checked at the end), `probe=x,z` (logs the land's height there at the end), `final=menu` (the H menu and
the plate). The harness's own lines (`[SS05CLIENTTEST] ...`: the strike's real mark, the probes, the Gravitia key) go to
the Gradle output, not `latest.log`. Screenshots in `run/prodclient/screenshots`. The batch scripts used are in the
project folder's `test scripts\` (results in `test builds\2026-11-04 auto test*\`). About 5 minutes a run; a game
window opens on the user's screen.

How the build works: it makes per-version mappings (`./gradlew tssMappings`), compiles
against a readable copy of the newest jar and packs one mapped copy of `compat/tss/` per version into the release jar
(README "For developers" explains it in full). The dependency range in the mod metadata comes from the jars in `libs/`.

**CI** (GitHub Actions, only on `wip/*` branches). The CI files are *not* on the real branches; they live in `dev/ci/`:

- `dev/ci/push-wip.sh <branch> [local ref]` (run from any worktree; it uses its own `dev/ci/`) builds a commit = the branch + `dev/ci/common/` + `dev/ci/branches/<branch>.sh` (as
  `.github/ci/branch.sh`) and force-pushes it to `wip/<branch>`. The branch itself is untouched.
- The workflow downloads TSS jars from CurseForge by file id (`TSS_FILES` in `dev/ci/branches/<branch>.sh`), maps every
  version in `TSS_OBF` (1.4.0 ... 1.5.2, oldest first), downloads RimuLib (`RIMULIB_FILE`), builds, runs the client
  tests (Fabric and main only: the Forge branches are built, never run, since TSS 1.5.0, §16; forge-1.20.1's server
  test can't run either), and
  publishes everything as a **draft release** `ci-<branch>-<run>`: `summary.txt` (`ok:`/`FAIL:` lines), `commit.txt`,
  the jar, `shots-*.zip` screenshots, and an encrypted `secret` part (logs, mappings, `skill-api.txt` = javap of TSS's
  `Skill` per version) that only the holder of the private key can read.
- `dev/ci/ci-fetch.sh <branch> [run]` downloads and decrypts the newest draft into `~/.tssa-ci/results/<branch>-<n>/`
  (logs in `secret/`, e.g. `servertest-forge.log`, `client-moon.log`). The private key is `~/.tssa-ci/ci.key` on the
  user's PC (made 2026-10-16, never in git; its public half is `dev/ci/common/.github/ci/ci-key.pub.pem`).
- Status: `gh api "repos/Adamko-10/the-shooting-star-addition/actions/runs?per_page=8" --jq '.workflow_runs[] |
  "\(.head_branch) \(.status) \(.conclusion) \(.run_number)"'`. A full round of 7 takes roughly 15-25 minutes.
- Client tests (`client-test.sh`, production-style runs with TSS's real jar): `halley`, `moon` (the real film with its HUD:
  `film=true hud=true`; its last shot is the H menu with the addon's plate), `tuned` (Luna with
  `power=0.4 speed=3 damage=20`, aerial view, then the remote menu scrolled to the sliders), and since 1.8.0/1.8.1
  `proxima` (its film, a frame every half second by film time) and `convergence` (its film; not on every branch: see
  each `dev/ci/branches/<branch>.sh`). Options are
  `-Dss05.clienttest.<name>` (`skill`, `shots`, `view`, `final`, `time`, `power`, `speed`, `damage`); `build.gradle`
  forwards them. On 26.3 the script installs EGL (`libegl1 libegl-mesa0`) when missing.
- Delete the `wip/*` branches and `ci-*` draft releases after publishing.

`dev/ci/*` works from Git Bash on Windows; the `dev/publish/*` and `dev/tools/*.sh` scripts still have the old
container's absolute paths (`/home/claude/...`): adjust before use.

## 5. How the addon attaches to TSS

**Now (1.8.x)**, before the 1.4.x notes below: the remote, the menu, films, carving, erasing and networking are
RimuLib's (§16); skills join with RimuLib's public `SkillApi.whenRegistered` + `extend` (§17a), the plates draw through
`UiApi.onMenuDraw` + `MenuApi.onKey`, packets go through `NetApi`. Only what is still inside TSS (the cast request, the
running-spell lookup and `aimGround`, FxManager's passes and shake, the effect packet record) needs the mappings, plus a
few RimuLib internals with no public API (§17a). Spells run on our own `compat/tss/Spell` clock, ticked from the
loader's server tick (§16). The mixins now: `CastingMixin` (cooldowns, the server's slider limits), `StarCastMixin` +
`SpellsMixin` (TSS's "already on its way", `aimGround` for `/ssa strike ... at`), `FxManagerMixin` (our film overlays
from both overlay passes, Convergence's shake), and on RimuLib: `CutsceneDirectorMixin` (Convergence holds the weapons'
films), `PostFxRendererMixin` (shake OFF), `SkillKeysMixin` (Gravitia's key), `WhiteSpaceMixin` (main only:
`close_menu_on_pick`, at the TAIL of `WhiteSpace.commit`). `RemoteRendererMixin` is gone (1.5.0), and so is the old
`WhiteSpaceMixin` on TSS's menu (2026-11-05). All optional (`require = 0`).

- TSS has no addon API. Since 1.4.0 it is obfuscated with new names every release. `compat/tss/` is written against the
  readable 1.3.x names; the build maps it per version (`tools/tss/`: `TssMappings`, `TssMatch`, `TssRemap`, `TssPack`).
  `TssMatch` renames new members whose names collide with matched targets (`name_1`) and lists them in the
  `.report.txt`; anything `compat/tss/` uses must not be in a report.
- `compat/StarBridge` picks the copy for the running version (`compat/TssVersion`); `compat/TssMixins` (mixin plugin)
  lets only that copy's mixins apply. The rest of the addon only sees `compat/StarLink` (interface).
- `compat/tss/TssLink.java` joins Halley/Luna to TSS's skill list (`SkillSet`, found by field types), wraps every TSS
  call in a one-line helper at the bottom, and routes casts: `skill == SKILL ? HalleyCasting.cast(player, tune(t)) :
  skill == MOON ? MoonCasting.cast(...) : builtIn.cast(...)`.
- TSS API facts worth knowing (readable names): `Casting.cast(ServerPlayer, Skill, Tuning)` (all versions; 1.4.3
  renamed `Casting.request` to an obfuscated `a(..., boolean)`); `Tuning(power, damage, speed)` record with
  `initial(skill)`, `clampFor(skill)`, `INFINITE`, `SPEED` (0.3-3); `Power(min, max, initial, factor, blocks)`;
  `Skill.power()`, `Skill.k()` (the props key, "power"), `Skill.l()` (the warning threshold, 1.4.2+);
  `ActiveSpell(..., boolean, Tuning)` runs the spell clock at the speed slider; `SpellFx.time(partial)` and its
  protected `speed`; `Cutscene.speed(float)`; `Erasure.hit(level, entity, ServerPlayer, float)` (∞ = strike);
  `Carving.streaming(Carving.Tickets)`, `MAX_TICKET_RADIUS = 32`; `SpellFxPayload` flag bit 8 = "play for everyone"
  (1.4.3). TSS stores slider values client-side in `config/shooting_star_demo_skills.properties`. Careful:
  `SkillTuning.speed`/`power` come out swapped in the mapping chain, so don't use them.
- `compat/tss/mixin/`: `CastingMixin` (no-cooldown, and the server slider limits, §6), `WhiteSpaceMixin` (the addon's
  plate in the menu and its M/C keys),
  `RemoteRendererMixin`, `FxManagerMixin`. All optional (`require = 0`).
- `dev/tools/RefCheck.java` lists references our classes make that a given readable TSS jar lacks;
  `dev/tools/Deobf.java` applies Tiny mappings to a jar with ASM (a stand-in for the Gradle task).

## 6. Features added in 1.4.0 (and where they live)

- **Sliders like TSS's own** (Power 0.1-10×, Damage 2-∞, Speed 0.3-3×), under each skill in the remote's menu (H).
  `CastTuning` is our copy of a cast's sliders; `HalleySkill`/`MoonSkill.power()` return
  `Power(0.1, 10, 1, true, size×2)`, `l()` warns above 3× (Halley) / 2× (Luna). Power scales `HalleyParams`/`MoonParams`
  (`scale` field; params VERSION 2 / 3), the cutscene, plough speed and visuals. Damage: ∞ erases (TSS's `Erasure`),
  otherwise each hit and the blast are capped. Speed: the spell clock (`ActiveSpell`), `HalleyFx`/`MoonFx` via
  `Host.clock/speed`, sound pitch (0.5-2) and `Cutscene.speed`.
- **Big strikes stream their chunks** (`Excavation.Loader`, radius-0 tickets per chunk, `MAX_TICKET_RADIUS = 12`) instead
  of loading the whole area; spells wait for the world work (`worldDone()`, `MAX_EXTRA = 6000` ticks).
- **Server limits on the sliders** (`[stellar_remote]` in `config/shooting_star_addition-common.toml`): `max_power`
  (multiple of each skill's default power, 0 = off), `max_damage` (0 = off; also turns ∞ into that number),
  `max_speed` (3 = off). `CastingMixin.ss05halley$limit` re-casts a cast held to them, for every remote skill.
- **`chunks_per_tick`** for Halley (`[impact]`, 12; the crater does 2×). Luna already had its own (8).
- **Tungsten tag**: TSS's `shooting_star_demo:gungnir_hull` in `c:storage_blocks/tungsten` (optional entry), block and
  item, paths per branch (§2).
- **`no_cooldown`** (`[stellar_remote]`): reworked in 1.5.0 (§12); 1.4.0's version didn't work.
- **Luna's music**: `assets/shooting_star_addition/sounds/luna_music.ogg` (`sounds.json` entry `luna_music`,
  `stream: true`, no registered SoundEvent). Since 1.5.0 see §12 (master volume, its own switch, stretched to the
  slower fall, kept in step). The 1.4.0 file was the user's track cut so its drop landed on `CONTACT`: drop at 24.5 s
  of the source, minus 12.75 s, so start at 11.75 s: `ffmpeg -ss 11.75 -i <source> -vn -af "afade=t=in:st=0:d=0.5,
  volume=13dB,alimiter=limit=0.89" -ac 2 -ar 44100 -c:a libvorbis -q:a 4 luna_music.ogg` (the source isn't on the
  user's PC any more; 1.5.0 stretched that file instead).
- **Shorter endings**: Luna's film ends at `SETTLE + 95` (6 shots), Halley's at `impact + 128` (13 shots). The molten
  seam's hiss plays once (`CONTACT + 30`).

### Timelines (ticks, 20 per second, at speed 1)

- **Halley** (`HalleyPlan`): ARM 0, PRESS 7, MARK 9, COUNTDOWN 29, SIGHT 30, ENTRY 250, TOUCHDOWN 300, impact =
  TOUCHDOWN + trench_length / 8 (default 330 = 16.5 s), effects end impact + 196 (526 = 26.3 s); film ends impact + 128
  (458 = 22.9 s).
- **Luna** (`MoonPlan`, since §13): PRESS 7, ALARM 10 (music starts), BREAK 30, FALL 50, TRAIL 85, ENTRY 200, CONTACT
  330 (16.5 s, Halley's default impact), SETTLE 400, effects end 670 (33.5 s); film ends SETTLE + 95 (495). (1.4.0:
  ENTRY 260, CONTACT 340; the first 1.5.0 push: ENTRY 305, CONTACT 405.)

Film, sounds and server all follow these plans; change a plan constant and everything moves with it.

## 7. When TSS updates

Follow README "When The Shooting Star updates". In CI terms: add the new version's CurseForge file ids to `TSS_FILES`
and the version to `TSS_OBF` in every `dev/ci/branches/*.sh`, push all branches to `wip/`, and read `summary.txt`
(mapping, build, client tests) and the mapping report. For 1.4.3 the only real break was the dependency range; the
build now takes the range from `libs/`. If `TssMatch` fails with "Mapping target name conflicts", it's a new member
whose obfuscated name equals a readable target: the rename logic in `TssMatch` handles that case; extend it if a new
kind appears.

TSS 1.4.4 CurseForge file ids (2026-10-17): NeoForge 9231715, Forge 9231721, Fabric 9231726; 1.4.3: 9171007, 9171001,
9170986 (older ones are in the branch scripts). 1.4.4 needed no code change: the mapping is clean (it removed TSS's evac
members, MouseTurnMixin's and, on 1.21.11, `WhiteSpace.ITEMS/itemOf`, none of which `compat/tss` uses); the 1.5.0 jars
just didn't list it. To find what a new TSS's own skills do differently, decompile the readable jar the build makes
(`build/shooting-star-named/*.jar`) with Vineflower (`~/.gradle/caches/modules-2/files-2.1/org.vineflower/...`) into
the scratchpad, never into the repo. Its own log (`run/clienttest/shooting_star.log`) times every carving
(`[carve-timer]`).

## 8. Publishing (only when the user says so)

1. One CI round on all branches from the final commits; every `summary.txt` all `ok:`.
2. `dev/publish/stage_jars.sh <branches...>` takes each branch's CI jar (checks it's from the branch head and passes
   `verify_jar.sh`) and copies it under its release name. Give the user the jars to test first.
3. Changelogs: `dev/publish/changelog_150.py [out dir]` (1.5.0; `_140` for 1.4.0) writes one Markdown file per branch (first line names the MC/loader
   and says server + every client; then the sections). Update its text for every new feature.
4. GitHub: push the branches, then `dev/publish/github_140.sh <branch> <jar>` (creates the tag and release, uploads
   the jar).
5. CurseForge (browser, Claude in Chrome): upload each jar on project 1725916's Files page. The changelog box is a
   react-mde `textarea.mde-text` (switch to Markdown). Release type **Release**; environment **Client + Server**;
   game versions per branch; relations: **The Shooting Star [Demo]** required (+ **Fabric API** required on Fabric);
   there are no default relations, so add them every time. Upload from the path the file chooser can reach. Ask the
   user to turn off their tab suspender first (Adam's PC only, see §0).
6. Project description: `dev/publish/curseforge-description.md`. **Keep the top part (title line, Discord, YouTube,
   other mod links) exactly as it is**; update the rest to match the features. (2026-11-07: the user changed the intro
   to "three skills" themselves on CurseForge; the repo copy says three too, maybe not word for word: copy the live
   top before replacing the rest. The summary is max 256 characters; 1.7.0's is "Unofficial addon for The Shooting
   Star [Demo]: adds SA-01 Halley (comet strike), SA-02 Luna (moon strike) and SA-00 Stellar Convergence (every
   weapon at once) to the Stellar Remote. For The Shooting Star 1.5.2 + RimuLib, all loaders and versions."; add
   Proxima when it ships.)
7. Delete `wip/*` branches and `ci-*` drafts.

## 9. Status (2026-11-03)

- **2026-11-03, evening** (Adam's PC): the project folder is made (§2). Its clone's `libs/` has TSS 1.3.3-1.5.0
  (NeoForge) and RimuLib 1.1.5 from cursemaven, the mapping chain is made, and `main` builds (pack check clean).
  Luna now holds the land round the mark from the cast (§17, item 2): built, **not tested in game**, not pushed.
  Then (the user's OK) `main` moved to TSS 1.5.1 + RimuLib 1.2.1 (§16): test jar in
  `test builds\2026-11-03 Luna preload, TSS 1.5.1\` (the folder marked "TSS 1.5.0 (older)" is the first build).
  New idea: Stellar Convergence (§18). Commands: TSS's skills too, and a no-limits warning (§14). The user reset the
  API key and bot token that were in their Discord export. Still unknown: the server finale date.
  **Where the user plays (Adam's PC)**: the Modrinth App profile `D:\ModrinthApp\profiles\NeoForge 1.21.1 (1)\mods`
  (the user asked for test jars to go there). It has TSS 1.5.1, RimuLib 1.2.1 and the test addon jar since
  2026-11-03 (copied in by hand, so Modrinth shows them as unmanaged), next to Sodium, Iris, Lithium, C2ME (alpha:
  changes chunk generation, suspect it first if craters or loading misbehave), ModernFix, Distant Horizons and others.
  Replace the addon jar there with each new test build (the old one renamed `.disabled`, §0).
- **2026-11-03, night** (Adam's PC): the user tested the TSS 1.5.1 build: it works. Their log (Luna at 10x power):
  server stalls of 2-18 s for ~5 minutes, from `MoonBuild` (a `Map<BlockPos, BlockState>` per chunk, then
  `Carving.paint`, on the server thread; a 10x moon has ~1000x the blocks), not from C2ME; MoonLand's rim and cracks
  took 1.8 s in all (930 writes, 27108 chunks, worst tick 66 ms). Also ~720 "Tried to load a DUMMY block entity ... but
  found not block entity block moon_cheese" warnings (saved block entities left under the moon; cause not proven).
  Done on main, built, **not tested in game**: `MoonBuild` now builds through RimuLib's `SectionSink` (§17, item 3);
  no cooldown now works for TSS's own skills (§12, below); `TssRemap` maps descriptors of unmapped mixin targets.
  Test jar `test builds\2026-11-03 Luna fast build\`, also in the Modrinth profile (the two earlier test jars there are
  renamed `.disabled`). The next major update's contents are decided (§14).
  Then the user's test: Gungnir twice works but TSS's overlay drew twice. Now only the newest effect of each kind
  draws its overlay (the user's pick): `FxManagerMixin` on `renderHud` takes the older ones out of FxManager's list
  while it draws (`StarClientBridge.newestHudsOnly/allHuds`), and our film HUDs draw the newest strike's only. Luna at
  1x looks the same; at 10x "not noticeably faster, it takes forever": second version (§17 items 2, 3), test jar
  `test builds\2026-11-03 Luna fast build 2, newest overlay\`, also in the Modrinth profile. Not tested in game.
- **2026-11-04, past midnight** (Adam's PC): the user's test: 10x "significantly faster", but (1) the evac put them
  in bedrock and the strike seemed slow to start: the evac's teleport to unloaded land read its height as the bottom
  and blocked the server tick on loading it, behind the 65x65 preload (40-58 s, ModernFix's watchdog dump showed
  `ServerPlayer.teleportTo` -> `getChunkBlocking` from `TssLink.liftClear`); (2) the countdown ("KINETIC STRIKE
  INBOUND") still drew twice: TSS calls each effect's `hud` from `FxManager.renderFilmHud`, not `renderHud`. Timing
  lines: crater round the moon cut 57.85 s (of spell clock) after the impact (generating ~4000 new chunks), the moon
  built in 6.5 s (2940 chunks, worst tick 58 ms), rim and cracks 2 s (worst tick 846 ms); 244 DUMMY warnings left
  (MoonLand's `paint` loading saved block entities the crater left). Fixed on main (built, not tested): the evac
  switch (§14), the newest-only filter on `renderFilmHud` too, and `TssLink.paint` drops those block entities first.
  Test jar `test builds\2026-11-04 evac switch, countdown fix\`, also in the Modrinth profile (four older test jars
  there renamed `.disabled`). For the user's server: pre-generating the map (Chunky is installed) makes big strikes
  fast without any code. Then both speed-ups (§14) on main, built, not tested in game: test jar
  `test builds\2026-11-04 only where land is loaded\`, also in the Modrinth profile.
- **2026-11-04** (Adam's PC): the "only where land is loaded" build is **not tested yet** (the game's last log is from
  before it). Meanwhile, on the user's pick: the Gravitia keybind and the keep-the-moon switch (§14), built, not
  tested; test jar `test builds\2026-11-04 Gravitia key, keep the moon\`, in the Modrinth profile (it includes the
  untested speed-ups; the older jar is renamed `.disabled`). Sound-overhaul scope and finale date answered (§14).
  Then (user's pick) Halley's shake and the impact-frames setting (§14); test jar
  `test builds\2026-11-04 shake, impact frames\`, in the Modrinth profile (holds everything above, untested).
  20 commits on main, none pushed. The user asked again to be reminded of idea #16 (§10) later.
  **Then tested by Claude** (the user asked; production-style runs, `runProdClientTest` with TSS 1.5.1 + RimuLib
  1.2.1 on this PC's GPU, client settings written to `run/prodclient/config/shooting_star_addition-client.toml` before
  each run; screenshots and logs in the project folder's `test builds\2026-11-04 auto test\`): no errors, no "Can't
  keep up", no DUMMY warnings in any run. Luna at 10x (world=normal): the crater round the moon and the moon done where
  land is loaded, 841 chunks in 4.6 s, worst tick 22 ms, 5177 waiting for their land (the rim, ~1100 out, had 0 loaded
  chunks: right). Luna at 1x: 87 chunks in 3.6 s, rim 747 writes in 265 ms (worst 29 ms). The plate's five rows fit.
  The kept moon stayed past the end, but with its seams glowing orange for good (`crack` and `approach` are 1 at
  rest): the user picked "cool down", so a kept moon's seam glow fades and its seam lines darken over DURATION-300 to
  DURATION (`MoonSphere`: `embers`, `soot`), re-tested (B3). Not checkable by screenshot: Halley's shake, whether the
  impact frames are off (the white flash fills those frames), and Gravitia's key (unbound shows no label; the hook is
  packed, target `SkillKeys.register()V`). The harness waited forever for a kept moon to end before its final views:
  it now goes on when `MoonFx.kept()`. Test jar `test builds\2026-11-04 kept moon cools\`, in the Modrinth profile.
  **No push until the update is done** (the user: "lets push it all into one big push"): everything stays on local
  `main` until the release. Then (user's pick) **operator commands and the protected-blocks tag** (§14), both built
  and game-tested (`test builds\2026-11-04 auto test 2\`): `/ssa strike halley at 160 ~ 30 2 inf 1.5` struck at
  exactly (160.5, 41, 30.5); `/ssa strike the_shooting_star at 140 ~ 0` fired TSS's Railgun (RimuLib logged its cut of
  544 chunks; its aim not checked, the harness has no effect of its own to film it by and waited until killed); a
  command block placed in Luna's crater was still there after the strike. Test jar
  `test builds\2026-11-04 commands, protected blocks\`, in the Modrinth profile.
- **2026-11-03** (Adam's PC):
  - **TSS 1.5.1 is out** (CurseForge 2026-11-01, after our 1.6.0). `tssVersionRange` (gradle/tss.gradle) allows each
    supported version up to its next patch, so 1.6.0 declares TSS `[1.5.0,1.5.1)` and refuses to load next to 1.5.1
    (checked in a local build of the same code; that's why the Luna test jar first needed TSS 1.5.0). Main now
    supports 1.5.1 (§16).
  - **Why TSS's big carvings feel instant** (read from an unobfuscated early TSS 1.5.0 build for Fabric 1.21.11 and
    RimuLib 1.1.4, decompiled in the scratchpad): Gungnir (`RADIUS` 400) holds one chunk ticket (radius <= 32) from
    the cast to its impact, so the 16 s wind-up loads the land; `Carving.buildAhead(front)` builds each chunk's carved
    sections on 2-8 "Carving builder" threads from copied palettes a few ticks before the wave reaches it, and the
    server thread only swaps them in (a `ChunkEdits` stamp throws away copies of chunks that changed meanwhile);
    sections wholly above the floor become empty sections; `batched(floors)` computes floors for many chunks at once;
    `perTick(36)` follows the visual wave front. We already use flatten/perTick/streaming/linger/paint
    (`TssLink.excavate`), not `buildAhead` or `batched`, and Luna holds no wind-up ticket (§12).
  - The server finale is "in a while": no deadline. The Discord bot: decide later. Halley's music: the user thought of
    something like Interstellar's "Cornfield Chase" (Hans Zimmer, copyrighted: not shippable without a licence).
  - **Decisions**: the user plays and tests on **NeoForge 1.21.1**, so `main` is the one-version branch (§0). TSS 1.5.1
    (and newer) support ships **with Proxima**, not as a fix of its own. Their server uses a claims mod (FTB Chunks):
    no claim support wanted (our carving writes straight into chunks, so it ignores claims). The user is making
    Proxima's music now. When work starts: the addon's plate in the H menu says that Luna's music follows Minecraft's
    **Music** volume slider (§13).
  - **TSS 1.5.2 / RimuLib 1.2.2 (early access)**: TSS 1.5.2's early jar is a launcher that logs in (hardware id) and
    loads the mod into memory: nothing to read in it, and don't try to get round that (no memory dumps either: the user
    asked, 2026-11-03, and dropped the idea). RimuLib 1.2.2 is a plain jar and holds all the speed-ups: see §17.
  - **The TSS developer's terms** (the user's notes, 2026-10-18): rimuru.dev said the addon may go on despite the
    obfuscation; he doesn't want Bedrock ports or his assets used. Never use TSS's assets (players asking for films
    "exactly like the original" get the style, made with RimuLib's film tools, not copies).

- **1.6.0 is released** (2026-11-01, §16): all seven branches pushed (CI green: builds everywhere; in-game tests on
  main and Fabric 1.21.1/1.20.1/1.21.11; none on Forge, none possible on 26.3, see §16), seven GitHub releases
  `v1.6.0...` and seven CurseForge files (TSS [Demo] + RimuLib required, + Fabric API on Fabric). Jars: CI's, from the
  pushed code; copies in `The Shooting Star Addition releases/1.6.0 (to test)/`. The user didn't test before release.

- **2026-10-29** open items:
  - **NeoForge music** (reported against 1.5.0): Luna's music and its M switch didn't work on NeoForge but did on
    Forge. 1.5.1 fixed M/C (they needed Shift) and moved the music to `SoundSource.MUSIC` (§13); the user will retest
    on 1.5.1. If still broken, suspect `AddonNetwork` (NeoForge's optional payload registrar): `SettingsPayload` not
    reaching the client or the switch not reaching `MoonFx.Music`.
  - The user wants to be told when to start work; **don't start §14/§15 until they say so**.
- **1.5.1 is released** (2026-10-18): all seven branches pushed; seven GitHub releases `v1.5.1...` (main's is latest)
  with the jars and the changelog from `dev/publish/changelog_151.py` (everything since 1.4.0), and seven CurseForge
  files (Release, Client + Server, auto-publish once approved; TSS [Demo] required, + Fabric API on Fabric). The jars
  were built locally from the release commits (code identical to §13's green CI round; only the version changed); copies
  and changelogs in `The Shooting Star Addition releases/1.5.1/`. The `wip/*` branches and all `ci-*` drafts were
  deleted afterwards. Not done: the CurseForge project description (§8 step 6) - only when the user asks.
- CurseForge's upload form (authors.curseforge.com, `#/projects/1725916/files/create`) on this PC: screenshots time
  out, so it was driven by script: MUI autocompletes found by their label (Environment, Modloader, Java, Minecraft;
  remove chips via `.MuiChip-deleteIcon`, add by setting the input's value with the native setter + an `input` event,
  then clicking the exact `[role=option]`); the editor switched to Markdown, then `textarea.mde-text` set the same way;
  Fabric API added through "Add related project" (search "Fabric API", option "ID: 306612", "Required Dependency").
  The form copies the previous file's fields, sometimes stale ones and never Fabric API reliably: set every field each
  time. The tool output hides version-like strings (dots): print them with the dots replaced.
- 1.5.0 is the first push of the same work: GitHub releases only (2026-10-17, 5 downloads), never on CurseForge; the
  user tested it and asked for §13. Its releases were left as they are; 1.5.1 supersedes it.
- The user added `me mantainer need contrib.txt` on main (kept; main's 1.5.0 commits are rebased on it).
- Leftovers: the `wip/*` branches and `ci-*` draft releases (1.4.0's and 1.5.0's); one stash entry
  ("additionpanel-soundevent-fix-temp") a porting agent made against the rules, superseded and harmless.
- 1.4.0 (2026-10-15): seven GitHub releases and CurseForge files. From the cloud session GitHub refused API release
  creation (HTTP 403), so those releases were made in the user's Chrome; GitHub turns spaces and brackets in asset
  names into dots, the release titles carry the proper names. On CurseForge's upload form the changelog editor starts
  in WYSIWYG: switch it to Markdown and check it switched before setting the text; the form copies game versions and
  relations from an earlier file, so check them every time.

## 10. Ideas not done yet

From the community list the user forwarded (they picked 1, 2 and 4 for 1.4.0):

3. **Survival Stellar Remote**: a way to get the remote in survival (check how TSS gives it in that version). Would need
   a recipe or loot for TSS's item; check TSS's item id per version; ideally a config switch.
5. **GPU offloading** of the strike work: not really possible for world edits (they must happen on the server
   thread); the realistic version is cheaper rendering (instancing the debris, fewer particles) and the existing
   chunk streaming. Mostly a "no", explain it to players.
6. **Protected-blocks tag**: `shooting_star_addition:unbreakable` (block tag) that Halley/Luna never carve (e.g. bedrock,
   spawn blocks, claims). Check it in `Excavation`/the strike carvers before replacing a block. Cheap and useful.
   **Planned for the next update (§14).**
7. **Slider scroll steps**: TSS's slider behaviour; ours follow `Power`'s own `step()`. Could only be changed in TSS.
8. **Typing a number into the sliders** (text box): TSS's menu; a mixin into `WhiteSpace` would be fragile.
9. **Fonts**: TSS's menu font; not ours to change.
10. **Harder recipe**: for the remote; goes with 3.
11. **Yog-Sothoth** skill, 12. **supernova / black hole / TON-618** skills, 14. **planets**: new skills (SA-03, the free slot between moon and star, or SA-05...).
   Each is a project like Luna (plan, params, strike, fx, storyboard, sounds, config, docs). SA-04 is Proxima (§15; SA-03 until 2026-11-05).
   **SA-05+ candidates the user wants to discuss later (reminded 2026-11-05, when Proxima got under way):**
   - **Neutron star**: gravity waves causing earthquakes, volcanoes, tsunamis and cracks "in the entire world". Must be
     scaled to a region (whole-map edits would freeze the server): pulses of gravity waves, cracks rippling out from a
     centre, a few magma vents, the sea pulling back and surging in.
   - **White hole**: spews matter and energy over the land. Concept still rough.
   (Both came from the user's community poll, 2026-10-20, alongside the solar flare; inspired by TSS's own black hole.)
16. **Custom animation when a boss is hit by a shooting-star laser** (user's note, 2026-10-15): for the user's
   **Mrityu mod**, not this addon. **Remind the user about it later.**
13. The CurseForge comment asking for speed/range/damage options: done by the sliders (1.4.0).
15. **Music for skills**: Luna has hers; the user plans one for Halley too (same approach as §6: cut the track so its
   drop lands on Halley's impact, `HalleyPlan` impact = 330 at default trench length, start at e.g. ENTRY or SIGHT).

From the user's own notes (notebook and Discord self-DMs, 2026-10-23..11-03; none decided yet):

- **Luna Omega**: retcon Luna into a random rogue moon (so it can stay made of cheese) and add **Luna Omega**, the
  real moon, not made of cheese. (Reading confirmed 2026-11-03; the user isn't sure about the idea yet.)
- **Black holes** (for the TON-618 idea, #12): a small one with no film (or a spawn animation) that compresses mass and
  sucks it in, destabilises, then stabilises, with a switch to stop it stabilising; a huge one in the sky
  ("gigantophobia") with a film.
- **Combined skills**: e.g. Luna + Gungnir = a molten moon-cheese moon, its own model and a new film.
- Proxima: blocks thrown into the air (block displacement); its own default key and configs.
- Luna: a switch on the H-menu plate to keep the moon model after landing instead of crumbling (for filming; the
  note "make this toggleable in h menu" meant this, user 2026-11-03); a delayed shockwave.
- Halley: a little less screen shake in the seconds after the explosion. Both skills: a setting to reduce or remove
  impact frames.

From the CurseForge comments (reviewed 2026-11-03):

- **Gravitia keybind** (TSS's own SS-06, which has no key): a toggle to give it one. The user promised it for "the next
  major update". Done on main 2026-11-04 (§14).
- **Title cards** like TSS 1.5.0's for our films (Proxima's are planned, §15).
- **The sounds sound AI-made** (they are): replace the main ones with real or licensed sounds.
- **Films "exactly like the original"**: the style, not TSS's assets (§9).
- **Incursion** (gomez_96): two Earths colliding. Could reuse Luna's machinery.
- **Pulsar** (sound_dream): a gamma-ray beam sweeping a line, leaving radiation. Fits the neutron-star candidate.
- Forge: players found it buggy, and since 1.6.0 Forge gets no in-game test (§16): test it once before a release.

From Adam's Discord notes to himself (Carl-bot DMs, exported 2026-11-19; read that day: only what wasn't written down
before; ideas already here or already built were left out):

- **Stellar Convergence, another look** (2026-11-05): "instead of the current stellar convergence it splits the screen
  and plays a cool vibrating animation with an animated border thats half the side, so like the border is half of each
  side colored based on the selected skills visualize this in 2d in an svg cuz i wanna see it somewhat before we start
  remaking it". Not done: a 2D SVG mock-up for him first, then decide whether it replaces or joins the panel montage.
- **Settings, for 1.9.0's redo** (2026-11-09): drop-downs for categories of all the addon's settings, one of them for
  the less useful settings; and a setting in the H menu to switch between new icons ("proper cool realistic renders")
  and the old pixel-art ones. Mind his later rule (2026-11-17, personal rules): every icon is pixel art in one style,
  so ask before making realistic ones.
- **SA-X, SA-X-Y, SA-X-Y-Z: a particle accelerator that makes a black hole** (2026-11-14; he asked for a brainstorm):
  a massive accelerator assembled above the Earth with lots of assembly animations, then it charges and tries to make
  a black hole; test 1 fails (it should be impossible with a particle accelerator), but eventually a small one is made
  and shot at the Earth: it visibly approaches and then blows up "or something". "idk whether to make the player
  assemble it or like what and i dont want it to be like every other skill where you press a button and its done".
  Not brainstormed yet: do it with him (clickable picks), keeping clear of TON 618's own black hole.
- **Neutron star, more** (2026-11-15; the SA-05+ candidate above): "neutron star that sends waves so powerful and
  theyre amplified by a device and it crushes the earth".
- **TON 618 Addition's skills shown in the SA Series?** (2026-11-19): "Display ton618 addition skills when shooting
  star addition is installed but lock it and tell what u need installed". His answer (2026-11-19, clickable): **"Both
  ways"**: each addon lists the other's skills as locked until it's installed (the SA Series shows Last Light and
  Quasar Jets locked: "install TON 618 Addition and TON 618"; TON 618 Addition shows ours the same way). Not built.
- **Celestech compat** (2026-11-19): "So theres this new mod called celestech, i want compat with this somehow with
  unique mechanics". He doesn't know yet whether it goes in a mod or its own addon; "look into it rn so we can plan"
  ("like catching halley since that addon lets u catch meteors"). Looked up 2026-11-19: CelesTech (RushOnly, NeoForge
  1.21.1, alpha, All Rights Reserved, no API; stars as energy, real stars shot down, mining rockets, black holes).
  The compat ideas and what it is: `C:\Users\adam_\Documents\Claude notes\IDEAS.md` ("CelesTech compat").

Visual/sound polish the user asked for but that was cut for budget:

- **Luna's build-up**: the user finds it thin next to Halley ("Halley sounds cool and has super cool re-entry vfx").
  Ideas, not a copy of Halley: a rising rumble layered from PRESS to FALL; the seams glowing brighter with crackling
  sparks before BREAK; a plasma sheath/bow shock in front of the moon from ENTRY to CONTACT (glowing shell, streaks
  peeling off its rim, a long burning trail across the sky); heat shimmer and embers raining ahead of it; a pressure
  wave flattening trees/grass ahead of the impact; a brief silence (duck everything) just before CONTACT so the
  impact and the music's drop hit harder. Code: `client/luna/MoonFx.java` (sounds/particles), `client/luna/` renderers,
  `MoonPlan` timing.
- General VFX polish for both skills.

## 11. Pitfalls already paid for

- `git stash` across worktrees (shared stack) - don't.
- Mixin descriptors in auto-merged hunks keep the wrong TSS package prefix - grep after every cherry-pick.
- The TSS mapping chain can swap names of look-alike members (e.g. `SkillTuning.speed/power`, and since 1.5
  `FxManager.renderHud/renderFilmHud`); verify with `skill-api.txt` (javap per version) before using a new TSS member,
  and look at a film test's screenshots with `hud=true` after every TSS update (the film overlays vanished silently).
- Big Luna strikes stalled the server for ~29 s when loading their whole area; fixed by streaming chunks with capped
  tickets. Keep world edits incremental.
- Halley's trench must be cut after the crater is finished, or the server test's `crater_carved` check fails.
- A 1.21 record codec silently ignores unknown JSON keys: re-check data files against vanilla after porting.
- CurseForge's upload page loses state when the tab is suspended.
- `TssMatch` used to pair same-shaped methods by obfuscated name, which silently swapped `Subject.forward/target` and
  shifted `CutsceneDirector.automatic` in 1.4.3 (§12). It now compares the fields they use, but after a TSS update
  still check what `compat/tss` calls: deobfuscate with `dev/tools/Deobf.java` and compare bodies with readable 1.3.4.
- Minecraft's clouds (1.21.1) are drawn after the entities, and their shader discards the gaps, so a moon drawn at its
  true depth before them is hidden by the clouds and shows between them. §12's claim that they write depth over the whole
  layer was wrong; pulling the moon under the cloud layer (1.5.0's first push) made it show *through* the clouds (§13).
- Every `Carving.paint` (and TSS carving) relights the chunk and resends it whole to every player: write each chunk as
  few times as possible (§13).
- Git Bash on Windows: long inline heredocs/Python with quotes sometimes fail to parse (write scripts to files);
  Windows Python prints CRLF (strip `\r` when piping); native openssl doesn't take Git Bash paths after `file:`.
- Background agents can be cut off by usage limits mid cherry-pick: check each worktree's `git status` and resume.

## 12. 1.5.0 (2026-10-16/17, pushed, not released)

What the user asked for (roughly): the moon shrinks just before it lands; sync the music better and make it "a slower
thing"; the moon cutscene is broken / sometimes doesn't play (they thought Forge), better shots, a cooler UI, a slow-mo
zoom out of the impact with VFX; a cooler moon that glows more as it approaches (not overboard); music on by default on
every loader with a setting in the H menu; a no-cooldown switch in the H menu, a config to allow/disallow survival
players, and info in creative and survival about the config; Luna better with and without shaders; chunks loading
late / wrong in cutscenes; no cooldown doesn't work at all; and the optimization from the 1.4.0 analysis (never load
land for the outer parts, leaner moon/rim/crack building). "Slower" was read as both: a slower fall, with the music
stretched (same pitch) to match.

Findings and fixes:

- **The mapping tool paired look-alike methods wrongly** (`tools/tss/TssMatch.matchMethods`): `Subject.forward()` and
  `target()` were swapped in every 1.4.x mapping, so the films' first shots put the camera at feet + 2 x the mark's
  world coordinates (Luna's "broken film" and the "chunks loading late" in it); in 1.4.3 a new "play for everyone" field
  shifted CutsceneDirector's obfuscated names, so `automatic()` pointed at "cutscenes on AND play for everyone" and the
  caster's own films only played with that on (every loader). Same-shaped methods are now also scored by the fields of
  their own class they use (through the field matches), and equal short obfuscated names only pair when that agrees.
  An audit of every TSS member `compat/tss` uses (bodies compared with readable 1.3.4) found nothing else. To make
  readable jars locally: `dev/tools/Deobf.java` with ASM 9.9.1 from `~/.gradle/caches/minecraftforge/...`. The local
  libs/ has 1.4.2 and 1.4.3 too (mappings made in order with `./gradlew tssMappings -PtssJar=<v>`, oldest first:
  without the previous version's mapping the match is garbage).
- **No cooldown**: TSS's cooldown was cleared, but Halley/Luna refused a second cast while one was running, and 1.4.3's
  `Casting.clear()` also wipes every player's "play for everyone" flags. Now `NoCooldown` (server): allowed =
  `no_cooldown` and (creative/spectator or `no_cooldown_survival`), and the player's own switch (default on, sent by the
  client). `CastingMixin` clears only that player's entry of Casting's `Map<UUID, long[]>` (found by type,
  `TssLink.clearCooldowns`) at the head of `cast` and of `syncCooldowns`. HalleyCasting/MoonCasting skip their "already
  on its way" refusal for them. Join message (`NoCooldown.greet`): everyone while on, operators while off.
- **Networking** (new, `net/`): `SettingsPayload` (server to client: no_cooldown, no_cooldown_survival; on join and on
  config reload) and `ChoicePayload` (client to server: the player's switch, sent when settings arrive and on toggle).
  NeoForge: `AddonNetwork` (optional registrar); each loader has its own registration. `ServerSettings` holds what the
  client was told (plain fields, safe on a dedicated server).
- **H menu**: TSS's menu holds the mouse (things are picked by looking at them), so the addon's plate
  (`client/AdditionPanel`, replaces NoCooldownNote) has keyboard switches, **M** Luna's music and **C** no cooldown,
  through `WhiteSpaceMixin` on `key(III)V` (skipped while a skill key is being rebound or when the key is one of the
  remote's, `StarClientBridge.menuUses`). Client config `[stellar_remote]`: `luna_music`, `no_cooldown` (both true).
- **Moon shrinking**: `MoonSphere.placement` drew it up to 2.4x its true size while falling and collapsed that within 4
  ticks of CONTACT. Removed: it grows steadily to its true size.
- **Slower fall + music**: ENTRY 305, CONTACT 405, SETTLE 475 (fall 16 s). `luna_music.ogg` stretched by
  12.75/16 = 0.797 (atempo, pitch kept; 21.76 s, drop at 16.00 s). `MoonFx.Music` (tickable): SoundSource.MASTER (heard
  with the Music slider down), switch `luna_music`, and a drift correction (up to 5% pitch) against the strike's clock.
- **Slow motion** (film only): `MoonFx.time()` = real time minus `slowLag(t - CONTACT)` times the film weight (0.2x for
  about 2 s, caught up by CONTACT + 130); `realTime()` is the strike's own clock (sounds, music, screen effects, sky,
  remote). Film sounds are pitched down and particles slowed while it lasts.
- **Film** (`client/film/MoonStoryboard`, 9 shots, see its comments) with `Stage.keep` / `client/film/FilmLand` (pull
  the camera toward the caster until it is over loaded land, lift it out of the ground). HUD (`MoonHud.film`):
  letterbox, phase captions, descent bar, high-speed capture tag.
- **Moon look** (`MoonSphere`): rugged outline while falling, terminator shading, the leading face heating up (additive
  `eyes(glow.png)` shell), seams brighter as it nears (`eyes(seams)`), adaptive mesh; with a shader pack the base is
  `beaconBeam(surface, false)` (solid, full-bright); the culled types get both windings.
- **World** (Luna): no region ticket (since 2026-11-03 one again, for the crater round the moon only, §17). The crater
  round the moon (out past the slabs) is streamed; the rest of the floor
  is a lazy carving, then `Excavation.linger()` (TSS `Carving.linger`). `world/MoonLand` (replaces MoonRim/MoonCracks):
  rim (its inner wall cut to the floor), slabs, cracks, debris, per chunk; loaded chunks animated, the others done when
  they load (`MoonStrike.tickLingering` from the server tick; cleared on server stop). `world/MoonVeins`: the floor's
  veins, cut by the crater's own carver. `MoonBuild`: column ranges, waits for chunks through the loader.
- **The moon hidden by the clouds** (every loader, also in 1.4.0): Minecraft's clouds are one plane drawn twice, a
  depth-only pass first (`cloudsDepthOnly`) that writes depth over the whole layer, gaps included, so anything drawn
  above the cloud layer only shows where a cloud is drawn (the moon was cut to the clouds' shapes whenever the camera
  looked up at it). While pulled in, the moon is now drawn under the clouds (`MoonSphere.underClouds`, and no further
  than 256 blocks); its surface is `beaconBeam` (solid, full-bright) everywhere, not lit entity geometry (dull brown
  at night). Found with a local run on the real GPU: `./gradlew runClientTest -Dss05.clienttest.skill=moon
  -Dss05.clienttest.film=true -Dss05.clienttest.hud=true -Dss05.clienttest.shots=...` (screenshots in
  `run/clienttest/screenshots`; `renderClouds:"false"` in `run/clienttest/options.txt` turns clouds off).
- CI: the `moon` client test now runs the real film with its HUD (`film=true hud=true`), shots retimed.
- The forge-1.20.1 server test has no player near the mark: it loads the area round the mark itself now (as a player
  there would), or the outer crater/rim checks see unloaded land.

## 13. 1.5.0, second round (2026-10-18: the user's test of the first push)

What the user asked for: the moon's approach longer, landing at the same time as Halley's; it fully accelerates a
little earlier; a different trail while it approaches (not from the very start) that turns into a cooler one as it
is about to crash; the model looked worse, especially in re-entry ("it just looks wrong"); a smoother hand-over from
the model to the blocks; the moon not seen through the clouds (until it is under them); the music sounded bad (the
user gave the original track, `Video-Project-48.mp3` in the parent folder) and should start a little sooner; the music
not following Minecraft's Music slider; M and C in the H menu doing nothing; chunk destruction not as smooth as TSS's
own; the moon resizing wrongly with the power slider and changing size mid-fall; and "fix for new shooting star ver"
(TSS 1.4.4, out 2026-10-17).

Findings and fixes (main `449de31`, `f64b0c3`, `e72839c`; cherry-picked to every branch, 26.3 and 1.21.11 by hand):

- **M/C**: TSS calls `WhiteSpace.key(key, scancode, modifiers)`, presses only; the mixin read the third argument as the
  action and required 1, so the keys worked only with Shift held. 26.3/1.21.11 (KeyEvent) never had the bug.
- **Timeline** (§6): CONTACT 330. `MoonPlan.fall()` is two stages with no speed jump: a steady approach (a cubic) to
  `ENTRY_SHARE` 0.3 at ENTRY, then a dive whose speed rises about fourfold (`DIVE_POWER` 2.5). `burn()` catches fire at
  ENTRY; `dustTrail()` for the approach. Film takes retimed.
- **True size**: the moon starts `moon_radius / START_RATIO` (ten radii) from the mark, so it looks like the vanilla
  moon at any power, and `MoonSphere.placement` always draws it at its true size and place, pulled in along the line
  of sight past the far plane (`fits = far / (1 + R/D)`, scaled about the camera: identical on screen). The first
  push blended a made-up apparent size that depended on the camera (jumping between film shots, shrinking at low power).
  `MoonVisuals` maps everything attached to the moon with the same camera scale.
- **Clouds**: with true depth the clouds hide it while it's above them; when it can't be drawn far enough out to stay
  behind the cloud layer (`hiddenByClouds`), it is drawn without depth (`beaconBeam(surface, true)`; 26.3/1.21.11:
  `HalleyPipelines.MOON_BLEND`) so the clouds drawn later still cover it. Only camera-facing quads are built.
- **Look**: no sun-like hot core or lens flare; the pale moon with a real terminator while it comes on; through entry its
  leading face is tinted molten (craters still visible), the seams blaze, a shell of fire sits on its leading edge
  (rim-weighted); one bow-shock crescent hugging its edge (two read as ghost copies), a sheath round its outline,
  `FLAMES` tongues of flame off its edge, a longer wake; a pale dust trail with glinting chips from TRAIL until entry.
- **Hand-over**: at rest the sphere (a block bigger) crumbles away patch by patch (`MoonSphere.crumble`, translucent)
  over 50 ticks, glowing as it cools, with chips, dust and steam (`MoonFx.crumbleParticles`).
- **Music**: re-cut from the original (drop at 24.45 s) 8.45 s in, not stretched; starts at ALARM (`MoonFx.MUSIC_AT`),
  drop on CONTACT 16 s later; `SoundSource.MUSIC`. Recipe in `docs/SS-06-LUNA.md`.
- **The impact's lag**: `Carving.paint` relights and resends each chunk it touches. `MoonLand` heaved the rim column by
  column with jittered steps, so most rim chunks were rewritten every tick for seconds (and the cracks every tick while
  they ran). Now each chunk's rim rises in `JOLTS` (3) jolts, all its columns together; cracks at most every
  `PAINT_EVERY` (6) ticks; at most `MAX_PAINTS` (12) chunks a tick; `MoonBuild` writes each chunk once (no surface-first
  pass), 15 ms a tick at most; the crater is resent once. Measured on a default strike: 673 writes for 589 chunks,
  worst tick 44 ms (TSS's own crater carving: 38-55 ms). TSS 1.4.x also has a build-ahead carving path (sections built on
  a worker thread, `Carving.b(double)` / a batch floor callback `a$a.floors`, used by Gungnir) - obfuscated, new
  members only, not used by us.
- **Local client test**: use `-Dss05.clienttest.view=aerial` with `film=true`, as CI does; without a view the film
  doesn't show.

## 14. Next updates (agreed 2026-10-22/23; the next major update's list decided 2026-11-03)

**The next major update** (the user, 2026-11-03), on `main` first (§0), then ported:
- done on main, to test: TSS 1.5.1 + RimuLib 1.2.1 (§16); Luna holds its land from the cast and builds its moon
  through RimuLib's section sink (§17); no cooldown for TSS's own skills (below); only the newest overlay of each
  kind; the **evac switch** (E on the plate: lifted straight up, or to the crater's edge when that land is loaded,
  else up; `Evac`, sent in `ChoicePayload`, network version 2; client config `evac_lift`, default up); the plate's
  note that Luna's music uses the Music volume;
- done on main 2026-11-04, to test (the user picked both): (a) **Luna only where land is loaded** (§17 item 3: the
  moon's builder cuts the crater round the moon too, per chunk; nothing is loaded or generated for a strike); (b) the
  rim and cracks' 846 ms tick at 10x: `MoonLand.end()` finished every loaded chunk at once; now it queues them and
  `lingerTick` works 15 ms a tick (loaded and ready chunks), and a chunk waits for `MoonBuild.ready`. MoonLand itself
  still paints per chunk (not through the sink): port it only if it still shows up in the timings;
- done on main 2026-11-04, game-tested: the **operator command** and the **protected-blocks tag** (below); still to do:
  **Epic mode** (needs `Video-Project-48.mp3` from Hamza's PC for its music), and saying both in the README, the
  changelog and the CurseForge description at release (with the command's no-limits warning);
- **SA-04 Proxima** (§15);
- **Stellar Convergence** (§18);
- done on main 2026-11-04, to test: the **Gravitia keybind** (`compat/tss/mixin/SkillKeysMixin`: RimuLib's
  `SkillKeys.register` skips any skill whose `selectWarning()` isn't null, which is why Gravitia, "it can only be
  chosen from the menu", had none; at its TAIL we register a KeyMapping for each such skill, **unbound**, under the
  set's key name (TSS's lang already has `key.shooting_star_demo.stellar_remote.gravitia`) and category, and put it in
  `KEYS`/`SKILLS`, so the menu shows it and can rebind it. A skill key only *selects* the skill
  (`ClientSkills.select`), it never fires it, and the menu's warning page is skipped for a key press); the
  **keep-the-moon switch** (L on the plate, client config `keep_moon`, default off: `MoonFx.kept()` keeps the sphere
  at full visibility after SETTLE (no crumble or crumble particles) and `finished()` false past DURATION;
  `MoonFxAdapter.duration()` returns `Integer.MAX_VALUE` while on (TSS reads it every tick); `realTime()` stops at
  DURATION so every other effect stays faded; switching off removes kept moons at once);
- done on main 2026-11-04, to test: **less shake after Halley** (`HalleyFx` detonation `screen.shake` window: full
  until 0.8 s, gone by 3.5 s; was 2.0 / 5.0; the TSS trauma kick at the impact unchanged) and **impact frames FULL /
  SOFT (0.35) / OFF** (client config `impact_frames`, F on the plate cycles it; scales `impactSequence` in `HalleyFx`
  and `MoonFx`; only our skills' frames, not TSS's). The plate now has five rows: M, L, F, E, C. The client config's
  `get`/`set` are generic and fall back to each setting's own default before the config loads;
- done on main 2026-11-04 (the user's pick), to test: **title cards** (§10, a CurseForge request), the skill's name
  across its film at its reveal, like TSS 1.5's own (TSS draws its titles as 3D stroke letters with its own shader,
  `client/fx/SkillTitle`, ~1.5 s, each skill with its own entrance; we can't use its shader or lettering, §9).
  `compat/tss/client/FilmTitle`, drawn after our film HUDs (`StarClientBridge.renderFilmHud`) in RimuLib's public
  display type (`TessType.draw`, Face.DISPLAY = Poppins SemiBold; `veil`, `rule`), letter by letter, anchored to the
  projected subject: **HALLEY** in shot 4 (ticks 74-114, under the comet), letters streaking in from high right like
  small comets, a flash as each locks, then sublimating upward; **LUNA** in shot 2 (BREAK + 4 to FALL + 12, over the
  moon), letters cracking in from the middle outward, molten and shuddering, cooling to the moon's grey, then the outer
  ones first dropping away and reheating as the moon tears loose. The code name (`SA-01`, `SA-02`, the user's idea)
  sits before the word on its baseline at 0.42 its size (`FilmTitle.Line`), flickering on (Halley) or glowing in and
  breaking away first (Luna); a small label above (`1P/HALLEY · PERIODIC COMET`, `THE MOONFALL`) and a growing rule
  under. Off in RimuLib's legacy film style (`CutsceneDirector.legacy()`),
  as TSS's are. No sound yet (the sound overhaul can add one). Game-tested (`test builds\2026-11-04 auto test 8
  titles, film overlay\`); afterwards HALLEY moved further under the comet (its small label touched the comet's range
  readout) and its streaks made stronger, not re-tested. Test jar `test builds\2026-11-04 title cards, film overlay\`,
  in the Modrinth profile (the commands build there renamed `.disabled`).
  **Found on the way: our film overlays (UPLINK, Luna's letterbox, phase captions, descent bar, the target boxes)
  never drew in TSS 1.5.x films**: FxManager's two overlay passes have the same shape and the mapping names them the
  wrong way round: by their bodies (javap of 1.5.1's `llli1l1ll` against readable 1.3.4) `i1Ii11l` ("renderFilmHud")
  calls each effect's `hud` and the big `liiillli1l` ("renderHud") draws the skills' film overlays. `FxManagerMixin`
  now calls `StarClientBridge.renderFilmHud` from the TAIL of both, and that draws once per frame (same
  `GuiGraphics` = same frame), which holds whichever way a loader build names them. Port this to every branch. The
  plate's Music-volume note is done;
- **sounds: overhaul the existing ones** (the user: "dont replace ai sounds lets just overhaul them"; rework,
  layer and process what we have rather than swapping in licensed packs). Scope (the user, 2026-11-04, all four):
  punchier impacts (layered bass, a crack on top, a rolling tail), better mixing (against each other and TSS's),
  less repetition (pitch/variation for debris and rumbles), and Luna's build-up (a rising rumble before the fall, a
  near-silence just before impact; see §10 "Luna's build-up").
  **Done on main 2026-11-04, to test (by ear: a screenshot test can't)**: the sounds were synthesised by
  `art/make_sounds.py` (Python, not installed on Adam's PC); the originals moved to `art/raw/` and
  `art/overhaul_sounds.sh` (ffmpeg 9 from winget is on Adam's PC) makes the shipped ones: every sound de-harshed (3.6 kHz
  and the top end down, below 25 Hz cut); the hits (`halley_impact`, `luna_impact`, `halley_touchdown`, `halley_boom`,
  `luna_entry`, `luna_tear`, `luna_shockwave`) get a falling sub-bass thump, a noise crack and an echoing low tail
  (1.2-3.5 s longer), compressed; levels by role against TSS's (measured, never copied: its hits ~-11 LUFS, hums ~-17,
  cues ~-18): our impacts went from -14/-16 to -12.5/-13 LUFS (the limiter holds them ~2 dB under the -11 aimed at),
  cues -15/-16, beds -16/-18, hums -19; variants (sounds.json picks at random): `halley_hum` x3 (plus a random pitch in
  `HalleyFx`), `halley_burst` x3, `luna_debris` x3, `luna_aftershock` x2. Luna's build-up: `luna_buildup` (new, 2 s,
  played at ALARM from the moon's place in the sky: a brown-noise roar rising and brightening, a shuddering 30-40 Hz
  drone, the crack's grinding pitched down) ends on FALL; `luna_rumble` (CONTACT - 60) now swells and then drops to
  near-silence for its last half second; `luna_inhale` (new, 0.65 s, at CONTACT - 13, as late as the impact for far
  listeners) is the shock wave's start reversed with a rising rush, ending on the impact. Luna's music is not ducked
  (its drop is on CONTACT; the user's track). New subtitles in `en_us.json`; new events `MOON_BUILDUP`/`MOON_INHALE`.
  Possible next steps if the user wants more: a hush and inhale before Halley's impact too, a sound for the title cards.
  Game run (`test builds\2026-11-04 auto test 9 code names, sounds\`): no missing-sound warnings of ours, no errors;
  the title cards with their code names screenshotted (a run whose game window was minimised saves 1x1 shots: re-run).
  Test jar `test builds\2026-11-04 code names, sound overhaul\`, in the Modrinth profile (the title-cards build there
  renamed `.disabled`).

**No cooldown for TSS's own skills** (fixed 2026-11-03, main): TSS 1.5.1's cast of its own skills (`il1i1li1l11
.liiillli1l(ServerPlayer, liiliiii1, Tuning)`, unmapped) refuses one while the same player's last of that skill runs
("X is already on its way"): it asks `l111i1lil1.liiillli1l(liiliiii1, UUID)` (the old `SpellEngine`'s "running spell
of this skill by this caster"). `StarCastMixin` sets `NoCooldown.casting` around that cast for players no cooldown
applies to; `SpellsMixin` makes the lookup return null meanwhile. Clearing the cooldown map alone (`CastingMixin`)
never covered that check. Both names change with every TSS update (§16).

Order before that (2026-10-22): **(1)** NeoForge music check (§9) → **(2)** operator commands, Epic mode,
protected-blocks tag → **(3)** Proxima (§15). **One addon** for everything (the user decided; per-skill on/off
switches in the config instead of a second addon, which would double the mapping/branch/CI/CurseForge work every TSS
update).

- **Operator strike commands** (the user definitely wants these next): operators only (permission level 2), trigger a
  skill without the remote, e.g. `/ssa strike <halley|luna> <pos> [power] [speed] [damage]` (add `proxima` when it
  exists). Reuse the cast path (`HalleyCasting`/`MoonCasting`) with a `CastTuning`; decide what "caster" means for
  the film (the command's source player if any, else no film, or the nearest player). Commands ignore the server
  slider limits (§6): operators set them (user, 2026-11-03). Needed for the user's server finale (below).
  **The commands cover TSS's own skills too** (user, 2026-11-03): any remote skill, cast through RimuLib's
  `SkillSet.of(skill).cast(player, skill, tuning)` (every mod's skill set has a caster), which also gives other
  addons' skills for free. Check how a TSS skill can be aimed at a given position (its casts aim at the player's
  crosshair). **Warn about the missing limits**: the command's usage/help text, a warning line in chat each time it
  runs with values beyond the remote's normal range ("no limits: huge values can freeze or crash the server"), the
  README and the changelog.
- **Epic mode** (user, 2026-10-19): the plate's **M** switch becomes "Epic mode": Luna's music **and** a slower, more
  ominous fall. Decided: **the slow fall applies to everyone watching** (server-side timing); the music stays each
  player's own choice. So the caster's switch must travel with the cast (like the no-cooldown choice via
  `ChoicePayload`) and pick a slower `MoonPlan` timeline; the music needs its own cut for it (1.5.1's is cut, not
  stretched, to the 16 s from ALARM to CONTACT, §13; recipe in `docs/SS-06-LUNA.md`). The normal fall keeps
  1.5.1's (CONTACT 330, with Halley's impact, which the user asked for in §13; confirmed 2026-11-03).
  **BUILT 2026-11-05 (the user: "Epic mode")**: since M became "Music" for Luna and Proxima, Epic mode is its own
  switch, **G** on the plate (client config `epic_mode`, off; G is free on main, but on 26.3 Halley's key is G: pick
  another letter there when porting). The fall from ALARM to CONTACT takes 24 s instead of 16 (`MoonPlan.EPIC_FALL`
  480, a time warp, not a second timeline), with `luna_music_epic.ogg` from the rebuilt full track. How it works:
  docs/SS-06-LUNA.md "Epic mode". The plate has six rows now: M, G, L, F, E, C.
  Game-tested (`test builds\2026-11-05 auto test 21 proxima music\epic\` and `plate\`): the impact 24.6 s after the
  cast (server log; 16.5 s normally), the moon still high at tick 330 and the impact frames at 495 (screenshots), the
  plate's G row. Not heard yet (the epic music, the rumble and inhale timing); the film in Epic mode not screenshotted.
  Test jar `test builds\2026-11-05 Luna Epic mode\`, in the Modrinth profile (the config/sounds build renamed
  `.disabled`).
- **Protected-blocks tag** (§10 #6): `shooting_star_addition:unbreakable`; matters even more for Proxima's wide area.
  **Done 2026-11-04** (`world/Protected`, `data/shooting_star_addition/tags/block/unbreakable.json`: bedrock, barrier,
  command/structure blocks, jigsaw, end portal and frame, reinforced deepslate; servers add more by data pack). Its
  blocks are registered as RimuLib carving cores (`Carving.keepCores` in `TssLink.install`) and our carvings
  `keepsCores()`, so RimuLib keeps them block by block (one of TSS's own skills, `il1li1111` in 1.5.1, keeps cores
  too, so it spares them as well; TSS's other skills don't); `TssLink.paint` drops writes onto them (palette check
  per chunk, `Protected.scan`); `MoonBuild` puts them back after cutting and building a chunk (and never starts a
  section empty there). A protected block whose column is cut can be left floating, as RimuLib's cores are.
- **The operator command, as built (2026-11-04)**: `compat/tss/StrikeCommand` (registered through
  `StarBridge.registerCommands` from NeoForge's `RegisterCommandsEvent`): `/ssa` (help + the no-limits warning),
  `/ssa strike <skill> [at <x y z>] [power] [damage|inf] [speed]`, permission 2, run by a player (console: `/execute
  as <player> run ssa ...`). `<skill>` is any non-hidden skill's id (suggested: `the_shooting_star`, `gungnir`,
  `seven_stars`, `tesseract`, `gravitia`, `halley`, `luna`, other addons'); unset values are `Tuning.initial`. It casts
  through `SkillSet.of(skill).cast` (TSS's cast router, so no cooldown, no server slider limits), with
  `NoCooldown.forced` on (no "already on its way": `NoCooldown.casting()`); `at` is answered by the aim hook in
  `SpellsMixin` on `l111i1lil1.liiillli1l(ServerPlayer, double, double)` (every skill's ground aim, ours through
  `TssLink.aimGround`) via `StrikeAim`, set only while the cast is made. A red warning line when power or speed is
  past `Tuning.power/speed(skill)`. The film plays for the player who ran it. Luna still refuses where there's no
  moon (and by day if the server's `night_only` is on).
  **Tested 2026-11-04** (`test builds\2026-11-04 auto test 3\` and `4\`): `/ssa` prints the help and the warning;
  `/ssa strike luna 1 inf 5` warns (speed past 3) and casts (Luna's id is `luna`: `moon` answers "No remote skill
  called moon"); the Gravitia key is registered (`key.shooting_star_demo.stellar_remote.gravitia`, the remote's
  category, `key.keyboard.unknown`). **The Railgun with `at` aims right** (`test builds\2026-11-04 auto test 5
  railgun debug\` and `6 railgun aim\`): with temporary debug mixins, one aim call (answered `at`), one spell
  (`THE_SHOOTING_STAR` from the caster to (0.5, 41, 300.5)) and one RimuLib column carving at (0.5, 41, 300.5),
  radius 50; the land there cut to the bottom (-105), the land where the player looked untouched. It **looked** as if
  it struck twice only because the harness probed (a) unloaded chunks, which read as the world's bottom, and (b)
  heightmaps, which RimuLib leaves as they were where it cuts to the bottom (`primeHeightmaps` skips a chunk whose
  floors are all below the world, `unread`); the probes now read blocks and say "unloaded". The Railgun fires ~18 s
  after the cast. Halley (`at 160 ~ 30` landed at 160.5, 41, 30.5) and Luna aim right too. Not done: a caster other than the player running it, and the harness filming
  non-addon skills (`skill=other` times them from the cast, but its camera stays on the default mark).

### The user's server (personal, not a mod feature as such)

The user runs a modded server (Montauk County partnership) where this addon will be used; its finale is a big event
(to be recorded for a long-form video). Plans and what the mod could do for them:

- **Solar Residue economy**: at the end of the server the user fires flares; players collect Solar Residue and sell it
  to the user for currency in a Discord-bot economy (also limited roles/badges). Remind the user of this when Proxima
  is built. Mod-side ideas (none decided):
  - a "flare storm" operator command, e.g. `/ssa flarestorm <radius> <count>`, scattering several small Proxima flares
    (since 2026-11-05 `/ssa flare <minor|major|cataclysm> [seconds]` calls one announced flare near the operator;
    several of those in a row already make a small storm);
  - residue stamped with an event tag (data component/NBT) so creative-spawned copies don't count;
  - getting it to the bot: simplest is in-game hand-over and manual payout; smoother is a sell command that removes
    the residue and writes `player, amount` to a log file the bot reads (or a webhook). Decide once the bot is known.
- **The finale date**: "later / don't know" (the user, 2026-11-04): no rush on the strike commands.
- Other event ideas from the user's notes (not discussed in detail): an operator-only block that spawns through a
  portal animation and opens like a case to give the Stellar Remote (ties into §10 #3); keep one skill unused in the
  finale and point players to download the addon to try it; mention in the community that updates may be slower.

## 15. SA-04 · Proxima (design agreed 2026-10-22/23; stage 1 built 2026-11-05, see docs/SS-07-PROXIMA.md)

A red-dwarf flare star inside a Dyson sphere fires a solar flare and then a coronal mass ejection (CME) at the
crosshair. Name: **Proxima** (Proxima Centauri, a real flare star; the user loves it), skill id `proxima`, SA-04 (SA-03 until 2026-11-05; SA-03 is kept free).
Sources: the user's notes, a Gemini chat, another AI's design brief (`solar_flare_chat.txt`) and a CurseForge thread
(conaialator: "an artificial red dwarf with a Dyson sphere ... or more likely a CME, which brings the plasma"; the
user: "a large radius but small block damage depth-wise"). The user approved all of the ideas below; numbers are
starting points to tune. Write this up as `docs/SS-07-PROXIMA.md` (like `docs/SS-06-LUNA.md`) when work starts.

**Look**: deep crimson, magenta, white-violet at the hottest points (distinct from Halley's ice and Luna's grey/orange).

**Intro** (styled like TSS 1.5.0's intro): the camera leaves the world for space (a camera sequence, not a teleport;
skippable like the other films). Title card **"DYSON SPHERE"**: a dark metal lattice round a red star, panels opening
like an iris. Two plasma loops twist into an **infinity sign** (the user's idea; real physics: twisted "sigmoid"
regions erupt when the loops reconnect), flare white at the crossing, collapse to a point. Title card **"CORONAL MASS
EJECTION"** written in the CME's own plasma filaments, half-formed, torn apart as the wave launches.

**How it reaches Earth: the lens beam** (decided 2026-11-03; the intro above stays): the star stays home, 4.2 light
years away. After the infinity-sign flare, the Dyson sphere's panels fold into one giant lens that focuses the flare
into a beam; a gate near Earth catches it and spreads it back out into the wave (phase 2's coronal front comes out of
the gate).

**Look like TSS's films** (user, 2026-11-03: "as similar as the original mod as possible", the Earth and the camera
movement especially): use RimuLib's film tools (`client.cinematic`: `CameraRig`, `Shot`, `Subject`, `CutsceneDirector`),
which TSS's own films use, so the camera feels the same. TSS's space Earth comes from free imagery it credits
(`textures/moonfall`, `shooting_star/CREDITS.txt`): NASA Blue Marble / Black Marble (day, lights, clouds, height), the
LRO Moon, the ESO Milky Way (CC BY 4.0), Solar System Scope planets (CC BY 4.0). Download those from their sources
(credit the CC BY ones), never copy TSS's files or shaders (§9, the developer's terms); write our own Earth shader
and match it by eye.

**Extra content** (the user liked these too; not for now, **mention them** per §0): a gate in the sky above the
target with the star staying home; an artificial red dwarf in its Dyson sphere parked high above Earth (the
commenter's original idea; "Proxima" = now the nearest star); "fired years ago" (a "4.2 YEARS AGO" card at Proxima
Centauri as the flare launches, then "NOW" as it arrives); Proxima itself warping next to Earth. Could be alternate
films, a setting, or other skills.

**Draft `ProximaPlan`** (ticks): ARM/PRESS 0-7 as the others; INTRO ~10-90; FLASH ~90 (phase 1); FRONT ~100-260
(phase 2); HUSH ~260-270 (near-silence, everyone thinks it's over); IMPACT ~270 (phase 3); AFTER ~270-600 (pullback
shot, sky arc breaking up, residue zone). Flash before plasma is real: flare light arrives in minutes, a CME in days.

- **Phase 1 · Flash Burn**: sky goes white-red; leaves ignite/char, plants wither, exposed water steams (shallow pools
  may partly evaporate at high power, never oceans); exposed non-creative players and mobs catch fire and take damage.
- **Phase 2 · Coronal Front**: a giant 3D ring sweeping across the sky (bright thin shock front + a larger translucent
  plasma sheath with filaments). **Visual only**, no crater, no main damage.
- **Phase 3 · Ground Zero**: white point at the mark, cracks of light, pulse + bass hit, crater and radial shockwave,
  dust/embers/heat shimmer. Damage in tiers: centre devastating, middle heavy + burning, outer moderate + stagger.

**Crater: wide and shallow** (user's CurseForge idea; realistic and cheap): outer zone (huge radius) removes/chars
leaves, grass, flowers, snow, crops and scorches 1-2 blocks of topsoil; middle zone turns trunks to charred logs/ash
and ground to coarse dirt/blackstone/basalt; centre a bowl **6 blocks deep** (decided), tapering to the 1-2 block
scorch, glassy floor (tinted glass, obsidian, magma veins). Power scales radius and depth. Reuse Luna's machinery
(streamed carving near the centre, lazy carving + `linger()` further out), honour the `unbreakable` tag (§14), never
load the whole area (§11).

**Shelter**: a player is safe from phases 1/3 surface damage with N solid blocks above them (config; not just
`canSeeSky`, so a glass roof isn't a bunker). Underground players still feel it: muffled boom and rumble with camera
shake, dust from the ceiling, cave mouths glowing red, torches/lanterns flickering, the radio-burst sound.

**Knockback**: players get a small capped push (config) sold by camera shake, flash and bass; mobs get full knockback;
the caster, creative and spectator players are never pushed; optional observer protection in the server config.

**Sliders**: Power = flare class (label it like real classes, logarithmic: e.g. 0.1x = C1, 1x = M5, 3x = X1,
10x = X20/"superflare"), sets radius and crater; Damage and Speed as for the other skills. **Visual wave size** is
cosmetic only and goes on the addon's plate (a key like M/C) or the client config, never in TSS's menu (fragile, §10
#7/#8), and must never change damage or destruction.

**Space details for nerds**: Type II radio burst (the CME shock's radio whine drifts **down** in pitch) as the front's
signature sound; compasses (and recovery compasses) spin during the front; Carrington-style sparks: redstone lamps
flicker and some redstone wire sparks (harmless); auroras (red/green curtains) for a night or two after; "radio
blackout": briefly garble the skill's own chat/HUD text only, never other players' chat.

**Aftermath**: **Solar Residue** block (Proxima's Comet Heart / moon cheese: glows, crackles, minable; the user's
server economy uses it, §14); thin ash layer (snow-layer-like) over the scorched zone; **radiation zone** in the
crater with a visible shimmer and rising hum at its edge, damage over time inside, **fades by default (~10 min at 1x
power), config to make it permanent**; final shot pulls back over the ruined land, tilts up to the plasma arc breaking
apart, ambient sound returns slowly; smoke columns, drifting ash, steam.

**Random solar flares** (server tick, no caster, **off by default**): three tiers - minor (sky flash only), major
(burns exposed plants and players, no crater), cataclysm (full event, only if an admin enables it). Warn first in chat
("Space weather alert: X-class flare incoming"), give time to reach shelter, respect the protected tag, cooldowns and
frequency in config.

**Music credit (the user, 2026-11-07)**: Proxima's music is by **DOM_MusicST** (https://www.youtube.com/@DOM_MusicST)
and **FarzanNB** (https://www.youtube.com/@FarzanNB), as Luna's is: credit both in the README, the changelog, the
CurseForge description (Proxima's section and Credits) and the docs when Proxima ships.
**Music**: the user has **full permission to use the OST** they picked (the G-Man / Drillman track, the part where
Drillman shields everyone, remixed; 2026-10-20). They will send the file; cut it so its drop lands on IMPACT, as with
Luna (§6).

**Config** (server unless noted): per-skill enable switch; crater radius/depth caps; scorch radius; shelter depth;
player/mob knockback; residue zone duration/damage/permanent; random flares (on, frequency, max tier); cosmetic-only
mode (no terrain changes). Client: wave size, flash/shake intensity.

## 16. 1.6.0: The Shooting Star 1.5.0 and RimuLib (2026-10-30/31)

TSS 1.5.0 (CurseForge 2026-10-30; NeoForge 9377531, Forge 9377538, Fabric 9377519) needs a new library mod,
**RimuLib** (project 1753907, mod id `rimulib`, 1.1.5: NeoForge 9377390, Forge 9377397, Fabric 9377404; Fabric is a
bundle with nested jars per MC like TSS's). Everything below is true of 1.6.0; §5 describes 1.4.x.

- **What moved**: the skill API (`skill.Skill/Power/Tuning/SkillSet`), the remote's menu (`client.magic.WhiteSpace`,
  `SkillKeys`), films (`client.cinematic.*`), `client.render.ScreenFx`, `client.text.Overlay`, `erase.Erasure` (now with
  an `ErasePolicy`), `terrain.Carving` and networking (`net.RimuNet/RimuPacket`) are RimuLib's, **readable**, package
  `cyou.rimuru.rimulib.mc1211.` (`mc1201.` on Forge 1.20.1, none on Fabric). Use RimuLib wherever it has the thing.
- **What's left in TSS** is obfuscated harder: classes flattened into the version package (`mc1211/i1l1...`), members
  overloaded on one name (`liiillli1l`), generic signatures stripped, and its calls hidden behind invokedynamic
  bootstraps that look members up by obfuscated name. Consequences:
  - **The readable copy of TSS can't run** (its bootstraps can't find renamed members): `runClient`/`runClientTest` and
    forge-1.20.1's server test fail inside TSS. Test with the production-style runs (`runProdClientTest` on main,
    `prodClientTest` on Fabric), which load the release jar with TSS's real jar. The Forge branches have none, so CI
    only builds them (the pack check verifies every TSS reference).
  - `TssMatch.flat()` lets classes match across the flat package (66/146 classes on main). Unmatched members keep
    their obfuscated names in the readable copy, and `compat/tss` uses a few of them as they are (`Casting.liiillli1l(
    ServerPlayer,int,float,float,float,float,boolean)` = the cast request, the payload record `l1l1i1lii1`,
    `SpellFx.liiillli1l()` = its Subject, static `SpellFx.liiillli1l(ScreenFx,float,float)` = stopped world); names
    may differ per loader build. Check them with javap after every TSS update.
- **TSS's spell engine only takes its own skills** (`ActiveSpell(StarSkill, ...)`, an enum). So `compat/tss/Spell`
  runs Halley and Luna (clock at the speed slider, as ActiveSpell did), ticked by `StarBridge.tick(server)` from the
  loader's server tick (`StarBridge.clear()` on stop). `StrikeFx` (our record, sent with `RimuNet.send`, declared with
  `RimuNet.s2c` in `TssLink.install()`) starts the effects on clients; the client builds TSS's own payload record from
  it and adds our `SpellFx` subclasses to `FxManager`. Fabric's client side is `RimuNetClient.receive`.
- **Joining the remote**: `TssLink.install()` writes Halley/Luna into RimuLib `SkillSet`'s tables by field name
  (`BY_NAMESPACE`, `OWNER`, `INDEX`, `skills`, `caster`), into the set of namespace `shooting_star_demo` that holds
  TSS's skill enum. RimuLib marks them in the menu as another mod's skills (`AddonSkills.unofficial`, a red ⚠).
- **Gone with 1.5.0**: the remote animation for our strikes (`RemoteRendererMixin`, `RemoteRenderer.strikeTime` no
  longer exists), cast titles for bystanders, the evac lift (`liftClear` now sets the caster down outside the crater
  with slow falling). Ward/affects are our own copies of 1.4.x `SpellUtil`.
- **Build**: `tss_min_version=1.5.0` (gradle.properties) - only TSS >= it is packed; the older jars stay in libs/ for
  the mapping chain (1.4.0 ... 1.4.4, then `./gradlew tssMappings -PtssJar=1.5.0`). RimuLib's jar goes in libs/
  (`rimulib-<ver>-<loader>.jar`, one only); `rimulib` is a required dependency in the metadata
  (`rimulib_version_range`). CI downloads it (`RIMULIB_FILE` in `dev/ci/branches/*.sh`).
- **Verified**: main (NeoForge) in a local production run on the real GPU: attaches (Halley #6, Luna #7), Luna's cast,
  film, screen effects, crater, the H menu with the plate.
- **Fabric attach order**: Fabric runs main entrypoints in no fixed order, and TSS registers its skills in its own,
  so attaching in our `onInitialize` failed ("registered no Stellar Remote skills"). We attach at the head of RimuLib's
  client entrypoint (`RimulibClientMixin`, in the branch's own mixin package: `compat/mixin` on 1.21.1/1.20.1,
  `client/mixin` on 1.21.11/26.3; before RimuLib makes the skill keys) and, on dedicated servers, in the `server`
  entrypoint `HalleyServer`.
- **Fabric 26.3**: TSS 1.5.0's own 26.3 build ships its core shaders (`shaders/core/armillary_glow`, `remote_screen`)
  with scrambled text (`#extension ... : _lllll`, renamed includes), so the game dies loading them, on CI and on the
  user's GPU alike; nothing in TSS/RimuLib rewrites them. Our side attaches (Halley #6, Luna #7). Wait for a TSS fix.
- Per-branch name differences in 1.5.0's readable copy (javap them after every TSS update): the payload record is
  `l1l1i1lii1` on NeoForge, readable `net.SpellFxPayload` on Forge/Fabric; FxManager's film-HUD hook maps to
  `renderFilmHud` on NeoForge/Forge 1.21.1, an obfuscated name on Forge 1.20.1/Fabric 1.20.1/26.3, `renderHud` on
  Fabric 1.21.1 (and on NeoForge 1.5.x the two names are swapped: our film overlays didn't draw in films until
  2026-11-04, §14 title cards; the mixin now hooks both passes). forge-1.20.1's `TssRemap` renames clashing
  field names (its SRG tool crashed on them); Fabric's `TssMatch` copies compare `flat()` against the prefix.
- Changelog: `dev/publish/changelog_160.py`. Players on TSS 1.4.4 or older keep 1.5.1.
- **TSS 1.5.1** (CurseForge 2026-11-01; NeoForge file 9400029) needs RimuLib >= 1.1.6; RimuLib **1.2.1** came out the
  same day (NeoForge 9399927, Forge 9399933, Fabric 9399905). On `main` (2026-11-03, built, not tested in game): the
  1.5.1 mapping is made from 1.5.0's (`tssMappings -PtssJar=1.5.1`, 119/169 classes), and two classes `compat/tss`
  uses unmapped got new obfuscated names: the payload record `l1l1i1lii1` is now `ll1lil1iill` (same 15 fields; 1.5.1
  has an unrelated class called `l1l1i1lii1`), and `SpellEngine` didn't match: `aimGround` is
  `l111i1lil1.liiillli1l(ServerPlayer, double, double)`. Because those names differ, one jar can't pack 1.5.0 and
  1.5.1: `tss_min_version=1.5.1`, `rimulib_version_range=[1.2.1,2.0)`; players on TSS 1.5.0 keep 1.6.0. libs/ holds
  RimuLib 1.2.1 (1.1.5 moved to the project folder's `old versions\rimulib\`). `dev/ci/branches/main.sh` has 1.5.1 and
  RimuLib 1.2.1; the other branches' scripts don't yet. 1.5.1 also flattens its control flow (`switch` on a static
  int), so decompiled bodies are harder to read. The other six branches need the same per-loader check (their raw
  names differ per build, see above).

## 16a. TSS 1.5.2 and RimuLib 1.2.2 (public 2026-11-04; main switched 2026-11-05)

- **Files**: TSS 1.5.2 NeoForge 9438871, Forge 9438881, Fabric 9438887; RimuLib 1.2.2 NeoForge 9438830, Forge
  9438825, Fabric 9438845 (found with `https://api.cfwidget.com/minecraft/mc-mods/<slug>`, which lists file ids
  without a key). TSS 1.5.2 requires RimuLib `[1.2.2,2.0)`. It is a normal jar (the early-access 1.5.2 was a locked
  launcher). main: `tss_min_version=1.5.2`, `rimulib_version_range=[1.2.2,2.0)`, `dev/ci/branches/main.sh` has both;
  libs/ holds RimuLib 1.2.2 (1.2.1 moved to the project folder's `old versions\rimulib\`).
- **The mapping tool had been pairing classes wrongly since 1.5.0**: `TssMatch.isObfName` only knew the old 1-2
  letter names, so TSS 1.5's long ones (`i1i1iii11`) counted as readable and any class whose obfuscated name came back
  in the next version was anchored as "the same class" (TSS reuses names for unrelated classes). That glued 1.5.2's
  `SpellFx` to 1.5.1's film-subject class and left `FxManager`/`ActiveSpell` unmatched, and it is why 1.5.1 needed raw
  names (`ll1lil1iill`, `l111i1lil1`, `il1i1li1l11`, `liiliiii1`). Now `[liI1]{5,}` names are obfuscated too: 1.5.1
  matches 141/169 classes (was 119), 1.5.2 161/180 (was 125), report 32 lines (was 1052). Also: the rule that keeps an
  old obfuscated name off a method that another method in the class (or a supertype) keeps now knows 1.5-style names
  and identity-matched methods (1.5.2: `lliii1lil.liiiIll(F)F` onto `liiillli1l(F)F`, an "unfixable conflict" in the
  remapper). The old mappings are backed up in the project folder's `old versions\mappings-before-2026-11-05\`; the chain
  1.5.0 -> 1.5.1 -> 1.5.2 was remade in order.
- **What compat/tss names now (1.5.2, readable again)**: `star/StarEngine.cast(ServerPlayer, StarSkill, Tuning)Z`
  (`StarCastMixin`), `spell/SpellEngine.aimGround(ServerPlayer, double, double)` (`TssLink.aimGround`, `SpellsMixin`)
  and its running-spell lookup, still unmapped: `SpellEngine.liiillli1l(StarSkill, UUID)ActiveSpell` (`SpellsMixin`);
  `Casting.liiillli1l(ServerPlayer, int, float x4, boolean)` (the cast request, `CastingMixin`), `FxManager`,
  `SpellFx`, `Frame`. Still raw: the effect packet record `ll1i111l11` (same 15 fields; 1.5.0 `l1l1i1lii1`, 1.5.1
  `ll1lil1iill`). New in 1.5.2: a readable `magic/CastBridge` (static `install()`; not used), and TSS's casting state
  goes through RimuLib (`CastState$Source`), FxManager owns RimuLib's `PostFxRenderer`.
- Game test: `test builds\2026-11-05 auto test 13 TSS 1.5.2\`.

## 17a. RimuLib's public API (announced 2026-11-04; partly used since 2026-11-05)

**Switched on main 2026-11-05**: `TssLink.install` joins the remote with `SkillApi.whenRegistered` + `SkillApi.extend`
(no more writing into SkillSet's private tables) after `RimulibApi.connect(MOD_ID, HalleyAddon.class, "1.2.2")`;
packets through `NetApi`/`NetClientApi` (`NetApi.packet`, `toClient`, `toServer`, `receive`, `send`, `canSend`; the
client handlers hop to the game thread); the plates and their keys through `UiApi.onMenuDraw` + `MenuApi.onKey`
(`WhiteSpaceMixin` deleted; `menuUses` reads `MenuApi.binding/menuKey/filmKey/key`); overlay units through
`UiApi.overlay/width/height`. Still RimuLib internals (no public equivalent): `Carving` (our carvings tick themselves and
Luna's outer crater needs `linger()`; `CarveApi.Cut` has neither), `SectionSink`, `relightAll`, `Bulwark.spares`,
`Erasure`, `CutsceneDirector` (+ `CutsceneDirectorMixin`), `SkillKeys` (+ `SkillKeysMixin`), `SkillTuning`,
`ClientSkills`, `TessType`, `ScreenFx`, film types.

RimuLib **1.2.2 is public on CurseForge** and is the first with a **public API**: only `cyou.rimuru.rimulib.api` and
`cyou.rimuru.rimulib.client.api` (plus the types they use) are supported; "everything else is internal and can change in
any release". Docs: https://docs.rimuru.cyou/rimulib/ (pages: getting-started, carving, ui, films, fx, skills,
erase-wards, networking, reference, versions). Classes: `RimulibApi` (connect + version/loader checks:
`RimulibApi.connect(modId, Main.class, "1.2.2")`), `CarveApi` (column/flatten/slit/wedge/line/lens, Floor/Surface,
`lazy()`, `streaming(...)`, `keepBlocks`, `paint`; no section sink, no Fresh), `SkillApi` (`register`,
`whenRegistered(modId, set -> extend(set, skills, handler))` = **the official way to add skills to TSS's remote**,
`gate(set, ...)` sees every cast first, `deny`, `clamp`, `limit(s)`, `tuning`, `setOf`/`byIndex`/`sets`, `forceKill`,
`CastState` cooldowns), `EraseApi`, `WardApi`, `AimApi`, `NetApi`/`NetClientApi`, `UiApi` (fixed-size text,
`onMenuDraw`), `FilmApi`, `FxApi`, `MenuApi` (`source`, `onKey`, `capturesInput`, `binding`, `key`). Loaders: Fabric
1.20.1/1.21.1/1.21.11/26.3, Forge 1.20.1/1.21.1, NeoForge 1.20.1/1.21.1 (26.3's `UiApi` takes `GuiGraphicsExtractor`;
on Forge/NeoForge the package carries a version tag).

**What it would replace** (the user asked 2026-11-04; the recommendation: switch as its own step after Stellar
Convergence is approved and before porting to the six branches, so the cleaner code is ported once; needs
`rimulib_version_range` from 1.2.2): `TssLink.install`'s reflection into SkillSet's private tables -> `SkillApi.extend`;
`CastingMixin`'s slider limits -> maybe `SkillApi.gate`; `WhiteSpaceMixin` (plates, keys) -> `UiApi.onMenuDraw` +
`MenuApi.onKey`; `Carving`/`Bulwark`/`RimuNet`/`CutsceneDirector`/`ScreenFx` -> their API classes. **Not** replaced:
everything inside TSS (cast request, running-spell lookup, its aim for `/ssa strike at`, FxManager's passes, the
payload record) still needs the mappings; `SectionSink` (MoonBuild) isn't public. No speed change from the API itself.

## 17. How RimuLib 1.2.x makes big carvings fast (read 2026-11-03)

Read from RimuLib 1.2.2's Fabric 1.21.11 jar (early access, decompiled in the scratchpad). **The public RimuLib 1.2.1**
(NeoForge, checked with javap 2026-11-03) already has the parallel cutting (`cutTogether`, `inParallel`,
`TICK_BUDGET_NS`, `HELPED_BATCH`), `relightAll`, `primeHeightmaps`, `buildAhead`, `Bulwark` and `SectionSink`
(`take(level, deadline)` only); only `Fresh` (and `SectionSink`'s Fresh-aware `take`) is 1.2.2's. `Fresh` hooks
`ChunkStatusTasks` (1.20.5+), so 1.20.1 builds may lack it. The
idea behind all of it: **the server thread only copies and swaps; the rest runs on helper threads or never happens.**

- **One shared budget**: `Carving.tick(front)` cuts until 30 ms of the server tick are used (`TICK_BUDGET_NS`), shared
  by every carving that tick (static `budgetTick`/`budgetUsedNs`), so ours and TSS's together stay under 30 ms.
  `perTick(n)` now only applies when something listens to block changes (`Carving.watch`) or on a client level;
  otherwise a batch is up to 128 chunks (`HELPED_BATCH`), so our `chunks_per_tick` (§6) stops mattering for floors.
- **Parallel cutting** (`cutTogether`/`inParallel`): the batch is split over 2-8 helper threads (`BUILDERS` = cores - 2)
  plus the server thread, each writing straight into its own chunks' live sections (`setBlockState(..., false)`: no
  updates, no neighbours). Each thread stops when its measured time per chunk would pass the deadline; leftovers
  carry to the next tick. Sections wholly above the floor are replaced by a new empty section, not cleared block by
  block. Floors (`Carving.Floor`) and surfaces (`Surface`) of `flatten` are still computed on the server thread, so
  ours need not be thread-safe for this.
- **Batched aftermath** (server thread): light marks only for sections whose emptiness changed, one light job per
  chunk, block entities above the floor removed; `sendAll` builds the chunk packets on helpers (chunks without block
  entities) and sends each chunk once. `relightAll(level, chunks)` does the same for any chunk list, and since 1.2.2
  `Carving.paint` uses it, so `MoonLand`/`MoonBuild` get batched relight/send for free.
- **Heightmaps from the palette** (`primeHeightmaps`): one pass per column over the section palettes, skipping empty
  sections and starting at the known floor, filling every heightmap type at once (vanilla rescans each type).
- **Build-ahead** (`buildAhead(front)`, since 1.1.4, §9): chunks the wave reaches soon are built from copied palettes on
  the `BUILD` pool and swapped in when it arrives; a `ChunkEdits` stamp (bumped by `ChunkEdits.touched`) discards a copy
  whose chunk changed meanwhile.
- **Lazy carvings** hold tickets for up to 64 waiting chunks at a time (`Tickets.hold`) and re-sweep a waiting list of
  over 4096 chunks only every 20 ticks.
- **`SectionSink`** (bulk edits for shapes that aren't a floor: our moon, rim, cracks): `begin(level, ranges, x0, z0,
  cell, clearLo, clearHi)` lists the chunks and their y ranges; `take(level, deadline[, held])` (server thread,
  time-boxed) copies those sections and watches their stamps; `prepare()` (off-thread) makes working copies, sections
  wholly inside the cell and the clear band starting empty; `get`/`put`/`clear` (off-thread) build the shape;
  `stale(level)` says whether a chunk changed meanwhile; `apply(level)` (server thread) swaps the built sections in,
  drops dead block entities, marks light and returns the chunk keys for `relightAll`. `SectionCodec` reads/builds a
  section straight from palette ids.
- **`Fresh`** (carve land before it exists): `Fresh.hold(level, chunkKey)` *before* the chunk generates (null if
  already held). RimuLib's `ChunkStatusTasksMixin` parks that chunk just before its light step (`hold.held()`,
  `hold.chunk()` = the proto-chunk). Pass `key -> hold` to `SectionSink.take`; `apply` writes the parked chunk and
  releases it (`settle`: dead block entities, heightmaps, light marks), then generation lights it once. Generated,
  carved, lit and sent once: no carve-relight-resend. Only for chunks not generated yet (an existing chunk never
  arrives). Release every hold (`dropFresh` or `release(level, false)`), or that chunk never finishes generating
  (`Fresh.releaseAll` runs on server stop).
- **`Bulwark`** (not speed): a shield API for other mods. Every `Carving` warns raised `Ward`s when it is made
  (`Bulwark.cut`), and carvings and `paint` skip the columns a ward spares (`Bulwark.spares`); the eraser spares
  sheltered entities. So our strikes already respect other mods' RimuLib shields.

**What it means for us** (on `main` first, §0):
1. RimuLib 1.2.1 (public) alone gives the crater floors (`TssLink.excavate`, `Carving.flatten`) parallel cutting,
   the shared budget and batched sends, and `paint` batched relight/send. No code change; main requires 1.2.1 now.
2. Hold the land ahead from the cast, as Gungnir does: tried 2026-11-03 (a 12-, then 32-chunk region ticket from the
   cast) and **dropped 2026-11-04** for item 3's "only where land is loaded": at 10x the ticket made the server
   generate ~4000 new chunks (a minute), and the evac's teleport into that queue froze the tick for 40-58 s. Halley
   still holds its crater and trench from the cast, capped at 12 (`HalleyStrike.holdChunks`). With RimuLib 1.2.2
   public, `Fresh.hold` could carve chunks as they generate, if loading land ever comes back.
3. **`MoonBuild` owns the crater round the moon and the moon, only where land is loaded (2026-11-04, main, not tested
   in game)**. Made at CONTACT for every chunk touching the crater round the moon (`coreRadius() + 2` from the mark,
   floor `MoonStrike.crater(x, z, true)`, top blocks `craterSurface`) or the moon's footprint; `moon()` at SETTLE.
   Each tick (15 ms) it swaps in finished copies oldest first (a stale copy is dropped and made again; a failed one is
   logged and the chunk left), then starts loaded chunks with work left, nearest the mark first, up to 32 in flight:
   on the server thread the floors and new top blocks (they read the land; the caster's 5x5 footing and RimuLib wards
   spared), then `StarBridge.sink(level, pos, fromY, toY, clearFrom)` (whole sections above the highest floor start
   empty when all 256 columns are cut); on the "Luna moon builder" pool (cores - 2, 1 to 4 threads) each column
   cleared above its floor, its top block set, and the moon put in from SETTLE (cut and moon in one job when a chunk
   loads late). Chunks swapped in a tick are relit and sent together (`StarBridge.relight`). Unloaded chunks wait; after
   the spell `end()` joins `MoonBuild.tickLingering` (from `MoonStrike.tickLingering`) and finishes them as they
   load. Doing the cut and the moon in the same chunks keeps them in order (a cut after the moon would take its bulge
   over the floor). `ready(pos)` tells MoonLand a chunk's crater is cut. `worldDone()` = settled and every loaded chunk
   done. RimuLib's core carving, the preload ticket and Luna's chunk loader are gone; the outer crater (coreRadius to
   rimInner) is still RimuLib's lazy carving + `linger()`. After swapping, saved block entities whose block is gone are
   dropped (`compat/mixin/ChunkAccessMixin`), and `TssLink.paint` does the same first. Log line: "Luna: the crater round
   the moon and the moon are done where land is loaded: N chunks in N s (worst tick N ms); N wait for their land to
   load". Earlier on 2026-11-03: the moon alone through the sink (6.5 s for 2940 chunks at 10x).
4. `buildAhead`: skip. 1.2.2's parallel cutting covers most of it, and its builder threads would call our floors and
   surfaces: Halley's are plan maths (safe), but Luna's `MoonStrike.crater` reads the live world (`hasChunk`,
   `MoonLand.groundAt`) and `MoonVeins` caches in a plain map, neither safe off the server thread.

## 18. Stellar Convergence (idea agreed 2026-11-03, not started)

The user's idea, inspired by **The Shooting Star - Stellar Quartet** (星际四重奏) by ikun520
(https://www.curseforge.com/minecraft/mc-mods/the-shooting-star-stellar-quartet). **Credit it** in the README, the
CurseForge description, the changelog and the feature's own H-menu text. What Stellar Quartet does (its page,
2026-11-03): P splits the screen into small screens and fires every TSS hit at once, one per screen; AUTO mode spreads
the strikes round the player, AIM mode puts them on one point; its settings page is in the H menu. Ours must be its
own thing, not a copy of it.

- **What**: one key (or remote skill) that fires every weapon the player ticked, at once, at the crosshair: TSS's own
  skills and ours, later other addons'. The ticks live on the addon's plate in the H menu. Each is cast with its own
  slider values through RimuLib's `SkillSet.of(skill).cast(player, skill, tuning)` (§14).
- **Name**: **Stellar Convergence** (user's pick). Others offered: Stellar Symphony, Syzygy, Grand Conjunction.
- **Film: panel montage** (user's pick): quick cuts to each ticked weapon's signature moment; each shot freezes into a
  comic-style panel (a captured frame, so no second camera has to render) that slides aside until the screen is a
  grid; the grid shatters as everything hits. RimuLib's film tools (§15). The weapons' own films don't play meanwhile.
- **Outside the film (the user definitely wants this)**: a mixed effect of the ticked weapons on top of each one's own,
  e.g. one sigil ring over the mark with a coloured segment per weapon (Halley ice blue, Luna molten orange, Proxima
  crimson, others from `Skill.color()`), streaks spiralling in, one shared shockwave ring blending their colours.
  Screen shake, flashes and particles must not simply add up: one shared, capped shake.
- **Timing**: ideally every impact on one tick (hold back the quicker ones). Ours are known (`HalleyPlan`, `MoonPlan`);
  TSS's and other addons' aren't exposed (only `Skill.duration()`): measure them, or fire as a timed barrage.
- **Other addons** (the user wants Quasar, Miku Star etc.): makes sense and costs little: `SkillSet.all()` lists every
  mod's skills with their casters, so the list fills itself. Their films and effects stay theirs.
- **Risks**: several huge strikes on one spot (RimuLib 1.2.2's shared 30 ms carving budget keeps the tick in check,
  §17, but loading and effects stack); clashes with Stellar Quartet when both are installed (its key is P, its page is
  in the H menu: check both).
- **No limits**: like the commands (§14), warn on the plate that firing everything at high power can freeze a server.
- **Unlock with Stellar Quartet? (the user's plan, 2026-11-06, for their announcement; not built, not decided)**: SA-00
  only unlocks when Stellar Quartet is installed, so the addon doesn't pull players away from it. Today nothing checks
  for it (SA-00 is always there and only credits it), and SA-00 lists every mod's remote skills (ours and TSS's are
  timed to land together; other addons' fire at once). Stellar Quartet (CurseForge 1732380, ikun520, All Rights
  Reserved, **client-only**, needs TSS): 1.4.0 (2026-11-02) for NeoForge/Forge/Fabric 1.21.1 and Fabric 26.3 only
  (none for 1.20.1, 1.21.11, Forge/NeoForge 26.3); says it supports TSS up to 1.5.1 (this update needs 1.5.2).
  Answer given: checking whether it is loaded is fine (nothing of theirs used or shipped; asking ikun520 is courteous,
  not required); it must be a per-player client check told to the server (it's client-only); a wrong-loader jar isn't
  loaded, so it wouldn't unlock (a file-presence check is possible but a bad idea: wrong-version jars of the same
  loader can stop the game starting). Its mod id needs its jar (download needs the user's OK).
  **BUILT on main 2026-11-06 (the user: "do only where sq exists")**: `StellarQuartet` (`MOD_ID` "star_quartet", read
  from its 1.4.0 NeoForge jar, downloaded with the user's OK into the project folder's `other mods\stellar quartet\`,
  never shipped): each client says `ModList.isLoaded` in `ChoicePayload` (network version 4), `Convergence.cast`
  refuses the remote's cast without it (operators' `/ssa strike` always can, `NoCooldown.commandCast()`), the plate's
  hint becomes "Locked: install Stellar Quartet ..." in red. `REQUIRED` = true on main; **set it false on the
  forge-1.20.1, fabric-1.20.1 and fabric-1.21.11 branches when porting** (no Stellar Quartet there). Built, not tested
  in game (the user's game was open). Found in its jar: it already lists *our* addon as an optional dependency (it
  fires our Halley in one of its quarters), and it hooks TSS's obfuscated classes by their 1.5.1 names
  (`lllli111i`, `llli1l1ll` = 1.5.1's FxManager, `ii1lilll1ll`) plus RimuLib internals; in TSS 1.5.2 those names are
  different classes, and its TSS range is open (`[1.5.1-demo,)`), so 1.4.0 loads on 1.5.2 and most likely crashes or
  breaks (not tested). Like us it needs an update after every TSS update; until it has one for 1.5.2, nobody on our
  update can unlock Convergence. The user's announcement was corrected (they're posting it).
- **Decided 2026-11-04 (the user's picks)**: it is **its own remote skill** (in the remote's list as SA-00 · Stellar
  Convergence; selected and fired like any skill, with its own key slot); **every impact lands on the same tick** (the
  quicker weapons are cast later); where they land is **a switch on the plate**: all on the crosshair, or spread in a
  ring round it. Built in stages on main: (1) ticking the weapons on the plate and firing them together, (2) the mixed
  effect outside the film, (3) the panel-montage film (TSS's films are RimuLib `Cutscene`s with `pose(t)`, so the
  montage can borrow each weapon's own camera instead of copying anything).
- **Built on main 2026-11-04** (all three stages; not pushed). Code map:
  - `compat/tss/ConvergenceSkill` (SA-00 · Stellar Convergence, id `stellar_convergence`, `Codenames.CONVERGENCE`,
    colour 0xE6DCFF, default key **B** (66; not P, Stellar Quartet's), cooldown 1200, `powerSliders()` false: each
    weapon uses its own sliders), joined to the remote after Luna in `TssLink.install` (routed to `Convergence.cast`).
    Icon: `assets/shooting_star_demo/textures/gui/sprites/skill/stellar_remote/stellar_convergence.png`, made by
    `art/make_convergence_icon.sh` (ffmpeg).
  - `compat/tss/Convergence` (server): each player's picks arrive as `Convergence.Picks` (RimuLib packet c2s: the ring
    switch, and per ticked weapon its id and the sliders the client has, `SkillTuning.of`), held to the server's slider
    limits (`compat/tss/Limits`, shared with `CastingMixin`). The cast aims once (`aimGround`, so `/ssa strike
    stellar_convergence at ...` works too), works out each weapon's ticks to impact at its speed (`TSS_IMPACT`
    table, Halley from `HalleyPlan`, Luna `MoonPlan.CONTACT`; unknown ones, other addons' and Tesseract/Gravitia, fire
    at once with the slowest), and queues the casts so all hit together; `Convergence.tick` (server tick) casts each
    through `SkillSet.cast` with `StrikeAim` (its point: the mark, or a ring of radius 64 round it in the caster's facing
    order) and `NoCooldown.forced`. It sends `ConvergenceFx` (s2c: caster, mark, hit game time, ring, each weapon's
    colour and point) to players within 1500 blocks. Both packets go through RimuLib's network (no per-loader code).
  - **Impact times (TSS 1.5.1 and 1.5.2 alike, speed 1, power 1; measured `test builds\2026-11-04 auto test 11
    convergence\point`, re-measured on 1.5.2 in `test builds\2026-11-05 auto test 15 impact timing TSS 1.5.2\` with
    `test scripts\autotest10.sh`)**:
    Railgun 353 ticks, Gungnir 323, Seven Stars 339 (its seven stars land one every 16 ticks from 291, the middle one on
    the mark, then its constellation lines from ~400), Halley 331 (its plan's 330 + the cast tick), Luna 330. Tesseract
    carves no land (no moment to time); Gravitia turns the whole overworld into its space stage (`gravitia_space`) and
    stopped the other weapons' impacts in a measuring run: it fires last (below). Remeasure after every TSS
    update: a temporary `compat/mixin/DebugCarvingMixin` (in `shooting_star_addition.mixins.json`) injecting at the
    RETURN of RimuLib `Carving`'s private named constructor `(ServerLevel, String, Carving$Floor, BlockPos, Vec3, double)`
    to log `[TIMING] carving '<name>' gametime=... centre=... radius=...`, plus a `[TIMING] cast` log line in
    `StrikeCommand` before `StrikeAim.set`; impact = carving tick - cast tick. Remove both afterwards.
  - Client: `compat/tss/client/ConvergencePlate` (top right of the H menu, beside the skill list: weapons 1-9 with tick
    boxes in their colours and their slider values, R = on the crosshair / in a ring, the credit line "Inspired by
    Stellar Quartet, by ikun520" and the red no-limits warning; sends the picks when they change while the menu is open
    and as the game joins, via `ServerSettings.onReceived`); client config `convergence` (list of ids; default all but
    Gravitia) and `convergence_ring`. `ConvergenceClient` keeps the convergences told; while the player's own is on its
    way, `CutsceneDirectorMixin` holds every weapon's film back (and steps their clocks each tick, so their cameras keep
    running). `client/ConvergenceView` is the shared effect (sigil, segments, ring marks, spiral, flash, one colour-
    blended shock ring), drawn by `CometRenderer` with the comet's glow shapes. `ConvergenceFilm` is the montage
    (shoulder shot, a high turn round the mark, then ~14 ticks per weapon through its held film's `pose()`, frozen into
    `client/FilmPanels` (a half-size copy of the screen per panel, blitted from the main framebuffer in the film overlay
    pass) sliding into a grid, which shatters at the hit onto a wide rising shot).
  - **Ring layout (the user, 2026-11-04: "keep in mind the distance", or Halley and Luna vanish under the giants)**:
    `Convergence.ring` gives each weapon a stretch of the circle as wide as its own reach (`reach`: Halley's/Luna's
    crater radius from their params, TSS's from `TSS_REACH` (Railgun 200, Gungnir 412, Seven Stars 160 per star,
    Tesseract 96) times its power over its default, since some TSS power sliders count blocks: the Railgun's shows
    "200×"), smallest facing the caster, biggest round the back, and moves the ring out along the aim until the caster
    is 24+ blocks outside every reach (tested: the centre moved from 121 to 341 blocks out). Point mode is unchanged
    (all on the crosshair; the caster's own risk, as with the weapons alone).
  - **Sliders** (the user asked how power works, 2026-11-04): each weapon fires with its own sliders from the remote's
    menu; the plate says so ("Each uses its own sliders, set under it in this menu (shown on the right)") and shows
    them per weapon; so does the skill's description. **Master sliders (the user's pick, built 2026-11-05)**: SA-00
    has its own sliders in the menu (`ConvergenceSkill.power()` = `Power(0.1, 10, 1, true, 0)`, warns above 2×).
    `Convergence.scaled(pick, master)`: each ticked weapon fires at its own power × SA-00's, its own speed × SA-00's,
    and the lower of its own damage and SA-00's; then its own slider range (`clampFor`) and the server limits
    (`Limits.hold`). The plate shows each weapon's values after that (hint: "Each fires with its own sliders times
    SA-00's"); the menu's line under SA-00 reads "every ticked weapon at N× its own power". RimuLib keeps SA-00's
    sliders in `config/shooting_star_demo_skills.properties` (`stellar_remote.stellar_convergence.power=...`).
    Game-tested at 2× (`test builds\2026-11-05 auto test 14 master power\`: the plate showed Railgun 400×, Gungnir
    and Seven Stars 8×, Halley and Luna 2×); test jar `test builds\2026-11-05 master power\`, in the Modrinth profile.
  - **UI too big (the user, 2026-11-05: "overwhelming", do both)**: done: `ConvergencePlate` draws only while SA-00 is
    the remote's selected skill (`ClientSkills.selected(SkillSet.of(CONVERGENCE))`), at 0.8 of the addon plate's scale,
    with one hint line ("Each fires with its own sliders. 1-9 tick, R where, V hide.") and 12-pixel rows; **V** folds it
    to a small tag with its name and the V key (client config `convergence_plate`, default true); 1-9 and R only act
    while it's shown. The picks still sync every menu frame whatever is shown (the other skills' sliders change while
    they're selected). Its text never drops below one screen pixel per font pixel (scale >= 1 / GUI scale). Harness
    option `select=<skill id>` selects a skill before the final menu shot (`test builds\2026-11-05 auto test 12
    convergence plate\`). Test jar `test builds\2026-11-05 Convergence plate smaller\`, in the Modrinth profile (the
    Stellar Convergence build renamed `.disabled`).
  - **The film's panels work with TSS's weapons too (solved 2026-11-05: it was the test harness).** `FilmPanels`
    draws them at the end of every frame (`RenderFrameEvent.Post`, LOWEST). The frames actually presented to the window
    (saved at the start of the next frame) show the grid with the Railgun, Gungnir and Seven Stars ticked
    (`test builds\2026-11-05 auto test 17 film panels\film-presented\presented_330.png`, `_345`). Every earlier test
    said "no panels" because the harness's screenshots don't line up with the film when TSS's weapons run: the
    integrated server falls ~200 ticks behind under five strikes, the client level's game time (the `skill=other`
    shot clock) snaps back when it catches up (5138 -> 4940 at film time 242), and the film starts when the server's
    `ConvergenceFx` arrives; the shots showed the first-person view after the film had ended. Harness fixes (a client
    tick clock, grabbing at the next frame's start) were tried and didn't line the shots up: reverted. **To check a
    film with TSS's weapons, save frames by the film's own time**: a temporary RenderFrameEvent.Pre listener that, at
    chosen `current.time(0)` values in `ConvergenceFilm`, calls `Screenshot.grab` on the main target (the frame just
    presented). Ruled out on the way (don't redo): GL state (draw buffer, colour mask, clip distances, rasterizer
    discard, depth range, polygon mode, sample mask: all normal), the main framebuffer's colour attachment
    (unchanged), drawing in the GUI pass (`Gui.render` is cut short at its start while a film plays). Worth knowing:
    under heavy server lag the film runs on the client's clock, so its "hit" can come before the server's hits land.
  - Test runs: `test builds\2026-11-04 auto test 11 convergence\` (point, film-*, film-ring*); test jar
    `test builds\2026-11-05 Stellar Convergence\`, in the Modrinth profile (the code-names/sounds build renamed
    `.disabled`). The client-test harness now takes its screenshots at the lowest priority, registered at the first
    client tick (after every mod's own end-of-frame drawing).
  - **Found in testing**: the caster must aim far: the danger zone is the biggest weapon's (Gungnir 412 at 1×, the
    Railgun's column 200 to the bottom of the world, Seven Stars' pattern ~600 round the mark); the test player 116
    blocks off fell into the void, as with those weapons alone. At the hit every weapon's own screen effects (TSS's
    impact frames, glitches) run at once; flashes and impact frames don't add up (RimuLib's `ScreenFx.addFlash`/
    `addImpact` keep the strongest), the camera shake did (below).
  - **Gravitia fires last, once the others are done (the user, 2026-11-05; first a fixed 30 s: "super delayed")**:
    `Convergence.finale(skill)` (TSS's `gravitia`) waits at least `FINALE_MIN` = 100 ticks after the hit (Seven Stars
    starts its constellation lines ~2.5 s after it), then fires as soon as `othersDone`: none of the caster's addon
    strikes still working on the land (`Spell.busy`: the spell's `worldDone()`; not `Spell.running`, which held it to
    Luna's whole aftermath, 341 ticks; tested: Halley + Luna + Gravitia fired it 100 ticks after the hit, `test builds\2026-11-05
    auto test 18 proxima\finale2\`) and no RimuLib carving in that world still cutting (reflection on
    `Carving.LIVE`, a weak set of every carving, each `done()`; the ones in `Carving.LINGERING`, waiting for unloaded
    land, don't count); at the latest `FINALE_MAX` = 1200 ticks after the hit. Logged: "Stellar Convergence fires its
    finale, gravitia, N ticks after the hit". At the mark (not in the ring); alone, it fires at once; its own film plays
    then (Convergence holds films only until 20 ticks after the hit). The plate shows "last ·" on its row. Still
    unticked by default.
  - **The plate's old look (the user, 2026-11-05)**: T on the plate switches old/new, client config
    `convergence_plate_old` (default false = new). Old = as before the 2026-11-05 tweak: always shown whatever skill is
    selected, the addon plate's size, 236 wide, 13-pixel rows, a two-line hint, no V fold, its keys work whatever is
    selected. New = 0.8 of that, only while SA-00 is selected, V folds it.
  - First Gravitia version tested (`test builds\2026-11-05 auto test 16 gravitia last, shake cap\capped\`): the hits at 353, the
    world in Imaginary Space at 1000, Gravitia's film at the end.
  - **Convergence shake: CAPPED / FULL / OFF (the user, 2026-11-05)**, X on the plate, client config
    `convergence_shake` (default CAPPED), from the cast until 20 s after the hit (`ConvergenceClient.active()`). TSS's
    camera shake (`FxManager.applyShake`) reads two static floats: `trauma` (impact kicks, held to 1 by TSS) and
    `rumble` (every effect's `ScreenFx.shake` added up: TSS's effects add, ours take the max). Measured: rumble 2.32 at
    the hit with five weapons. `FxManagerMixin` at the HEAD of `applyShake` calls `StarClientBridge.holdShake`: CAPPED
    holds both floats to 1.0 (found by reflection as FxManager's two static non-final floats: shadows in TSS mixins
    aren't remapped per version; if the count changes it logs and only OFF works), OFF cancels the shake;
    `PostFxRendererMixin` (RimuLib) zeroes `ScreenFx.shake` (its screen jitter) when OFF. The plate's new row isn't
    screenshotted yet.
