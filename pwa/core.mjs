// Pure schedule contract: same four half-hour states as Android Schedule.java.
const fmt=new Intl.DateTimeFormat("en-GB",{timeZone:"Europe/Kyiv",year:"numeric",month:"2-digit",day:"2-digit",hour:"2-digit",minute:"2-digit",hourCycle:"h23"});
export const GROUP=/^GPV[0-9]{1,4}(?:\.[0-9]{1,2})?$/;
export const REGION=/^[a-z0-9-]{1,64}$/;
export const names=["Немає даних","Світло за графіком","Відключення","Можливе відключення"];
export function kyiv(ms){const p=Object.fromEntries(fmt.formatToParts(ms).map(x=>[x.type,x.value]));return {day:p.year+"-"+p.month+"-"+p.day,hour:+p.hour,minute:+p.minute};}
export function nextDay(day){return new Date(Date.parse(day+"T00:00:00Z")+86400000).toISOString().slice(0,10);}
export function half(s,h){if(h!==0&&h!==1)return 0;if(typeof s!=="string")return 0;if(/^s[0-3]{2}$/.test(s))return +s[h+1];return +(({yes:"11",no:"22",maybe:"33",first:"21",second:"12",mfirst:"31",msecond:"13"})[s]?.[h]||0);}
export function slots(data,group,day){
 const a=Array(48).fill(0);
 for(const [key,groups] of Object.entries(data?.fact?.data||{})){
  const ms=Number(key)*1000;if(!Number.isFinite(ms)||Math.abs(ms)>8640000000000000||kyiv(ms).day!==day)continue;
  const hours=groups?.[group];if(!hours||typeof hours!=="object")continue;
  for(let i=0;i<24;i++){a[2*i]=half(hours[i+1],0);a[2*i+1]=half(hours[i+1],1);}break;
 }return a;
}
export function publication(data){
 const m=/^(\d{2})\.(\d{2})\.(\d{4}) (\d{2}):(\d{2})$/.exec(data?.fact?.update||data?.fact?.updateFact||"");if(!m)return 0;
 const [_,d,mo,y,h,mi]=m, wall=Date.UTC(+y,+mo-1,+d,+h,+mi);
 const day=y+"-"+mo+"-"+d;
 // Kyiv modern offsets; select earlier occurrence for an ambiguous fall-back hour.
 for(const offset of [3,2]){const ms=wall-offset*3600000, p=kyiv(ms);if(p.day===day&&p.hour===+h&&p.minute===+mi){
  const notice=data?.sourceOrigin==="official"?data?.operationalNotice?.publishedAt:0;
  return Number.isSafeInteger(notice)&&notice>0&&Number.isSafeInteger(notice*1000)?Math.max(ms,notice*1000):ms;
 }}return 0;
}
export function usable(data,region){return data?.regionId===region&&data.fact?.data&&typeof data.fact.data==="object"&&!Array.isArray(data.fact.data)&&publication(data)>0;}
export function suspended(data){
 const status=data?.dataStatus;
 if(status&&typeof status==="object")return data.sourceOrigin==="official"&&(status.mode==="emergency"||data.scheduleSuspended===true||status.mode==="unknown"&&!!data.operationalNotice);
 // Older API: only the explicit server flag, never untrusted free text.
 return data?.scheduleSuspended===true&&data.sourceOrigin!=="third-party-mirror";
}
export function freshness(data,region,checked,now=Date.now(),online=true){
 if(!usable(data,region))return "missing";
 const stamp=publication(data),st=data.lastUpdateStatus,status=data.dataStatus;
 const valid=online&&st?.ok!==false&&st?.status!=="error"&&Number.isFinite(checked)&&checked>0&&checked<=now+300000&&now-checked<1800000&&stamp<=now+300000&&now-stamp<86400000;
 if(!valid||status?.freshness==="stale"||status?.freshness==="unavailable")return "stale";
 if(suspended(data)){
  const notice=data.operationalNotice;
  if(status&&status.mode!=="emergency")return "stale";
  const published=notice?Number(notice.publishedAt)*1000:stamp;
  return Number.isFinite(published)&&published>0&&published<=now+300000&&now-published<21600000?"suspended":"stale";
 }
 if(status&&status.mode!=="scheduled")return "stale";
 const today=kyiv(now).day;
 const hasToday=Object.entries(data.fact.data).some(([k,g])=>{const n=Number(k)*1000;return Number.isFinite(n)&&Math.abs(n)<=8640000000000000&&kyiv(n).day===today&&g&&Object.values(g).some(h=>h&&typeof h==="object"&&Object.keys(h).length>0);});
 return hasToday?"current":"stale";
}
export function scheduleMessage(data,state,hasSlots){
 if(state==="suspended")return "Екстрені відключення · планові графіки не діють";
 if(state==="stale"&&suspended(data))return "Останнє повідомлення про екстрені відключення · актуальність не підтверджено";
 if(state==="stale"&&!hasSlots)return "Немає актуального графіка";
 if(state==="current"&&!hasSlots)return "Графік для цієї підчерги ще не опубліковано";
 return ({current:"Графік перевірено",stale:"Збережений / неперевірений графік",missing:"Графік недоступний"})[state]||"Немає даних";
}
// Server event watermark, separate from schedule publication and source coverage.
function eventOf(data,now){
 const e=data?.operationalEvent;
 if(!e||typeof e!=="object"||Array.isArray(e)||e.region!==data.regionId)return null;
 const ms=v=>Number.isSafeInteger(v)&&v>0&&Number.isSafeInteger(v*1000)&&v*1000<=now+300000?v*1000:0;
 const stamp=ms(e.publishedAt),post=e.postId;
 if(!stamp||!Number.isSafeInteger(post)||post<1||post>999999999999)return null;
 const source=e.sourceId;
 if(!(source==="notice:dtek"&&e.url==="https://t.me/dtek_ua/"+post ||
      source==="notice:koda"&&e.region==="kyiv-region"&&e.url==="https://koda.gov.ua/?p="+post))return null;
 let superseded=0;
 if(e.kind==="emergency"){
  const n=data.operationalNotice;
  if(e.scope!=="region"||data.sourceOrigin!=="official"||n?.kind!=="emergency"||n?.scope!=="region"||ms(n.publishedAt)!==stamp)return null;
 }else if(e.kind==="restored"){if(e.scope!=="region")return null;}
 else if(e.kind==="uncertain"){if(e.scope!=="unknown")return null;}
 else if(e.kind==="superseded"){
  superseded=ms(e.supersededAt);if(e.scope!=="region"||superseded<=stamp||publication(data)<superseded)return null;
 }else return null;
 return {stamp,post,source,kind:e.kind,superseded};
}
export function validEvent(data,now=Date.now()){return data?.operationalEvent==null||eventOf(data,now)!==null;}
export function preferSnapshot(next,old,now=Date.now()){
 const stamp=publication(next),prior=publication(old);
 if(!stamp||stamp>now+300000||!validEvent(next,now)||old?.regionId&&old.regionId!==next.regionId)return false;
 const a=eventOf(next,now),b=eventOf(old,now);
 if(a&&!b)return true;
 if(!a&&b)return false;
 if(a&&b){
  if(a.stamp!==b.stamp)return a.stamp>b.stamp;
  if(a.source!==b.source){
   const weight=e=>({restored:1,uncertain:2,emergency:3,superseded:4}[e.kind]||0)*2+(e.source==="notice:dtek"?1:0);
   return weight(a)>weight(b);
  }
  if(a.post!==b.post)return a.post>b.post;
  if(a.kind!==b.kind)return b.kind==="emergency"&&a.kind==="superseded"&&a.superseded>b.superseded;
  if(a.superseded!==b.superseded)return a.superseded>b.superseded;
 }
 return stamp>=prior;
}
export function acceptResponse(status,data,headers,region,old,now=Date.now()){
 const etag=headers.get("ETag")||"", rawChecked=headers.get("X-Lampo-Checked-At");
 if(status===304){if(!old?.etag||etag!==old.etag||!usable(old.data,region))throw Error("Unmatched 304");data=old.data;}
 else if(status!==200)throw Error("HTTP "+status);
 if(!usable(data,region)||!preferSnapshot(data,old?.data,now))throw Error("Invalid or older schedule");
 const parsed=rawChecked&&/^\d+$/.test(rawChecked)?Number(rawChecked)*1000:0;
 const checked=Number.isFinite(parsed)&&parsed>0&&parsed<=now+300000?parsed:0;
 return {data,etag,checked};
}
export function clock(i){return String(Math.floor(i/2)).padStart(2,"0")+":"+String(i%2*30).padStart(2,"0");}
export function intervals(a){const out=[];for(let i=0;i<a.length;){let j=i+1;while(j<a.length&&a[j]===a[i])j++;out.push({start:i,end:j,state:a[i]});i=j;}return out;}
