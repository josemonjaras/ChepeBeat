package sv.chepebeat.carlab;
import java.util.Arrays;

/** Validates observed FF55 length and additive checksum; does not produce responses. */
final class SppParser {
    interface FrameConsumer { void accept(byte[] frame); }
    private final byte[] buffer=new byte[261]; private int used=0;
    void feed(byte[] bytes,int n,FrameConsumer callback) {
        for(int i=0;i<n;i++){
            if(used==buffer.length)discard(1);
            buffer[used++]=bytes[i];
            while(used>=2){
                if((buffer[0]&255)!=255||(buffer[1]&255)!=85){discard(1);continue;}
                if(used<4)break;
                int len=((buffer[2]&255)<<8)|(buffer[3]&255);
                if(len<1||len>256){discard(1);continue;}
                if(used<len+5)break;
                int sum=0;for(int k=2;k<4+len;k++)sum+=buffer[k]&255;
                if((sum&255)!=(buffer[4+len]&255)){discard(1);continue;}
                byte[] p=Arrays.copyOfRange(buffer,4,4+len); discard(len+5);callback.accept(p);
            }
        }
    }
    private void discard(int n){System.arraycopy(buffer,n,buffer,0,used-n);used-=n;}
    static String describe(byte[] p){
        StringBuilder h=new StringBuilder();for(byte b:p)h.append(String.format(java.util.Locale.ROOT,"%02X ",b&255));
        String name="Solicitud no interpretada";
        if(p.length==3&&(p[0]&255)==0x91&&(p[1]&255)==0x0f){
            switch(p[2]&255){case 0:name="Reproducir";break;case 2:name="Siguiente";break;case 3:name="Anterior";break;case 8:name="Repetir (modo experimental)";break;}
        }else if(p.length==2&&(p[0]&255)==0x91&&(p[1]&255)==2)name="Solicitud asociada a biblioteca";
        return h.toString().trim()+" | "+name;
    }
}
