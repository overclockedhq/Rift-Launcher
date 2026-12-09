package com.overclocked.launcher.data

/**
 * Stock live wallpapers (B69): animated GIFs by Bao Vu, bundled under
 * `assets/bao_backgrounds/`. A selection is stored in [HomeBackground.gifUri]
 * as an `asset://` URI so it flows through the normal GIF rendering path.
 */
data class StockWallpaper(val assetPath: String, val label: String) {
    val assetUri: String get() = STOCK_WALLPAPER_URI_PREFIX + assetPath
}

const val STOCK_WALLPAPER_URI_PREFIX = "asset://"

/** Credit line shown under the stock wallpaper picker. */
const val STOCK_WALLPAPER_CREDIT = "Provided by Bao Vu"

val STOCK_WALLPAPERS: List<StockWallpaper> = listOf(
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

/** The stock wallpaper's display name for a stored GIF URI, or null if it isn't a stock one. */
fun stockWallpaperLabelFor(gifUri: String?): String? =
    STOCK_WALLPAPERS.firstOrNull { it.assetUri == gifUri }?.label
