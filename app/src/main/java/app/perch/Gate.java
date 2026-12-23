package app.perch;
import android.content.*;
import android.graphics.*;
import android.media.*;
import android.os.*;
import android.util.Size;
import java.io.*;
import java.nio.*;
import java.util.*;
import org.tensorflow.lite.Interpreter;
import app.perch.core.Crossings;

final class Gate {
    interface Rotation {int getAsInt();}
    final SharedPreferences prefs;
    final Context context;
    final HandlerThread thread=new HandlerThread("gate");
    final Handler handler;
    final Crossings tracker;
    final List<Long> events=new ArrayList<>();
    volatile long last,watchUntil,photoTime;
    volatile byte[] photo;
    volatile boolean failed;
    private Interpreter model;
    private ByteBuffer pixels;
    Gate(Context context){
        this.context=context;
        prefs=context.getSharedPreferences("gate",0);
        tracker=new Crossings(prefs.getInt("direction",0),prefs.getInt("line",60),prefs.getInt("low",0),prefs.getInt("high",100));
        for(String s:prefs.getString("times","").split(","))if(!s.isEmpty())events.add(Long.parseLong(s));
        thread.start();handler=new Handler(thread.getLooper());
    }
    synchronized String times(long cutoff,int add,long now){
        int before=events.size();
        while(!events.isEmpty()&&events.get(0)<cutoff)events.remove(0);
        for(int i=0;i<add;i++)events.add(now+i);
        while(events.size()>500)events.remove(0);
        String str=android.text.TextUtils.join(",",events);
        if(add>0||events.size()!=before)prefs.edit().putString("times",str).apply();
        return "["+str+"]";
    }
    ImageReader reader(Size[] sizes,Rotation orientation,float ratio){
        Size best=null;
        double score=Double.MAX_VALUE;
        for(Size s:sizes){
            double v=Math.abs(s.getWidth()-640)+2000*Math.abs(s.getWidth()/(double)s.getHeight()-ratio);
            if(v<score){score=v;best=s;}
        }
        ImageReader r=ImageReader.newInstance(best.getWidth(),best.getHeight(),ImageFormat.YUV_420_888,3);
        r.setOnImageAvailableListener(src->{
            try(Image frame=src.acquireLatestImage()){
                long now=System.currentTimeMillis();
                if(frame==null||now-last<220)return;
                detect(frame,orientation.getAsInt(),now);
                last=now;failed=false;
            }catch(Exception|LinkageError e){failed=true;android.util.Log.e("Gate","Analysis failed",e);}
        },handler);
        return r;
    }
    void close(){handler.post(()->{if(model!=null)model.close();thread.quitSafely();});}
    static class Channel {
        final ByteBuffer bytes;
        final int row,pixel;
        Channel(Image.Plane plane){
            bytes=plane.getBuffer();row=plane.getRowStride();pixel=plane.getPixelStride();
        }
    }
    static int sample(Channel plane,int x,int y){
        return plane.bytes.get(y*plane.row+x*plane.pixel)&255;
    }
    static int clamp(int n){return Math.max(0,Math.min(255,n));}
    void detect(Image frame,int rotation,long now)throws Exception{
        if(model==null){
            try(InputStream in=context.getAssets().open("ml/detect.tflite")){
                byte[] all=new byte[in.available()];new DataInputStream(in).readFully(all);
                ByteBuffer buf=ByteBuffer.allocateDirect(all.length).order(ByteOrder.nativeOrder());
                buf.put(all);buf.rewind();
                model=new Interpreter(buf,new Interpreter.Options().setNumThreads(2));
                pixels=ByteBuffer.allocateDirect(300*300*3).order(ByteOrder.nativeOrder());
            }
        }
        Image.Plane[] rawPlanes=frame.getPlanes();
        Channel[] planes={new Channel(rawPlanes[0]),new Channel(rawPlanes[1]),new Channel(rawPlanes[2])};
        pixels.rewind();
        int w=frame.getWidth(),h=frame.getHeight();
        for(int j=0;j<300;j++)for(int i=0;i<300;i++){
            int x=(rotation==90?j:rotation==180?299-i:rotation==270?299-j:i)*w/300;
            int y=(rotation==90?299-i:rotation==180?299-j:rotation==270?i:j)*h/300;
            int l=298*(sample(planes[0],x,y)-16),u=sample(planes[1],x/2,y/2)-128,v=sample(planes[2],x/2,y/2)-128;
            pixels.put((byte)clamp((l+409*v)>>8)).put((byte)clamp((l-100*u-208*v)>>8)).put((byte)clamp((l+516*u)>>8));
        }
        pixels.rewind();
        float[][][] boxes=new float[1][10][4];
        float[][] labels=new float[1][10],scores=new float[1][10];
        Map<Integer,Object> outputs=new HashMap<>();
        outputs.put(0,boxes);outputs.put(1,labels);outputs.put(2,scores);outputs.put(3,new float[1]);
        model.runForMultipleInputsOutputs(new Object[]{pixels},outputs);
        List<float[]> people=new ArrayList<>();
        for(int i=0;i<10;i++)if(labels[0][i]==0&&scores[0][i]>=.53f){
            float[] b=boxes[0][i];people.add(new float[]{(b[1]+b[3])/2,b[2]});
        }
        int count=tracker.update(now,people);
        if(count>0)times(now-3600000,count,now);
        if(watchUntil>now && now-photoTime>=550){
            int[] rgb=new int[w*h];
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int l=298*(sample(planes[0],x,y)-16),u=sample(planes[1],x/2,y/2)-128,v=sample(planes[2],x/2,y/2)-128;
                rgb[y*w+x]=Color.rgb(clamp((l+409*v)>>8),clamp((l-100*u-208*v)>>8),clamp((l+516*u)>>8));
            }
            Bitmap raw=Bitmap.createBitmap(rgb,w,h,Bitmap.Config.ARGB_8888);
            Matrix m=new Matrix();m.postRotate(rotation);
            Bitmap upright=Bitmap.createBitmap(raw,0,0,w,h,m,false);
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            upright.compress(Bitmap.CompressFormat.JPEG,70,out);
            photo=out.toByteArray();photoTime=now;upright.recycle();if(raw!=upright)raw.recycle();
        }
    }
}
