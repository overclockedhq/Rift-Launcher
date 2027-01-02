package com.overclocked.launcher.data
import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.URL
data class ReforgeEntry(val id:String,val title:String,val project:String,val console:String,val version:String,val category:String,val downloadUrl:String,val downloadKind:String,val sizeBytes:Long,val releaseUrl:String,val sourceRepo:String,val article:String,val art:String,val notes:String,val guideVersion:String,val guideFiles:String,val setupSteps:List<String>,val ownCopySource:String)
object ReforgeCatalog {
 const val URL="https://overclockedhq.com/recomps-hub.json"
 fun load(ctx:Context):List<ReforgeEntry>{ val cache=File(ctx.cacheDir,"reforge.json"); val text=try{URL(URL).readText().also{cache.writeText(it)}}catch(e:Exception){if(cache.exists())cache.readText() else return emptyList()}
  val arr=JSONObject(text).optJSONArray("recomps")?:return emptyList(); return List(arr.length()){i->val o=arr.getJSONObject(i);val d=o.optJSONObject("download");val g=o.optJSONObject("guide");val own=o.optJSONObject("own_copy");val steps=g?.optJSONArray("setup_steps")
   ReforgeEntry(o.optString("id"),o.optString("title"),o.optString("project"),o.optString("console"),o.optString("version"),o.optString("category","recomp"),d?.optString("url")?:"",d?.optString("kind")?:"",d?.optLong("size_bytes")?:0,d?.optString("release_url")?:"",o.optString("source_repo"),o.optString("article"),o.optString("art"),o.optString("notes"),g?.optString("required_version")?:"",g?.optString("required_files")?:"",if(steps==null)emptyList()else List(steps.length()){steps.optString(it)},own?.optString("source")?:"")}}
 // Detection: user-granted SAF roots only; match title tokens in filenames, never scan without permission.
 fun detect(entries:List<ReforgeEntry>,fileNames:List<String>):Set<String>{val names=fileNames.map{it.lowercase()};return entries.filter{e->names.any{it.contains(e.title.lowercase().substringBefore(":"))}}.map{it.id}.toSet()}
}
