import 'dart:io';
import 'package:path/path.dart' as p;

const rates = <double>[0.1,0.2,0.3,0.4,0.5,0.6,0.7,0.8,0.9,1,1.1,1.2,1.3,1.4,1.5,1.6,1.7,1.8,1.9,2,2.1,2.2,2.3,2.4,2.5,3,3.5,4,4.5,5];
const audioExt = {'mp3','flac','wav','aac','ogg','opus','m4a','wma','aiff','ape','alac','mka'};
const videoExt = {'mp4','mkv','webm','mov','avi','m4v','wmv','3gp','mpeg','mpg'};
String extension(String name) => p.extension(name).replaceFirst('.', '').toLowerCase();
bool supported(String name) => audioExt.contains(extension(name)) || videoExt.contains(extension(name));
String clean(dynamic v, String fallback) => v == null || v.toString().trim().isEmpty ? fallback : v.toString().trim();
String clock(Duration d) { final s = d.inSeconds.clamp(0, 9999999); return '${s ~/ 60}:${(s % 60).toString().padLeft(2,'0')}'; }
class Track {
  final String id, name, title, artist, album, genre, year, folder, source, art;
  final int durationMs;
  const Track({required this.id,required this.name,required this.title,required this.artist,required this.album,required this.genre,required this.year,required this.folder,required this.source,required this.art,required this.durationMs});
  factory Track.fromJson(Map j) { final name=clean(j['name'],'Archivo'); return Track(id: j['id'].toString(),name:name,title:clean(j['title'],p.basenameWithoutExtension(name)),artist:clean(j['artist'],'Artista desconocido'),album:clean(j['album'],'Sin álbum'),genre:clean(j['genre'],'Sin género'),year:clean(j['year'],'Sin año'),folder:clean(j['folder'],'Archivos'),source:clean(j['source'],''),art:clean(j['art'],''),durationMs:(j['durationMs'] as num?)?.toInt()??0); }
  bool get video=>videoExt.contains(extension(name));
  String get uri => id.startsWith('content://') ? id : File(id).uri.toString();
  Map<String,dynamic> toJson()=>{'id':id,'name':name,'title':title,'artist':artist,'album':album,'genre':genre,'year':year,'folder':folder,'source':source,'art':art,'durationMs':durationMs};
}
