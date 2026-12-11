#!/usr/bin/env python3
"""Host-side reference extraction; does not execute Android SQLite or JNI."""
import base64, json, pathlib, sqlite3, subprocess, sys, tempfile, zipfile, collections

def fields(data, wanted):
    pos=0
    def varint():
        nonlocal pos
        v=0
        for shift in range(0,64,7):
            b=data[pos];pos+=1;v|=(b&127)<<shift
            if b<128:return v
        raise ValueError('invalid varint')
    while pos<len(data):
        tag=varint();wire=tag&7
        if wire==0:varint()
        elif wire==1:pos+=8
        elif wire==5:pos+=4
        elif wire==2:
            n=varint();v=data[pos:pos+n];pos+=n
            if tag>>3==wanted:yield v
        else:raise ValueError('wire')

def unpack(z,name):return subprocess.check_output(['zstd','-dc'],input=z.read(name))
with zipfile.ZipFile(sys.argv[1]) as z, tempfile.TemporaryDirectory() as td:
    p=pathlib.Path(td)/'db';p.write_bytes(unpack(z,'collection.anki21b'))
    media={}
    for i,item in enumerate(fields(unpack(z,'media'),1)):
        name=next(fields(item,1)).decode();b=unpack(z,str(i));assert b[:2]==b'\xff\xd8';media[name]='data:image/jpeg;base64,'+base64.b64encode(b).decode()
    c=sqlite3.connect(p);names={i:n.replace('\x1f','::') for i,n in c.execute('select id,name from decks')};fs={(i,o):n for i,o,n in c.execute('select ntid,ord,name from fields')};ts={(i,o):next(fields(b,1)).decode().strip() for i,o,b in c.execute('select ntid,ord,config from templates')};cards=[]
    for did,ord,mid,raw,guid in c.execute('select c.did,c.ord,n.mid,n.flds,n.guid from cards c join notes n on c.nid=n.id order by c.id'):
        q=ts[mid,ord];v=raw.split('\x1f');assert q in ('{{'+fs[mid,0]+'}}','{{'+fs[mid,1]+'}}');rev=q=='{{'+fs[mid,1]+'}}';cards.append(dict(source=guid+':'+str(ord),path=names[did],front=v[int(rev)],back=v[int(not rev)]))
    assert len(cards)==43 and len(media)==2
    print('Reference extraction:',len(cards),'cards,',len(media),'JPEGs,',c.execute('select count(*) from revlog').fetchone()[0],'review records (not migrated)')
    print('Direct deck counts:',dict(collections.Counter(x['path'] for x in cards)))
    pathlib.Path(sys.argv[2]).write_text(json.dumps(dict(ankiImport=True,cards=cards,media=media,skipped=0)))
