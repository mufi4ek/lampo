import test from "node:test";import assert from "node:assert/strict";import {readFileSync} from "node:fs";
import {half,slots,kyiv,nextDay,publication,freshness,acceptResponse,intervals} from "../core.mjs";
const now=Date.parse("2026-12-17T10:00:00Z"),day="2026-12-17",key=String(Date.parse(day+"T00:00:00+02:00")/1000),data={regionId:"kyiv-region",fact:{update:"17.12.2026 11:00",data:{[key]:{"GPV1.1":{"1":"first","2":"s13"}}}},lastUpdateStatus:{ok:true}};
test("shared Android half-hour fixture",()=>{for(const line of readFileSync(new URL("../../fixtures/half-hours.tsv",import.meta.url),"utf8").trim().split("\n")){const [value,pair]=line.split("\t");assert.equal(String(half(value,0))+half(value,1),pair);}});
test("Kyiv date, slots, missing values",()=>{assert.equal(kyiv(now).hour,12);assert.equal(nextDay(day),"2026-12-18");assert.deepEqual(slots(data,"GPV1.1",day).slice(0,6),[2,1,1,3,0,0]);assert.equal(slots(data,"GPV2",day).some(Boolean),false);assert.equal(publication(data),Date.parse("2026-12-17T09:00:00Z"));assert.equal(intervals([1,1,2,0]).length,3);});
test("freshness is conservative",()=>{assert.equal(freshness(data,"kyiv-region",now,now),"current");assert.equal(freshness(data,"kyiv-region",now,now,false),"stale");assert.equal(freshness(data,"kyiv-region",now-1800001,now),"stale");assert.equal(freshness(data,"wrong",now,now),"missing");assert.equal(freshness({...data,scheduleSuspended:true},"kyiv-region",now,now),"suspended");});
test("conditional response and invalid timestamp",()=>{const headers=new Headers({"ETag":'"a"',"X-Lampo-Checked-At":String(now/1000)});const first=acceptResponse(200,data,headers,"kyiv-region",null,now);assert.equal(first.checked,now);assert.equal(acceptResponse(304,null,headers,"kyiv-region",first,now).data,data);assert.throws(()=>acceptResponse(304,null,new Headers({"ETag":'"b"'}),"kyiv-region",first,now));assert.equal(acceptResponse(200,data,new Headers(),"kyiv-region",first,now).checked,0);assert.throws(()=>acceptResponse(200,{...data,regionId:"wrong"},headers,"kyiv-region",first,now));});

test("engine 0.4 emergency without hours and expiry",()=>{
 const emergency={regionId:"kyiv-region",sourceOrigin:"official",scheduleSuspended:true,fact:{update:"17.12.2026 11:00",data:{}},dataStatus:{mode:"emergency",freshness:"current"},operationalNotice:{publishedAt:now/1000-3600},lastUpdateStatus:{ok:true}};
 assert.equal(freshness(emergency,"kyiv-region",now,now),"suspended");
 assert.equal(freshness(emergency,"kyiv-region",now,now,false),"stale");
 assert.equal(freshness(emergency,"kyiv-region",now-1800000,now),"stale");
 assert.equal(freshness({...emergency,operationalNotice:{publishedAt:now/1000-21600}},"kyiv-region",now,now),"stale");
 assert.equal(freshness({...emergency,dataStatus:{mode:"unknown",freshness:"current"}},"kyiv-region",now,now),"stale");
 const h=new Headers({"ETag":'"notice"',"X-Lampo-Checked-At":String(now/1000)});
 assert.equal(acceptResponse(200,emergency,h,"kyiv-region",null,now).data,emergency);
});
test("a mirror message and missing data never imply emergency",()=>{
 const mirror={...data,sourceOrigin:"third-party-mirror",attention:{text:"Екстрені відключення. Графіки не діють."},dataStatus:{mode:"scheduled",freshness:"current"}};
 assert.equal(freshness(mirror,"kyiv-region",now,now),"current");
 assert.equal(freshness({...mirror,fact:{...mirror.fact,data:{}},dataStatus:{mode:"unknown",freshness:"current"}},"kyiv-region",now,now),"stale");
});

function event(kind,post,stamp){
 const e={...data,sourceOrigin:"official",publicationKind:"notice",fact:{update:"17.12.2026 10:00",data:{}},operationalEvent:{kind,scope:kind==="uncertain"?"unknown":"region",region:"kyiv-region",sourceId:"notice:dtek",postId:post,publishedAt:stamp/1000,url:"https://t.me/dtek_ua/"+post}};
 if(kind==="emergency")e.operationalNotice={kind:"emergency",scope:"region",publishedAt:stamp/1000};
 return e;
}
const checkHeaders=new Headers({"ETag":'"e"',"X-Lampo-Checked-At":String(now/1000)});
const accept=(next,old)=>acceptResponse(200,next,checkHeaders,"kyiv-region",old?{data:old}:null,now).data;
test("event takes precedence and cannot disappear",()=>{
 const e=event("emergency",501,now-7200000);
 assert.equal(accept(e,data),e);assert.throws(()=>accept(data,e));
});
test("restoration defeats replay and rejects wrong region",()=>{
 const e=event("emergency",501,now-7200000),r=event("restored",502,now-1800000);
 assert.equal(accept(r,e),r);assert.throws(()=>accept(e,r));
 assert.throws(()=>accept({...r,operationalEvent:{...r.operationalEvent,region:"kyiv"}},e));
});
test("wrong provenance or future event cannot override plan",()=>{
 const e=event("emergency",501,now-7200000);
 assert.throws(()=>accept({...e,sourceOrigin:"third-party-mirror"},data));
 assert.throws(()=>accept(event("emergency",501,now+360000),data));
});
test("superseded operational watermark cannot regress",()=>{
 const e=event("emergency",501,now-7200000),s={...data,operationalEvent:{...e.operationalEvent,kind:"superseded",supersededAt:now/1000-3600}};
 assert.equal(accept(s,e),s);assert.throws(()=>accept(e,s));
});
test("same event still orders real schedule timestamps",()=>{
 const a=event("restored",502,now-7200000),b={...data,operationalEvent:a.operationalEvent};
 assert.equal(accept(b,a),b);assert.throws(()=>accept(a,b));
});
test("official oblast RSS accepts only exact provenance and conservative same-second order",()=>{
 const a=event("emergency",501,now-3600000),b=event("restored",123,now-3600000);
 b.operationalEvent={...b.operationalEvent,sourceId:"notice:koda",url:"https://koda.gov.ua/?p=123"};
 assert.equal(accept(b,data),b);
 assert.throws(()=>accept(b,a));
 assert.equal(accept(a,b),a);
 assert.throws(()=>accept({...b,operationalEvent:{...b.operationalEvent,url:"https://evil.example/?p=123"}},data));
});
