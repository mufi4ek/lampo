import {GROUP,REGION,names,kyiv,nextDay,slots,publication,freshness,acceptResponse,clock,intervals,usable,suspended} from "./core.mjs";
const $=id=>document.getElementById(id), key="lampo-pwa-v1";
function read(key,fallback){try{return JSON.parse(localStorage.getItem(key))??fallback;}catch{return fallback;}}
function save(key,value){try{localStorage.setItem(key,JSON.stringify(value));return true;}catch{return false;}}
let places=read(key+":places",[]);places=Array.isArray(places)?places.filter(p=>p&&typeof p.region==="string"&&REGION.test(p.region)&&typeof p.group==="string"&&GROUP.test(p.group)&&typeof p.label==="string").slice(0,20):[];
let index=0,catalog=[],busy=false,problem="",cached=new Map(),failed=new Set();
const disk=read(key+":schedules",{});if(disk&&typeof disk==="object")for(const [r,v] of Object.entries(disk).slice(0,8))if(REGION.test(r)&&usable(v?.data,r))cached.set(r,v);
function persist(){if(!save(key+":places",places))problem="Не вдалося зберегти адреси у браузері.";}
function cache(r,value){cached.delete(r);cached.set(r,value);while(cached.size>8)cached.delete(cached.keys().next().value);save(key+":schedules",Object.fromEntries(cached));}
function node(tag,text,cls){const n=document.createElement(tag);n.textContent=text;if(cls)n.className=cls;return n;}
function option(value,text){const n=node("option",text);n.value=value;return n;}
async function api(path,headers={}){
 const controller=new AbortController(),timer=setTimeout(()=>controller.abort(),18000);
 try{const res=await fetch("/pwa-api/"+path,{headers,signal:controller.signal,cache:"no-store",credentials:"same-origin",redirect:"error"});
 if(res.status===304)return {res,data:null};
 if(!res.ok)throw Error("HTTP "+res.status);
 const raw=await res.text();if(raw.length>2*1024*1024)throw Error("Response too large");return {res,data:JSON.parse(raw)};
 }finally{clearTimeout(timer);}
}
function groups(){const r=catalog.find(x=>x.id===$("region").value);$("group").replaceChildren(...(r?.groups||[]).map(g=>option(g,g.replace("GPV",""))));$("add").querySelector("button").disabled=!$("group").value;}
async function loadCatalog(){
 try{const {data}=await api("catalog");if(!Array.isArray(data.regions))throw Error("Catalog");
 catalog=data.regions.filter(r=>typeof r.id==="string"&&REGION.test(r.id)&&typeof r.name==="string"&&Array.isArray(r.groups)).map(r=>({...r,groups:r.groups.filter(g=>typeof g==="string"&&GROUP.test(g))}));save(key+":catalog",catalog);
 }catch{const old=read(key+":catalog",[]);catalog=Array.isArray(old)?old.filter(r=>r&&REGION.test(r.id)&&Array.isArray(r.groups)):[];problem="Довідник не оновлено. Доступні збережені дані.";}
 $("region").replaceChildren(...catalog.map(r=>option(r.id,r.name)));groups();
}
function render(){
 $("places").replaceChildren();
 places.forEach((p,i)=>{const row=node("div","","place"),b=node("button",p.label+" · "+p.group.replace("GPV",""),i===index?"selected":""),del=node("button","Видалити");
 b.type=del.type="button";b.setAttribute("aria-pressed",String(i===index));b.onclick=()=>{index=i;render();refresh();};del.onclick=()=>{places.splice(i,1);index=Math.max(0,Math.min(index,places.length-1));persist();render();refresh();};row.append(b,del);$("places").append(row);});
 $("refresh").disabled=busy||!places.length;$("status").textContent=busy?"Оновлення…":problem;
 const out=$("schedule");out.replaceChildren();const p=places[index];if(!p){out.append(node("p","Додай область і підчергу.","muted"));return;}
 const v=cached.get(p.region),data=v?.data,now=Date.now(),k=kyiv(now),state=freshness(data,p.region,v?.checked,now,navigator.onLine&&!failed.has(p.region));
 const panel=node("section","","panel");panel.append(node("h2",p.label));
 if(suspended(data)){panel.append(node("h2",state==="suspended"?"Екстрені відключення":"Екстрені відключення · не підтверджено","warning"),node("p","Стабілізаційні графіки не діють за останнім повідомленням. Час відновлення невідомий."));if(data.attention?.text)panel.append(node("p",String(data.attention.text),"warning"));out.append(panel);return;}
 panel.append(node("p",({current:"Графік перевірено",stale:"Збережений / неперевірений графік",suspended:"Оператор призупинив графіки",missing:"Графік недоступний"})[state],state==="current"?"muted":"warning"));
 if(data){panel.append(node("p","Оператор: "+(data.fact.update||data.fact.updateFact||"невідомо")+" · Перевірка: "+(v.checked?new Date(v.checked).toLocaleString("uk-UA",{timeZone:"Europe/Kyiv"}):"невідома"),"muted"));if(data.attention?.text)panel.append(node("p",String(data.attention.text),"warning"));}
 for(const [day,title] of [[k.day,"Сьогодні"],[nextDay(k.day),"Завтра"]]){
 const a=slots(data,p.group,day),block=node("section","","panel");block.append(node("h2",title+" · "+day));
 if(!a.some(Boolean)){block.append(node("p","Графік для цієї підчерги не опубліковано або відсутній.","muted"));out.append(block);continue;}
 const grid=node("div","","grid");a.forEach((s,i)=>{const n=node("div",clock(i),"cell s"+s+(state==="current"&&day===k.day&&i===k.hour*2+Math.floor(k.minute/30)?" active":""));n.setAttribute("aria-label",clock(i)+" – "+clock(i+1)+": "+names[s]);grid.append(n);});block.append(grid);
 for(const run of intervals(a)){const r=node("div","","range");r.append(node("span",clock(run.start)+"–"+clock(run.end)),node("span",names[run.state]));block.append(r);}out.append(block);}
 out.prepend(panel);
}
async function refresh(){
 if(busy||!places[index])return;const region=places[index].region;busy=true;problem="";render();
 try{const old=cached.get(region),headers=old?.etag?{"If-None-Match":old.etag}:{};
 const {res,data}=await api(region+".json",headers);cache(region,acceptResponse(res.status,data,res.headers,region,old));failed.delete(region);
 }catch{failed.add(region);problem="Не вдалося перевірити графік. Показано збережені дані, якщо вони є.";}
 finally{busy=false;render();if(places[index]&&places[index].region!==region)refresh();}
}
$("region").onchange=groups;$("add").onsubmit=e=>{e.preventDefault();const r=catalog.find(x=>x.id===$("region").value),g=$("group").value;if(!r||!r.groups.includes(g)||places.length>=20)return;
 places.push({region:r.id,group:g,label:$("label").value.trim()||r.name});index=places.length-1;$("label").value="";persist();render();refresh();};
$("refresh").onclick=refresh;window.addEventListener("online",()=>{loadCatalog().then(refresh);});window.addEventListener("offline",render);
document.addEventListener("visibilitychange",()=>{if(!document.hidden){render();refresh();}});
setInterval(()=>{if(!document.hidden)render();},30000);setInterval(()=>{if(!document.hidden)refresh();},300000);
render();loadCatalog().then(()=>{render();refresh();});if("serviceWorker" in navigator)navigator.serviceWorker.register("./sw.js").catch(()=>{});
