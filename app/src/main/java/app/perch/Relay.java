package app.perch;
import app.perch.core.*;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.net.*;
import javax.net.ssl.HttpsURLConnection;

final class Relay extends Thread {
    private final ClipStore store;
    private final Gate gate;
    Relay(ClipStore store,Gate gate){this.store=store;this.gate=gate;}
    private String video(long t)throws IOException{
        if(t<store.oldest()||t>store.newest())return "missing";
        Mp4.Export x=store.export(t-3000,t+3000);
        try{
            if(x.isEmpty())return "missing";
            if(x.prepare()>3000000)return "large";
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            x.write(data);
            return Base64.encodeToString(data.toByteArray(),Base64.NO_WRAP);
        }finally{x.close();}
    }
    private JSONObject send(JSONObject payload)throws Exception{
        URL url=new URL(gate.prefs.getString("url","")+"/api/gate");
        HttpsURLConnection c=(HttpsURLConnection)url.openConnection();
        try{
            c.setConnectTimeout(8000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Authorization","Bearer "+gate.prefs.getString("token",""));
            c.setRequestProperty("Content-Type","application/json");
            c.setDoOutput(true);
            byte[] bytes=payload.toString().getBytes("UTF-8");c.setFixedLengthStreamingMode(bytes.length);
            try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            try(BufferedReader in=new BufferedReader(new InputStreamReader(c.getInputStream()))){
                return new JSONObject(in.readLine());
            }
        }finally{c.disconnect();}
    }
    public void run(){
        JSONObject answer=new JSONObject();
        while(!isInterrupted()){
            long delay=10000;
            try{
                long now=System.currentTimeMillis();
                JSONObject data=new JSONObject().put("op","sync").put("answer",answer)
                    .put("events",new JSONArray(gate.times(now-store.retentionMs,0,now)))
                    .put("minutes",store.retentionMs/60000).put("oldest",store.oldest()).put("latest",store.newest())
                    .put("line",gate.prefs.getInt("line",60)).put("dir",gate.prefs.getInt("direction",0))
                    .put("low",gate.prefs.getInt("low",0)).put("high",gate.prefs.getInt("high",100))
                    .put("detecting",!gate.failed&&Math.abs(now-gate.last)<4000);
                if(gate.watchUntil>now&&gate.photo!=null&&Math.abs(now-gate.photoTime)<3000&&data.getBoolean("detecting"))
                    data.put("photo",Base64.encodeToString(gate.photo,Base64.NO_WRAP)).put("taken",gate.photoTime);
                JSONObject result=send(data);
                answer=new JSONObject();
                if(result.optBoolean("watch")){
                    gate.watchUntil=System.currentTimeMillis()+5000;
                    delay=650;
                }
                JSONObject job=result.optJSONObject("job");
                if(job!=null){
                    long time=job.getLong("time");
                    if(time>=now-store.retentionMs&&time<=now+1000){
                        answer.put("id",job.getString("id")).put("video",video(time));
                        delay=10;
                    }
                }
            }catch(Exception e){android.util.Log.w("Perch","Relay unavailable, retrying");}
            try{sleep(delay);}catch(InterruptedException done){return;}
        }
    }
}
