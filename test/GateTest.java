package app.perch.core;
import java.util.*;
public class GateTest {
    static int walk(int dir,float... ys){
        Crossings c=new Crossings(dir,50,10,90);
        int n=0;long t=10000;
        for(float y:ys)n+=c.update(t+=300,Arrays.asList(new float[]{.3f,y},new float[]{.7f,y},new float[]{.02f,y}));
        return n;
    }
    public static void main(String[] args)throws Exception{
        for(int minutes:new int[]{30,45,60}){
            java.io.File dir=java.nio.file.Files.createTempDirectory("gateHistory").toFile();
            ClipStore store=new ClipStore(dir);
            store.retentionMs=minutes*60000L;
            for(int i=1;i<=70;i++){
                ClipStore.Clip clip=store.begin(i*60000L,true,0,new byte[]{1});
                Mp4.Frag frag=new Mp4.Frag();frag.dur=60*Mp4.TIMESCALE;
                store.append(clip,new byte[]{1},frag);
                store.finish(clip);
                store.trim(1000000,(i+1)*60000L+1);
            }
            assert store.oldest()==(71-minutes)*60000L;
            store.trim(0,7200000);
            assert dir.delete();
        }
        assert walk(0,.4f,.5f,.6f,.48f,.6f)==2;
        assert walk(0,.6f,.5f,.4f)==0;
        assert walk(1,.6f,.5f,.4f)==2;
        assert walk(0,.48f,.52f,.49f)==0;
        assert walk(0,.3f,.7f)==0;
        System.out.println("Crossing tests passed");
    }
}
