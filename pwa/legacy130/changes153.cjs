// Android ScheduleChanges150 equivalent: never infer outages from unknown slots.
function compare153(a,b,from=0){
 if(!Array.isArray(a)||!Array.isArray(b)||a.length!==48||b.length!==48||!Number.isInteger(from)||from<0||from>48)throw Error('Invalid slots');
 const definite=x=>x==='on'||x==='off',time=i=>i===48?'00:00':String(Math.floor(i/2)).padStart(2,'0')+':'+(i%2?'30':'00');
 const runs=(x,i,j)=>{const out=[];while(i<j){if(x[i]!=='off'){i++;continue}let k=i+1;while(k<j&&x[k]==='off')k++;out.push([i,k]);i=k}return out};
 const ranges=x=>x.map(([i,j])=>time(i)+'–'+time(j)).join(', '),notes=[];let added=0,removed=0,uncertain=false;
 for(let i=from;i<48;i++){if(a[i]===b[i])continue;if(definite(a[i])&&definite(b[i])){if(b[i]==='off')added+=30;else removed+=30}else if(a[i]!=='unknown'&&b[i]!=='unknown')uncertain=true}
 for(let i=0;i<48;){if(!definite(a[i])||!definite(b[i])||a[i]!=='off'&&b[i]!=='off'){i++;continue}let j=i+1;while(j<48&&definite(a[j])&&definite(b[j])&&(a[j]==='off'||b[j]==='off'))j++;
 if(a.slice(Math.max(i,from),j).some((x,k)=>x!==b[Math.max(i,from)+k])){
 const before=runs(a,i,j),after=runs(b,i,j),incomplete=i>0&&(!definite(a[i-1])||!definite(b[i-1]))||j<48&&(!definite(a[j])||!definite(b[j]));let title='Час відключення змінено';
 if(incomplete)title='Змінено відомі інтервали';else if(!before.length)title='Додано відключення';else if(!after.length)title='Відключення скасовано';else if(before.length===1&&after.length===1){const [x,y]=[before[0],after[0]];if(y[0]<=x[0]&&y[1]>=x[1])title='Відключення продовжено';else if(y[0]>=x[0]&&y[1]<=x[1])title='Відключення скорочено';else if(y[1]-y[0]===x[1]-x[0])title='Відключення перенесено'}
 notes.push([title,!before.length?'Без світла за графіком: '+ranges(after):!after.length?'Світло за графіком: '+ranges(before):'Було: '+ranges(before)+'\nСтало: '+ranges(after)])}i=j}
 if(uncertain)notes.push(['Уточнено графік','Змінено невизначені інтервали. Перевір графік.']);if(!notes.length)return null;
 const lines=notes.slice(0,3).map(x=>x.join('\n'));if(notes.length>3)lines.push('І ще змін: '+(notes.length-3));const m=Math.abs(added-removed),h=Math.floor(m/60),r=m%60,delta=added===removed?'':'\nЗа графіком '+(added>removed?'менше':'більше')+' світла на '+(h?h+' год'+(r?' '+r+' хв':''):r+' хв');
 const details=lines.join('\n\n');return {title:notes.length===1?notes[0][0]:'Графік змінився',body:(notes.length===1?notes[0][1]:details)+delta,details:details+delta,count:notes.length};
}
if(typeof module!=='undefined')module.exports=compare153;
