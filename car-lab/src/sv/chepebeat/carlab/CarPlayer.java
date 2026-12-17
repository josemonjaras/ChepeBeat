package sv.chepebeat.carlab;
import android.app.Activity;
import android.content.Context;
import android.media.*;
import android.net.Uri;
import android.database.Cursor;
import android.provider.OpenableColumns;
import java.util.ArrayList;
import java.util.List;
/** Foreground-only test player. No control of third-party applications. */
final class CarPlayer {
    interface Status {void show(String s);}
    private final Activity host; private final Status status; private final AudioManager audio;
    private final List<Uri> songs=new ArrayList<>();
    private MediaPlayer media; private int index=0; private boolean ready=false,wantPlay=false,repeat=false,focus=false;
    private final AudioManager.OnAudioFocusChangeListener focusListener=change->{if(change<=0)hostRunPause();};
    CarPlayer(Activity a,Status s){host=a;status=s;audio=(AudioManager)a.getSystemService(Context.AUDIO_SERVICE);}
    private void hostRunPause(){host.runOnUiThread(()->pause());}
    boolean hasSongs(){return !songs.isEmpty();}
    void load(List<Uri> list){releaseMedia();abandon();songs.clear();songs.addAll(list);index=0;repeat=false;update("Listo");}
    void command(int c){switch(c){case 0:play();break;case 2:skip(1);break;case 3:skip(-1);break;case 8:repeat=!repeat;if(media!=null&&ready)media.setLooping(repeat);update("Repetir "+(repeat?"activado":"desactivado"));break;default:break;}}
    void toggle(){if(wantPlay)pause();else play();}
    private boolean acquire(){if(focus)return true;focus=audio!=null&&audio.requestAudioFocus(focusListener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;return focus;}
    private void abandon(){if(focus&&audio!=null)audio.abandonAudioFocus(focusListener);focus=false;}
    private void play(){
        if(!hasSongs()){update("Selecciona canciones primero");return;}
        if(!acquire()){update("Android no concedió enfoque de audio");return;}
        wantPlay=true;
        if(media==null){open();return;}
        if(ready){try{media.start();update("Reproduciendo");}catch(RuntimeException e){fail();}}
    }
    private void skip(int delta){if(!hasSongs())return;index=(index+delta+songs.size())%songs.size();releaseMedia();play();}
    private void open(){
        try{
            MediaPlayer m=new MediaPlayer();media=m;ready=false;
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            m.setDataSource(host,songs.get(index));
            m.setOnPreparedListener(p->{if(media!=p)return;ready=true;p.setLooping(repeat);if(wantPlay&&focus){try{p.start();update("Reproduciendo");}catch(RuntimeException e){fail();}}else update("Pausado");});
            m.setOnCompletionListener(p->{if(media==p&&wantPlay){if(index+1<songs.size())skip(1);else pause();}});
            m.setOnErrorListener((p,w,x)->{if(media==p)fail();return true;});
            m.prepareAsync();update("Cargando");
        }catch(Exception e){fail();}
    }
    void pause(){wantPlay=false;if(media!=null&&ready){try{if(media.isPlaying())media.pause();}catch(RuntimeException ignored){}}abandon();update("Pausado");}
    private void releaseMedia(){if(media!=null){media.release();media=null;}ready=false;wantPlay=false;}
    void release(){releaseMedia();abandon();}
    private void fail(){release();update("No se pudo reproducir el archivo");}
    private void update(String s){String name="Sin canciones";if(hasSongs()){name="Pista "+(index+1);try(Cursor c=host.getContentResolver().query(songs.get(index),new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())name=c.getString(0);}catch(Exception ignored){}}
        status.show(s+" · "+name+" ("+(hasSongs()?index+1:0)+"/"+songs.size()+")"+(repeat?" · Bucle":""));}
}
