import {test} from 'node:test';
import assert from 'node:assert/strict';
import {typedSession} from '../kernel/runtime/skydive/session.mjs';
import {readFileSync} from 'node:fs';
import {randomUUID} from 'node:crypto';
import {runInNewContext} from 'node:vm';
const project = '项目：卡牌日常\n只查看任务，不购买。\n## 技能\n点击领取';
const answer = {session:{id:'scope-1'},transport:{type:'webrtc',sdp:'test'}};
const created = {type:'session.created',session:answer.session};
const receipt = e => ({type:'input.accepted', delivery:'inference_transport',client_event_id:e.event_id,submission_id:e.submission_id});
function setup() {
  const events=[], state=[];
  const client=typedSession({voice:true,voiceContext:project,send:e=>events.push(e),ready:()=>state.push('ready'),close:()=>state.push('closed'),
    commands:()=>state.push('commands')});
  client.answer(answer);
  return {events,state,client,receive:e=>client.receive(JSON.stringify(e))};
}
test('project voice submits the preview exactly once and activates only after its receipt',async()=>{
  const {events,state,client,receive}=setup();
  assert.equal(events.length,0);
  await receive(created);
  assert.equal(events.length,1);
  assert.equal(events[0].text,project);
  assert.equal(events[0].type,'input.text.append');
  assert.deepEqual(state,[]);
  await receive(receipt(events[0]));
  await receive({type:'computer.commands'});
  assert.deepEqual(state,['ready','commands']);
  client.disconnect();
  assert.equal(events.filter(e=>e.text).length,1);
});
test('premature commands and incorrect acknowledgments cannot trigger control',async()=>{
  for(const bad of [{type:'computer.commands'},created,{type:'input.accepted',delivery:'inference_transport',client_event_id:'other'}]){
    const {events,state,receive}=setup();
    await receive(created);
    await assert.rejects(receive(bad));
    await receive(receipt(events[0]));
    assert.deepEqual(state,[]);
    assert.equal(events.length,1);
  }
});
test('no delivery to a different session', async()=>{
  const {events,state,receive}=setup();
  await assert.rejects(receive({...created,session:{id:'wrong'}}));
  assert.deepEqual([events,state],[[],[]]);
});
test('voice context is bounded and can never replace a typed task',()=>{
  for(const voiceContext of [' ', 'x'.repeat(8193),{},null])
    assert.throws(()=>typedSession({voice:true,voiceContext}));
  assert.throws(()=>typedSession({voice:false,voiceContext:project,instruction:'task'}));
});
test('disconnect before receipt never replays a project', async()=>{
  const {events,state,client,receive}=setup();
  await receive(created);
  client.connection('disconnected');
  client.connection('connected');
  await receive(receipt(events[0]));
  assert.deepEqual(state,['closed']);
  assert.equal(events.length,1);
});
// Exercise the exact concatenation used by Android SkydiveCalls, including the app-specific peer adapter.
function peer() {
  let message;
  const out=[], state=[];
  const asset = name=>readFileSync(new URL('../kernel/runtime/skydive/'+name,import.meta.url),'utf8');
  const source = ['commands','android','session','peer'].map(name=>asset(name+'.mjs').split('\n').filter(line=>!line.startsWith('import ')).map(line=>line.replace(/^export /,'')).join('\n')).join('\n');
  const ctx={randomUUID,utf8Size:s=>Buffer.byteLength(s),takeMessage:()=>JSON.stringify(message),
    activate:()=>state.push('ready'),endCall:fail=>state.push(fail?'error':'end'),sendMessage:x=>out.push(JSON.parse(x)),
    alarm(){},cancelAlarm(){},dispatch(){throw Error('should not execute anything')}};
  runInNewContext('const timing = '+asset('timing.json')+';\n'+source,ctx);
  return {out,state,async post(type,value){message={type,value};ctx.pump();await new Promise(resolve=>setImmediate(resolve))}};
}
for (const mode of ['plain','project','text']) test('Android peer handshake for '+mode, async()=>{
  const h=peer();
  const task=mode==='text'?project:'';
  await h.post('start',{task,voiceContext:mode==='project'?project:undefined,id:answer.session.id,ink:true});
  await h.post('event',JSON.stringify(created));
  if(mode==='plain'){assert.equal(h.out.length,0);}
  else{
    assert.deepEqual(h.state,[]);
    assert.equal(h.out.length,1);
    assert.equal(h.out[0].text,project);
    await h.post('event',JSON.stringify(receipt(h.out[0])));
  }
  assert.deepEqual(h.state,['ready']);
});
