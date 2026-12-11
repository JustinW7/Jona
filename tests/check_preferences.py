from pathlib import Path
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox']); page=b.new_page(); page.set_content(Path('assets/index.html').read_text().replace('<head>','<head><script>const store=new Map();Object.defineProperty(window,"localStorage",{value:{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)}});</script>',1))
    page.evaluate('settings()'); page.locator('input[name=shuffle]').uncheck(); page.locator('button').filter(has_text='Save settings').click(); assert page.evaluate('db.settings.shuffle') is False
    assert page.evaluate("JSON.stringify(shuffledIds(['a2','a0','a1']))")=='["a0","a1","a2"]'
    page.evaluate('settings()'); page.locator('input[name=shuffle]').check(); page.locator('button').filter(has_text='Save settings').click(); assert page.evaluate('db.settings.shuffle') is True
    assert page.evaluate("(()=>{let a=['a0','a1','a2'];return JSON.stringify(shuffledIds(a))!==JSON.stringify(shuffledIds(a))})()")
    assert page.evaluate("JSON.parse(localStorage.getItem('jonaV2')).settings.shuffle") is True
    assert page.evaluate("analyticsRange==='Today' && inAnalyticsRange({date:Date.now()})")
    page.evaluate("window.messages=[];window.JonaFiles={postMessage:s=>messages.push(JSON.parse(s))};exportData();exportAnki(true)")
    assert page.evaluate("messages[0].name==='jona-anki.tsv' && messages[0].share && messages[0].data.includes('#separator:tab')")
    print('PASS: shuffle settings toggle, stored order, new shuffle, persistence, Today filter, TSV native bridge request');b.close()
