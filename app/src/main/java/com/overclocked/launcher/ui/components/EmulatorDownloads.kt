package com.overclocked.launcher.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * B64: the Downloads settings page — every emulator Rift can launch
 * into, with its OFFICIAL download source, plus the drivers link-out.
 *
 * Rules for this table (Chris, Dec 8):
 * - Official links only: Play Store, the project's own site, or its
 *   GitHub releases. Rift never hosts emulator APKs and never links
 *   third-party mirrors or re-hosts.
 * - Drivers is a link-out only: https://overclockedhq.com/drivers.
 *   Never re-host proprietary Qualcomm driver zips, and Rift cannot
 *   set another emulator's driver — the row just opens the site page.
 * - No per-console detection or install-status checks in this build;
 *   that is future work.
 *
 * Every URL below was verified Dec 8, 2026 (Play listing or releases
 * page actually loads). Emulators Rift knows that are DELIBERATELY
 * NOT here, and why — do not re-add without a live official source:
 * - Sudachi (Switch): no verifiable official download — its GitHub
 *   repo is gone (404) and the search results are all lookalike
 *   fan/mirror sites. Eden is the maintained Switch emulator.
 * - Citra (3DS): discontinued after the Nintendo settlement; no
 *   official download remains. Azahar is its successor.
 * - Lime3DS (3DS): its GitHub repo now redirects to Azahar's
 *   releases — covered by the Azahar row.
 * - AetherSX2 (PS2): development suspended Jan 2023, pulled from
 *   Play Mar 2024. Superseded by NetherSX2 / ARMSX2.
 * - DraStic (DS): delisted from Play Feb 2025; no official download
 *   channel remains. MelonDS is the maintained alternative.
 * - Nestopia (NES) / Stella (Atari 2600): desktop / libretro cores
 *   only — no Android app. Covered by the RetroArch row.
 * - X360 Mobile is closed-source and has had security questions
 *   raised (Android Authority, Jun 2026); it stays because it is in
 *   Rift's launch list and its official site is live, but it is the
 *   one row to reconsider if Chris wants it dropped.
 * - RPCS3 / Xemu / MAME have no Android build — their rows link the
 *   official site and say so ("PC only"). Cemu's row is the
 *   unofficial Android port (GitHub releases only; store copies are
 *   scams), and hakuX is likewise GitHub-releases-only.
 */
data class EmulatorDownload(
    val name: String,
    /** Consoles this emulator covers, as Rift lists them. */
    val systems: String,
    /** Trailing label: where the link goes. */
    val sourceLabel: String,
    val url: String
)

