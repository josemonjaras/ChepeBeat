import 'dart:async';
import 'dart:convert';
import 'dart:io';
import 'package:audiotags/audiotags.dart';
import 'package:file_picker/file_picker.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter/services.dart';
import 'package:path/path.dart' as p;
import 'package:path_provider/path_provider.dart';
import 'model.dart';

class Library extends ChangeNotifier {
  static const channel=MethodChannel('sv.chepebeat/storage');
  final Map<String,Track> tracks={};
  final Set<String> roots={}, favorites={};
  final Map<String,List<String>> playlists={};
  final List<String> recent=[];
  String view='Carpetas',lastId=''; int lastMs=0,repeat=0; double rate=1,volume=75; bool shuffle=false, pitch=true, animation=true;
  bool busy=false; String status='';
  late Directory home; Future<void> _pending=Future.value();
  Future<void> load() async {
    home=await getApplicationSupportDirectory(); await home.create(recursive:true);
    try { final j=jsonDecode(await File(p.join(home.path,'library.json')).readAsString()) as Map;
      for(final x in (j['tracks'] as List? ?? [])){final t=Track.fromJson(x as Map);tracks[t.id]=t;}
      roots.addAll(List<String>.from(j['roots']??[])); favorites.addAll(List<String>.from(j['favorites']??[])); recent.addAll(List<String>.from(j['recent']??[]));
      (j['playlists'] as Map? ?? {}).forEach((k,v)=>playlists[k.toString()]=List<String>.from(v));
      view=clean(j['view'],'Carpetas');lastId=clean(j['lastId'],'');lastMs=(j['lastMs'] as num?)?.toInt()??0;repeat=(j['repeat'] as num?)?.toInt().clamp(0,2).toInt()??0;rate=(j['rate'] as num?)?.toDouble()??1; if(!rates.contains(rate))rate=1;volume=(j['volume'] as num?)?.toDouble().clamp(0,100).toDouble()??75;shuffle=j['shuffle']==true;pitch=j['pitch']!=false;animation=j['animation']!=false;
    } on FileSystemException { } catch(e){ status='No se pudo leer la biblioteca: $e'; }
  }
  Future<void> save(){final data=jsonEncode({'tracks':tracks.values.map((e)=>e.toJson()).toList(),'roots':roots.toList(),'favorites':favorites.toList(),'recent':recent,'playlists':playlists,'view':view,'lastId':lastId,'lastMs':lastMs,'repeat':repeat,'rate':rate,'volume':volume,'shuffle':shuffle,'pitch':pitch,'animation':animation});
    _pending=_pending.catchError((Object e){}).then((_)async{final f=File(p.join(home.path,'library.json'));final tmp=File('${f.path}.tmp');await tmp.writeAsString(data,flush:true);await tmp.rename(f.path);});return _pending; }
  void changed(){notifyListeners();unawaited(save().catchError((Object e){status='Error al guardar: $e';notifyListeners();}));}
  void favorite(String id){if(!favorites.add(id))favorites.remove(id);changed();}
  void played(String id){recent.remove(id);recent.insert(0,id);if(recent.length>200)recent.removeLast();lastId=id;lastMs=0;changed();}
  Future<Track> _windowsTrack(String path,String source)async{
    final name=p.basename(path);final j=<String,dynamic>{'id':path,'name':name,'folder':p.dirname(path),'source':source};
    try{final t=await AudioTags.read(path);if(t!=null){j.addAll({'title':t.title,'artist':t.trackArtist??t.albumArtist,'album':t.album,'genre':t.genre,'year':t.year});
      final pics=t.pictures;if(pics!=null&&pics.isNotEmpty){final bytes=pics.first.bytes;if(bytes.length<3000000){final d=Directory(p.join(home.path,'covers'));await d.create(recursive:true);final f=File(p.join(d.path,'${base64Url.encode(utf8.encode(path)).hashCode.abs()}.img'));await f.writeAsBytes(bytes);j['art']=f.path;}}}}
    catch(_){ } return Track.fromJson(j);
  }
  Future<List<Track>> _scanWin(String dir)async{final found=<Track>[];await for(final f in Directory(dir).list(recursive:true,followLinks:false)){if(f is File&&supported(f.path)){found.add(await _windowsTrack(f.path,dir));}}return found;}
  Future<List<Track>> _native(String method,[String? root])async{final list=await channel.invokeListMethod<dynamic>(method,root==null?null:{'root':root});return (list??[]).map((x)=>Track.fromJson(x as Map)).toList();}
  Future<void> add({required bool folder})async{if(busy)return;busy=true;status='Leyendo biblioteca…';notifyListeners();try{List<Track> items=[];if(Platform.isAndroid){items=await _native(folder?'pickFolder':'pickFiles');if(folder){roots.addAll(items.map((t)=>t.source).where((x)=>x.isNotEmpty));}}else if(folder){final dir=await FilePicker.platform.getDirectoryPath();if(dir!=null){items=await _scanWin(dir);roots.add(dir);}}else{final result=await FilePicker.platform.pickFiles(allowMultiple:true,type:FileType.custom,allowedExtensions:[...audioExt,...videoExt]);for(final f in result?.files??[]){if(f.path!=null)items.add(await _windowsTrack(f.path!,''));}}
    for(final t in items){tracks[t.id]=t;}status=items.isEmpty?'Sin archivos nuevos seleccionados.':'${items.length} archivos leídos.';await save();}catch(e){status='No se pudo acceder: $e';}finally{busy=false;notifyListeners();}}
  Future<void> refresh()async{if(busy)return;busy=true;status='Actualizando…';notifyListeners();int n=0;final errors=<String>[];for(final root in roots.toList()){try{final list=Platform.isAndroid?await _native('scan',root):await _scanWin(root);final ids=list.map((e)=>e.id).toSet();tracks.removeWhere((id,t)=>t.source==root&&!ids.contains(id));for(final t in list){tracks[t.id]=t;n++;}}catch(e){errors.add(root);}}status='$n archivos actualizados${errors.isEmpty?'':' · ${errors.length} carpetas no accesibles'}';busy=false;changed();}
  void removeRoot(String root){roots.remove(root);tracks.removeWhere((_,t)=>t.source==root);changed();}
}
