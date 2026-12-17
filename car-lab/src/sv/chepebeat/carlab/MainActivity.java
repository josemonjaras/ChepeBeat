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
    private Button scan, copy;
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
        intro.setText("Diagnóstico SP 800 · v0.1\nCon el vehículo estacionado, conecta Bluetooth normalmente. Solo consultamos servicios; no abrimos un canal de control ni modificamos la radio.");
        intro.setTextColor(FG); intro.setTextSize(16); intro.setPadding(0,padding/2,0,padding);
        layout.addView(intro);
        Button refresh=button(layout,"Detectar SP 800");
        scan=button(layout,"Consultar servicios (SDP)");
        copy=button(layout,"Copiar diagnóstico");
        output=new TextView(this); output.setTextColor(FG); output.setTextSize(15);
        output.setTextIsSelectable(true); output.setPadding(0,padding,0,padding);
        layout.addView(output); scan.setEnabled(false);
        refresh.setOnClickListener(v->detect());
        scan.setOnClickListener(v->query());
        copy.setOnClickListener(v->{
            android.content.ClipboardManager clipboard=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            if (clipboard!=null) clipboard.setPrimaryClip(ClipData.newPlainText("ChepeBeat Car Lab",result));
            Toast.makeText(this,"Diagnóstico copiado",Toast.LENGTH_SHORT).show();
        });
        BluetoothManager manager=(BluetoothManager)getSystemService(BLUETOOTH_SERVICE);
        adapter=manager==null?null:manager.getAdapter();
        show("Pulsa Detectar SP 800 para comenzar.");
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
        result="ChepeBeat Car Lab v0.1\nAndroid API "+Build.VERSION.SDK_INT+"\n"+s;
        output.setText(result);
    }
    private void detect() {
        pending=false; handler.removeCallbacks(timeout); radio=null; scan.setEnabled(false);
        if (!allowed()) { requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},100); return; }
        try {
            if (adapter==null || !adapter.isEnabled()) { show("Bluetooth no disponible o apagado."); return; }
            for (BluetoothDevice d:adapter.getBondedDevices()) {
                String name=d.getName();
                if (name!=null && name.replaceAll("[^A-Za-z0-9]","").equalsIgnoreCase("SP800")) { radio=d; break; }
            }
            if (radio==null) { show("SP 800 no aparece entre los dispositivos emparejados. Empareja la radio en los ajustes normales del móvil."); return; }
            scan.setEnabled(true);
            render("Dispositivo emparejado detectado. Servicios en caché; pulsa Consultar para solicitar SDP.",radio.getUuids());
        } catch (SecurityException e) { show("Android no permite acceder al Bluetooth. Revisa el permiso Dispositivos cercanos."); }
    }
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grants) {
        super.onRequestPermissionsResult(code,p,grants);
        if (code==100 && allowed()) detect();
        else if (code==100) show("Permiso Dispositivos cercanos denegado.");
    }
    private void query() {
        if (!allowed() || radio==null || pending) return;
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
            case "0000112f": return "Phonebook Access Server (solo identificación)";
            default: return "Servicio Bluetooth estándar / otro";
        }
    }
    @Override protected void onDestroy() {
        pending=false; handler.removeCallbacks(timeout);
        if (registered) unregisterReceiver(receiver);
        super.onDestroy();
    }
}
