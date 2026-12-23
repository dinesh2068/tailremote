import {inputSender} from './input-sender.mjs'
const ch={readyState:'open',bufferedAmount:0,send(packet){console.log(Buffer.from(packet).toString('hex'))}}
const send=inputSender(ch,ch)
for(const [x,y,button] of [[0,0,0],[1,1,0],[.5,.25,2],[-.1,1.2,1]])
  for(const action of ['down','up'])send({type:'pointer',action,x,y,button})
for(const code of ['Enter','Backspace','Escape','Tab','ArrowLeft','KeyA'])
  for(const action of ['down','up'])send({type:'key',action,code})
for(const text of ['a','0123','Hello world','தமிழ்','🙂'])send({type:'text',text})
send({type:'wheel',x:.25,y:.75,dx:2.5,dy:-15})
send({type:'pointer',action:'move',x:.01,y:.34})
process.exit()
