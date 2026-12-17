"""Compare initial HTML rendering with an optional V0.11 HTML baseline; not Android launch timing."""
import json, sys, statistics
from pathlib import Path
from playwright.sync_api import sync_playwright
from datetime import datetime
now=int(datetime.now().timestamp()*1000)
decks=[dict(id='root',name='Large collection',parent='',date='')]+[dict(id=f'd{i}',name=f'Deck {i}',parent='root',date='') for i in range(200)]
cards=[dict(id=f'c{i}',deck=f'd{i%200}',front=f'Question {i}',back=f'Answer {i}',rating=['Again','Hard','Good','Easy',''][i%5],due=now+(86400000 if i%2 else -86400000)) for i in range(20000)]
db=dict(decks=decks,cards=cards,settings=dict(batch=30,timer=15,shuffle=False),logs=[],done={},catTopicsV1=True)
seed=json.dumps(json.dumps(db))
shim=f'<script>const store=new Map([["jonaV2",{seed}]]);Object.defineProperty(window,"localStorage",{{value:{{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)}}}});</script>'
with sync_playwright() as p:
 b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox','--disable-gpu']);
 for path in ([sys.argv[1]] if len(sys.argv)>1 else [])+['assets/index.html']:
  html=Path(path).read_text().replace('<head>','<head>'+shim,1).replace('const $=id=>document.getElementById(id)',"performance.mark('bench-start');const $=id=>document.getElementById(id)",1).replace("$('moreIcon').innerHTML=icon('more');render();","$('moreIcon').innerHTML=icon('more');render();performance.mark('bench-end');performance.measure('bench-startup','bench-start','bench-end');",1); timings=[]; startup=[]
  for _ in range(5):
   page=b.new_page(viewport={'width':390,'height':844});page.set_content(html)
   startup.append(page.evaluate("performance.getEntriesByName('bench-startup')[0].duration"))
   timings.append(page.evaluate('(()=>{let t=performance.now();home();return performance.now()-t})()'))
   if path=='assets/index.html':
    assert page.evaluate('homeStats().map.get("root").total')==20000
    assert page.evaluate('cards("d0").length')==100
    assert page.evaluate('batches("d0").map(b=>b.length)')==[30,30,30,10]
    assert page.evaluate('fastRatingCounts("root")===ratingCounts(cards("root"))')
    assert page.evaluate('(()=>{let c=cardById("c0");c.rating="Good";save();return fastRatingCounts("root")===ratingCounts(cards("root"))})()')
    assert page.evaluate('(()=>{let d=deck("d0");d.parent="d1";invalidateStructure();save();return cards("d1").length===200 && fastRatingCounts("d1")===ratingCounts(cards("d1"))})()')
    assert page.evaluate('(()=>{db.cards=db.cards.filter(c=>c.id!=="c0");save();return !cardById("c0")&&cards("root").length===19999})()')
    assert page.evaluate('performance.getEntriesByName("jona-home-js").length===1')
   page.close()
  print(path, 'median initial JS + home render ms:',round(statistics.median(startup),2),'runs:',[round(t,2) for t in startup]);print(path, 'median home re-render ms:',round(statistics.median(timings),2), 'runs:',[round(t,2) for t in timings])
 b.close()
