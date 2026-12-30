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
