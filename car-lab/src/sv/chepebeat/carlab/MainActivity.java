package sv.chepebeat.carlab;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private CarService service;private boolean bound=false,helloPending=true,video=false;
    private TextView state,connection,greeting,diagnostic;private Presentation externalVideo;private Button videoButton,connectButton,disconnectButton;
    private final CarService.Listener listener=()->refresh();
    private final ServiceConnection binding=new ServiceConnection(){
        @Override public void onServiceConnected(ComponentName n,IBinder b){service=((CarService.LocalBinder)b).service();service.attach(listener);refresh();if(helloPending){helloPending=false;if(allowed())service.hello();else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},100);}}
        @Override public void onServiceDisconnected(ComponentName n){service=null;refresh();}
    };
    private boolean allowed(){return Build.VERSION.SDK_INT<31||checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)==PackageManager.PERMISSION_GRANTED;}
    private boolean ready(){if(service!=null)return true;Toast.makeText(this,"Servicio iniciándose",Toast.LENGTH_SHORT).show();return false;}
    private void startOwned(){startService(new Intent(this,CarService.class));}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);if(saved!=null)helloPending=false;
        getWindow().setStatusBarColor(0xff101115);getWindow().setNavigationBarColor(0xff101115);
        ScrollView scroll=new ScrollView(this);LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setBackgroundColor(0xff101115);int pad=(int)(18*getResources().getDisplayMetrics().density);layout.setPadding(pad,pad,pad,pad);scroll.addView(layout);setContentView(scroll);
        TextView title=text(layout,"ChepeBeat Car Lab · v0.8",27,0xffff8424);title.setTypeface(null,android.graphics.Typeface.BOLD);
        greeting=text(layout,"Hola Chepe",17,0xffff8424);
        state=text(layout,"Sin archivos",18,0xffeeeeee);
        connection=text(layout,"Conectando servicio",15,0xffeeeeee);
        text(layout,"Audio MP3/MP4. Controles independientes. Selecciona archivos, detecta SP 800, activa SPP y pulsa el robot Android de la radio. Video externo: requiere una pantalla de presentación compatible; SPP solo transmite controles.",14,0xffcccccc);
        button(layout,"Elegir música y videos").setOnClickListener(v->choose());
        LinearLayout controls=new LinearLayout(this);controls.setOrientation(LinearLayout.HORIZONTAL);layout.addView(controls);
        mediaButton(controls,"⏮ Anterior",()->{if(ready()&&service.hasSongs()){startOwned();service.skip(-1);}});
        mediaButton(controls,"▶ / Ⅱ",()->{if(ready()&&service.hasSongs()){startOwned();service.toggle();}});
        mediaButton(controls,"Siguiente ⏭",()->{if(ready()&&service.hasSongs()){startOwned();service.skip(1);}});
        button(layout,"Detectar SP 800").setOnClickListener(v->{if(!ready())return;if(!allowed())requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},102);else service.detect();});
        connectButton=button(layout,"Activar SPP");connectButton.setOnClickListener(v->{if(!ready())return;if(!allowed()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},101);return;}if(service.hasSongs()){startOwned();service.connect();}else Toast.makeText(this,"Selecciona archivos primero",Toast.LENGTH_SHORT).show();});
        disconnectButton=button(layout,"Desconectar SPP");disconnectButton.setOnClickListener(v->{if(ready())service.closeLink("SPP cerrado manualmente");});
        button(layout,"Saludar por el carro").setOnClickListener(v->{if(ready()){if(allowed())service.hello();else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},100);}});
        videoButton=button(layout,"Video en pantalla externa");
        videoButton.setOnClickListener(v->{if(externalVideo!=null){hideVideo();return;}chooseExternal();});
        button(layout,"Buscar conexión de pantalla").setOnClickListener(v->{try{startActivity(new Intent(android.provider.Settings.ACTION_CAST_SETTINGS));}catch(ActivityNotFoundException e){Toast.makeText(this,"El teléfono no ofrece ajustes de transmisión de pantalla",Toast.LENGTH_LONG).show();}});
        
        button(layout,"Detener reproducción y conexión").setOnClickListener(v->{hideVideo();if(ready())service.stopAll();});
        button(layout,"Copiar diagnóstico").setOnClickListener(v->{if(ready()){android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(c!=null)c.setPrimaryClip(ClipData.newPlainText("ChepeBeat Car Lab",service.report()));Toast.makeText(this,"Diagnóstico copiado",Toast.LENGTH_SHORT).show();}});
        diagnostic=text(layout,"",13,0xffcccccc);diagnostic.setTextIsSelectable(true);
        bound=bindService(new Intent(this,CarService.class),binding,BIND_AUTO_CREATE);
    }
    private TextView text(LinearLayout parent,String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,6,0,6);parent.addView(t);return t;}
    private Button button(LinearLayout parent,String label){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(0xffeeeeee);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff393333));parent.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
    private void mediaButton(LinearLayout parent,String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(0xffeeeeee);b.setTextSize(13);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff393333));parent.addView(b,new LinearLayout.LayoutParams(0,-2,1));b.setOnClickListener(v->action.run());}
    private void refresh(){if(service==null){connection.setText("Servicio no conectado");return;}connectButton.setEnabled(!service.sppRequested());disconnectButton.setEnabled(service.sppRequested());state.setText(service.state());connection.setText(service.connection()+(service.active()?" · Segundo plano activo":""));greeting.setText(service.greeting());diagnostic.setText(service.report());}
    private void choose(){if(!ready())return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"});i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,201);}
    @Override protected void onActivityResult(int req,int code,Intent data){super.onActivityResult(req,code,data);if(req!=201||code!=RESULT_OK||data==null||service==null)return;ArrayList<Uri> files=new ArrayList<>();ClipData clip=data.getClipData();if(clip!=null){for(int n=0;n<clip.getItemCount()&&n<100;n++)files.add(clip.getItemAt(n).getUri());}else if(data.getData()!=null)files.add(data.getData());for(Uri u:files)try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}service.load(files);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(allowed()&&service!=null){if(code==100)service.hello();else if(code==102)service.detect();else if(code==101&&service.hasSongs()){startOwned();service.connect();}}}
    private void chooseExternal(){
        if(!ready())return;
        android.hardware.display.DisplayManager dm=(android.hardware.display.DisplayManager)getSystemService(DISPLAY_SERVICE);
        Display[] all=dm.getDisplays(android.hardware.display.DisplayManager.DISPLAY_CATEGORY_PRESENTATION);
        ArrayList<Display> displays=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
        int localId=getWindowManager().getDefaultDisplay().getDisplayId();
        for(Display d:all)if(d.isValid()&&d.getDisplayId()!=localId&&d.getDisplayId()!=Display.DEFAULT_DISPLAY){displays.add(d);names.add(d.getName()+" · "+d.getDisplayId());}
        service.videoEvent("Pantallas secundarias de presentación detectadas: "+displays.size());
        if(displays.isEmpty()){new AlertDialog.Builder(this).setTitle("Sin pantalla externa compatible").setMessage("SP 800 por Bluetooth no ofrece una salida de imagen conocida. Se requiere una conexión de pantalla compatible o Mirror USB. No se cambia el firmware ni el freno de mano.").setPositiveButton("Entendido",null).show();return;}
        new AlertDialog.Builder(this).setTitle("Seleccionar pantalla externa").setItems(names.toArray(new String[0]),(dialog,which)->{
            Display chosen=displays.get(which);
            new AlertDialog.Builder(this).setTitle("Reproducir video externo").setMessage("Usa video visible desde el conductor únicamente con el vehículo estacionado. No se anulan las restricciones de la radio.").setNegativeButton("Cancelar",null).setPositiveButton("Vehículo estacionado",(d,w)->showExternal(chosen)).show();
        }).show();
    }
    private void showExternal(Display target){
        if(!ready()||!target.isValid())return;
        hideVideo();
        final Presentation window=new Presentation(this,target);
        SurfaceView view=new SurfaceView(window.getContext());
        window.setContentView(view);
        view.getHolder().addCallback(new SurfaceHolder.Callback(){
            @Override public void surfaceCreated(SurfaceHolder h){if(externalVideo==window&&service!=null)service.setSurface(h.getSurface());}
            @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int z){if(externalVideo==window&&service!=null)service.setSurface(h.getSurface());}
            @Override public void surfaceDestroyed(SurfaceHolder h){if(externalVideo==window&&service!=null)service.setSurface(null);}
        });
        window.setOnDismissListener(d->{if(externalVideo==window){externalVideo=null;if(service!=null){service.setSurface(null);service.videoEvent("Pantalla externa cerrada");}videoButton.setText("Video en pantalla externa");}});
        externalVideo=window;
        try{window.show();if(window.getWindow()!=null){window.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);window.getWindow().setLayout(-1,-1);}videoButton.setText("Cerrar video externo");service.videoEvent("Presentación abierta: "+target.getName());}
        catch(RuntimeException e){hideVideo();service.videoEvent("Error de pantalla externa: "+e.getClass().getSimpleName());}
    }
    private void hideVideo(){Presentation old=externalVideo;externalVideo=null;if(service!=null)service.setSurface(null);if(old!=null)old.dismiss();if(videoButton!=null)videoButton.setText("Video en pantalla externa");}
    @Override protected void onStart(){super.onStart();if(service!=null)service.attach(listener);}
    @Override protected void onPause(){hideVideo();super.onPause();}
    @Override protected void onStop(){if(service!=null)service.detach(listener);super.onStop();}
    @Override protected void onDestroy(){if(service!=null)service.detach(listener);if(bound){unbindService(binding);bound=false;}service=null;super.onDestroy();}
}
