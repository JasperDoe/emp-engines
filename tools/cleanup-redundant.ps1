# One-off cleanup (2026-11-24, ragdoll configs 2026-11-25): files the pack no longer uses, from ARCHITECTURE-HANDOFF section 9 plus today's leftovers.
# Lists everything it found, asks once, then sends it to the Recycle Bin (restore from there if something was needed).
#
#   powershell -ExecutionPolicy Bypass -File tools\cleanup-redundant.ps1 [-Profile 'Empyrean Engines'] [-Yes]
param([string]$Profile = 'Empyrean Engines', [switch]$Yes)
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
$Inst = Join-Path $env:USERPROFILE "curseforge\minecraft\Instances\$Profile"

# --- repo, relative to the repo root ---
$repo = @(
    # inert overrides (emptied earlier, do nothing)
    'pack\kubejs\data\emp_engines\neoforge\biome_modifier\no_ravines_hilly.json',
    'pack\kubejs\data\emp_engines\tags\worldgen\biome\no_ravines.json',
    'pack\kubejs\client_scripts\emi_folds.js',                       # Bro Know My EMI Folder is gone; REMI does folders
    # overrides identical to the mods' own defaults (reverted ore-count edits); New Age's configured_feature stays
    'pack\kubejs\data\create\worldgen\placed_feature\zinc_ore.json',
    'pack\kubejs\data\create\worldgen\placed_feature\striated_ores_overworld.json',
    'pack\kubejs\data\create\worldgen\placed_feature\striated_ores_nether.json',
    'pack\kubejs\data\create_new_age\worldgen\placed_feature\thorium_ore.json',
    'pack\kubejs\data\create_new_age\worldgen\placed_feature\magnetite_block.json',
    'pack\kubejs\data\silentgear\worldgen\placed_feature\bort_ore.json',
    'pack\kubejs\data\silentgear\worldgen\placed_feature\crimson_iron_ore.json',
    'pack\kubejs\data\silentgear\worldgen\placed_feature\azure_silver_ore.json',
    # configs and recipe removals for mods no longer in the pack
    'pack\config\appleseed-common.toml',
    'pack\kubejs\data\immersiveengineering',
    'pack\kubejs\data\createaddition\recipe\compat\immersiveengineering',
    'manual-mods\universal_ores_neo-1.0.0-fabric-1.21.1.jar',      # Fabric build: install-client copies every manual-mods jar
    # dead code
    'mods\chunkupkeep',
    '_glue_fix',                                                      # the same four files already live in tieredfoundry
    # one-off 0.1 helpers and stale logs
    '_cleanup_docs.bat', '_finalize_build.bat', '_fix_and_export.bat', '_install_only.bat',
    'compat-report.txt', 'install-only.log',
    'Claude outputs'                                                  # a stray preview image from today
)
$found = [System.Collections.Generic.List[string]]::new()
foreach ($r in $repo) { $p = Join-Path $Root $r; if (Test-Path $p) { $found.Add($p) } }
# Research Enchanting's ragdoll leftovers (stubs and the dropped Knockout enchant), wherever they sit in the source tree
$re = Join-Path $Root 'mods\researchenchanting\src'
if (Test-Path $re) {
    Get-ChildItem $re -Recurse -File -Include 'RagdollBridge.java', 'RagdollEvents.java', 'knockout.json' |
        ForEach-Object { $found.Add($_.FullName) }
}

# --- game profile ---
if (Test-Path $Inst) {
    $inst = @(
        'kubejs\server_scripts\CreateMMM-BaseRecipes', 'kubejs\server_scripts\MustJs',   # left by Many More Mechanisms
        'config\appleseed-common.toml', 'config\ae2-client.toml', 'config\ae2-common.toml', 'config\guideme.toml',
        'config\mustjs-common.toml', 'config\broknowmyemifolder-client.json'              # configs of removed mods,
        'mods\universal_ores_neo-1.0.0-fabric-1.21.1.jar'                                # the Fabric jar above
    )
    foreach ($r in $inst) { $p = Join-Path $Inst $r; if (Test-Path $p) { $found.Add($p) } }
    # Sable: Ragdolls back to its own defaults (2026-11-25): every saved copy of its config goes, so the mod
    # writes fresh ones (the pack's defaultconfigs override is gone too)
    foreach ($dir in @('config', 'defaultconfigs')) {
        Get-ChildItem (Join-Path $Inst $dir) -Filter 'sable_player_ragdoll*' -File -ErrorAction SilentlyContinue |
            ForEach-Object { $found.Add($_.FullName) }
    }
    Get-ChildItem (Join-Path $Inst 'saves') -Directory -ErrorAction SilentlyContinue | ForEach-Object {
        Get-ChildItem (Join-Path $_.FullName 'serverconfig') -Filter 'sable_player_ragdoll*' -File -ErrorAction SilentlyContinue |
            ForEach-Object { $found.Add($_.FullName) }
    }
    Get-ChildItem (Join-Path $Inst 'config') -Filter '*.toml.bak' -File -ErrorAction SilentlyContinue |
        ForEach-Object { $found.Add($_.FullName) }
}

if ($found.Count -eq 0) { Write-Host 'Nothing to clean up.' -ForegroundColor Green; exit 0 }
Write-Host "These $($found.Count) files/folders will go to the Recycle Bin:" -ForegroundColor Yellow
$found | ForEach-Object { Write-Host "  $_" }
if (-not $Yes) {
    $a = Read-Host 'Go ahead? (y/N)'
    if ($a -notmatch '^[yY]') { Write-Host 'Nothing changed.'; exit 0 }
}
Add-Type -AssemblyName Microsoft.VisualBasic
$ui = [Microsoft.VisualBasic.FileIO.UIOption]::OnlyErrorDialogs
$bin = [Microsoft.VisualBasic.FileIO.RecycleOption]::SendToRecycleBin
$n = 0
foreach ($p in $found) {
    try {
        if (Test-Path $p -PathType Container) { [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteDirectory($p, $ui, $bin) }
        else { [Microsoft.VisualBasic.FileIO.FileSystem]::DeleteFile($p, $ui, $bin) }
        $n++
    } catch { Write-Host "  could not remove $p : $($_.Exception.Message)" -ForegroundColor Red }
}
Write-Host "Moved $n to the Recycle Bin." -ForegroundColor Green
