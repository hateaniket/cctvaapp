package app.perch.core;
import java.util.*;

public final class Crossings {
    static class Track {
        float x,y;
        long seen;
        boolean outside,counted;
    }
    private final List<Track> tracks=new ArrayList<>();
    private final int direction;
    private final float line,low,high;
    public Crossings(int direction,int line,int low,int high){
        this.direction=direction;this.line=line/100f;this.low=low/100f;this.high=high/100f;
    }
    // Match bottom centres once per frame. Require observations beyond both sides of a dead band.
    public int update(long now,List<float[]> feet){
        for(Iterator<Track> i=tracks.iterator();i.hasNext();)if(now-i.next().seen>1500)i.remove();
        int count=0;
        for(float[] p:feet){
            Track best=null;
            double distance=.21;
            for(Track t:tracks){
                double d=Math.hypot(p[0]-t.x,p[1]-t.y);
                if(t.seen!=now && d<distance){distance=d;best=t;}
            }
            if(best==null){best=new Track();tracks.add(best);}
            best.x=p[0];best.y=p[1];best.seen=now;
            float along=direction<2?p[0]:p[1];
            float side=((direction<2?p[1]:p[0])-line)*(direction%2==0?1:-1);
            if(along<low||along>high){best.outside=false;continue;}
            if(side<-.035f)best.outside=true;
            if(side>.035f && best.outside && !best.counted){best.counted=true;count++;}
        }
        return count;
    }
}
