export function createXiaomiCard(root,write){
  const container=root.querySelector('.page-scroll');
  const previous=[...container.children];
  const card=document.createElement('section');card.className='advanced-card xiaomi-card';
  const title=document.createElement('h2');title.textContent='mi · 小米充电';
  const info=document.createElement('p'),error=document.createElement('p');error.setAttribute('role','status');
  const readings=document.createElement('dl');readings.className='advanced-readings';
  const values=new Map();
  for(const [key,label] of [['protocol','充电协议'],['battery','生效电池限流'],['input','生效输入限流'],['enabled','普通通道开关'],['quickEnabled','快充通道开关'],['qmax','电量计 Qmax'],['cutoff','电量计截止电压（只读）'],['manufactureDate','电池生产日期']]){
    const row=document.createElement('div'),name=document.createElement('dt'),value=document.createElement('dd');name.textContent=label;row.append(name,value);readings.append(row);values.set(key,value);
  }
  const buttons=[];
  card.append(title,info,readings,error);
  for(const [key,label] of [['battery','电池限流'],['input','输入限流']]){
    const row=document.createElement('div');row.className='xiaomi-current-row';
    const name=document.createElement('span');name.textContent=label;row.append(name);
    for(const value of [300,500,1000,0]){
      const button=document.createElement('button');button.type='button';button.textContent=value?`${value} mA`:'撤销';
      button.onclick=()=>write(key,value);row.append(button);buttons.push({button,restrict:value!==0});
    }
    card.append(row);
  }
  const row=document.createElement('div');row.className='advanced-field';
  for(const [label,value] of [['暂停充电',1],['恢复充电',0]]){
    const button=document.createElement('button');button.type='button';button.textContent=label;button.onclick=()=>write('pause',value);row.append(button);buttons.push({button,restrict:value!==0,pause:true});
  }
  card.append(row);
  const note=document.createElement('p');note.textContent='已验证 USB（SDP）限流及 SDP / PD_PPS 暂停、恢复。PPS 限流暂未开放，普通通道限值不代表快充通道。限流与系统温控共同生效，显示的是驱动最终限值，不是实际电流。设置在关闭应用后仍可能保留，重启手机后不自动恢复；点击顶部恢复默认可撤销本应用限制。恢复充电仍受系统策略约束。暂停不等于旁路供电，系统充电图标也可能不变。';card.append(note);
  const unsupported=document.createElement('p');unsupported.textContent='适配范围：小米存在电量计采样、快充限流及温控节点，但控制及撤销语义尚未完整验证，因此暂不开放。未确认可替代的软件关机电压、浮充电压调整、旁路供电及 UFCS 开关；VOOC 为其他厂商接口，不映射到小米。';card.append(unsupported);
  container.prepend(card);
  return {render(data,busy,message){
    for(const item of previous)item.hidden=true;
    info.textContent='REDMI K80 Pro · 单电芯 · 小米 MCA';
    error.textContent=message||'';error.hidden=!message;
    for(const {button,restrict,pause} of buttons)button.disabled=busy||!!message||restrict&&!(pause?data?.canPause:data?.canControl);
    for(const [key,element] of values){
      const value=data?.[key];
      if(key==='battery'||key==='input')element.textContent=data?.protocol==='PD_PPS'?'PPS 下不适用':Number.isFinite(value?.value)?`${value.value} mA`:'未读取到';
      else if(key==='enabled'||key==='quickEnabled')element.textContent=value?.value===0?'已暂停':value?.value===1?'允许充电':'未读取到';
      else element.textContent=value?`${value}${key==='qmax'?' mAh':key==='cutoff'?' mV':''}`:'未读取到';
    }
  }};
}
