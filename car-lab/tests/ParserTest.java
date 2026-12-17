package sv.chepebeat.carlab;
import java.util.*;
public class ParserTest {
    static byte[] hex(String s){String[] p=s.split(" ");byte[] b=new byte[p.length];for(int i=0;i<p.length;i++)b[i]=(byte)Integer.parseInt(p[i],16);return b;}
    public static void main(String[] args){
        byte[] sample=hex("FF 55 00 03 91 0F 00 A3 FF 55 00 02 91 07 9A FF 55 00 02 91 07 9A FF 55 00 03 91 0F 02 A5 FF 55 00 03 91 0F 03 A6 FF 55 00 03 91 0F 08 AB FF 55 00 03 91 0F 00 A3 FF 55 00 02 91 02 95");
        for(int size=1;size<=sample.length;size++){SppParser parser=new SppParser();List<String> got=new ArrayList<>();for(int i=0;i<sample.length;i+=size){byte[] p=Arrays.copyOfRange(sample,i,Math.min(i+size,sample.length));parser.feed(p,p.length,v->got.add(SppParser.describe(v)));}if(got.size()!=8||!got.get(3).endsWith("Siguiente")||!got.get(4).endsWith("Anterior")||!got.get(5).contains("Repetir")||!got.get(7).contains("biblioteca"))throw new AssertionError(got.toString());}
        byte[] bad=hex("FF 55 00 03 91 0F 02 00 FF 55 00 03 91 0F 03 A6");List<String> got=new ArrayList<>();new SppParser().feed(bad,bad.length,v->got.add(SppParser.describe(v)));if(got.size()!=1||!got.get(0).endsWith("Anterior"))throw new AssertionError("checksum "+got);
        System.out.println("Parser tests OK: fragmented/coalesced frames, checksum rejection, command mapping");
    }
}
