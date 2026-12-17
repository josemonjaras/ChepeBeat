package sv.chepebeat.carlab;

import android.bluetooth.BluetoothDevice;
import android.content.Context;
import android.media.*;
import android.os.*;
import android.speech.tts.*;
import java.io.File;
import java.util.*;

final class CarGreeting {
    interface Status {void show(String s);}
    private final Context context;private final Status status;private final Handler main=new Handler(Looper.getMainLooper());
    private final AudioManager audio;private TextToSpeech tts;private MediaPlayer media;private File file;private int generation=0;
    CarGreeting(Context c,Status s){context=c;status=s;audio=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);}
    private AudioDeviceInfo target(BluetoothDevice radio){
        if(Build.VERSION.SDK_INT<28||audio==null)return null;
        for(AudioDeviceInfo d:audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)){
            if(d.getType()!=AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)continue;
            String name=d.getProductName().toString().replaceAll("[^A-Za-z0-9]","");
            if("SP800".equalsIgnoreCase(name)||radio.getAddress().equalsIgnoreCase(d.getAddress()))return d;
        }return null;
    }
    void say(BluetoothDevice radio){
        cancel();final int gen=generation;
        AudioDeviceInfo d;
        try{d=target(radio);}catch(RuntimeException e){d=null;}
        if(d==null){status.show("Hola Chepe · sin salida SP 800 verificada; saludo silenciado");return;}
        final AudioDeviceInfo output=d;
        status.show("Preparando Hola Chepe");
        tts=new TextToSpeech(context,code->main.post(()->{
            if(gen!=generation||tts==null)return;
            if(code!=TextToSpeech.SUCCESS){fail("Motor de voz no disponible");return;}
            Voice best=null;int score=-1;
            Set<Voice> voices=tts.getVoices();
            if(voices!=null)for(Voice v:voices){if(!"es".equals(v.getLocale().getLanguage())||v.isNetworkConnectionRequired()||v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))continue;int rank=v.getQuality()+("SV".equals(v.getLocale().getCountry())?10:0);if(rank>score){score=rank;best=v;}}
            if(best==null||tts.setVoice(best)!=TextToSpeech.SUCCESS){fail("No hay voz española local");return;}
            tts.setSpeechRate(0.95f);tts.setPitch(1.0f);
            try{file=File.createTempFile("hola-chepe-", ".wav",context.getCacheDir());}catch(Exception e){fail("No se pudo preparar el saludo");return;}
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                @Override public void onStart(String id){}
                @Override public void onDone(String id){main.post(()->{if(gen==generation)play(output,gen);});}
                @Override public void onError(String id){main.post(()->{if(gen==generation)fail("No se pudo generar la voz");});}
            });
            if(tts.synthesizeToFile("Hola Chepe",new Bundle(),file,"hola-"+gen)!=TextToSpeech.SUCCESS)fail("No se pudo sintetizar el saludo");
        }));
    }
    private boolean routed(MediaPlayer m,AudioDeviceInfo d){if(Build.VERSION.SDK_INT<28)return false;AudioDeviceInfo actual=m.getRoutedDevice();return actual!=null&&actual.getId()==d.getId()&&actual.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP;}
    private void play(AudioDeviceInfo d,int gen){
        try{
            MediaPlayer m=new MediaPlayer();media=m;
            m.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
            m.setDataSource(file.getAbsolutePath());m.setVolume(0,0);
            if(!m.setPreferredDevice(d)){fail("No se pudo seleccionar SP 800");return;}
            m.addOnRoutingChangedListener(r->{if(media==m&&audible&&!routed(m,d))fail("Ruta Bluetooth cambió; saludo cancelado");},main);
            m.setOnCompletionListener(x->{if(media==m){boolean heard=audible;cancel();status.show(heard?"Hola Chepe · saludo enviado a SP 800":"Hola Chepe · no se confirmó salida; saludo silenciado");}});
            m.setOnErrorListener((x,a,b)->{if(media==m)fail("Error del saludo");return true;});
            m.setOnPreparedListener(x->{if(media!=m||gen!=generation)return;m.start();verify(m,d,gen,0);});
            m.prepareAsync();
        }catch(Exception e){fail("No se pudo reproducir el saludo");}
    }
    private boolean audible=false;
    private void verify(MediaPlayer m,AudioDeviceInfo d,int gen,int attempt){
        if(media!=m||gen!=generation)return;
        if(routed(m,d)){
            m.setOnSeekCompleteListener(x->{if(media!=m||gen!=generation)return;if(!routed(m,d)){fail("Salida no confirmada");return;}audible=true;m.setVolume(1,1);});
            m.seekTo(0);return;
        }
        if(attempt>=8){fail("Salida SP 800 no confirmada; saludo silenciado");return;}
        main.postDelayed(()->verify(m,d,gen,attempt+1),65);
    }
    private void fail(String s){cancel();status.show("Hola Chepe · "+s);}
    void cancel(){generation++;audible=false;if(media!=null){try{media.setVolume(0,0);media.release();}catch(Exception ignored){}media=null;}if(tts!=null){tts.stop();tts.shutdown();tts=null;}if(file!=null){file.delete();file=null;}}
    void destroy(){cancel();}
}
