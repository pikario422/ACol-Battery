const assert=require('node:assert/strict');
const {pathToFileURL}=require('node:url');
const path=require('node:path');
class Element{
  constructor(){this.children=[];this.hidden=false;}
  append(...items){this.children.push(...items);}
  prepend(item){this.children.unshift(item);}
  setAttribute(){}
}
(async()=>{
  global.window={};
  const load=name=>import(pathToFileURL(path.resolve('src/main/assets/webroot',name)).href);
  const {validateApiArgs}=await load('root-bridge.js');
  for(const pair of [['battery',300],['input',3000],['battery',0],['pause',1],['pause',0],['reset',0],['suspend',1],['fast_disable',0],['ratio',50],['ratio',0]])assert.doesNotThrow(()=>validateApiArgs('set_xiaomi_charge',pair));
  for(const pair of [['battery',-1],['input',3001],['battery',299],['pause',2],['reset',1],['input','300;id'],['unknown',0],['suspend',2],['fast_disable',2],['ratio',100],['ratio',9]])assert.throws(()=>validateApiArgs('set_xiaomi_charge',pair));
  const {createXiaomiCard}=await load('xiaomi-charging.js');
  global.document={createElement:()=>new Element()};
  const container=new Element(),old=new Element();container.append(old);
  const writes=[],card=createXiaomiCard({querySelector:()=>container},(...args)=>writes.push(args));
  const all=node=>[node,...node.children.flatMap(all)];
  const buttons=all(container).filter(e=>e.onclick);
  card.render({canControl:false},false,'');
  assert.ok(old.hidden);
  assert.ok(buttons[0].disabled);assert.equal(buttons[3].disabled,false);
  buttons[3].onclick();assert.deepEqual(writes.pop(),['battery',0]);
  card.render({canControl:true,battery:{value:300,client:'acol_k80'}},false,'');
  assert.equal(buttons[0].disabled,false);
  buttons[0].onclick();assert.deepEqual(writes.pop(),['battery',300]);
  card.render({protocol:'PD_PPS',canControl:false,canPause:true,battery:{value:3000}},false,'');
  assert.ok(buttons[0].disabled);assert.equal(buttons[8].disabled,false);
  buttons[8].onclick();assert.deepEqual(writes.pop(),['pause',1]);
  assert.ok(all(container).some(e=>e.textContent==='PPS 下不适用'));
  card.render({protocol:'PD_PPS',canSuspend:true,canFastDisable:true,canRatio:true},false,'');
  buttons.find(b=>b.textContent==='停止输入').onclick();assert.deepEqual(writes.pop(),['suspend',1]);
  buttons.find(b=>b.textContent==='50%').onclick();assert.deepEqual(writes.pop(),['ratio',50]);
  assert.equal(buttons.find(b=>b.textContent==='50%').disabled,false);
  card.render({canControl:true},true,'');assert.ok(buttons.every(b=>b.disabled));
  card.render({canControl:true},false,'read failed');assert.ok(buttons.every(b=>b.disabled));
  console.log('Xiaomi charging: input validation, protocol gating, restore, busy and read-error states passed');
})().catch(error=>{console.error(error);process.exitCode=1;});
