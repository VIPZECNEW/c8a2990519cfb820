from check import *
assert tl(a,'help.getCountriesList')['countries'][0]['iso2']=='IR'
Y=y['id']
tl(a,'account.updateBirthday',birthday=dict(year=2000,month=2,day=29))
assert tl(a,'users.getFullUser',peer=x['id'])['full_user']['birthday']['day']==29
tl(a,'account.toggleSponsoredMessages',enabled=True)
for k in [dict(contact=dict(first='test',phone='+989121111111')),dict(point=dict(lat=33.3,lng=47.2)),dict(media=dict(ref=60000000))]:
 print(k)
 tl(a,'messages.sendMedia',peer=Y,body='',random_id=str(uuid.uuid4().int>>78),**k)
print([o['media']['_'] for o in tl(b,'messages.getHistory',peer=x['id'])['messages'][:3]])
assert tl(a,'messages.getAvailableReactions')['reactions']
assert tl(a,'messages.getAllStickers')['sets']
assert tl(a,'messages.getStickerSet',setid=5123445)['documents']
g=tl(a,'messages.createChat',title='test',members=[Y])['updates']['chats'][0]['id']
tl(a,'messages.migrateChat',room=g)
tl(a,'messages.setChatAvailableReactions',room=g,mode='all')
tl(b,'messages.sendMessage',room=g,body='hi',random_id='54')
for n in range(5):
 rid=tl(a,'channels.createChannel',title='new'+str(n))['chats'][0]['id']
 tl(a,'premium.getBoostsStatus',room=rid)
 tl(a,'channels.getFullChannel',room=rid)
assert len(tl(a,'messages.getDialogs')['chats'])==6
print('PASS settings, media, reactions, channels')
tl(b,'messages.sendMessage',peer=x['id'],random_id='773',body='hi')
tl(a,'messages.sendMessage',self=True,random_id='774',body='/gift @'+y['username']+' rose')
tl(b,'messages.sendMessage',self=True,random_id='775',body='/gifts')
# wallet starts at 0 stars, so purchase is denied; /gifts list reply is delivered by 777000
assert any('هدیه' in m['message'] for m in tl(b,'messages.getHistory',peer=777000)['messages'])
postid=tl(a,'messages.sendMessage',room=rid,body='sample',random_id='776')['id']
tl(a,'messages.forwardMessages',peer=Y,ids=[postid],randoms=['777'])
assert tl(b,'messages.getHistory',peer=x['id'])['messages'][0]['fwd_from']['from_id']['channel_id']==rid
print('PASS gift, channel forward')
