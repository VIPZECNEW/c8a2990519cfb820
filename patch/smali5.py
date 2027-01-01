from pathlib import Path
import re,json
def read(p):
 p=Path(p);b=Path(p.name+'.orig')
 if not b.exists(): b.write_bytes(p.read_bytes())
 return b.read_text()
def save(p,s):Path(p).write_text(s)
b='Lcv/irogram/android/Bridge;->'
s=Path('T').read_text().replace('    .line 82\n    new-instance v1','    .line 82\n    new-instance v1')
s=s.replace('    :try_start_1c\n    invoke-virtual {v1, v2}, Ljava/net/HttpURLConnection;', '    :try_start_1c\n    invoke-static {v1}, '+b+'network(Ljava/net/HttpURLConnection;)V\n    invoke-virtual {v1, v2}, Ljava/net/HttpURLConnection;')
s=s.replace('    move-result p2\n\n    const/16 v0, 0x1f4','    move-result p2\n    invoke-static {p0, v1, p2}, '+b+'response(Ljava/lang/Object;Ljava/net/HttpURLConnection;I)V\n\n    const/16 v0, 0x1f4')
s=s.replace('    :cond_fc\n    invoke-virtual {v1}, Ljava/net/HttpURLConnection;','    :cond_fc\n    invoke-static {v0}, '+b+'settings(Lorg/json/JSONObject;)V\n    invoke-virtual {v1}, Ljava/net/HttpURLConnection;')
s=s.replace('"[+]?[0-9]{6,15}"',json.dumps('[+]?98'+Path('mobile.ir').read_text()))
save('T',s)
p='sm/org/telegram/messenger/LocaleController.smali'
# p0 is the LocaleController under construction (line 692 is in its constructor)
s=read(p).replace('    .line 692\n','    invoke-static {p0}, '+b+'languages(Ljava/lang/Object;)V\n    .line 692\n',1)
# Only fa/en/ar ship: stop the async remote langpack load from re-adding
# every other language to the list after Bridge.languages() trimmed it.
for needle in ('public loadRemoteLanguages(I)V','public loadRemoteLanguages(IZ)V'):
 if '.method '+needle in s:
  a=s.index('\n',s.index('.registers',s.index('.method '+needle)))
  s=s[:a]+'\n    return-void\n'+s[s.index('.end method',a):]
 else:
  print('smali5: WARNING loadRemoteLanguages not found:',needle)
save(p,s)
p='sm8/org/telegram/ui/SettingsActivity.smali';s=read(p)
for label,name in [('cond_b4','Features'),('pswitch_d6','Privacy'),('pswitch_e4','IroGramFAQ'),('pswitch_f2','Question')]:
 a=s.index('    :'+label+'\n',s.index('    .line 1029\n'))+len(label)+6
 z=s.index('    return-void',a)
 s=s[:a]+'''    invoke-virtual {p0}, Lorg/telegram/ui/SettingsActivity;->getMessagesController()Lorg/telegram/messenger/MessagesController;
    move-result-object p1
    const-string p2, "'''+name+'''"
    const/4 p3, 0x1
    invoke-virtual {p1, p2, p0, p3}, Lorg/telegram/messenger/MessagesController;->openByUserName(Ljava/lang/String;Lorg/telegram/ui/ActionBar/BaseFragment;I)V
'''+s[z:]
save(p,s)
p='sm8/org/telegram/ui/DialogsActivity.smali';s=read(p).replace('    .line 3446\n','    invoke-static {v2}, '+b+'seasonal(Landroid/text/SpannableStringBuilder;)V\n    .line 3446\n',1)
a=s.index('    .line 13698\n');s=s[:a]+s[a:].replace('    if-eqz v1, :cond_1ed','    goto/16 :cond_1ed',1)
save(p,s)
p='sm8/org/telegram/ui/DataSettingsActivity.smali';s=read(p);a=s.index('    .line 199\n');z=s.index('    .line 202\n',a);s=s[:a]+'''    const/4 v1, -0x1
    iput v1, p0, Lorg/telegram/ui/DataSettingsActivity;->proxySectionRow:I
    iput v1, p0, Lorg/telegram/ui/DataSettingsActivity;->proxyRow:I
    iput v1, p0, Lorg/telegram/ui/DataSettingsActivity;->proxySection2Row:I
    add-int/lit8 v1, v0, 0x4
    add-int/lit8 v2, v0, 0x5
'''+s[z:].replace('add-int/lit8 v0, v0, 0x9','add-int/lit8 v0, v0, 0x6',1)
save(p,s)
for p,needle in [('sm/org/telegram/messenger/AndroidUtilities.smali','public static handleProxyIntent('),('sm9/org/telegram/ui/ProxyListActivity.smali','public onFragmentCreate('),('sm/org/telegram/tgnet/ConnectionsManager.smali','public static setProxySettings(')]:
 s=read(p);a=s.index('\n',s.index('.registers',s.index('.method '+needle)));z=s.index('.end method',a)
 save(p,s[:a]+('\n    return-void\n' if 'setProxy' in needle else '\n    const/4 v0, 0x0\n    return v0\n')+s[z:])
p='sm9/org/telegram/ui/ProxySettingsActivity.smali';s=read(p)
if ' onFragmentCreate()Z' not in s:s+='\n.method public onFragmentCreate()Z\n    .registers 2\n    const/4 v0, 0x0\n    return v0\n.end method\n'
save(p,s)
p='T';s=Path(p).read_text()
k='    invoke-direct {v1}, Lorg/telegram/tlgen/TLGen_upload_File_file;-><init>()V'
assert s.count(k)==1
s=s.replace(k,k+'''
    sget-object v2, Lorg/telegram/tlgen/TLGen_storage_FileType;->fileUnknown:Lorg/telegram/tlgen/TLGen_storage_FileType;
    iput-object v2, v1, Lorg/telegram/tlgen/TLGen_upload_File_file;->type:Lorg/telegram/tlgen/TLGen_storage_FileType;''')
save(p,s)
p='sm/org/telegram/messenger/FileUploadOperation.smali'
s=read(p)
k='    .line 304\n    :try_start_8'
assert s.count(k)==1
s=s.replace(k,'''    iget-wide v3, v1, Lorg/telegram/messenger/FileUploadOperation;->estimatedSize:J
    const-wide/16 v5, 0x0
    cmp-long v0, v3, v5
    if-eqz v0, :readyfile
    iput v2, v1, Lorg/telegram/messenger/FileUploadOperation;->maxRequestsCount:I
    const/4 v0, 0x0
    iput-boolean v0, v1, Lorg/telegram/messenger/FileUploadOperation;->uploadFirstPartLater:Z
    return-void
    :readyfile
'''+k)
k='    .line 306\n    new-instance v8, Ljava/io/File;'
assert s.count(k)==1
s=s.replace(k,'''    iget-object v0, v1, Lorg/telegram/messenger/FileUploadOperation;->uploadingFilePath:Ljava/lang/String;
    invoke-static {v0}, Lcv/irogram/android/Scan;->check(Ljava/lang/String;)V
'''+k)
save(p,s)
