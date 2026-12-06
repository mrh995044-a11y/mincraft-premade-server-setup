<#
.SYNOPSIS
    CyberCraft official Purpur + plugin downloader for Windows (PowerShell 5.1+ / 7+).

.EXAMPLE
    .\setup\download-plugins.ps1 -Target .\cybercraft-server
#>
param(
    [string]$Target = ".\cybercraft-server",
    [switch]$NoTemp,
    [switch]$SkipPurpur
)

$ErrorActionPreference = "Stop"
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$Headers = @{ "User-Agent" = "CyberCraft-Setup/1.0"; "Accept" = "application/json" }

$TargetPath = [System.IO.Path]::GetFullPath($Target)
$PluginsDir = Join-Path $TargetPath "plugins"
New-Item -ItemType Directory -Force -Path $PluginsDir | Out-Null

function Download-Jar([string]$Url, [string]$DestPath) {
    $Tmp = "$DestPath.part"
    Invoke-WebRequest -Uri $Url -OutFile $Tmp -Headers @{ "User-Agent" = "CyberCraft-Setup/1.0" } -UseBasicParsing
    $Bytes = [System.IO.File]::ReadAllBytes($Tmp)
    if ($Bytes.Length -lt 1024 -or $Bytes[0] -ne 0x50 -or $Bytes[1] -ne 0x4B) {
        Remove-Item $Tmp -Force -ErrorAction SilentlyContinue
        throw "Invalid JAR/ZIP response from $Url"
    }
    Move-Item -Force $Tmp $DestPath
}

function Get-GitHubAsset([string]$Repo, [string]$Pattern, [string]$Exclude = "") {
    $Release = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases/latest" -Headers $Headers
    foreach ($Asset in $Release.assets) {
        if ($Asset.name -match "^$Pattern`$" -and ([string]::IsNullOrEmpty($Exclude) -or $Asset.name -notmatch $Exclude)) {
            return @{ Name = $Asset.name; Url = $Asset.browser_download_url }
        }
    }
    $Releases = Invoke-RestMethod -Uri "https://api.github.com/repos/$Repo/releases?per_page=10" -Headers $Headers
    foreach ($Rel in $Releases) {
        foreach ($Asset in $Rel.assets) {
            if ($Asset.name -match "^$Pattern`$" -and ([string]::IsNullOrEmpty($Exclude) -or $Asset.name -notmatch $Exclude)) {
                return @{ Name = $Asset.name; Url = $Asset.browser_download_url }
            }
        }
    }
    throw "No asset matching $Pattern in $Repo"
}

function Get-ModrinthJar([string]$Slug) {
    $Versions = Invoke-RestMethod -Uri "https://api.modrinth.com/v2/project/$Slug/version" -Headers $Headers
    $Loaders = @("paper", "purpur", "spigot", "bukkit")
    $Candidates = $Versions | Where-Object {
        ($_.loaders | Where-Object { $Loaders -contains $_ }).Count -gt 0 -and $_.files.Count -gt 0
    }
    $Preferred = @("1.21.11", "1.21.10", "1.21.8", "1.21.4", "1.21.1", "1.21")
    $Chosen = $null
    foreach ($Mc in $Preferred) {
        $Chosen = $Candidates | Where-Object { $_.game_versions -contains $Mc } | Select-Object -First 1
        if ($Chosen) { break }
    }
    if (-not $Chosen) {
        $Chosen = $Candidates | Where-Object { ($_.game_versions | Where-Object { $_ -like "1.21*" -or $_ -like "1.20*" }).Count -gt 0 } | Select-Object -First 1
    }
    if (-not $Chosen) { $Chosen = $Candidates | Select-Object -First 1 }
    if (-not $Chosen) { throw "No Paper/Bukkit version found on Modrinth for $Slug" }
    $File = $Chosen.files | Where-Object { $_.primary } | Select-Object -First 1
    if (-not $File) { $File = $Chosen.files[0] }
    return @{ Name = $File.filename; Url = $File.url }
}

function Get-HangarJar([string]$Slug) {
    $Resp = Invoke-RestMethod -Uri "https://hangar.papermc.io/api/v1/projects/$Slug/versions?limit=15" -Headers $Headers
    foreach ($Ver in $Resp.result) {
        $Paper = $Ver.downloads.PAPER
        if ($Paper) {
            $Url = if ($Paper.downloadUrl) { $Paper.downloadUrl } else { $Paper.externalUrl }
            if ($Url) {
                $Name = if ($Paper.fileInfo.name) { $Paper.fileInfo.name } else { "$Slug-$($Ver.name).jar" }
                return @{ Name = $Name; Url = $Url }
            }
        }
    }
    throw "No PAPER download found on Hangar for $Slug"
}

