"""Chromium DOM integration with in-memory localStorage substitute (no Android runtime)."""
import json, pathlib, sys
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox','--disable-gpu']); page=b.new_page(); page.on('dialog',lambda d:d.dismiss())
    s=pathlib.Path('assets/index.html').read_text().replace('<head>','<head><script>const store=new Map();Object.defineProperty(window,"localStorage",{value:{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)}});</script>',1)
    page.set_content(s)
    result=page.evaluate('''payload=>{const before=db.cards.length;const first=jonaMergeAnki(JSON.stringify(payload));const second=jonaMergeAnki(JSON.stringify(payload));const imported=db.cards.filter(c=>c.ankiSource);const checks={first,second,added:db.cards.length-before,imported:imported.length,images:imported.filter(c=>c.back.includes('data:image/jpeg')).length,decks:descendants(db.decks.find(d=>d.name==='CAT 2026'&&!d.parent).id).length,persisted:JSON.parse(localStorage.getItem('jonaV2')).cards.length===db.cards.length,sanitized:!safeAnkiHTML('<img src=x onerror=alert(1)><script>bad()</script><b onclick=x>OK</b>').includes('onclick')&&!safeAnkiHTML('<script>bad()</script>').includes('bad()')};const img=imported.find(c=>c.back.includes('data:image/jpeg'));readCard(img.id);checks.renderedImage=!!document.querySelector('#modal img');closeModal();return checks}''',json.loads(pathlib.Path(sys.argv[1]).read_text()))
    print(json.dumps(result,indent=2)); assert result['added']==43 and result['images']==2 and result['decks']==6 and result['persisted'] and result['sanitized'] and result['renderedImage'] and 'duplicates skipped 43' in result['second'];b.close()
