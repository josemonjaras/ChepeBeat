package sv.chepebeat.carlab;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.AudioDeviceInfo;
import android.media.AudioManager;
import android.os.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private final int BG=0xff101115, FG=0xffeeeeee, ORANGE=0xffff8424;
    private BluetoothAdapter adapter;
    private BluetoothDevice radio;
    private TextView output;
    private Button scan, copy, listen;
    private Probe probe;
    private CarPlayer player;
    private Button arm;
    private TextView playerStatus, controlStatus;
    private String lastPlayerState="Sin canciones";
    private final StringBuilder actions=new StringBuilder();
    private android.speech.tts.TextToSpeech speech;
    private boolean armed=false, visible=false;
    private static final String HELLO="Hola Chepe, vamos a darle en la chincheta";
    private String priorReport="";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean registered=false, pending=false;
    private String result="";
    private final Runnable timeout=()->{
        if (!pending) return;
        pending=false; scan.setEnabled(true);
        if (allowed() && radio!=null) {
            try { render("Sin respuesta SDP en 25 s. Datos en caché; no concluyente.",radio.getUuids()); }
            catch (SecurityException e) { show("Permiso Bluetooth no disponible."); }
        }
    };
    private final BroadcastReceiver receiver=new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (!BluetoothDevice.ACTION_UUID.equals(intent.getAction()) || !pending || !allowed()) return;
            BluetoothDevice device=intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (radio==null || !radio.equals(device)) return;
            Parcelable[] data=intent.getParcelableArrayExtra(BluetoothDevice.EXTRA_UUID);
            pending=false; scan.setEnabled(true); handler.removeCallbacks(timeout);
            ArrayList<ParcelUuid> services=new ArrayList<>();
            if (data!=null) for (Parcelable p:data) if (p instanceof ParcelUuid) services.add((ParcelUuid)p);
            render("Respuesta SDP (puede contener datos de caché).", services.toArray(new ParcelUuid[0]));
        }
    };
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(20*getResources().getDisplayMetrics().density);
        layout.setPadding(padding,padding,padding,padding);
        layout.setBackgroundColor(BG); scroll.addView(layout); setContentView(scroll);
        TextView title=new TextView(this);
        title.setText("ChepeBeat Car Lab"); title.setTextSize(27); title.setTextColor(ORANGE);
        title.setTypeface(null,android.graphics.Typeface.BOLD); layout.addView(title);
        TextView intro=new TextView(this);
        intro.setText("Diagnóstico SP 800 · v0.5\nCon el vehículo estacionado, conecta Bluetooth normalmente. Prototipo musical SPP. Selecciona 3 canciones. Prueba primero Bluetooth normal (nota musical), luego SPP (robot Android). Controles SPP se habilitan al conectar con canciones elegidas. Mantén la app abierta. No envía comandos ni modifica firmware.");
        intro.setTextColor(FG); intro.setTextSize(16); intro.setPadding(0,padding/2,0,padding);
        layout.addView(intro);
        TextView greeting=new TextView(this); greeting.setText("📌 "+HELLO); greeting.setTextColor(ORANGE); greeting.setTextSize(18); layout.addView(greeting);
        playerStatus=new TextView(this); playerStatus.setTextColor(FG); playerStatus.setTextSize(15); layout.addView(playerStatus);
        player=new CarPlayer(this,s->{lastPlayerState=s;playerStatus.setText(s);});
        player.setObserver(s->logAction(s));
        controlStatus=new TextView(this);controlStatus.setTextColor(ORANGE);controlStatus.setTextSize(16);controlStatus.setText("Modo Bluetooth normal · AVRCP");layout.addView(controlStatus);
        playerStatus.setText("Selecciona dos o más canciones locales.");
        button(layout,"Elegir canciones").setOnClickListener(v->chooseSongs());
        button(layout,"Reproducir / pausar en móvil").setOnClickListener(v->player.toggle());
        arm=button(layout,"Habilitar controles de la radio"); arm.setEnabled(false);
        arm.setOnClickListener(v->{if(probe==null||!probe.connected)return; if(!player.hasSongs())return; setArmed(!armed);});
        Button refresh=button(layout,"Detectar SP 800");
        scan=button(layout,"Consultar servicios (SDP)");
        listen=button(layout,"Conectar SPP (120 s)");
        listen.setEnabled(false);
        listen.setOnClickListener(v->{ if(probe==null) startProbe(); else finishProbe(probe,"Prueba detenida."); });
        copy=button(layout,"Copiar diagnóstico");
        output=new TextView(this); output.setTextColor(FG); output.setTextSize(15);
        output.setTextIsSelectable(true); output.setPadding(0,padding,0,padding);
        layout.addView(output); scan.setEnabled(false);
        refresh.setOnClickListener(v->detect());
        scan.setOnClickListener(v->query());
        copy.setOnClickListener(v->{
            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            if (clipboard!=null) clipboard.setPrimaryClip(ClipData.newPlainText("ChepeBeat Car Lab",result+"\n\nEstado reproductor: "+lastPlayerState+"\nRegistro de acciones:\n"+actions));
            Toast.makeText(this,"Diagnóstico copiado",Toast.LENGTH_SHORT).show();
        });
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        adapter=manager==null?null:manager.getAdapter();
        show("Pulsa Detectar SP 800 para comenzar.");
        if(state==null){Toast.makeText(this,HELLO,Toast.LENGTH_LONG).show(); speech=new android.speech.tts.TextToSpeech(this,status->handler.post(()->{if(speech==null||!visible||status!=android.speech.tts.TextToSpeech.SUCCESS)return; int lang=speech.setLanguage(new Locale("es","SV")); if(lang<0)lang=speech.setLanguage(new Locale("es")); if(lang>=0){speech.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build()); speech.speak(HELLO,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"hola-chepe");}}));}
    }
    private Button button(LinearLayout parent,String label) {
        Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(16);
        b.setTextColor(FG); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff393333));
        parent.addView(b,new LinearLayout.LayoutParams(-1,-2));
        return b;
    }
    private boolean allowed() {
        return Build.VERSION.SDK_INT<31 || checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;
    }
    private void show(String s) {
        result="ChepeBeat Car Lab v0.5\nAndroid API "+Build.VERSION.SDK_INT+"\n"+s;
        output.setText(result);
    }
    private void detect() {
        if(probe!=null) return;
        listen.setEnabled(false);
        pending=false; handler.removeCallbacks(timeout); radio=null; scan.setEnabled(false);
        if (!allowed()) { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},100); return; }
        try {
            if (adapter==null || !adapter.isEnabled()) { show("Bluetooth no disponible o apagado."); return; }
            for (BluetoothDevice d:adapter.getBondedDevices()) {
                String name=d.getName();
                if (name!=null && name.replaceAll("[^A-Za-z0-9]","").equalsIgnoreCase("SP800")) { radio=d; break; }
            }
            if (radio==null) { show("SP 800 no aparece entre los dispositivos emparejados. Empareja la radio en los ajustes normales del móvil."); return; }
            scan.setEnabled(true); listen.setEnabled(true);
            render("Dispositivo emparejado detectado. Servicios en caché; pulsa Consultar para solicitar SDP.",radio.getUuids());
        } catch (SecurityException e) { show("Android no permite acceder al Bluetooth. Revisa el permiso Dispositivos cercanos."); }
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants) {
        super.onRequestPermissionsResult(code,p,grants);
        if (code==100 && allowed()) detect();
        else if (code==100) show("Permiso Dispositivos cercanos denegado.");
    }
    private void query() {
        if (!allowed() || radio==null || pending || probe!=null) return;
        try {
            if (!registered) {
                IntentFilter filter=new IntentFilter(BluetoothDevice.ACTION_UUID);
                String permission=Build.VERSION.SDK_INT>=31?Manifest.permission.BLUETOOTH_CONNECT:Manifest.permission.BLUETOOTH;
                if (Build.VERSION.SDK_INT>=33) registerReceiver(receiver,filter,permission,null,Context.RECEIVER_EXPORTED);
                else registerReceiver(receiver,filter,permission,null);
                registered=true;
            }
            pending=true; scan.setEnabled(false); show("Consultando servicios Bluetooth del SP 800…");
            if (!radio.fetchUuidsWithSdp()) {
                pending=false; scan.setEnabled(true);
                render("Android no inició SDP. Servicios en caché.",radio.getUuids()); return;
            }
            handler.postDelayed(timeout,25000);
        } catch (RuntimeException e) {
            pending=false; scan.setEnabled(true); show("No se pudo iniciar la consulta: "+e.getClass().getSimpleName());
        }
    }
    private void render(String status,ParcelUuid[] services) {
        StringBuilder s=new StringBuilder("Dispositivo: SP 800\n").append(status).append("\n\n");
        boolean spp=false;
        if (services==null || services.length==0) s.append("No se recibieron UUID. No demuestra que el servicio esté ausente.\n");
        else {
            TreeSet<String> ids=new TreeSet<>();
            for (ParcelUuid id:services) if(id!=null) ids.add(id.toString().toLowerCase(Locale.ROOT));
            for (String id:ids) {
                if (id.equals("00001101-0000-1000-8000-00805f9b34fb")) spp=true;
                s.append(label(id)).append("\n").append(id).append("\n\n");
            }
        }
        s.append("SPP estándar: ").append(spp?"anunciado (protocolo de aplicación aún desconocido).":"no observado; no descarta servicios privados o no anunciados.").append("\n");
        AudioManager audio=(AudioManager)getSystemService(AUDIO_SERVICE);
        boolean a2dp=false;
        if (audio!=null) for(AudioDeviceInfo info:audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)) if(info.getType()==AudioDeviceInfo.TYPE_BLUETOOTH_A2DP) a2dp=true;
        s.append("Salida A2DP disponible en Android: ").append(a2dp?"sí":"no detectada").append(" (no identifica la ruta de una canción).\n");
        s.append("No se abrió un socket RFCOMM. Sin comandos ni cambios de firmware.");
        show(s.toString());
    }
    private String label(String id) {
        if (!id.endsWith("-0000-1000-8000-00805f9b34fb")) return "UUID específico/desconocido";
        switch(id.substring(0,8)) {
            case "00001101": return "SPP / Serial Port";
            case "0000110a": return "Audio Source";
            case "0000110b": return "Audio Sink (A2DP)";
            case "0000110c": return "AVRCP Target";
            case "0000110d": return "Advanced Audio Distribution";
            case "0000110e": return "AVRCP";
            case "0000110f": return "AVRCP Controller";
            case "0000111e": return "Hands-Free";
            case "0000111f": return "Hands-Free Audio Gateway";
            case "00001108": return "Headset";
            case "00001124": return "HID / Human Interface Device";
            case "0000112f": return "Phonebook Access Server (solo identificación)";
            default: return "Servicio Bluetooth estándar / otro";
        }
    }

    private void chooseSongs() {
        if(probe!=null)finishProbe(probe,"Prueba detenida para seleccionar canciones.");
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT); i.setType("audio/*"); i.addCategory(Intent.CATEGORY_OPENABLE); i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true); startActivityForResult(i,201);
    }
    @Override protected void onActivityResult(int request,int code,Intent data){super.onActivityResult(request,code,data); if(request!=201||code!=RESULT_OK||data==null)return; ArrayList<android.net.Uri> songs=new ArrayList<>(); ClipData clip=data.getClipData(); if(clip!=null){for(int n=0;n<clip.getItemCount()&&n<100;n++)songs.add(clip.getItemAt(n).getUri());}else if(data.getData()!=null)songs.add(data.getData()); player.load(songs);}
    private void logAction(String s){
        actions.append(SystemClock.elapsedRealtime()).append(" ms | ").append(s).append(" | ").append(lastPlayerState).append('\n');
        if(actions.length()>10000)actions.delete(0,actions.length()-10000);
        controlStatus.setText((probe==null?"AVRCP normal":armed?"SPP activo":"SPP sin habilitar")+" · "+s);
    }
    private void setArmed(boolean value){
        armed=value; arm.setText(value?"Deshabilitar controles SPP":"Habilitar controles SPP");
        player.setSppMode(value);
        logAction(value?"Controles SPP activos":"Controles SPP desactivados");
    }
    private void startProbe() {
        if (!allowed() || radio==null || pending || probe!=null) {
            Toast.makeText(this,"Primero detecta SP 800 y termina la consulta SDP.",Toast.LENGTH_SHORT).show(); return;
        }
        priorReport=result.length()>12000?result.substring(result.length()-12000):result;
        if(!player.hasSongs()){Toast.makeText(this,"Elige canciones antes de conectar.",Toast.LENGTH_LONG).show();return;}
        setArmed(false); arm.setEnabled(false);
        Probe p=new Probe(radio);
        probe=p; scan.setEnabled(false); listen.setText("Detener prueba SPP");
        show("Prueba SPP entrante\nPreparando escucha autenticada. No se envían datos.");
        handler.postDelayed(p.deadline,120000);
        new Thread(p,"SP800-receive-only").start();
    }
    private void finishProbe(Probe p,String reason) {
        if(probe!=p) return;
        probe=null; handler.removeCallbacks(p.deadline); p.stop();
        setArmed(false); arm.setEnabled(false); player.pause();
        scan.setEnabled(radio!=null); listen.setText("Conectar SPP (120 s)");
        result=priorReport+"\n\n--- Prueba SPP entrante ---\n"+reason+
            "\nServicio SPP local publicado: "+(p.published?"sí":"no confirmado")+
            "\nConexión autenticada desde SP 800: "+(p.connected?"sí":"no observada")+
            "\n"+p.traceReport()+
            "\nNo se enviaron datos. Servicio cerrado. Un resultado negativo no descarta otro UUID, rol o protocolo.";
        output.setText(result);
    }
    private final class Probe implements Runnable {
        final BluetoothDevice expected;
        volatile boolean stopped=false, published=false, connected=false;
        volatile int count=0;
        final StringBuilder hex=new StringBuilder();
        final StringBuilder frames=new StringBuilder();
        final SppParser parser=new SppParser();
        long lastAt=-10000; int lastCmd=-1;
        final StringBuilder reads=new StringBuilder();
        final long started=SystemClock.elapsedRealtime();
        long connectedAt=0;
        synchronized void record(byte[] data,int n) {
            if(stopped)return;
            reads.append("+").append(SystemClock.elapsedRealtime()-connectedAt).append(" ms: ").append(n).append(" bytes\n");
            for(int i=0;i<n;i++) { if(hex.length()>0)hex.append(' '); int v=data[i]&255; hex.append("0123456789ABCDEF".charAt(v>>>4)).append("0123456789ABCDEF".charAt(v&15)); }
            count+=n;
            parser.feed(data,n,payload->{
                String label=SppParser.describe(payload); frames.append(label).append('\n');
                if(payload.length==3&&(payload[0]&255)==0x91&&(payload[1]&255)==0x0f){
                    int cmd=payload[2]&255; long at=SystemClock.elapsedRealtime();
                    handler.post(()->{
                        if(probe!=this)return;
                        if(!visible||!armed){logAction("SPP ignorado: controles inactivos "+label);return;}
                        if(at-connectedAt<1200){logAction("SPP inicial ignorado "+label);return;}
                        if(cmd==lastCmd&&at-lastAt<750){logAction("SPP repetición rápida omitida "+label);return;}
                        lastCmd=cmd;lastAt=at;
                        if(cmd==0||cmd==2||cmd==3||cmd==8){player.command(cmd);logAction("SPP ejecutado: "+label);}
                        else logAction("SPP sin mapeo: "+label);
                    });
                }
            });
        }
        synchronized String traceReport() {
            return "Bytes capturados: "+count+" / 512\nHEX: "+(hex.length()==0?"(sin datos)":hex.toString())+"\nLecturas RFCOMM (no equivalen necesariamente a mensajes):\n"+reads.toString()+"\nTramas validadas:\n"+frames.toString();
        }
        BluetoothServerSocket server;
        BluetoothSocket peer;
        final Runnable deadline=()->finishProbe(this,"Tiempo de captura agotado (120 s).");
        Probe(BluetoothDevice d) { expected=d; }
        synchronized boolean setServer(BluetoothServerSocket s) throws java.io.IOException {
            if(stopped){s.close();return false;} server=s;return true;
        }
        synchronized boolean setPeer(BluetoothSocket s) throws java.io.IOException {
            if(stopped){s.close();return false;} peer=s;return true;
        }
        synchronized void stop() {
            stopped=true;
            if(server!=null) try{server.close();}catch(java.io.IOException ignored){}
            if(peer!=null) try{peer.close();}catch(java.io.IOException ignored){}
        }
        void update(String message) {
            handler.post(()->{if(probe==this) show("Prueba SPP entrante\n"+message+"\nConexión SP 800: "+(connected?"sí":"no observada")+"\n"+traceReport()+"\nNo enviamos datos.");});
        }
        void done(String message) { handler.post(()->finishProbe(this,message)); }
        @Override public void run() {
            try {
                BluetoothServerSocket s=adapter.listenUsingRfcommWithServiceRecord("ChepeBeat Car Lab",UUID.fromString("00001101-0000-1000-8000-00805f9b34fb"));
                if(!setServer(s))return;
                published=true;
                update("Escuchando. Pulsa el robot Android en la radio ahora, con el vehículo estacionado.");
                while(!stopped) {
                    BluetoothSocket incoming=s.accept();
                    if(!expected.equals(incoming.getRemoteDevice())) { incoming.close(); continue; }
                    if(!setPeer(incoming))return;
                    connectedAt=SystemClock.elapsedRealtime();
                    connected=true;
                    handler.post(()->{if(probe==this){arm.setEnabled(true);setArmed(player.hasSongs());}});
                    s.close();
                    update("SP 800 abrió una conexión. Escuchando sin responder.");
                    java.io.InputStream input=incoming.getInputStream();
                    byte[] buf=new byte[512];
                    while(!stopped && count<512) {
                        int n=input.read(buf,0,Math.min(buf.length,512-count));
                        if(n<0)break;
                        if(n==0)continue;
                        record(buf,n);
                        Arrays.fill(buf,(byte)0);
                        update("SP 800 conectado. Captura limitada en memoria; no se responde.");
                    }
                    done("Conexión finalizada o límite de recepción alcanzado.");
                    return;
                }
            } catch (java.io.IOException | RuntimeException e) {
                if(!stopped) done("Escucha finalizada: "+e.getClass().getSimpleName()+".");
            } finally { stop(); }
        }
    }
    @Override protected void onStart(){super.onStart();visible=true;if(player!=null)player.setVisible(true);}
    @Override protected void onStop() {
        visible=false; player.setVisible(false); player.pause(); if(speech!=null)speech.stop();
        if(probe!=null)finishProbe(probe,"Prueba detenida al salir de la aplicación.");
        super.onStop();
    }

    @Override protected void onDestroy() {
        if(probe!=null)finishProbe(probe,"Prueba cerrada.");
        pending=false; handler.removeCallbacks(timeout);
        if (registered) unregisterReceiver(receiver);
        if(player!=null)player.destroy(); if(speech!=null){speech.stop();speech.shutdown();speech=null;}
        super.onDestroy();
    }
}
