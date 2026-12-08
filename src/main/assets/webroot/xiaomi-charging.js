export function createXiaomiCard(root,write){
  const container=root.querySelector('.page-scroll');
  const previous=[...container.children];
  const card=document.createElement('section');card.className='advanced-card xiaomi-card';
  const title=document.createElement('h2');title.textContent='mi · 小米充电';
  const info=document.createElement('p'),error=document.createElement('p');error.setAttribute('role','status');
  const readings=document.createElement('dl');readings.className='advanced-readings';
  const values=new Map();
  for(const [key,label] of [['protocol','充电协议'],['pdVerified','PD 认证'],['suspend','普通通道输入'],['quickSuspend','快充通道输入'],['ratio','快充电流比例'],['battery','生效电池限流'],['input','生效输入限流'],['enabled','普通通道开关'],['quickEnabled','快充通道开关'],['qmax','电量计 Qmax'],['cutoff','电量计截止电压（只读）'],['manufactureDate','电池生产日期']]){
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
  for(const [key,label,choices,capability] of [
    ['suspend','输入供电',[['停止输入',1],['恢复输入',0]],'canSuspend'],
    ['fast_disable','快充通道',[['禁用快充',1],['允许快充',0]],'canFastDisable'],
    ['ratio','快充电流比例（实验）',[['50%',50],['75%',75],['90%',90],['撤销',0]],'canRatio']
  ]){
    const group=document.createElement('div');group.className='xiaomi-current-row';
    const labelElement=document.createElement('span');labelElement.textContent=label;group.append(labelElement);
    for(const [text,value] of choices){
      const button=document.createElement('button');button.type='button';button.textContent=text;button.onclick=()=>write(key,value);
      group.append(button);buttons.push({button,restrict:value!==0,capability});
    }
    card.append(group);
  }
  const note=document.createElement('p');note.textContent='已验证普通 USB 限流、暂停/恢复、停止/恢复输入和快充通道开关。快充比例会在系统目标上进一步降流，不是固定 mA；目前完成写入与撤销验证，高功率下的实际效果待验证。普通通道限值不代表 PPS 快充通道。限流与系统温控共同生效，显示的是驱动最终限值，不是实际电流。关闭应用后设置可能保留，重启不自动重新施加；快充比例撤销时恢复修改前的值，不覆盖其他工具后来作出的修改。点击顶部恢复默认可撤销本应用限制。恢复充电仍受系统策略约束。暂停不等于旁路供电，系统充电图标也可能不变。';card.append(note);
  const unsupported=document.createElement('p');unsupported.textContent='本机原生智能旁路未启用（设备配置为 0）。电量计采样间隔节点只验证了读写，尚未确认实际改变采样频率；固定 mA 的 PPS 限流、截止/关机/浮充电压修改和 UFCS 开关尚无完整验证的接口。VOOC 不适用于小米。温控不作修改。';card.append(unsupported);
  container.prepend(card);
  return {render(data,busy,message){
    for(const item of previous)item.hidden=true;
    info.textContent='REDMI K80 Pro · 单电芯 · 小米 MCA';
    error.textContent=message||'';error.hidden=!message;
    for(const {button,restrict,pause,capability} of buttons)button.disabled=busy||!!message||restrict&&!(capability?data?.[capability]:pause?data?.canPause:data?.canControl);
    for(const [key,element] of values){
      const value=data?.[key];
      if(key==='battery'||key==='input')element.textContent=data?.protocol==='PD_PPS'?'PPS 下不适用':Number.isFinite(value?.value)?`${value.value} mA`:'未读取到';
      else if(key==='ratio')element.textContent=value==='0'?'系统策略':value?`${value}%${data?.ratioConfigured?' · 本应用设置':''}`:'未读取到';
      else if(key==='pdVerified')element.textContent=value==='1'?'已认证':value==='0'?'未认证':'未读取到';
      else if(key==='suspend'||key==='quickSuspend')element.textContent=value?.value===1?'已停止输入':value?.value===0?'允许输入':'未读取到';
      else if(key==='enabled'||key==='quickEnabled')element.textContent=value?.value===0?'已暂停':value?.value===1?'允许充电':'未读取到';
      else element.textContent=value?`${value}${key==='qmax'?' mAh':key==='cutoff'?' mV':''}`:'未读取到';
    }
  }};
}
