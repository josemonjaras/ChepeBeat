package sv.chepebeat.carlab;

import android.app.*;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.view.Surface;
import java.io.*;
import java.util.*;

/** Owns the player and authenticated, receive-only SPP link independently of the Activity. */
public final class CarService extends Service {
    private static final int NOTIFY=61;
    private static final String CHANNEL="chepebeat_car";
    final Handler main=new Handler(Looper.getMainLooper());
    private final IBinder binder=new LocalBinder();
    final class LocalBinder extends Binder { CarService service(){return CarService.this;} }
    interface Listener { void changed(); }
    private Listener listener;
    private CarPlayer player;
    private BluetoothAdapter adapter;
    private BluetoothDevice radio;
    private Link link;
    private boolean running=false,armed=false,destroyed=false,receiverRegistered=false;
    private String playerState="Sin archivos",connection="Bluetooth normal · AVRCP",greetingState="Hola Chepe · pendiente de salida SP 800";
    private final StringBuilder log=new StringBuilder();
    private final ArrayDeque<String> frames=new ArrayDeque<>();
    private long frameCount=0;
    private CarGreeting greeting;
    @Override public void onCreate(){
        super.onCreate();
        BluetoothManager bm=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        adapter=bm==null?null:bm.getAdapter();
        player=new CarPlayer(this,s->{playerState=s;changed();});
        player.setObserver(this::event);
        greeting=new CarGreeting(this,s->{greetingState=s;changed();});
        if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel(CHANNEL,"ChepeBeat Car",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(c);}
        IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        if(Build.VERSION.SDK_INT>=33)registerReceiver(noisy,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(noisy,f);
        receiverRegistered=true;
    }
    private final BroadcastReceiver noisy=new BroadcastReceiver(){@Override public void onReceive(Context c,Intent i){if(AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(i.getAction())){player.pause();greeting.cancel();event("Salida de audio desconectada: pausa");}}};
    @Override public IBinder onBind(Intent i){return binder;}
    @Override public int onStartCommand(Intent i,int flags,int id){
        if(i!=null){String a=i.getAction();
            if("stop".equals(a)){stopAll();return START_NOT_STICKY;}
            if("toggle".equals(a)&&running)toggle();
            if("next".equals(a)&&running)player.skip(1);
            if("previous".equals(a)&&running)player.skip(-1);
        }
        return START_NOT_STICKY;
    }
    void attach(Listener l){listener=l;changed();}
    void detach(Listener l){if(listener==l)listener=null;player.setSurface(null);}
    void setSurface(Surface s){player.setSurface(s);}
    void videoEvent(String s){event("Video: "+s);}
    private void changed(){if(destroyed)return;if(listener!=null)listener.changed();if(running)try{getSystemService(NotificationManager.class).notify(NOTIFY,notification());}catch(RuntimeException ignored){}}
    private void event(String s){log.append(SystemClock.elapsedRealtime()).append(" | ").append(s).append(" | ").append(playerState).append('\n');if(log.length()>14000)log.delete(0,log.length()-14000);changed();}
    String state(){return playerState;}
    String connection(){return connection;}
    String greeting(){return greetingState;}
    boolean active(){return running;}
    boolean sppRequested(){return link!=null;}
    void skip(int delta){if(!player.hasSongs())return;greeting.cancel();if(!running&&!foreground(link!=null))return;player.skip(delta);event(delta>0?"Móvil: siguiente":"Móvil: anterior");}
    boolean hasSongs(){return player.hasSongs();}
    String report(){StringBuilder s=new StringBuilder("ChepeBeat Car Lab v0.8\nAndroid API ").append(Build.VERSION.SDK_INT).append("\n").append(connection).append("\n").append(playerState).append("\n").append(greetingState).append("\nTramas válidas: ").append(frameCount).append("\nÚltimas tramas (máx. 60):\n");for(String v:frames)s.append(v).append('\n');return s.append("\nAcciones:\n").append(log).append("\nSPP: solo recepción; no se envían respuestas.").toString();}
    boolean allowed(){return Build.VERSION.SDK_INT<31||checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT)==android.content.pm.PackageManager.PERMISSION_GRANTED;}
    boolean detect(){
        if(!allowed()){connection="Permiso Bluetooth requerido";changed();return false;}
        try{
            radio=null;if(adapter!=null&&adapter.isEnabled())for(BluetoothDevice d:adapter.getBondedDevices()){String n=d.getName();if(n!=null&&n.replaceAll("[^A-Za-z0-9]","").equalsIgnoreCase("SP800")){radio=d;break;}}
            if(radio==null){connection="SP 800 no emparejado";changed();return false;}
            connection=link==null?"SP 800 emparejado · AVRCP":connection;changed();return true;
        }catch(SecurityException e){connection="Bluetooth sin permiso";changed();return false;}
    }
    void hello(){if(player.wantsPlayback())return;if(detect())greeting.say(radio);else{greetingState="Hola Chepe · sin saludo audible: SP 800 no identificado";changed();}}
    void load(List<Uri> list){greeting.cancel();player.load(list);event("Archivos elegidos: "+list.size());}
    private PendingIntent action(String name,int code){return PendingIntent.getService(this,code,new Intent(this,CarService.class).setAction(name),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    private Notification notification(){
        PendingIntent ui=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,CHANNEL):new Notification.Builder(this);
        n.setSmallIcon(android.R.drawable.ic_media_play).setContentTitle("ChepeBeat Car").setContentText(playerState).setContentIntent(ui).setOngoing(true).setOnlyAlertOnce(true).setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(android.R.drawable.ic_media_previous,"Anterior",action("previous",1))
            .addAction(player.wantsPlayback()?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,"Play / pausa",action("toggle",2))
            .addAction(android.R.drawable.ic_media_next,"Siguiente",action("next",3))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Detener",action("stop",4))
            .setStyle(new Notification.MediaStyle().setMediaSession(player.token()).setShowActionsInCompactView(0,1,2));
        return n.build();
    }
    private boolean foreground(boolean connected){
        try{
            int type=ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK|(connected?ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE:0);
            if(Build.VERSION.SDK_INT>=29)startForeground(NOTIFY,notification(),type);else startForeground(NOTIFY,notification());
            running=true;player.setVisible(true);return true;
        }catch(RuntimeException e){event("No se pudo iniciar servicio: "+e.getClass().getSimpleName());return false;}
    }
    void toggle(){if(!player.hasSongs()){event("Selecciona archivos");return;}greeting.cancel();if(!running&&!foreground(link!=null))return;player.toggle();}
    void connect(){
        if(link!=null){event("SPP ya solicitado");return;}
        if(!player.hasSongs()){event("Selecciona archivos antes de conectar");return;}
        if(!detect()||!foreground(true))return;
        greeting.cancel();armed=false;player.setSppMode(false);Link l=new Link(radio);link=l;
        connection="SPP: preparando servicio";event("Escucha solicitada");new Thread(l,"car-spp").start();
    }
    void closeLink(String reason){Link l=link;link=null;if(l!=null)l.close();armed=false;player.setSppMode(false);connection="AVRCP · "+reason;event(reason);}
    void stopAll(){closeLink("Detenido");greeting.cancel();player.pause();player.setVisible(false);running=false;stopForeground(true);stopSelf();changed();}
    private final class Link implements Runnable{
        final BluetoothDevice expected;volatile boolean closed=false;
        BluetoothServerSocket server;BluetoothSocket peer;
        long connectedAt=0,lastAt=-10000;int last=-1;
        Link(BluetoothDevice d){expected=d;}
        synchronized boolean server(BluetoothServerSocket s)throws IOException{if(closed){s.close();return false;}server=s;return true;}
        synchronized boolean peer(BluetoothSocket s)throws IOException{if(closed){s.close();return false;}peer=s;return true;}
        synchronized void close(){closed=true;if(server!=null)try{server.close();}catch(IOException ignored){}if(peer!=null)try{peer.close();}catch(IOException ignored){}}
        void acceptFrame(byte[] p,long at){final long sessionStart=connectedAt;main.post(()->{
            if(link!=this)return;
            String label=SppParser.describe(p);frameCount++;if(frames.size()>=60)frames.removeFirst();frames.addLast(label);
            if(armed&&p.length==3&&(p[0]&255)==0x91&&(p[1]&255)==0x0f){
                int cmd=p[2]&255;
                if(at-sessionStart<1200){event("SPP inicio ignorado "+label);return;}
                if(cmd==last&&at-lastAt<750){lastAt=at;event("SPP repetición rápida omitida "+label);return;}
                last=cmd;lastAt=at;
                if(cmd==0||cmd==2||cmd==3||cmd==8){player.sppCommand(cmd);event("SPP recibido "+label);}else event("SPP sin mapeo "+label);
            }else changed();
        });}
        @Override public void run(){
            String reason="SPP desconectado";
            try{
                BluetoothServerSocket s=adapter.listenUsingRfcommWithServiceRecord("ChepeBeat Car Lab",UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));if(!server(s))return;
                main.post(()->{if(link==this){connection="SPP listo · pulsa el robot Android";event("Servicio SPP publicado");}});
                while(!closed){
                    BluetoothSocket b=s.accept();if(!expected.equals(b.getRemoteDevice())){b.close();continue;}if(!peer(b))return;
                    connectedAt=SystemClock.elapsedRealtime();
                    main.post(()->{if(link==this){armed=true;last=-1;lastAt=-10000;player.setSppMode(true);connection="SPP activo · SP 800";event("SPP conectado");}});
                    SppParser parser=new SppParser();InputStream in=b.getInputStream();byte[] buffer=new byte[512];
                    try{while(!closed){int n=in.read(buffer);if(n<0)break;if(n>0)parser.feed(buffer,n,p->acceptFrame(p,SystemClock.elapsedRealtime()));}}
                    catch(IOException e){if(closed)break;}
                    finally{try{b.close();}catch(IOException ignored){}}
                    main.post(()->{if(link==this){armed=false;player.setSppMode(false);connection="SPP listo · reconecta robot Android";event("Cliente SPP desconectado; escucha disponible");}});
                }
            }catch(IOException|RuntimeException e){reason="SPP finalizado: "+e.getClass().getSimpleName();}
            finally{close();String msg=reason;main.post(()->{if(link==this)closeLink(msg);});}
        }
    }
    @Override public void onDestroy(){destroyed=true;listener=null;if(link!=null){link.close();link=null;}if(receiverRegistered)unregisterReceiver(noisy);greeting.destroy();player.destroy();super.onDestroy();}
}
