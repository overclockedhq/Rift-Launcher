package com.overclocked.launcher.data

/**
 * Stock live wallpapers (B69): Bao Vu's GIF artworks, bundled as APK
 * assets under `assets/bao_backgrounds/`. Bao agreed (Dec 7, 2026)
 * that selected pieces may ship in Rift as selectable background art,
 * with credit — Chris picked these 17 pieces himself.
 *
 * A stock wallpaper is stored in [HomeBackground.gifUri] as an
 * `asset://` URI (see [StockWallpaper.assetUri]), so it flows through
 * the same rendering path as a user-picked GIF — no model migration,
 * and it persists across restarts in DataStore like every other
 * background choice. No website link is shown yet: Chris will ask
 * Bao whether he wants a different display name and a link.
 */
data class StockWallpaper(
    /** Path relative to `assets/`, e.g. `bao_backgrounds/night-camp.gif`. */
    val assetPath: String,
    /** Display name, e.g. `Night Camp`. */
    val label: String,
) {
    /** The URI stored in [HomeBackground.gifUri] for this wallpaper. */
    val assetUri: String get() = "$STOCK_WALLPAPER_URI_PREFIX$assetPath"
}

/** URI scheme marking a bundled-asset GIF (vs an SAF document URI). */
const val STOCK_WALLPAPER_URI_PREFIX = "asset://"

val STOCK_WALLPAPERS = listOf(
    StockWallpaper("bao_backgrounds/night-camp.gif", "Night Camp"),
    StockWallpaper("bao_backgrounds/hong-kong-recipe.gif", "Hong Kong Recipe"),
    StockWallpaper("bao_backgrounds/live-your-life.gif", "Live Your Life"),
    StockWallpaper("bao_backgrounds/night-rider.gif", "Night Rider"),
    StockWallpaper("bao_backgrounds/exchange.gif", "Exchange"),
    StockWallpaper("bao_backgrounds/late-train.gif", "Late Train"),
    StockWallpaper("bao_backgrounds/tobac.gif", "TOBAC"),
    StockWallpaper("bao_backgrounds/evo-car.gif", "EVO Car"),
    StockWallpaper("bao_backgrounds/highrise.gif", "HighRise"),
    StockWallpaper("bao_backgrounds/donkey-kong.gif", "Donkey Kong"),
    StockWallpaper("bao_backgrounds/sky-zone.gif", "Sky Zone"),
    StockWallpaper("bao_backgrounds/night-city.gif", "Night City"),
    StockWallpaper("bao_backgrounds/space-city.gif", "Space City"),
    StockWallpaper("bao_backgrounds/cherry-blossom.gif", "Cherry Blossom"),
    StockWallpaper("bao_backgrounds/mission-zero.gif", "Mission Zero"),
    StockWallpaper("bao_backgrounds/lonely-knight.gif", "Lonely Knight"),
    StockWallpaper("bao_backgrounds/travel-mars.gif", "Travel Mars"),
)

/** Display name of the stock wallpaper for a stored [HomeBackground.gifUri], or null. */
fun stockWallpaperLabelFor(gifUri: String?): String? =
    STOCK_WALLPAPERS.firstOrNull { it.assetUri == gifUri }?.label
