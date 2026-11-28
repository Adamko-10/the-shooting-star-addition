#!/usr/bin/env node
// The 1.9.1 changelog for players, one per branch (GitHub release notes, reused for CurseForge).
// node dev/publish/changelog_183.js [out dir]   writes <out>/<branch>.md (default ~/.tssa-ci/publish/1.9.1/)
// In Markdown changelogs, never a "(" right after "]" (CLAUDE.md §0): checked below.
const fs = require("fs");
const os = require("os");
const path = require("path");

const OUT = process.argv[2] || path.join(os.homedir(), ".tssa-ci", "publish", "1.9.1");

const HEAD = {
  "main": "**For Minecraft 1.21.1 with NeoForge 21.1.x.** Goes on the server and on every client.",
  "forge-1.21.1": "**For Minecraft 1.21.1 with Forge 52.1.16+.** Goes on the server and on every client.",
  "forge-1.20.1": "This jar runs on both **Forge and NeoForge 1.20.1**. Goes on the server and on every client.",
  "fabric-26.3": "**For Minecraft 26.3 with Fabric Loader 0.19.5+ and Fabric API.** Goes on the server and on every client.",
  "fabric-1.21.11": "**For Minecraft 1.21.11 with Fabric Loader 0.17.0+ and Fabric API.** Goes on the server and on every client.",
  "fabric-1.21.1": "**For Minecraft 1.21.1 with Fabric Loader 0.17.0+ and Fabric API.** Goes on the server and on every client.",
  "fabric-1.20.1": "**For Minecraft 1.20.1 with Fabric Loader 0.17.0+ and Fabric API.** Goes on the server and on every client.",
};


const body = b => `
A small patch on top of 1.9.0, for **The Shooting Star 1.6.1** and **RimuLib 1.3.1** (both updated on 27 November).

### Changed
- Works with **The Shooting Star 1.6.1** and needs **RimuLib 1.3.1** or newer. 1.9.0 wouldn't load next to The Shooting Star 1.6.1.
- Still on The Shooting Star 1.6.0? Keep version 1.9.0 of this addon (it works with that one).

Nothing else changed: everything from 1.9.0 is here as it was.
`;
fs.mkdirSync(OUT, { recursive: true });
for (const [b, head] of Object.entries(HEAD)) {
  const text = (head + "\n" + body(b)).replace(/\n+$/, "") + "\n";
  if (text.includes("](")) throw new Error(b + ": a \"(\" right after \"]\"");
  fs.writeFileSync(path.join(OUT, b + ".md"), text, "utf8");
  console.log(b, text.length);
}
