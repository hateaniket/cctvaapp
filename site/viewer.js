const $=q=>document.querySelector(q), preview=$('#preview'), player=$('video'), seek=$('#seek')
let state={},target=0,blob,revision=0,logged=false,previous=''
const clock=t=>new Date(+t).toLocaleTimeString()
const pause=t=>new Promise(resolve=>setTimeout(resolve,t))
async function api(op,body={}){
  const r=await fetch('/api/gate',{method:'POST',headers:{'Content-Type':'application/json'},
    body:JSON.stringify({op,...body}),signal:AbortSignal.timeout(15000)})
  if(r.status===401&&logged)location.reload()
  if(!r.ok)throw r.status
  return r.json()
}
$('form').onsubmit=async e=>{
  e.preventDefault()
  try{
    await api('login',{pin:$('form input').value})
    logged=true;$('form').reset();$('form').hidden=true
    $('main').hidden=$('#lock').hidden=false
    poll()
  }catch(err){$('#error').textContent=err===429?'Too many attempts. Try in 10 minutes.':err===401?'Incorrect PIN.':'Unable to connect to Perch.'}
}
$('#lock').onclick=async()=>{try{await api('logout')}finally{location.reload()}}
function line(){
  const g=$('#gate'),s=state
  g.hidden=!!target||!s.photo||!preview.naturalWidth
  if(g.hidden)return
  const scale=Math.min(preview.width/preview.naturalWidth,preview.height/preview.naturalHeight)
  const w=preview.naturalWidth*scale,h=preview.naturalHeight*scale,flat=s.dir<2
  Object.assign(g.style,{
    left:((preview.width-w)/2+w*(flat?s.low:s.line)/100)+'px',
    top:((preview.height-h)/2+h*(flat?s.line:s.low)/100)+'px',
    width:(flat?w*(s.high-s.low)/100:2)+'px',height:(flat?2:h*(s.high-s.low)/100)+'px'})
}
preview.onload=line;window.onresize=line
function render(){
  const s=state
  $('#health').textContent=!s.online?'Camera offline':!s.detecting?'Detection unavailable':Date.now()-s.latest>8000?'Recording delayed':'● Camera online'
  if(!target){
    preview.hidden=!s.photo;$('#wait').hidden=!!s.photo
    if(s.photo)preview.src='data:image/jpeg;base64,'+s.photo
    else $('#gate').hidden=true
    $('#badge').textContent=s.photo?'Live preview':s.online?'Connecting':'Offline'
    if(document.activeElement!==seek){$('#clock').textContent=s.photo?clock(s.taken):'';seek.value=s.latest||0}
  }
  seek.disabled=!s.online||!s.latest
  if(s.latest){
    seek.min=Math.max(s.oldest,s.latest-s.minutes*60000);seek.max=s.latest
    $('#start').textContent=clock(seek.min);$('#end').textContent=clock(seek.max)
  }
  $('#desc').textContent=s.minutes?'Last '+s.minutes+' min · Entering '+['↓','↑','→','←'][s.dir]+' · Local time':'Waiting for log'
  const events=s.events||[]
  const signature=JSON.stringify([events,s.online,events.filter(t=>t>=s.oldest&&t<=s.latest).length])
  if(signature===previous)return
  previous=signature
  $('#count').textContent=events.length
  const list=$('#entries');list.textContent=events.length?'':'No entries logged.'
  for(const time of events.slice().reverse()){
    const b=document.createElement('button')
    b.disabled=!s.online||time<s.oldest||time>s.latest
    b.innerHTML='<span>'+clock(time)+'<small>Person entered</small></span><b>'+(b.disabled?'Unavailable':'▶ Replay')+'</b>'
    b.onclick=()=>play(time);list.append(b)
  }
}
async function poll(){
  while(logged){
    try{state=await api('state')}catch{state={...state,online:false,photo:null}}
    render();await pause(document.hidden?10000:1000)
  }
}
function reset(){
  revision++;player.pause();player.hidden=true;player.removeAttribute('src');player.load()
  if(blob)URL.revokeObjectURL(blob)
  $('#notice').textContent=''
}
async function play(time){
  reset();target=time
  const current=revision
  preview.hidden=$('#gate').hidden=true
  $('#wait').hidden=false;$('#wait').textContent='Fetching recording…'
  $('#badge').textContent='Playback';$('#clock').textContent=clock(time);seek.value=time
  try{
    const {id}=await api('request',{time})
    for(let i=0;i<26&&revision===current;i++){
      await pause(1000)
      const {video}=await api('fetch',{id})
      if(current!==revision)return
      if(!video)continue
      if(video==='large'||video==='missing')throw video
      blob=URL.createObjectURL(new Blob([Uint8Array.from(atob(video),c=>c.charCodeAt(0))],{type:'video/mp4'}))
      player.src=blob;player.hidden=false;$('#wait').hidden=true
      player.play().catch(()=>{});return
    }
    throw 408
  }catch(e){
    if(current!==revision)return
    $('#wait').textContent='Playback unavailable'
    $('#notice').textContent=e===409?'Camera busy. Try again shortly.':e==='large'?'Clip exceeds the upload limit. Lower recording quality.':e===410||e==='missing'?'Footage unavailable or expired.':'Connection interrupted. Try again.'
  }
}
seek.oninput=()=>$('#clock').textContent=clock(seek.value)
seek.onchange=()=>play(+seek.value)
$('#live').onclick=()=>{reset();target=0;$('#wait').textContent='Waiting for the camera…';render()}
