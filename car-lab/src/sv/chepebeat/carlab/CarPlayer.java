package sv.chepebeat.carlab;
import android.view.Surface;
import android.os.PowerManager;
import android.content.Context;
import android.media.*;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.util.ArrayList;
import java.util.List;
/** Service-owned player. No control of third-party applications. */
final class CarPlayer {
    interface Status {void show(String s);}
    private final Context host; private final Status status; private final AudioManager audio;
    private final List<Uri> songs=new ArrayList<>();
    private final MediaSession session;
    private boolean visible=false,sppMode=false;
    private long lastTransport=-10000;private int lastTransportCmd=-1;private String lastTransportSource="";
    private Status observer=s->{};
    private int metadataIndex=-1;
    void setObserver(Status s){observer=s;}
    void setVisible(boolean v){visible=v;session.setActive(v&&hasSongs());}
    void setSppMode(boolean v){sppMode=v;}
    private boolean crossDuplicate(int cmd,String source){
        long now=android.os.SystemClock.elapsedRealtime();
        if(cmd==lastTransportCmd&&!source.equals(lastTransportSource)&&now-lastTransport<850){observer.show(source+" duplicado de "+lastTransportSource+" omitido");return true;}
        lastTransport=now;lastTransportCmd=cmd;lastTransportSource=source;return false;
    }
    void sppCommand(int c){if(!crossDuplicate(c,"SPP")){if(c==0)toggle();else command(c);observer.show("SPP aplicado "+c+(c==0?(wantPlay?" · reproducir":" · pausa"):""));}}
    private void standard(String name,Runnable action){
        if(!visible){observer.show("AVRCP inactivo "+name);return;}
        int cmd=(name.equals("play")||name.equals("pause"))?0:name.equals("next")?2:name.equals("previous")?3:-1;
        if(cmd>=0&&crossDuplicate(cmd,"AVRCP"))return;
        action.run();observer.show("AVRCP aplicado "+name);
    }
    private Surface surface;
    void setSurface(Surface s){surface=s;if(media!=null)try{media.setSurface(s);}catch(RuntimeException ignored){}}
    boolean wantsPlayback(){return wantPlay;}
    MediaSession.Token token(){return session.getSessionToken();}
    private MediaPlayer media; private int index=0; private boolean ready=false,wantPlay=false,repeat=false,focus=false;
    private final AudioManager.OnAudioFocusChangeListener focusListener=change->{if(change<=0)hostRunPause();};
    CarPlayer(Context a,Status s){
        host=a;status=s;audio=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);
        session=new MediaSession(a,"ChepeBeatCar");
        session.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS|MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS);
        session.setPlaybackToLocal(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
        session.setCallback(new MediaSession.Callback(){
            @Override public void onPlay(){standard("play",()->play());}
            @Override public void onPause(){standard("pause",()->pause());}
            @Override public void onSkipToNext(){standard("next",()->skip(1));}
            @Override public void onSkipToPrevious(){standard("previous",()->skip(-1));}
            @Override public void onStop(){standard("stop",()->pause());}
        },new Handler(Looper.getMainLooper()));
    }
    private void hostRunPause(){new Handler(Looper.getMainLooper()).post(()->pause());}
    boolean hasSongs(){return !songs.isEmpty();}
    void load(List<Uri> list){releaseMedia();abandon();songs.clear();songs.addAll(list);index=0;metadataIndex=-1;repeat=false;session.setActive(visible&&hasSongs());update("Listo");}
    void command(int c){switch(c){case 0:play();break;case 2:skip(1);break;case 3:skip(-1);break;case 8:repeat=!repeat;if(media!=null&&ready)media.setLooping(repeat);update("Repetir "+(repeat?"activado":"desactivado"));break;default:break;}}
    void toggle(){if(wantPlay)pause();else play();}
    private boolean acquire(){if(focus)return true;focus=audio!=null&&audio.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;return focus;}
    private void abandon(){if(focus&&audio!=null)audio.abandonAudioFocus(focusListener);focus=false;}
    void play(){
        if(!hasSongs()){update("Selecciona canciones primero");return;}
        if(!acquire()){update("Android no concedió enfoque de audio");return;}
        wantPlay=true;
        if(media==null){open();return;}
        if(ready){try{media.start();update("Reproduciendo");}catch(RuntimeException e){fail();}}
    }
    void skip(int delta){if(!hasSongs())return;index=(index+delta+songs.size())%songs.size();releaseMedia();play();}
    private void open(){
        try{
            MediaPlayer m=new MediaPlayer();media=m;ready=false;
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            m.setDataSource(host,songs.get(index));
            m.setWakeMode(host,PowerManager.PARTIAL_WAKE_LOCK);
            if(surface!=null&&surface.isValid())m.setSurface(surface);
            m.setOnPreparedListener(p->{if(media!=p)return;ready=true;p.setLooping(repeat);if(wantPlay&&focus){try{p.start();update("Reproduciendo");}catch(RuntimeException e){fail();}}else update("Pausado");});
            m.setOnCompletionListener(p->{if(media==p&&wantPlay){if(index+1<songs.size())skip(1);else pause();}});
            m.setOnErrorListener((p,w,x)->{if(media==p)fail();return true;});
            m.prepareAsync();update("Cargando");
        }catch(Exception e){fail();}
    }
    void pause(){wantPlay=false;if(media!=null&&ready){try{if(media.isPlaying())media.pause();}catch(RuntimeException ignored){}}abandon();update("Pausado");}
    private void releaseMedia(){if(media!=null){media.release();media=null;}ready=false;wantPlay=false;}
    void release(){releaseMedia();abandon();}
    void destroy(){release();session.setActive(false);session.release();}
    private void fail(){release();update("No se pudo reproducir el archivo");}
    private void update(String s){String name="Sin canciones";if(hasSongs()){name="Pista "+(index+1);try(Cursor c=host.getContentResolver().query(songs.get(index),new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}}
        status.show(s+" · "+name+" ("+(hasSongs()?index+1:0)+"/"+songs.size()+")"+(repeat?" · Bucle":""));
        if(hasSongs()&&metadataIndex!=index){
            String title=name,artist="",album="";long duration=-1;
            MediaMetadataRetriever mm=new MediaMetadataRetriever();
            try{mm.setDataSource(host,songs.get(index));String t=mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE);if(t!=null&&!t.isEmpty())title=t;
                String ar=mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);if(ar!=null)artist=ar;
                String al=mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM);if(al!=null)album=al;
                String du=mm.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);if(du!=null)try{duration=Long.parseLong(du);}catch(NumberFormatException ignored){}
            }catch(Exception ignored){}finally{try{mm.release();}catch(Exception ignored){}}
            MediaMetadata.Builder meta=new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title).putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE,title).putString(MediaMetadata.METADATA_KEY_ARTIST,artist).putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE,artist).putString(MediaMetadata.METADATA_KEY_ALBUM,album).putString(MediaMetadata.METADATA_KEY_MEDIA_ID,String.valueOf(index)).putLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER,index+1).putLong(MediaMetadata.METADATA_KEY_NUM_TRACKS,songs.size());if(duration>=0)meta.putLong(MediaMetadata.METADATA_KEY_DURATION,duration);session.setMetadata(meta.build());
            metadataIndex=index;
        }
        int state=!hasSongs()?PlaybackState.STATE_NONE:wantPlay?(ready?PlaybackState.STATE_PLAYING:PlaybackState.STATE_BUFFERING):PlaybackState.STATE_PAUSED;
        long pos=0;if(ready&&media!=null)try{pos=media.getCurrentPosition();}catch(Exception ignored){}
        session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PLAY|PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SKIP_TO_NEXT|PlaybackState.ACTION_SKIP_TO_PREVIOUS|PlaybackState.ACTION_STOP).setState(state,pos,state==PlaybackState.STATE_PLAYING?1f:0f).build());
    }
}
