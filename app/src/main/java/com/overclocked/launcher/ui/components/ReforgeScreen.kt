package com.overclocked.launcher.ui.components
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.pager.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import android.graphics.BitmapFactory
import java.io.File
import java.net.URL
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.overclocked.launcher.data.*
import kotlinx.coroutines.*
private val Bg=Color(0xFF121116);private val Panel=Color(0xFF1A1A22);private val Coral=Color(0xFFE05A4E);private val Muted=Color(0xFF8F8D99)
/** Synthetic package id for the in-Rift ReFORGE app tile (not a real APK). */
const val REFORGE_PACKAGE_ID = "rift.internal.reforge"

/** F-115 tall-clean hammer (site reforge-icon.svg), drawn as vector strokes. */
@Composable fun ReforgeHammerIcon(modifier: Modifier = Modifier, color: Color = Coral) {
    Canvas(modifier) {
        val sx = size.width / 24f; val sy = size.height / 24f
        fun path(vararg pts: Pair<Float, Float>, close: Boolean = false): Path =
            Path().apply {
                moveTo(pts[0].first * sx, pts[0].second * sy)
                pts.drop(1).forEach { lineTo(it.first * sx, it.second * sy) }
                if (close) close()
            }
        val stroke = Stroke(width = 1.7f * sx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path(8.92f to 0.70f, 22.64f to 7.09f, 19.51f to 13.80f, 5.80f to 7.40f, close = true), color, style = stroke)
        drawPath(path(11.29f to 9.96f, 7.66f to 17.76f, 10.38f to 19.03f, 14.02f to 11.23f), color, style = stroke)
        drawPath(path(8.53f to 15.88f, 11.26f to 17.16f), color, style = stroke)
        drawPath(path(7.23f to 17.56f, 10.81f to 19.23f, 10.01f to 20.94f, 6.43f to 19.27f, close = true), color, style = stroke)
    }
}

