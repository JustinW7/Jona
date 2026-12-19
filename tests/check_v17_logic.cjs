const fs=require('fs'),vm=require('vm'),assert=require('assert/strict');
const s=fs.readFileSync(require('path').join(__dirname,'../assets/index.html'),'utf8').match(/<script>([\s\S]*?)<\/script>/)[1];
function el(){return {open:false,innerHTML:'',hidden:false,value:'',style:{},addEventListener(){},insertAdjacentHTML(){},querySelector(){return el()},querySelectorAll(){return []},append(){},appendChild(){},setAttribute(){},classList:{add(){},remove(){},toggle(){}},close(){},showModal(){}}}
const elements=new Map(), storage=new Map();const document={getElementById(id){if(!elements.has(id))elements.set(id,el());return elements.get(id)},createElement:()=>el(),head:el(),body:el(),addEventListener(){}};
const c=vm.createContext({console,document,localStorage:{getItem:k=>storage.get(k),setItem:(k,v)=>storage.set(k,v)},window:{addEventListener(){},scrollTo(){}},performance:{mark(){},measure(){}},Date,JSON,Map,Set,Array,Object,Number,String,Math,setTimeout(){},setInterval(){},clearInterval(){},requestAnimationFrame(){}});
vm.runInContext(s.slice(0,s.lastIndexOf("$('menuIcon').innerHTML=icon('menu');")),c);
const run=x=>vm.runInContext(x,c);
assert.equal(run("JSON.stringify(parseAnkiRows('#separator:tab\\n#deck column:3\\n\"a\\tb\"\\t\"answer \"\"x\"\"\"\\t\"A::B\"').rows)"),JSON.stringify([['a\tb','answer "x"','A::B']]));
assert.equal(run("parseAnkiRows('Front,Back,Deck\\nQ,A,Category').deckColumn"),2);
assert.throws(()=>run("parseAnkiRows('only one field')"));
assert.throws(()=>run("parseAnkiRows('\"unclosed')"));
run("render=()=>{};home=()=>{};updateHeader=()=>{};showSummary=()=>{};study=()=>{};stop=()=>{session=null};forgetResume=()=>{}");
let r=JSON.parse(run(`selected='strategy'; session={deck:selected,mode:'Review',ids:cards(selected).map(c=>c.id),i:1,rated:new Map(),recallInitial:{demo1:0,demo2:0},started:Date.now(),cardStart:Date.now(),addedDuring:7};moveReview(1);JSON.stringify(recallReport)`));
assert.equal(r.skipped,2);assert.equal(r.added,7);assert.equal(r.planned,2);
assert.equal(run("recallText(recallReport).includes('Cards skipped: 2, 100%')"),true);
run("db.settings.batch=100;selected='ar';dailyBoxCache=new Map();let bs16=batches(selected);for(let i=0;i<bs16.length;i++){let ids=bs16[i].map(c=>c.id);let b={deck:selected,mode:'Daily Practice',ids,i:99,batch:batchKey(selected,bs16[i]),batchIndex:i,rated:new Map(),started:Date.now(),cardStart:Date.now()};dailyBoxCache.set(b.batch,b);session=b}moveReview(1)");
assert.equal(run("recallReport.skipped"),300);assert.equal(run("Object.keys(db.done).length"),0);
run("let b16=bs16[0];session={deck:'ar',mode:'Daily Practice',ids:b16.map(c=>c.id),i:99,batch:batchKey('ar',b16),batchIndex:0,rated:new Map(b16.map(c=>[c.id,'Good'])),started:Date.now(),cardStart:Date.now()};dailyBoxCache=new Map([[session.batch,session]]);completeV16(session)");
assert.equal(run("Object.keys(db.done).length"),1);assert.equal(run("recallReport.total"),100);assert.equal(run("recallReport.skipped"),200);
assert.equal(run("jonaValidateBackup(JSON.stringify(db))"),true);
assert.equal(run("jonaValidateBackup('{\\\"cards\\\":[]}')"),false);
console.log('PASS: quoted TSV/CSV, invalid rows, final-arrow report, skips, new additions, daily box completion, JSON validation');

// Simulated native channels; no real device or clipboard needed for these assertions.
run("window.JonaClipboard={postMessage:t=>window.copied=t};window.JonaFiles={postMessage:t=>window.lastFile=JSON.parse(t)};globalThis.JonaFiles=window.JonaFiles");
run("db.settings.batch=3;session={mode:'Daily Practice',deck:'ar',ids:batches('ar')[0].map(c=>c.id),i:0,rated:new Map(),batch:batchKey('ar',batches('ar')[0]),batchIndex:0};dailyBoxCache=new Map();copyQuestion()");
assert.equal(run("window.copied"),run("cardById(session.ids[0]).front"));
run("copyPracticeBox(1)");
assert.equal(run("window.copied"),run("v17CardList(batches('ar')[1])"));
assert.equal(run("window.copied.match(/Slno:/g).length"),3);
assert.equal(run("session.batchIndex"),0);
run("session=null;v17OpenFile('text')");
assert.equal(run("window.lastFile.action"),'import');
assert.equal(run("window.lastFile.format"),'text');
run("v17ExportFile('json',true)");
assert.equal(run("window.lastFile.action"),'export');
assert.equal(run("window.lastFile.mime"),'application/json');
assert.equal(run("window.lastFile.share"),true);
assert.equal(run("jonaValidateBackup(window.lastFile.data)"),true);
assert.equal(run("JSON.parse(jonaInspectText('Q\\tA')).count"),1);
assert.equal(run("Boolean(JSON.parse(jonaInspectText('malformed')).error)"),true);
// The mock DOM cannot sanitize HTML; use a deterministic text-only sanitizer substitute here.
run("safeAnkiHTML=x=>String(x);let raw17='Front,Back,Deck\\nTest question,Test answer,Copy test::Nested';let initialCount=db.cards.length;let merge17=jonaImportText(raw17)");
assert.equal(run("db.cards.length-initialCount"),1);
assert.equal(run("jonaImportText(raw17)"),'Imported 0 cards; skipped 1 duplicates.');
assert.equal(run("db.cards.length-initialCount"),1);
console.log('PASS: current-card copy, per-box copy isolation, native format request, JSON share payload, text preview and duplicate merge (mock DOM)');