if (-not $SkipPurpur) {
    Write-Host "[GET ] purpur.jar (1.21.11)..."
    Download-Jar "https://api.purpurmc.org/v2/purpur/1.21.11/latest/download" (Join-Path $TargetPath "purpur.jar")
    Write-Host "  OK   purpur.jar"
}

$RepoRoot = Split-Path -Parent $PSScriptRoot
foreach ($CustomName in @("CyberElementalSMP", "CyberGodSMP", "CyberUnstableSMP", "CyberHorrorSMP", "CyberBootstrap")) {
    $PluginSrc = Join-Path $RepoRoot "plugins-src\$CustomName"
    if ((Get-Command mvn -ErrorAction SilentlyContinue) -and (Test-Path $PluginSrc)) {
        Write-Host "[BUILD] $CustomName-1.0.0.jar..."
        Push-Location $PluginSrc
        & mvn -B -q clean package
        Pop-Location
        $BuiltJar = Join-Path $PluginSrc "target\$CustomName-1.0.0.jar"
        if (Test-Path $BuiltJar) {
            Copy-Item $BuiltJar (Join-Path $PluginsDir "$CustomName-1.0.0.jar") -Force
            Write-Host "  OK   $CustomName-1.0.0.jar"
        }
    }
}

$Jobs = @(
    @{ Label = "LuckPerms"; Get = {
        $Data = Invoke-RestMethod -Uri "https://metadata.luckperms.net/data/all" -Headers $Headers
        $Url = $Data.downloads.bukkit
        @{ Name = ($Url.Split("/")[-1]); Url = $Url }
    }},
    @{ Label = "Vault"; Get = { Get-GitHubAsset "MilkBowl/Vault" "Vault\.jar" } },
    @{ Label = "EssentialsX"; Get = { Get-GitHubAsset "EssentialsX/Essentials" "EssentialsX-[\d.]+\.jar" } },
    @{ Label = "EssentialsXChat"; Get = { Get-GitHubAsset "EssentialsX/Essentials" "EssentialsXChat-[\d.]+\.jar" } },
    @{ Label = "PlaceholderAPI"; Get = { Get-GitHubAsset "PlaceholderAPI/PlaceholderAPI" "PlaceholderAPI-[\d.]+\.jar" } },
    @{ Label = "ProtocolLib"; Get = { @{ Name = "ProtocolLib.jar"; Url = "https://github.com/dmulloy2/ProtocolLib/releases/download/dev-build/ProtocolLib.jar" } } },
    @{ Label = "Multiverse-Core"; Get = { Get-GitHubAsset "Multiverse/Multiverse-Core" "multiverse-core-[\d.]+\.jar" } },
    @{ Label = "Multiverse-Inventories"; Get = { Get-GitHubAsset "Multiverse/Multiverse-Inventories" "multiverse-inventories-[\d.]+\.jar" } },
    @{ Label = "WorldGuard"; Get = { Get-ModrinthJar "worldguard" } },
    @{ Label = "GriefPrevention"; Get = { Get-ModrinthJar "griefprevention" } },
    @{ Label = "ViaVersion"; Get = { Get-GitHubAsset "ViaVersion/ViaVersion" "ViaVersion-[\d.]+\.jar" } },
    @{ Label = "ViaBackwards"; Get = { Get-GitHubAsset "ViaVersion/ViaBackwards" "ViaBackwards-[\d.]+\.jar" } },
    @{ Label = "ViaRewind"; Get = { Get-GitHubAsset "ViaVersion/ViaRewind" "ViaRewind-[\d.]+\.jar" } },
    @{ Label = "TAB"; Get = { Get-GitHubAsset "NEZNAMY/TAB" "TAB\.v[\d.]+\.jar" "Paper\.1\.20\.5" } },
    @{ Label = "DeluxeMenus"; Get = { Get-HangarJar "DeluxeMenus" } },
    # Build #4250 is the final Citizens2 build bundling v1_21_R7 (Minecraft 1.21.11)
    @{ Label = "Citizens2"; Get = {
        @{ Name = "Citizens-2.0.43-b4250.jar"; Url = "https://ci.citizensnpcs.co/job/Citizens2/4250/artifact/dist/target/Citizens-2.0.43-b4250.jar" }
    }},
    @{ Label = "CMILib"; Get = { Get-GitHubAsset "Zrips/CMILib" "CMILib[\d.]+\.jar" } },
    @{ Label = "Jobs"; Get = { Get-GitHubAsset "Zrips/Jobs" "Jobs[\d.]+\.jar" } },
    @{ Label = "QuickShop-Hikari"; Get = { Get-GitHubAsset "QuickShop-Community/QuickShop-Hikari" "QuickShop-Hikari-[\d.]+\.jar" } },
    @{ Label = "CrazyAuctions"; Get = { Get-GitHubAsset "Crazy-Crew/CrazyAuctions" "CrazyAuctions-.*\.jar" } },
    @{ Label = "ScreamingBedWars"; Get = { Get-ModrinthJar "screamingbedwars" } },
    @{ Label = "RealSkywars"; Get = { Get-ModrinthJar "realskywars" } },
    @{ Label = "Duels-Optimised"; Get = { Get-ModrinthJar "duels-optimised" } },
    @{ Label = "OldCombatMechanics"; Get = { Get-GitHubAsset "kernitus/BukkitOldCombatMechanics" "OldCombatMechanics\.jar" } },
    @{ Label = "MagicSpells"; Get = { @{ Name = "MagicSpells-4.0-Beta-18.jar"; Url = "https://github.com/TheComputerGeek2/MagicSpells/releases/download/4.0-Beta-18/MagicSpells-4.0-Beta-18.jar" } } },
    @{ Label = "Bending"; Get = { @{ Name = "bending-paper-3.15.0.jar"; Url = "https://github.com/PrimordialMoros/Bending/releases/download/v3.15.0/bending-paper-3.15.0.jar" } } },
    @{ Label = "MysticHorror"; Get = { Get-ModrinthJar "mystichorror" } },
    @{ Label = "Herobrine"; Get = { @{ Name = "Herobrine-2.0.0.jar"; Url = "https://github.com/euandrelucas/herobrine/releases/download/v1.0.0-b5dabea/Herobrine-2.0.0.jar" } } },
    @{ Label = "FastAsyncWorldEdit"; Get = { Get-GitHubAsset "IntellectualSites/FastAsyncWorldEdit" "FastAsyncWorldEdit-Paper-[\d.]+\.jar" } }
)