/** Alphabetical by emulator name. */
val EmulatorDownloads: List<EmulatorDownload> = listOf(
    EmulatorDownload(
        "ARMSX2", "PS2", "Play Store",
        "https://play.google.com/store/apps/details?id=come.nanodata.armsx2"
    ),
    EmulatorDownload(
        "ARMSX3", "PS3", "GitHub",
        "https://github.com/ARMSX2/ARMSX3/releases"
    ),
    EmulatorDownload(
        "Asterwake", "Switch & Switch 2", "GitHub",
        "https://github.com/Link-248/asterwake/releases"
    ),
    EmulatorDownload(
        "Azahar", "Nintendo 3DS", "GitHub",
        "https://github.com/azahar-emu/azahar/releases"
    ),
    EmulatorDownload(
        "Banana Native", "Switch & Switch 2", "Official site",
        "https://git.eden-emu.dev/Wick3dPhant0m/BananaNative/releases"
    ),
    EmulatorDownload(
        "Cemu", "Wii U", "GitHub",
        "https://github.com/SapphireRhodonite/Cemu/releases"
    ),
    EmulatorDownload(
        "Dolphin", "GameCube & Wii", "Play Store",
        "https://play.google.com/store/apps/details?id=org.dolphinemu.dolphinemu"
    ),
    EmulatorDownload(
        "DroidDeck", "Steam / PC", "GitHub",
        "https://github.com/Droid-Deck/DroidDeck/releases"
    ),
    EmulatorDownload(
        "DuckStation", "PS1", "Play Store",
        "https://play.google.com/store/apps/details?id=com.github.stenzek.duckstation"
    ),
    EmulatorDownload(
        "Eden", "Switch", "Official site",
        "https://eden-emu.dev/"
    ),
    EmulatorDownload(
        "Eden Duo", "Switch", "GitHub",
        "https://github.com/igawa6/eden-duo/releases"
    ),
    EmulatorDownload(
        "Flycast", "Dreamcast", "GitHub",
        "https://github.com/flyinghead/flycast/releases"
    ),
    EmulatorDownload(
        "GameHub", "Steam / PC", "Official site",
        "https://gamehub.xiaoji.com/"
    ),
    EmulatorDownload(
        "hakuX", "Xbox", "GitHub",
        "https://github.com/rfandango/hakuX/releases"
    ),
    EmulatorDownload(
        "GameNative", "Steam / PC", "GitHub",
        "https://github.com/utkarshdalal/GameNative/releases"
    ),
    EmulatorDownload(
        "MAME", "Arcade & Neo Geo · PC only", "Official site",
        "https://www.mamedev.org/"
    ),
    EmulatorDownload(
        "MAME4droid", "Arcade", "GitHub",
        "https://github.com/seleuco/MAME4droid-Current/releases"
    ),
    EmulatorDownload(
        "Machlator", "Mac games", "GitHub",
        "https://github.com/K1rAQu/Machlator/releases"
    ),
    EmulatorDownload(
        "MaliBridge", "Steam / PC", "GitHub",
        "https://github.com/ASEbrahim/MaliBridge/releases"
    ),
    EmulatorDownload(
        "MD.emu", "Genesis, Master System, Sega CD", "Play Store",
        "https://play.google.com/store/apps/details?id=com.explusalpha.MdEmu"
    ),
    EmulatorDownload(
        "MelonDS", "Nintendo DS", "GitHub",
        "https://github.com/rafaelvcaetano/melonDS-android/releases"
    ),
    EmulatorDownload(
        "mGBA", "GBA, GB & GBC", "Official site",
        "https://mgba.io/downloads.html"
    ),
    EmulatorDownload(
        "Mupen64Plus AE", "N64", "GitHub",
        "https://github.com/mupen64plus-ae/mupen64plus-ae"
    ),
    EmulatorDownload(
        "Mupen64Plus FZ", "N64", "Play Store",
        "https://play.google.com/store/apps/details?id=org.mupen64plusae.v3.fzurita"
    ),
    EmulatorDownload(
        "NetherSX2", "PS2", "GitHub",
        "https://github.com/Trixarian/NetherSX2-patch/releases"
    ),
    EmulatorDownload(
        "Peanuts Native", "Switch", "Official site",
        "https://git.peanuts-native.dev/igawa6/peanuts-native/releases"
    ),
    EmulatorDownload(
        "PPSSPP", "PSP", "Play Store",
        "https://play.google.com/store/apps/details?id=org.ppsspp.ppsspp"
    ),
    EmulatorDownload(
        "RetroArch", "Multi-system · most retro consoles", "Official site",
        "https://www.retroarch.com/"
    ),
    EmulatorDownload(
        "RPCS3", "PS3 · PC only", "Official site",
        "https://rpcs3.net/"
    ),
    EmulatorDownload(
        "Snes9x EX+", "SNES", "Play Store",
        "https://play.google.com/store/apps/details?id=com.explusalpha.Snes9xPlus"
    ),
    EmulatorDownload(
        "Vita3K", "PS Vita", "Official site",
        "https://vita3k.org/"
    ),
    EmulatorDownload(
        "WatermelonDS", "Nintendo DS", "GitHub",
        "https://github.com/SapphireRhodonite/WatermelonDS/releases"
    ),
    EmulatorDownload(
        "Winlator", "Steam / PC", "GitHub",
        "https://github.com/brunodev85/winlator/releases"
    ),
    EmulatorDownload(
        "X360 Mobile", "Xbox 360", "Official site",
        "https://x360mobile.com/"
    ),
    EmulatorDownload(
        "xbased", "Xbox", "GitHub",
        "https://github.com/crazyriddler/xbased/releases/latest"
    ),
    EmulatorDownload(
        "Xemu", "Xbox · PC only", "Official site",
        "https://xemu.app/"
    ),
    EmulatorDownload(
        "Xendroid+", "Xbox 360", "GitHub",
        "https://github.com/phforner0/Xendroid-Plus/releases"
    ),
    EmulatorDownload(
        "Yaba Sanshiro", "Saturn", "Play Store",
        "https://play.google.com/store/apps/details?id=org.devmiyax.yabasanshioro2"
    ),
)

/** The site's curated driver page — link-out only, see the header. */
const val DriversUrl: String = "https://overclockedhq.com/drivers"

/** Opens a URL in the browser, same pattern as AppUpdate.openReleasePage. */
fun openExternalUrl(context: Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
