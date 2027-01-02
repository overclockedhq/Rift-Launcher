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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.overclocked.launcher.data.*
import kotlinx.coroutines.*
private val Bg=Color(0xFF121116);private val Panel=Color(0xFF1A1A22);private val Coral=Color(0xFFE05A4E);private val Muted=Color(0xFF8F8D99)
@Composable fun ReforgeHomeTile(onOpen:()->Unit){Box(Modifier.size(180.dp,110.dp).clip(RoundedCornerShape(18.dp)).background(Panel).clickable{onOpen()}.padding(16.dp)){Column{Text("🔨",fontSize=28.sp);Text("ReFORGE",color=Color.White,fontWeight=FontWeight.Bold,fontSize=22.sp);Text("142 recomp downloads",color=Muted)}}}
@OptIn(ExperimentalFoundationApi::class)
@Composable fun ReforgeScreen(ctx:android.content.Context,onBack:()->Unit){
 var entries by remember{mutableStateOf<List<ReforgeEntry>>(emptyList())};var filter by remember{mutableStateOf("All")};var view by remember{mutableStateOf("Grid")};var selected by remember{mutableStateOf<ReforgeEntry?>(null)};var scanAsked by remember{mutableStateOf(false)};var owned by remember{mutableStateOf<Set<String>>(emptySet())}
 LaunchedEffect(Unit){entries=withContext(Dispatchers.IO){ReforgeCatalog.load(ctx)}}
 val shown=entries.filter{filter=="All"||(filter=="ROM Hacks"&&it.category.contains("rom"))||(filter=="Pokémon"&&it.title.contains("Pokémon"))||(filter=="Recomps"&&!it.category.contains("rom"))}
 Column(Modifier.fillMaxSize().background(Bg).padding(28.dp)){
  Row(verticalAlignment=Alignment.CenterVertically){Text("🔨 ReFORGE",color=Color.White,fontSize=34.sp,fontWeight=FontWeight.Bold);Spacer(Modifier.weight(1f));listOf("Grid","Cover Flow").forEach{v->FilterChip(view==v,{view=v},{Text(v)})}}
  Text("${entries.size} titles · own copy required",color=Muted)
  Row{listOf("All","Recomps","ROM Hacks","Pokémon","Installed","Updates").forEach{f->FilterChip(filter==f,{filter=f},{Text(f)});Spacer(Modifier.width(8.dp))}}
  if(!scanAsked)Button(onClick={scanAsked=true},colors=ButtonDefaults.buttonColors(containerColor=Coral)){Text("Allow scan for your games")}
  else Text(if(owned.isEmpty())"Scanning your granted folders…" else "We see you have this — ${owned.size} ready to reforge",color=Coral)
  AnimatedContent(view,transitionSpec={fadeIn(tween(280))+slideInHorizontally(tween(280)){it/12} togetherWith fadeOut(tween(180))}){v->
   if(v=="Grid")LazyVerticalGrid(GridCells.Fixed(6),Modifier.fillMaxSize(),contentPadding=PaddingValues(8.dp)){items(shown){e->ReforgeBox(e,e.id in owned){selected=e}}}
   else{val pager=rememberPagerState{shown.size};HorizontalPager(pager,Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=220.dp)){i->val e=shown[i];Box(Modifier.graphicsLayer{val o=(pager.currentPage-i).toFloat();rotationY=o*28;scaleX=1f-kotlin.math.abs(o)*.12f;scaleY=scaleX}){ReforgeBox(e,e.id in owned){selected=e}}}}}
 }
 selected?.let{e->ReforgeDetail(e){selected=null}}
}
@Composable fun ReforgeBox(e:ReforgeEntry,owned:Boolean,onClick:()->Unit){Column(Modifier.padding(8.dp).clip(RoundedCornerShape(14.dp)).background(Panel).clickable{onClick()}.padding(12.dp)){Text(e.console,color=Coral,fontSize=11.sp);Text(e.title,color=Color.White,fontWeight=FontWeight.Bold,maxLines=2);Text(e.version,color=Muted);if(e.category.contains("rom"))Text("ROM HACK",color=Coral);if(owned)Text("YOU HAVE THIS",color=Color(0xFF3DDC84))}}
@Composable fun ReforgeDetail(e:ReforgeEntry,onClose:()->Unit){val uri=LocalUriHandler.current;AlertDialog(onDismissRequest=onClose,title={Text(e.title)},text={Column(Modifier.verticalScroll(rememberScrollState())){Text("${e.console} · ${e.version}");Text(e.notes);Text("Own copy: ${e.ownCopySource}");Text("Required: ${e.guideVersion} ${e.guideFiles}");e.setupSteps.forEachIndexed{i,s->Text("${i+1}. $s")}}},confirmButton={Button(onClick={uri.openUri(e.downloadUrl)},colors=ButtonDefaults.buttonColors(containerColor=Coral)){Text(if(e.category.contains("rom"))"Get official patch" else "Download")}},dismissButton={Row{TextButton(onClick={uri.openUri(e.sourceRepo)}){Text("Source")};if(e.article.isNotEmpty())TextButton(onClick={uri.openUri("https://overclockedhq.com"+e.article)}){Text("Coverage")};TextButton(onClick=onClose){Text("Close")}}})}
