package sv.chepebeat.chepebeat

import android.app.Activity
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import com.ryanheise.audioservice.AudioServiceActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Executors

class MainActivity : AudioServiceActivity() {
    private val worker = Executors.newSingleThreadExecutor()
    private var pending: MethodChannel.Result? = null
    private val audio = setOf("mp3","flac","wav","aac","ogg","opus","m4a","wma","aiff","ape","alac","mka","mp4","mkv","webm","mov","avi","m4v","wmv","3gp","mpeg","mpg")
    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, "sv.chepebeat/storage").setMethodCallHandler { call, result ->
            when(call.method) {
                "pickFolder", "pickFiles" -> {
                    if(pending != null) { result.error("busy","Selector abierto",null); return@setMethodCallHandler }
                    val folder = call.method == "pickFolder"
                    val intent = Intent(if(folder) Intent.ACTION_OPEN_DOCUMENT_TREE else Intent.ACTION_OPEN_DOCUMENT).apply {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
                        if(!folder) { addCategory(Intent.CATEGORY_OPENABLE); type="*/*"; putExtra(Intent.EXTRA_MIME_TYPES,arrayOf("audio/*","video/*","application/ogg","application/octet-stream")); putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true) }
                    }
                    pending=result
                    try { startActivityForResult(intent, if(folder) 321 else 322) } catch(e:Exception){pending=null;result.error("picker",e.message,null)}
                }
                "scan" -> { val root=call.argument<String>("root"); if(root==null){result.error("root","Sin carpeta",null)}else async(result){scan(Uri.parse(root))} }
                "notifications" -> { if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS),323); result.success(null) }
                else -> result.notImplemented()
            }
        }
    }
    private fun async(result:MethodChannel.Result, block:()->List<Map<String,Any?>>) { worker.execute { try { val value=block();runOnUiThread{result.success(value)} } catch(e:Exception){runOnUiThread{result.error("storage",e.message,null)}} } }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=321&&requestCode!=322)return
        val result=pending?:return;pending=null
        if(resultCode!=Activity.RESULT_OK||data==null){result.success(emptyList<Any>());return}
        val uris=mutableListOf<Uri>();data.clipData?.let{for(i in 0 until it.itemCount)uris.add(it.getItemAt(i).uri)};data.data?.let{if(!uris.contains(it))uris.add(it)}
        async(result){ val out=mutableListOf<Map<String,Any?>>()
            for(uri in uris){contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);if(requestCode==321)out.addAll(scan(uri))else { val name=nameOf(uri); if(supported(name))out.add(meta(uri,name,"Archivos seleccionados","")) }};out }
    }
    private fun nameOf(uri:Uri):String=contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)else null}?:"Archivo"
    private fun supported(name:String)=name.substringAfterLast('.',"").lowercase() in audio
    private fun scan(root:Uri):List<Map<String,Any?>> {
        val out=mutableListOf<Map<String,Any?>>()
        val rootId=DocumentsContract.getTreeDocumentId(root)
        val visited=mutableSetOf<String>()
        fun walk(id:String,folder:String) {
            if(!visited.add(id))return
            val children=DocumentsContract.buildChildDocumentsUriUsingTree(root,id)
            val cols=arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,DocumentsContract.Document.COLUMN_DISPLAY_NAME,DocumentsContract.Document.COLUMN_MIME_TYPE)
            val entries=mutableListOf<Triple<String,String,String>>()
            contentResolver.query(children,cols,null,null,null)?.use{c->while(c.moveToNext())entries.add(Triple(c.getString(0),c.getString(1)?:"Archivo",c.getString(2)?:""))}?:throw IllegalStateException("Carpeta no accesible")
            for((child,name,mime) in entries){if(mime==DocumentsContract.Document.MIME_TYPE_DIR)walk(child,"$folder/$name")else if(supported(name))out.add(meta(DocumentsContract.buildDocumentUriUsingTree(root,child),name,folder,root.toString()))}
        }
        walk(rootId,rootId.substringAfter(':').ifBlank{"Almacenamiento"});return out
    }
    private fun meta(uri:Uri,name:String,folder:String,source:String):Map<String,Any?> {
        val row=mutableMapOf<String,Any?>("id" to uri.toString(),"name" to name,"folder" to folder,"source" to source)
        val r=MediaMetadataRetriever()
        try {r.setDataSource(this,uri);row["title"]=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);row["artist"]=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?:r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST);row["album"]=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);row["genre"]=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE);row["year"]=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_YEAR);row["durationMs"]=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?:0L
            val art=r.embeddedPicture;if(art!=null&&art.size<3000000){val dir=File(filesDir,"covers");dir.mkdirs();val key=MessageDigest.getInstance("SHA-256").digest(uri.toString().toByteArray()).joinToString(""){"%02x".format(it)};val f=File(dir,"$key.img");f.writeBytes(art);row["art"]=f.absolutePath}
        }catch(_:Exception){}finally{try{r.release()}catch(_:Exception){}}
        return row
    }
}
