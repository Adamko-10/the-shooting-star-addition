#!/usr/bin/env node
// The 2.0.0 changelog for players, one per branch (GitHub release notes, reused for CurseForge).
// node dev/publish/changelog_200.js [out dir]   writes <out>/<branch>.md (default ~/.tssa-ci/publish/2.0.0/)
// In Markdown changelogs, never a "(" right after "]" (CLAUDE.md): checked below.
const fs = require("fs");
const os = require("os");
const path = require("path");

const OUT = process.argv[2] || path.join(os.homedir(), ".tssa-ci", "publish", "2.0.0");

const HEAD = {
  "main": "**For Minecraft 1.21.1 with NeoForge 21.1.x.** Goes on the server and on every client.",
  "forge-1.21.1": "**For Minecraft 1.21.1 with Forge 52.1.16+.** Goes on the server and on every client.",
  "forge-1.20.1": "This jar runs on both **Forge and NeoForge 1.20.1**. Goes on the server and on every client.",
  "fabric-26.3": "**For Minecraft 26.3 with Fabric Loader 0.19.5+ and Fabric API.** Goes on the server and on every client.",
  "fabric-1.21.11": "**For Minecraft 1.21.11 with Fabric Loader 0.17.0+ and Fabric API.** Goes on the server and on every client.",
  "fabric-1.21.1": "**For Minecraft 1.21.1 with Fabric Loader 0.17.0+ and Fabric API.** Goes on the server and on every client.",
  "fabric-1.20.1": "**For Minecraft 1.20.1 with Fabric Loader 0.17.0+ and Fabric API.** Goes on the server and on every client.",
};

const only = (b, list, text) => (list.includes(b) ? text : "");
const not = (b, list, text) => (list.includes(b) ? "" : text);
const NO_SKY_PASS = ["fabric-1.21.11", "fabric-26.3"];
const is263 = b => b === "fabric-26.3";

const body = b => {
  const varKey = is263(b) ? "Z" : "G";
  const holdKey = is263(b) ? "`\\` (backslash)" : "**]**";
  return `
The biggest SA Series update yet: **SA-03A · Roche**, **SA-03B · JuMBO** (with **REPEL**), **SA-04B · Proxima CME**, new film modes, and 44+ new sounds.
Works with **The Shooting Star 1.6.1** and needs **RimuLib 1.3.1** or newer.

### SA-03A · Roche
- Shares the **SA-03** row on the Stellar Remote with JuMBO (press **${varKey}** on SA-03's card in the remote menu to switch between them; each keeps its own sliders).
- A rogue ice world crosses Earth's Roche limit in the sky, cracks open from within, unravels into a glowing planetary ring, and rains ice meteors down on the land.
- Leaves frosted craters, a glowing **Ring Shard** block (minable with a pickaxe), and a lingering ring in the sky that sheds shooting stars at night.
- Includes its own film and custom music (put your own \`roche.ogg\` in \`config/shooting_star_addition/music/\` to replace it).

### SA-03B · JuMBO
- The second skill on the **SA-03** row: a rogue gas giant rises across the sky, stops Earth's spin, and batters the land with gale winds, gusts, flying debris, torn-off mountain lumps, deep fissures, tornadoes, and a coastal drawback and tsunami surge before locking in time overhead.
- **REPEL**: while JuMBO is held in time, a banner at the top of the screen says **"Press H, then L to repel it"**. Press **L** in the remote menu to trigger the **REPEL** cutscene and push JuMBO away as a shockwave echo rolls across the land and time resumes (it also lets itself pass after ten minutes).
- Full arrival and REPEL films with custom soundtracks and world sound effects.
- **Distant Horizons helper**: pauses distant chunk generation while JuMBO tears up the land (\`jumbo_hold_far_land\`, on by default) and restores it afterwards.

### SA-04B · Proxima CME
- Shares the **SA-04** row on the Stellar Remote with SA-04A Proxima (press **${varKey}** on SA-04's card to switch between Solar Flare and CME; each keeps its own sliders).
- Proxima Centauri's Dyson sphere strains, squeezes the star, and fires a Coronal Mass Ejection through an orbital gate and into the heavens over the land, sweeping the terrain with a wall of fire, shockwave, and charred ruins.
- **Extended cutscenes** (**;** in the remote menu): switches between the 59 s cut and the 102 s extended cut with extra shots (set by the caster for everyone watching).
- **Educational mode** (**'** in the remote menu): shows short science notes during the films on your screen (mixes freely with Extended cutscenes).
- SA-04A's charging title card now reads **SOLAR FLARE** so it stays distinct from SA-04B's **CORONAL MASS EJECTION**.

### Settings, audio and quality of life
- **Hold to cast** (${holdKey} in the remote menu, off by default): stops holding right-click with the Stellar Remote from firing skills repeatedly.
- **Megalophobia mode** (**9** on SA-03's cards): keeps Roche and JuMBO under about 10 degrees wide in the land's sky.
- Over 44 new sound effects and soundtracks made from real recordings.
- Code is now licensed under **MIT** (except \`compat/tss/\` and \`tools/tss/\`); textures, sounds and other assets remain All Rights Reserved.${only(b, NO_SKY_PASS, `

### Notes for this Minecraft version
- Shader-pack behind-the-clouds sky pass and JuMBO's wind-driven clouds / bald spot are not on this version yet (the planets in the sky, rings, wind, fissures, tornadoes, tsunami, CME heavens and all films are here).${is263(b) ? `
- Key differences on Fabric 26.3: **Z** toggles Epic mode and switches SA-03 / SA-04 variants, **]** is Proxima's skill key, and \`\\\` (backslash) toggles Hold to cast.` : ""}`)}

### Credits
- The Shooting Star and RimuLib by **rimuru_dev**. Music by **DOM_MusicST** and **FarzanNB**. Earth imagery from NASA Blue Marble / Black Marble and Solar System Scope (CC BY 4.0). Stellar Convergence inspired by Stellar Quartet by **ikun520**.
`;
};

fs.mkdirSync(OUT, { recursive: true });
for (const [b, head] of Object.entries(HEAD)) {
  const text = (head + "\n" + body(b)).replace(/\n+$/, "") + "\n";
  if (text.includes("](")) throw new Error(b + ": a \"(\" right after \"]\"");
  fs.writeFileSync(path.join(OUT, b + ".md"), text, "utf8");
  console.log(b, text.length);
}