/** Physical app tile on Home: focusable/clickable like a pinned app. */
@Composable fun ReforgeHomeTile(onOpen: () -> Unit, modifier: Modifier = Modifier) {
    var focused by remember { mutableStateOf(false) }
    Box(
        modifier.size(180.dp, 110.dp).clip(RoundedCornerShape(18.dp)).background(Panel)
            .border(if (focused) 2.dp else 1.dp, if (focused) Coral else Color.White.copy(alpha = 0.08f), RoundedCornerShape(18.dp))
            .onFocusChanged { focused = it.isFocused }
            .clickable { onOpen() }.padding(16.dp)
    ) {
        Column {
            ReforgeHammerIcon(Modifier.size(34.dp))
            Spacer(Modifier.height(6.dp))
            Text("ReFORGE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("Recomp downloads", color = Muted, fontSize = 13.sp)
        }
    }
}

/** Box art loader: disk-cached bitmap, no new dependency. Null while loading/failed. */
@Composable fun rememberReforgeArt(ctx: android.content.Context, art: String): androidx.compose.ui.graphics.ImageBitmap? {
    if (art.isBlank()) return null
    val url = if (art.startsWith("http")) art else "https://overclockedhq.com" + if (art.startsWith("/")) art else "/$art"
    val state = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, url) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(ctx.cacheDir, "reforge-art").apply { mkdirs() }
                val file = File(dir, url.hashCode().toString() + ".img")
                val bytes = if (file.exists()) file.readBytes()
                    else URL(url).readBytes().also { file.writeBytes(it) }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }
    return state.value
}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun ReforgeScreen(ctx:android.content.Context,onBack:()->Unit){
 BackHandler { onBack() }
 var entries by remember{mutableStateOf<List<ReforgeEntry>>(emptyList())};var filter by remember{mutableStateOf("All")};var view by remember{mutableStateOf("Grid")};var selected by remember{mutableStateOf<ReforgeEntry?>(null)};var scanAsked by remember{mutableStateOf(false)};var owned by remember{mutableStateOf<Set<String>>(emptySet())}
 LaunchedEffect(Unit){entries=withContext(Dispatchers.IO){ReforgeCatalog.load(ctx)}}
 val shown=entries.filter{filter=="All"||(filter=="ROM Hacks"&&it.category.contains("rom"))||(filter=="Pokémon"&&it.title.contains("Pokémon"))||(filter=="Recomps"&&!it.category.contains("rom"))}
 Column(Modifier.fillMaxSize().background(Bg).padding(28.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){ReforgeHammerIcon(Modifier.size(36.dp));Spacer(Modifier.width(10.dp));Text("ReFORGE",color=Color.White,fontSize=34.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));listOf("Grid","Cover Flow").forEach{v->FilterChip(view==v,{view=v},{Text(v)})}}
  Text("${entries.size} titles · own copy required",color=Muted)
  Row{listOf("All","Recomps","ROM Hacks","Pokémon","Installed","Updates").forEach{f->FilterChip(filter==f,{filter=f},{Text(f)});Spacer(Modifier.width(8.dp))}}
  if(!scanAsked)Button(onClick={scanAsked=true},colors=ButtonDefaults.buttonColors(containerColor=Coral)){Text("Allow scan for your games")}
  else Text(if(owned.isEmpty())"Scanning your granted folders…" else "We see you have this — ${owned.size} ready to reforge",color=Coral)
  AnimatedContent(view,transitionSpec={fadeIn(tween(280))+slideInHorizontally(tween(280)){it/12} togetherWith fadeOut(tween(180))}){v->
   if(v=="Grid")LazyVerticalGrid(GridCells.Fixed(6),Modifier.fillMaxSize(),contentPadding=PaddingValues(8.dp)){items(shown){e->ReforgeBox(ctx,e,e.id in owned){selected=e}}}
   else{val pager=rememberPagerState{shown.size};HorizontalPager(pager,Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=220.dp)){i->val e=shown[i];Box(Modifier.graphicsLayer{val o=(pager.currentPage-i).toFloat();rotationY=o*28;scaleX=1f-kotlin.math.abs(o)*.12f;scaleY=scaleX}){ReforgeBox(ctx,e,e.id in owned){selected=e}}}}}
 }
 selected?.let{e->ReforgeDetail(e){selected=null}}
}
@Composable fun ReforgeBox(ctx:android.content.Context,e:ReforgeEntry,owned:Boolean,onClick:()->Unit){var focused by remember{mutableStateOf(false)};Column(Modifier.padding(8.dp).clip(RoundedCornerShape(14.dp)).background(Panel).border(if(focused)2.dp else 0.dp,Coral,RoundedCornerShape(14.dp)).onFocusChanged{focused=it.isFocused}.clickable{onClick()}.padding(12.dp)){val art=rememberReforgeArt(ctx,e.art);if(art!=null)Image(art,contentDescription=e.title,Modifier.fillMaxWidth().aspectRatio(0.72f).clip(RoundedCornerShape(8.dp)),contentScale=ContentScale.Crop);Text(e.console,color=Coral,fontSize=11.sp);Text(e.title,color=Color.White,fontWeight=FontWeight.Bold,maxLines=2);Text(e.version,color=Muted);if(e.category.contains("rom"))Text("ROM HACK",color=Coral);if(owned)Text("YOU HAVE THIS",color=Color(0xFF3DDC84))}}
@Composable fun ReforgeDetail(e:ReforgeEntry,onClose:()->Unit){val uri=LocalUriHandler.current;AlertDialog(onDismissRequest=onClose,title={Text(e.title)},text={Column(Modifier.verticalScroll(rememberScrollState())){Text("${e.console} · ${e.version}");Text(e.notes);Text("Own copy: ${e.ownCopySource}");Text("Required: ${e.guideVersion} ${e.guideFiles}");e.setupSteps.forEachIndexed{i,s->Text("${i+1}. $s")}}},confirmButton={Button(onClick={uri.openUri(e.downloadUrl)},colors=ButtonDefaults.buttonColors(containerColor=Coral)){Text(if(e.category.contains("rom"))"Get official patch" else "Download")}},dismissButton={Row{TextButton(onClick={uri.openUri(e.sourceRepo)}){Text("Source")};if(e.article.isNotEmpty())TextButton(onClick={uri.openUri("https://overclockedhq.com"+e.article)}){Text("Coverage")};TextButton(onClick=onClose){Text("Close")}}})}
