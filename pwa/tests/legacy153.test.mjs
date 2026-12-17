import test from "node:test";import assert from "node:assert/strict";import compare from "../legacy130/changes153.cjs";
const cells=(a,b)=>Array.from({length:48},(_,i)=>i>=a&&i<b?"off":"on");
test("legacy iOS parity with ScheduleChanges150Test",()=>{const a=cells(28,32),b=cells(28,36);
assert.deepEqual([compare(a,b).title,compare(a,b).body],["Відключення продовжено","Було: 14:00–16:00\nСтало: 14:00–18:00\nЗа графіком менше світла на 2 год"]);
assert.equal(compare(b,a).title,"Відключення скорочено");assert.equal(compare(a,cells(30,34)).title,"Відключення перенесено");
assert.equal(compare(cells(46,48),cells(0,0)).body,"Світло за графіком: 23:00–00:00\nЗа графіком більше світла на 1 год");
assert.equal(compare(cells(0,0),cells(20,23)).title,"Додано відключення");
assert.equal(compare(a,b,36),null);assert.equal(compare(a,Array(48).fill("unknown")),null);
let x=[...a];x[31]="maybe";assert.equal(compare(a,x).title,"Уточнено графік");});
