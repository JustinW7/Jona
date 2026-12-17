from pathlib import Path
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox']); page=b.new_page(viewport={'width':390,'height':844})
    page.set_content(Path('assets/index.html').read_text().replace('<head>','<head><script>const store=new Map();Object.defineProperty(window,"localStorage",{value:{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)}});</script>',1))
    page.evaluate("db.settings.batch=3;db.settings.shuffle=false; selected=db.cards[0].deck; start('Daily Practice',0)")
    assert page.evaluate('session.ids.length')==3
    page.locator('[aria-label="Next card"]').click(click_count=1)
    page.locator('[aria-label="Next card"]').click()
    page.locator('[aria-label="Next card"]').click()
    assert page.evaluate('currentBoxIndex(session)')==1
    assert page.evaluate('Object.keys(db.done).length')==0
    page.locator('[aria-label="Previous card"]').click()
    assert page.evaluate('currentBoxIndex(session)')==0
    page.locator('[aria-label="Daily Practice boxes"]').click()
    assert page.locator('.box-info-grid button').count()>1
    page.locator('.box-info-grid button').first.click()
    for rating in ['Easy','Good','Hard']: page.evaluate(f"answer('{rating}')")
    assert page.evaluate('currentBoxIndex(session)')==1
    page.locator('[aria-label="Daily Practice boxes"]').click()
    assert page.locator('.box-info-done').count()==1
    print('PASS: cross-box arrows, no completion by skipping, picker, rating completion and automatic next box');b.close()
