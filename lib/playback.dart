import 'dart:async';
import 'dart:io';
import 'dart:math';
import 'package:audio_service/audio_service.dart';
import 'package:audio_session/audio_session.dart';
import 'package:flutter/foundation.dart';
import 'package:media_kit/media_kit.dart' hide Track;
import 'package:media_kit_video/media_kit_video.dart';
import 'library.dart';
import 'model.dart';

class BeatHandler extends BaseAudioHandler with SeekHandler {
  final Library library;
  final Player player=Player();
  late final VideoController video=VideoController(player);
  final changes=ChangeNotifier();
  List<Track> items=[]; int index=-1;
  bool loading=false, videoVisible=true, _loopSeeking=false, _resumeAfterInterruption=false;
  Duration? a,b; Timer? sleepTimer, checkpoint; String error='';
  List<double> gains=List.filled(10,0); bool bass=false;
  AudioSession? session;
  Track? get track=>index>=0&&index<items.length?items[index]:null;
  BeatHandler(this.library){
    player.stream.playing.listen((_)=>publish());player.stream.buffering.listen((_)=>publish());player.stream.duration.listen((_)=>publish());
    player.stream.position.listen((pos){if(a!=null&&b!=null&&pos>=b!&&player.state.playing&&!_loopSeeking&&!loading){_loopSeeking=true;player.seek(a!).whenComplete(()=>_loopSeeking=false).catchError((Object e){error='$e';});}publish();});
    player.stream.completed.listen((v){if(v&&!loading&&track!=null)unawaited(_finished());});
    player.stream.error.listen((e){error=e;publish();});
    checkpoint=Timer.periodic(const Duration(seconds:12),(_){if(track!=null){library.lastMs=player.state.position.inMilliseconds;unawaited(library.save().catchError((Object e){}));}});
  }
  Future<void> configure()async{await player.setVolume(library.volume);await setRate(library.rate);await setPitch(library.pitch);if(Platform.isAndroid){session=await AudioSession.instance;await session!.configure(const AudioSessionConfiguration.music());session!.becomingNoisyEventStream.listen((_)=>pause());session!.interruptionEventStream.listen((e){if(e.begin){_resumeAfterInterruption=player.state.playing;unawaited(pause());}else if(_resumeAfterInterruption&&e.type==AudioInterruptionType.pause){_resumeAfterInterruption=false;unawaited(play());}else{_resumeAfterInterruption=false;}});}}
  void publish(){final s=player.state;playbackState.add(PlaybackState(controls:[MediaControl.skipToPrevious,s.playing?MediaControl.pause:MediaControl.play,MediaControl.skipToNext,MediaControl.stop],systemActions:const {MediaAction.seek,MediaAction.seekForward,MediaAction.seekBackward},androidCompactActionIndices:const [0,1,2],processingState:track==null?AudioProcessingState.idle:loading?AudioProcessingState.loading:s.buffering?AudioProcessingState.buffering:s.completed?AudioProcessingState.completed:AudioProcessingState.ready,playing:s.playing,updatePosition:s.position,bufferedPosition:s.buffer,speed:library.rate,queueIndex:index>=0?index:null));changes.notifyListeners();}
  MediaItem _item(Track t)=>MediaItem(id:t.id,title:t.title,artist:t.artist,album:t.album,duration:t.durationMs>0?Duration(milliseconds:t.durationMs):null,artUri:t.art.isEmpty?null:Uri.file(t.art));
  Future<void> start(List<Track> list,Track t,{bool auto=true,Duration position=Duration.zero})async{if(loading)return;items=List.of(list);index=items.indexWhere((x)=>x.id==t.id);if(index<0){items.insert(0,t);index=0;}queue.add(items.map(_item).toList());await _open(auto:auto,position:position);}
  Future<void> _open({bool auto=true,Duration position=Duration.zero})async{final t=track;if(t==null||loading)return;loading=true;error='';a=null;b=null;videoVisible=true;publish();try{mediaItem.add(_item(t));await player.open(Media(t.uri),play:false);await player.setRate(library.rate);await player.setVolume(library.volume);if(position>Duration.zero)await player.seek(position);if(auto){if(session==null||await session!.setActive(true)){await player.play();}}library.played(t.id);library.lastMs=position.inMilliseconds;}catch(e){error='No se pudo reproducir: $e';}finally{loading=false;publish();}}
  Future<void> _finished()async{if(a!=null&&b!=null){await player.seek(a!);await play();return;}if(library.repeat==1){await _open();return;}await next(automatic:true);}
  Future<void> next({bool automatic=false})async{if(items.isEmpty||loading)return;if(library.shuffle&&items.length>1){var n=Random().nextInt(items.length-1);if(n>=index)n++;index=n;}else if(index+1<items.length){index++;}else if(library.repeat==2||!automatic){index=0;}else{await pause();return;}await _open();}
  @override Future<void> skipToNext()=>next();
  @override Future<void> skipToPrevious()async{if(items.isEmpty||loading)return;if(player.state.position>const Duration(seconds:3)){await seek(Duration.zero);return;}index=(index-1+items.length)%items.length;await _open();}
  @override Future<void> skipToQueueItem(int i)async{if(i>=0&&i<items.length&&!loading){index=i;await _open();}}
  @override Future<void> play()async{if(track==null||loading)return;try{if(session==null||await session!.setActive(true)){if(player.state.completed)await player.seek(Duration.zero);await player.play();}}catch(e){error='$e';publish();}}
  @override Future<void> pause()async{await player.pause();library.lastMs=player.state.position.inMilliseconds;library.changed();}
  @override Future<void> stop()async{await player.pause();if(track!=null){library.lastMs=player.state.position.inMilliseconds;library.changed();}index=-1;await player.stop();mediaItem.add(null);await session?.setActive(false);publish();await super.stop();}
  @override Future<void> seek(Duration position)async{if(track==null)return;final d=player.state.duration;await player.seek(Duration(milliseconds:position.inMilliseconds.clamp(0,d.inMilliseconds>0?d.inMilliseconds:position.inMilliseconds.abs()).toInt()));}
  @override Future<void> fastForward()=>seek(player.state.position+const Duration(seconds:10));
  @override Future<void> rewind()=>seek(player.state.position-const Duration(seconds:10));
  Future<void> toggle()=>player.state.playing?pause():play();
  Future<void> setRate(double rate)async{if(!rates.contains(rate))return;try{await player.setRate(rate);library.rate=rate;library.changed();}catch(e){error='Velocidad no disponible: $e';}publish();}
  Future<void> setPitch(bool on)async{try{final p=player.platform;if(p is NativePlayer){await p.setProperty('audio-pitch-correction',on?'yes':'no');library.pitch=on;library.changed();}}catch(e){error='No se pudo ajustar el tono: $e';}publish();}
  Future<void> volume(double v)async{await player.setVolume(v);library.volume=v;library.changed();}
  void markA(){a=player.state.position;b=null;publish();}
  void markB(){final pos=player.state.position;if(a!=null&&pos>a!+const Duration(milliseconds:200)){b=pos;}else{error='Marca B después de A.';}publish();}
  void clearLoop(){a=null;b=null;publish();}
  void timer(int min){sleepTimer?.cancel();sleepTimer=min>0?Timer(Duration(minutes:min),(){unawaited(pause());sleepTimer=null;publish();}):null;publish();}
  Future<void> equalize(List<double> values,{required bool boost})async{try{final p=player.platform;if(p is! NativePlayer)return;const freqs=[31,62,125,250,500,1000,2000,4000,8000,16000];final filters=<String>[];for(var i=0;i<freqs.length;i++){if(values[i]!=0)filters.add('equalizer=f=${freqs[i]}:t=o:w=1:g=${values[i].toStringAsFixed(1)}');}if(boost)filters.add('bass=g=4:f=100');await p.setProperty('af',filters.isEmpty?'':'lavfi=[${filters.join(',')}]');gains=List.of(values);bass=boost;error='';}catch(e){error='Ecualizador no disponible: $e';}publish();}
}