if (-not $NoTemp) {
    $Jobs += @(
        @{ Label = "Chunky (temp)"; Get = { Get-ModrinthJar "chunky" } }
    )
}

foreach ($Job in $Jobs) {
    try {
        Write-Host "[GET ] $($Job.Label)..."
        $Info = & $Job.Get
        Download-Jar $Info.Url (Join-Path $PluginsDir $Info.Name)
        Write-Host "  OK   $($Info.Name)"
    } catch {
        Write-Warning "FAIL $($Job.Label): $_"
    }
}

$PapiDir = Join-Path $PluginsDir "PlaceholderAPI\expansions"
New-Item -ItemType Directory -Force -Path $PapiDir | Out-Null
$PapiExpansions = @{
    "Vault"      = "https://dl.placeholderapi.com/Expansion-Vault-1.8.3.jar"
    "Player"     = "https://dl.placeholderapi.com/PAPI-Expansion-Player_R5xV754.jar"
    "Server"     = "https://dl.placeholderapi.com/PAPI-Expansion-Server-2.7.3.jar"
    "Statistic"  = "https://dl.placeholderapi.com/PAPI-Expansion-Statistic-2.0.2.jar"
    "Essentials" = "https://dl.placeholderapi.com/PAPI-Expansion-Essentials_EY69iDy.jar"
}
foreach ($Name in $PapiExpansions.Keys) {
    try {
        $Url = $PapiExpansions[$Name]
        $Fname = $Url.Split("/")[-1]
        Write-Host "[GET ] PAPI Expansion $Name..."
        Download-Jar $Url (Join-Path $PapiDir $Fname)
        Write-Host "  OK   $Fname"
    } catch {
        Write-Warning "FAIL PAPI Expansion ${Name}: $_"
    }
}

Write-Host ""
Write-Host "=================================================================="
Write-Host "All official plugins downloaded into: $PluginsDir"
Write-Host "Zero manual SpigotMC browser downloads required!"
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Host "NOTE: Install Maven + JDK 21 (or grab the GitHub Actions bundle)"
    Write-Host "      to compile CyberElementalSMP, CyberGodSMP, CyberUnstableSMP, CyberHorrorSMP & CyberBootstrap."
}
Write-Host "=================================================================="
