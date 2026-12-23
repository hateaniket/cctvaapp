const {randomBytes, timingSafeEqual, createHash}=require('node:crypto')
const digest=x=>createHash('sha256').update(String(x)).digest()
const same=(a,b)=>timingSafeEqual(digest(a),digest(b))
const id=()=>randomBytes(24).toString('hex')
async function redis(...commands){
  const r=await fetch(process.env.UPSTASH_REDIS_REST_URL+'/pipeline',{
    method:'POST',headers:{Authorization:'Bearer '+process.env.UPSTASH_REDIS_REST_TOKEN,'Content-Type':'application/json'},
    body:JSON.stringify(commands),signal:AbortSignal.timeout(8000)})
  if(!r.ok)throw Error()
  const rows=await r.json()
  return rows.map(row=>{if(row.error)throw Error();return row.result})
}
const put=(key,value,ttl)=>['SET',key,value,'EX',ttl]
const get=k=>['GET',k]
module.exports=async function gate(req,res){
  res.setHeader('Cache-Control','private, no-store')
  res.setHeader('X-Content-Type-Options','nosniff')
  const fail=n=>res.status(n).json({error:n})
  const {VIEW_PIN:pin,CAMERA_SECRET:key}=process.env
  if(!/^\d{8,16}$/.test(pin)||!key||!/^[\w-]{32,128}$/.test(key))return fail(503)
  if(req.method!=='POST'||!req.headers['content-type']?.startsWith('application/json'))return fail(405)
  if(req.headers.origin && req.headers.origin!=='https://'+req.headers.host)return fail(403)
  const b=req.body||{},now=Date.now()
  try{
    if(b.op==='sync'){
      if(!same(req.headers.authorization,'Bearer '+key))return fail(403)
      const {photo,answer,events,minutes,oldest,latest,line,dir,low,high,detecting,taken}=b
      if(!Array.isArray(events)||events.length>500||![30,45,60].includes(minutes))return fail(400)
      const state={events,minutes,oldest,latest,line,dir,low,high,detecting,updated:now}
      const ops=[get('watch'),['GETDEL','job'],put('state',JSON.stringify(state),minutes*60)]
      if(photo)ops.push(put('preview',JSON.stringify({photo,taken}),5))
      if(answer?.video&&/^[a-f0-9]{48}$/.test(answer.id))ops.push(put('video:'+answer.id,answer.video,45))
      const [watch,job]=await redis(...ops)
      return res.json({watch:!!watch,job:JSON.parse(job||'null')})
    }
    const sid=req.headers.cookie?.match(/(?:^|; )__Host-perch=([a-f0-9]{48})(?:;|$)/)?.[1]
    const session=s=>'session:'+digest(key+':'+pin+':'+s).toString('hex')
    if(b.op==='login'){
      const ip=req.headers['x-vercel-forwarded-for']||req.headers['x-real-ip']||req.socket.remoteAddress
      const bucket=Math.floor(now/600000)
      const [local,total]=await redis(['INCR','ip:'+ip+bucket],['INCR','all:'+bucket],['EXPIRE','ip:'+ip+bucket,610],['EXPIRE','all:'+bucket,610])
      if(local>6||total>60)return fail(429)
      if(typeof b.pin!=='string'||!same(b.pin,pin))return fail(401)
      const s=id()
      await redis(put(session(s),'1',3600))
      res.setHeader('Set-Cookie','__Host-perch='+s+'; Path=/; Max-Age=3600; HttpOnly; Secure; SameSite=Strict')
      return res.json({ok:true})
    }
    if(!sid||!(await redis(get(session(sid))))[0])return fail(401)
    if(b.op==='logout'){
      await redis(['DEL',session(sid)])
      res.setHeader('Set-Cookie','__Host-perch=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Strict')
      return res.json({ok:true})
    }
    if(b.op==='state'){
      const [raw,image]=await redis(get('state'),get('preview'),put('watch','1',15))
      const s=JSON.parse(raw||'{}')
      s.events=(s.events||[]).filter(t=>t>=now-s.minutes*60000)
      return res.json({...s,...JSON.parse(image||'{}'),online:now-s.updated<24000})
    }
    if(b.op==='request'){
      const state=JSON.parse((await redis(get('state')))[0]||'{}')
      if(!Number.isSafeInteger(b.time)||b.time<Math.max(state.oldest||0,now-(state.minutes||0)*60000)||b.time>state.latest||now-state.updated>24000)return fail(410)
      const job={time:b.time,id:id()}
      if(!(await redis([...put('job',JSON.stringify(job),20),'NX']))[0])return fail(409)
      return res.json(job)
    }
    if(b.op==='fetch'&&/^[a-f0-9]{48}$/.test(b.id)){
      const [video]=await redis(['GETDEL','video:'+b.id])
      return res.json({video})
    }
    return fail(400)
  }catch{return fail(503)}
}
