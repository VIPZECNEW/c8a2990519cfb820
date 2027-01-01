from pathlib import Path as P
import zipfile,struct,sys,re
s=P('fa.xml').read_text()
for name in ['InviteText2','InviteTextNum_one','InviteTextNum_other']:
 s=re.sub('(<string name="'+name+'">[^<]*)%[12]\\$s',r'\g<1>https://irogram.cv/dl',s)
s=re.sub('(<string name="AuthAnotherClientInfo[1-5]">)[^<]*',r'\g<1>نسخهٔ وب و دسکتاپ آیروگرام هنوز در دسترس نیست.',s)
assert 'telegram.org' not in s and 't.me/' not in s,'fa.xml still links to Telegram'
P('fa.xml').write_text(s)
with zipfile.ZipFile(sys.argv[1]) as old,zipfile.ZipFile('raw.apk','w') as new:
 for e in old.infolist():
  n=e.filename
  if n.startswith('META-INF/') and n.upper().endswith(('.SF','.RSA','.MF','.DSA','.EC')):continue
  b=old.read(e)
  if n=='classes11.dex':b=P('pack/classes.dex').read_bytes()
  if n=='assets/ig-fa.xml':b=s.encode()
  if n=='AndroidManifest.xml':
   for a,c in [('13.5.9'.encode('utf-16le'),'13.6.0'.encode('utf-16le')),(struct.pack('<I',75039),struct.pack('<I',75049))]:
    assert b.count(a)==1;b=b.replace(a,c)
  if n=='resources.arsc':
   for a,c in [(b'web.telegram.org',b'irogram.cv/webui'),(b'desktop.telegram.org',b'irogram.cv/desktopui')]:
    assert len(a)==len(c);b=b.replace(a,c)
  e.extra=b''
  new.writestr(e,b)
