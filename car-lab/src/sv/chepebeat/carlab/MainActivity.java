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
    private TextView state,connection,greeting,diagnostic;private SurfaceView screen;private Button videoButton;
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
        TextView title=text(layout,"ChepeBeat Car Lab · v0.6",27,0xffff8424);title.setTypeface(null,android.graphics.Typeface.BOLD);
        greeting=text(layout,"Hola Chepe",17,0xffff8424);
        state=text(layout,"Sin archivos",18,0xffeeeeee);
        connection=text(layout,"Conectando servicio",15,0xffeeeeee);
        text(layout,"Audio y controles en segundo plano. Video únicamente en el móvil con el carro estacionado. Sin respuestas SPP experimentales.",14,0xffcccccc);
        button(layout,"Elegir música y videos").setOnClickListener(v->choose());
        button(layout,"Reproducir / pausar").setOnClickListener(v->{if(ready()&&service.hasSongs()){startOwned();service.toggle();}else Toast.makeText(this,"Selecciona archivos primero",Toast.LENGTH_SHORT).show();});
        button(layout,"Conectar / desconectar SP 800 (SPP)").setOnClickListener(v->{if(!ready())return;if(!allowed()){requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},101);return;}if(service.hasSongs()){startOwned();service.connect();}else Toast.makeText(this,"Selecciona archivos primero",Toast.LENGTH_SHORT).show();});
        button(layout,"Saludar por el carro").setOnClickListener(v->{if(ready()){if(allowed())service.hello();else requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},100);}});
        videoButton=button(layout,"Ver video (estacionado)");
        screen=new SurfaceView(this);screen.setVisibility(View.GONE);layout.addView(screen,new LinearLayout.LayoutParams(-1,(int)(220*getResources().getDisplayMetrics().density)));
        screen.getHolder().addCallback(new SurfaceHolder.Callback(){
            @Override public void surfaceCreated(SurfaceHolder h){if(video&&service!=null)service.setSurface(h.getSurface());}
            @Override public void surfaceChanged(SurfaceHolder h,int f,int w,int z){if(video&&service!=null)service.setSurface(h.getSurface());}
            @Override public void surfaceDestroyed(SurfaceHolder h){if(service!=null)service.setSurface(null);}
        });
        videoButton.setOnClickListener(v->{if(video){hideVideo();return;}new AlertDialog.Builder(this).setTitle("Video en el móvil").setMessage("Únicamente con el vehículo estacionado. No se transmite imagen al SP 800.").setNegativeButton("Cancelar",null).setPositiveButton("Estoy estacionado",(d,w)->{video=true;screen.setVisibility(View.VISIBLE);videoButton.setText("Ocultar video");}).show();});
        button(layout,"Detener reproducción y conexión").setOnClickListener(v->{hideVideo();if(ready())service.stopAll();});
        button(layout,"Copiar diagnóstico").setOnClickListener(v->{if(ready()){android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);if(c!=null)c.setPrimaryClip(ClipData.newPlainText("ChepeBeat Car Lab",service.report()));Toast.makeText(this,"Diagnóstico copiado",Toast.LENGTH_SHORT).show();}});
        diagnostic=text(layout,"",13,0xffcccccc);diagnostic.setTextIsSelectable(true);
        bound=bindService(new Intent(this,CarService.class),binding,BIND_AUTO_CREATE);
    }
    private TextView text(LinearLayout parent,String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setPadding(0,6,0,6);parent.addView(t);return t;}
    private Button button(LinearLayout parent,String label){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(0xffeeeeee);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xff393333));parent.addView(b,new LinearLayout.LayoutParams(-1,-2));return b;}
    private void refresh(){if(service==null){connection.setText("Servicio no conectado");return;}state.setText(service.state());connection.setText(service.connection()+(service.active()?" · Segundo plano activo":""));greeting.setText(service.greeting());diagnostic.setText(service.report());}
    private void choose(){if(!ready())return;Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"audio/*","video/*"});i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_ALLOW_MULTIPLE,true);i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);startActivityForResult(i,201);}
    @Override protected void onActivityResult(int req,int code,Intent data){super.onActivityResult(req,code,data);if(req!=201||code!=RESULT_OK||data==null||service==null)return;ArrayList<Uri> files=new ArrayList<>();ClipData clip=data.getClipData();if(clip!=null){for(int n=0;n<clip.getItemCount()&&n<100;n++)files.add(clip.getItemAt(n).getUri());}else if(data.getData()!=null)files.add(data.getData());for(Uri u:files)try{getContentResolver().takePersistableUriPermission(u,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(SecurityException ignored){}service.load(files);}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] g){super.onRequestPermissionsResult(code,p,g);if(allowed()&&service!=null){if(code==100)service.hello();else if(code==101&&service.hasSongs()){startOwned();service.connect();}}}
    private void hideVideo(){video=false;if(service!=null)service.setSurface(null);if(screen!=null)screen.setVisibility(View.GONE);if(videoButton!=null)videoButton.setText("Ver video (estacionado)");}
    @Override protected void onStart(){super.onStart();if(service!=null)service.attach(listener);}
    @Override protected void onPause(){hideVideo();super.onPause();}
    @Override protected void onStop(){if(service!=null)service.detach(listener);super.onStop();}
    @Override protected void onDestroy(){if(service!=null)service.detach(listener);if(bound){unbindService(binding);bound=false;}service=null;super.onDestroy();}
}
