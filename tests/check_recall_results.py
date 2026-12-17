from pathlib import Path
from playwright.sync_api import sync_playwright
with sync_playwright() as p:
    b=p.chromium.launch(executable_path='/usr/bin/chromium',args=['--no-sandbox'])
    page=b.new_page(viewport={'width':390,'height':844})
    page.set_content(Path('assets/index.html').read_text().replace('<head>','<head><script>const store=new Map();Object.defineProperty(window,"localStorage",{value:{getItem:k=>store.get(k)||null,setItem:(k,v)=>store.set(k,v)}});</script>',1))
    page.evaluate('''db.settings.shuffle=false; selected=db.cards[0].deck; start('Review'); window.JonaClipboard={postMessage:t=>window.copiedReport=t};''')
    n=page.evaluate('session.ids.length')
    for i in range(n): page.evaluate("answer('Good')")
    page.get_by_role('button',name='Copy Results').click()
    report=page.evaluate('window.copiedReport')
    assert '**Recall Results**' in report and f'Total cards - {n}' in report and f'Good - {n}, 100%' in report, report
    print('PASS: Review completion, rating totals and clipboard bridge payload')
    b.close()
