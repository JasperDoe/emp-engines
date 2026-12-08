# Empyrean Engines — Project Handoff (2026-11-21)

Context primer for continuing work in a new chat. Covers the modpack's state, workflow, and the 0.2/0.3 roadmap.

## What it is
- **Create: Empyrean Engines** — NeoForge 1.21.1 modpack, built on Create + Create Aeronautics + Sable. For a 10–15 player SMP.
- Local repo: `C:\Users\neils\Downloads\SkyBound Master` (git, branch `main`).
- GitHub: `github.com/JasperDoe/emp-engines` (public). Push with `_push_github.bat`.
- Client pack ships via **GitHub Releases** (zip is too big for git). Players import the CurseForge `.zip`.
- Server: **Shockbyte**, `209.102.250.155:9045`, NeoForge **21.1.267**, 6 GB, fresh world + Chunky pre-gen.

## Versioning & timeline
- **0.1** = live baseline (deployed + released). Frozen until 0.2 ships.
- **0.2** (current): research locks, quests, balancing / recipe changes, remove elytra.
- **0.3** (next): remodels, renames, fixes of the custom mods.
- **0.4+**: new content and mods.
- **Dev model:** live 0.1 is frozen; all 0.2 work is local + tested in single-player; don't redeploy the server or republish the release until 0.2 is finished, then bump `pack/pack.toml` version → rebuild → deploy → publish `v0.2.0`.

## Done this session
- **Server stabilized.** Root causes found: (1) Windows zip stored backslash paths → Linux host unpacked flat files — fixed so `build-server.ps1` writes forward-slash zip entries; (2) lag was **GC pauses from memory pressure** + chunk-gen throughput, NOT CPU (spark: median tick 8 ms, TPS ~20, but heap at 93% and a 2790 ms GC spike). Lowered `view-distance=8`/`simulation-distance=6`, fixed server `Xmx` 10G→5G.
- **Chunky** added server-side for pre-gen. **Distant Horizons made client-only** (`side=client`) — DH + Chunky crashed the dedicated server (DH's Chunky hook throws "Chunky is not loaded" on first chunk load). Consequence: DH renders only chunks a player has loaded; pre-gen does NOT feed DH (that needs server-side DH). Accepted as fine for an SMP.
- Removed **diet (AppleSeed)** and **skycreeps** (both via `remove:` in `mods.txt` — deleting the pack file alone lets `update-client` resurrect them). Kept **StreamsReflowing** (spark showed 0.07% — negligible).
- DH client render distance → **40** (`lodChunkRenderDistanceRadius`, kept across updates via install-client keep-list).
- GitHub repo + release workflow set up; stripped README/CHANGELOG/COMPATIBILITY/docs from the repo (raw code only); `mods.txt` kept (it's the mod list, not a doc).
- **Elytra removed** via the Disabler mod (`config/disabler-server.json` → `blocked_items: ["minecraft:elytra"]`). Reload the SP world to apply.

## Pending 0.2 (in progress)
- **Research locks** — harder, tiered. Target costs: 10 andesite / 100 iron / 1000 brass, escalating by age (Andesite → Alloy → Brass → …). Gates were turned OFF earlier this session (to fix EMI hiding recipes); 0.2 re-enables them harder. User building research + quests **manually**. Still need: tier→cost ladder for the higher ages, what's gated behind each tier, and gate style (hidden in EMI vs visible-but-uncraftable).
- **Quests** — user building in the FTB Quests in-game editor (live, no restart).
- **Balancing / recipe changes** — incl. more ore/early-game processing recipes (e.g. andesite mechanism intermediates) via KubeJS.
- **Resource packs auto-load on install** — recommended fix: add **Default Options** + **Balm** (both client-side, NeoForge 1.21.1), then `/defaultoptions saveAll` to snapshot the pack selection and ship the `defaultoptions` folder. (Alternative: ToF Neo Packs, but no order/selectivity control — your pack needs FA Player Extension above Fresh Animations and the optional "recolourful dark" left off.)

## 0.3 research (mod candidates found)
- **Structures generating over air (Terralith):** *SGI: Foundations!* (fills cavities, adaptive slopes, biome-consistent surface) — direct fix. *Moog's Structure Lib* (already installed) 2.0.2 improved floating too.
- **Infinite Create drills:** *Create ReAutomated* (KubeJS-customizable drills/nodes — best fit for custom progression), *Create: Rock & Stone*, *Create Ore Excavation*. **Avoid Resourceful Refinement** — warns Create Aeronautics incompatibility.
- **Processing recipes:** *Create: Geological Processing* (renewable recipes, e.g. Tuff = Andesite + Cobblestone + Lava; pure recipe addition).
- **Pinned for 0.3 (found 2026-12-07): three Many More Mechanisms parts have no recipe.** The mod ships no recipes, only KubeJS templates it copies into `kubejs/server_scripts/CreateMMM-BaseRecipes`, which `tools/cleanup-redundant.ps1` deletes on purpose. The pack writes its own recipes for the Andesite, Waterproof, Low Heat and Brass Mechanisms, but none for the **Physics Mechanism** (Exploration Age costs 16, and Electric Age needs Exploration Age, so everything after the Brass Age is blocked), the **Heat Mechanism** (Heat Components research and quest) or the **Energy Mechanism** (Electric Age quest).
- Also 0.3: reduce structure generation ~15%, sky villages −30% and above-water-only (Create: Sky Village config + placement), foundry textures, air-raid/night-raid text 1:1 with vanilla raids.
- **Shaders (hard):** Aeronautics contraptions casting weird shadows, DH turning things invisible, layer issues with custom mods — Iris/shader compatibility debugging, needs its own focused session with repro cases.
- **DH + Chunky server-side:** the timing crash — research a newer DH/Chunky build or a config that delays the Chunky hook before attempting to re-enable.

## Workflow / tooling cheatsheet
- **Bats** (in repo root): `_finalize_build.bat` (rebuild server pack), `_fix_and_export.bat` (sync client + rebuild client zip), `_push_github.bat` (commit + push), `update-client.bat` (sync CurseForge instance), `_run_build.bat` (server build). Helper bats are gitignored (`_*.bat`).
- **`mods.txt`** = master mod list read by `setup-mods`/`install-client`. Add = `slug` / `cf:slug` / `mr:slug`; remove = `remove:<pw.toml-stem>`. Does NOT prune unlisted mods.
- **Live-reloadable (no restart, Chunky keeps running):** FTB Quests (editor is live), recipes/loot/tags/advancements/KubeJS via `/reload`.
- **Needs restart:** mod config files (`config/*.toml`/`*.json`), adding/removing mods, `server.properties`.
- **Chunky:** `chunky pause` / `chunky continue` / `chunky progress`; survives restarts (auto-resumes), skips already-generated chunks. Radius 3000 ≈ 140k chunks; 10000 ≈ 1.5M chunks (days + 50–100 GB — watch Shockbyte disk quota).
- **Conventions:** config changes go in `pack/config/` (ships to server + client); custom mod GUIs **always vanilla container width 176**; "remove a mod" = `remove:` in mods.txt; "remove an item" = no recipe + hidden in EMI.
- Custom mods source: `mods/<mod>/` (tieredfoundry, emp_engines, expresearch, silentraids, researchenchanting, weatheredmaps). Shipped jars have debug info stripped (keeps line numbers, drops local-var names).

## Open loose end
- Confirm the **0.1 client release zip + the live server match** (no leftover AppleSeed/skycreeps). If the published release still bundles AppleSeed, run `_fix_and_export` and swap the release asset so players aren't rejected.
