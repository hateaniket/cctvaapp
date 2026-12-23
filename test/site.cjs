const http=require('node:http'),fs=require('node:fs'),assert=require('node:assert')
const gate=require('../site/api/gate')
process.env.VIEW_PIN='12345678'
process.env.CAMERA_SECRET='x'.repeat(40)
const db=new Map()
global.fetch=async(url,{body})=>({ok:true,json:async()=>JSON.parse(body).map(([op,k,v,...flags])=>{
  let result=db.get(k)??null
  if(op==='INCR')db.set(k,result=Number(result)+1)
  if(op==='SET'){
    if(flags.includes('NX')&&db.has(k))result=null
    else db.set(k,v),result='OK'
  }
  if(op==='GETDEL'||op==='DEL')db.delete(k)
  return {result}
})})
const server=http.createServer(async(req,res)=>{
 if(req.url==='/api/gate'){
  let str=''
  for await(const chunk of req)str+=chunk
  req.body=JSON.parse(str)
  res.status=n=>{res.statusCode=n;return res}
  res.json=value=>{res.setHeader('Content-Type','application/json');res.end(JSON.stringify(value))}
  if(req.headers.origin==='http://127.0.0.1:8789')req.headers.origin='https://127.0.0.1:8789'
  return gate(req,res)
 }
 const name=req.url==='/'?'index.html':req.url.slice(1)
 if(!['index.html','icon.svg','viewer.js','atkinson.woff2'].includes(name)){res.writeHead(404);return res.end()}
 res.end(fs.readFileSync('site/'+name))
})
server.listen(8789,'127.0.0.1')
