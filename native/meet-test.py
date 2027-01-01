from check import *
def ask(t,r):
 tl(t,'messages.sendMessage',self=True,body='/join '+str(r),random_id=str(uuid.uuid4().int>>78))
 return tl(t,'messages.getHistory',peer=777000)['messages'][0]['message'].split()[-1]
def api(status=200,**data):
 r=client.post('/api/meet',json=data,headers={'origin':'https://irogram.cv'})
 assert r.status_code==status,(r.status_code,r.text[:150])
 return r.json()
for mode in ['voice','live']:
 g=mode=='voice'
 obj=tl(a,'messages.createChat' if g else 'channels.createChannel',title='QA',members=[y['id']])
 rid=(obj['updates'] if g else obj)['chats'][0]['id']
 tl(a,'messages.sendMessage',room=rid,body='/'+mode,random_id='445')
 assert '/join' in tl(b,'messages.getHistory',room=rid)['messages'][0]['message']
 code=ask(a,rid)
 host=api(code=code);api(403,code=code)
 guest=api(code=ask(b,rid))
 assert host['host'] and not guest['host'] and host['live']!=g
 assert api(token=guest['token'])['peers'][0]['id']==host['id']
 if not g:api(403,token=guest["token"],to=host["id"],type="offer",sdp="bad")
 api(token=host['token'],to=guest['id'],type='offer',sdp='test')
 assert api(token=guest['token'])['signals'][0]['src']==host['id']
 api(token=host['token'],leave=True)
 api(403,token=guest['token'])
 print('PASS',mode,'membership, tickets, signaling, close')
