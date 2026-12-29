import test from 'node:test';
import assert from 'node:assert/strict';
import {freshness,slots,usable,acceptResponse} from '../core.mjs';
const now=Date.parse('2026-12-30T10:00:00+02:00');
const region='kyiv-region';
const emergency={regionId:region,fact:{update:'30.12.2026 09:55',data:{}},attention:{text:'Екстрені відключення. Стабілізаційні графіки не діють.'},lastUpdateStatus:{ok:true}};
test('notice only with fresh check, stale offline, no operative intervals',()=>{
 assert.equal(usable(emergency,region),true);
 assert.equal(freshness(emergency,region,now,now), 'suspended');
 assert.equal(freshness(emergency,region,now,now,false), 'stale');
 assert.equal(freshness(emergency,region,now-3600000,now), 'stale');
 assert.equal(freshness(emergency,'kyiv',now,now), 'missing');
 const legacy={...emergency,fact:{...emergency.fact,data:{[Date.parse('2026-12-30T00:00:00+02:00')/1000]:{GPV1_1:{1:'yes'}}}}};
 assert.equal(slots(legacy,'GPV1_1','2026-12-30').some(Boolean),false);
});
test('normal schedule can recover only with newer publication',()=>{
 const old={data:emergency}, headers=new Headers({'X-Lampo-Checked-At':String(now/1000)});
 const normal={regionId:region,fact:{update:'30.12.2026 09:55',data:{}}};
 assert.throws(()=>acceptResponse(200,normal,headers,region,old,now));
 normal.fact.update='30.12.2026 09:56';
 assert.equal(acceptResponse(200,normal,headers,region,old,now).data,normal);
});
