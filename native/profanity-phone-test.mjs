import assert from 'node:assert/strict'
import {DatabaseSync} from 'node:sqlite'
import {readFileSync} from 'node:fs'
import {createHash} from 'node:crypto'
import worker from './worker.mjs'

const db=new DatabaseSync(':memory:')
db.exec(readFileSync('schema.sql','utf8'))
const DB={prepare(s){return{bind(...a){const z=db.prepare(s);return{all:()=>({results:z.all(...a)}),first:()=>z.get(...a),run:()=>z.run(...a)}}}},batch:a=>a.map(s=>s.all())}
const env={DB,PEPPER:'test-pepper',MAIL:'test-mail'}
let mails=[]
globalThis.fetch=async(url,opts)=>{mails.push(JSON.parse(opts.body));return{ok:true}}
async function call(op,body,token){
 const headers={'Content-Type':'application/json'}
 if(token)headers.Authorization='Bearer '+token
 const r=await worker.fetch(new Request('https://irogram.cv/api/'+op,{method:'POST',headers,body:JSON.stringify(body)}),env)
 return{status:r.status,body:await r.json().catch(()=>({}))}
}
const clearLimits=()=>db.exec('DELETE FROM limits')
const lastCode=()=>mails.at(-1).text.match(/آیروگرام: (\d{6}) است/)[1]

// --- signup with 0912... form, email template ---
let r=await call('code',{email:'user@example.org',mobile:'09123456789'})
assert.equal(r.status,200,JSON.stringify(r.body))
assert.equal(mails.at(-1).to[0],'user@example.org')
assert.ok(mails.at(-1).text.startsWith('سلام،\n\nکد ورود شما به آیروگرام: '),mails.at(-1).text)
assert.match(mails.at(-1).text,/اگر شما این درخواست را نداده‌اید/)
assert.ok(mails.at(-1).text.endsWith('با احترام، تیم آیروگرام'),mails.at(-1).text)
r=await call('verify',{email:'user@example.org',mobile:'09123456789',code:lastCode()})
assert.equal(r.status,200,JSON.stringify(r.body))
const uid=db.prepare("SELECT id FROM users WHERE email='user@example.org'").get().id
db.prepare("UPDATE users SET name='phoneuser' WHERE id=?").run(uid)
db.prepare("INSERT OR IGNORE INTO profiles VALUES(?,'Phone User','')").run(uid)
console.log('PASS signup 0912 form + email template')

// --- every Iranian form logs in by phone alone, masked email returned ---
for(const mobile of ['9123456789','+989123456789','989123456789','00989123456789','+98 912 345 6789','0912-345-6789','۰۹۱۲۳۴۵۶۷۸۹','(0912) 345.6789']){
 clearLimits();mails=[]
 r=await call('code',{mobile})
 assert.equal(r.status,200,mobile+' '+JSON.stringify(r.body))
 assert.equal(r.body.maskedEmail,'u***@example.org',mobile)
 assert.equal(mails.length,1,mobile)
 assert.equal(mails[0].to[0],'user@example.org',mobile)
 r=await call('verify',{mobile,code:lastCode()})
 assert.equal(r.status,200,mobile+' verify '+JSON.stringify(r.body))
 assert.ok(r.body.token,mobile)
}
console.log('PASS phone normalization: 0912 / 912 / +98912 / 98912 / 0098 / spaces / Persian digits, masked email, no email re-asked')

// --- non-Iranian / invalid numbers rejected, unknown Iranian number asks setup ---
clearLimits()
r=await call('code',{mobile:'+14155550123'})
assert.equal(r.status,403);assert.match(r.body.error,/فقط شمارهٔ موبایل ایران/)
r=await call('code',{mobile:'02112345678'})
assert.equal(r.status,403)
r=await call('code',{mobile:'09350000000'})
assert.equal(r.status,200);assert.equal(r.body.setup,true)
console.log('PASS non-Iranian rejected, unknown Iranian number -> setup')

// --- suspended user: clear message by phone and by email, no code sent ---
db.prepare("INSERT INTO ig_control VALUES('users',?,0)").run(uid)
clearLimits();mails=[]
r=await call('code',{mobile:'+989123456789'})
assert.equal(r.status,403);assert.match(r.body.error,/حساب کاربری شما تعلیق شده است/)
r=await call('code',{email:'user@example.org'})
assert.equal(r.status,403);assert.match(r.body.error,/حساب کاربری شما تعلیق شده است/)
assert.equal(mails.length,0)
db.prepare("DELETE FROM ig_control WHERE scope='users' AND target=?").run(uid)
console.log('PASS suspended login message (phone + email), no code mailed')

// --- two named users with sessions for TL tests ---
const digest=v=>createHash('sha256').update(v).digest('hex')
db.exec(`INSERT INTO users(id,email,name) VALUES(9001,'a@example.org','alice_qa'),(9002,'b@example.org','bob_qa');
 INSERT INTO profiles VALUES(9001,'Alice',''),(9002,'Bob','');
 INSERT INTO sessions VALUES('${digest('tok-a')}',9001,9999999999999),('${digest('tok-b')}',9002,9999999999999)`)
let randomId=1000
const tl=(token,body)=>call('tl',body,token)
const send=(token,body,peer=9002)=>tl(token,{method:'messages.sendMessage',peer,random_id:String(randomId++),body})
const msgCount=()=>db.prepare('SELECT count(*) n FROM messages WHERE a IN (9001,9002)').get().n

// clean text incl. false-positive traps must pass
for(const text of ['سلام، هر کس آمد خبرم کن','کسانی که می‌آیند','مادر و پدر آمدند','آگهی جدید را دیدی؟','class dismissed, see Dickens','کسری نمره‌اش خوب شد']){
 r=await send('tok-a',text)
 assert.equal(r.status,200,text+' '+JSON.stringify(r.body))
}
// profanity in text / caption / album caption / edit must not be stored
const before=msgCount()
for(const text of ['کیر','این کس‌کش است','fuck you','what the shit','bitch','f.u.c.k','f u c k','مادر جنده','کصخل']){
 r=await send('tok-a',text)
 assert.equal(r.status,403,text)
 assert.match(r.body.error,/توهین‌آمیز/,text)
}
r=await tl('tok-a',{method:'messages.sendMedia',peer:9002,random_id:'77',body:'کپشن fuck',media:{file:'1',parts:1,photo:true}})
assert.equal(r.status,403);assert.match(r.body.error,/توهین‌آمیز/)
r=await tl('tok-a',{method:'messages.sendMultiMedia',peer:9002,album:[{body:'',caption:'shit caption',random_id:'78',media:{file:'1',parts:1,photo:true}}]})
assert.equal(r.status,403);assert.match(r.body.error,/توهین‌آمیز/)
assert.equal(msgCount(),before)
console.log('PASS profanity filter fa/en + captions, false positives allowed, nothing stored')

// --- edit own only, reaction returns, delete for both sides ---
r=await send('tok-a','پیام اول')
assert.equal(r.status,200)
const mid=db.prepare("SELECT id FROM messages WHERE body='پیام اول'").get().id
const nid=db.prepare('SELECT id FROM native_ids WHERE mid=?').get(mid).id
r=await tl('tok-b',{method:'messages.editMessage',peer:9001,id:nid,message:'دستکاری'})
assert.equal(r.status,403,'other user must not edit')
r=await tl('tok-a',{method:'messages.editMessage',peer:9002,id:nid,message:'پیام ویرایش‌شده'})
assert.equal(r.status,200,JSON.stringify(r.body))
assert.equal(db.prepare('SELECT body FROM messages WHERE id=?').get(mid).body,'پیام ویرایش‌شده')
r=await tl('tok-a',{method:'messages.editMessage',peer:9002,id:nid})
assert.equal(r.status,403,'missing message field is 403 not 500')
r=await tl('tok-b',{method:'messages.sendReaction',peer:9001,id:nid,emoji:'🔥'})
assert.equal(r.status,200,JSON.stringify(r.body));assert.ok(r.body.tl)
assert.equal(db.prepare('SELECT emoji FROM reactions WHERE mid=? AND uid=9002').get(mid).emoji,'🔥')
r=await tl('tok-b',{method:'messages.sendReaction',peer:9001,id:nid,emoji:'fuck'})
assert.equal(r.status,400,'non-emoji reaction rejected')
r=await tl('tok-b',{method:'messages.sendReaction',peer:9001,id:nid,emoji:''})
assert.equal(r.status,200)
assert.equal(db.prepare('SELECT count(*) n FROM reactions WHERE mid=?').get(mid).n,0)
// B deletes A's message in private chat: gone for both sides
r=await tl('tok-b',{method:'messages.deleteMessages',peer:9001,ids:[nid]})
assert.equal(r.status,200,JSON.stringify(r.body))
assert.equal(db.prepare('SELECT count(*) n FROM messages WHERE id=?').get(mid).n,0)
console.log('PASS edit own-only, reaction set/clear returned, private delete removes for both')

// --- contacts: any Iranian form resolves the registered user ---
clearLimits()
r=await tl('tok-a',{method:'contacts.importContacts',contacts:[{phone:'+98 912 345 6789',client:'42'}]})
assert.equal(r.status,200,JSON.stringify(r.body))
assert.equal(db.prepare("SELECT count(*) n FROM ig_pref WHERE scope='contact' AND target=9001 AND k=?").get(String(uid)).n,1)
console.log('PASS contacts.importContacts with +98 form')

// --- new Settings / channel handlers (were unsupported 501) ---
for(const [method,body] of [
 ['account.setContentSettings',{enabled:true}],
 ['account.getContentSettings',{}],
 ['account.setAccountTTL',{days:365}],
 ['account.getAccountTTL',{}],
 ['account.getContactSignUpNotification',{}],
 ['account.setContactSignUpNotification',{silent:true}],
 ['contacts.toggleTopPeers',{enabled:true}],
 ['messages.toggleDialogFilterTags',{enabled:true}],
 ['account.updateEmojiStatus',{emoji:'🔥'}],
 ['messages.setDefaultReaction',{emoji:'👍'}],
 ['account.getWallPapers',{}],
 ['account.getThemes',{}],
 ['account.getChatThemes',{}],
 ['account.getAutoSaveSettings',{}],
 ['account.saveAutoSaveSettings',{users:true}],
 ['account.getNotifyExceptions',{}],
 ['messages.saveDraft',{peer:9002,message:'پیش‌نویس تست'}],
 ['messages.getAllDrafts',{}],
 ['messages.toggleDialogPin',{peer:9002,pinned:true}],
 ['messages.markDialogUnread',{peer:9002,unread:true}],
 ['messages.getDialogUnreadMarks',{}],
 ['messages.getPinnedDialogs',{}],
 ['messages.setHistoryTTL',{peer:9002,period:86400}],
 ['users.getUsers',{ids:[9002]}],
 ['help.getNearestDc',{}],
 ['help.getPromoData',{}],
 ['premium.getMyBoosts',{}],
 ['premium.getBoostsList',{peer:9002}],
 ['messages.getEmojiKeywords',{lang_code:'fa'}],
 ['channels.getLeftChannels',{}],
]){
 r=await tl('tok-a',{method,...body})
 assert.equal(r.status,200,method+' '+JSON.stringify(r.body).slice(0,120))
 assert.ok(r.body.tl,method+' returns TL')
}
// draft + pin show up in dialogs payload
r=await tl('tok-a',{method:'messages.getDialogs'})
assert.equal(r.status,200)
assert.ok(Buffer.from(r.body.tl,'base64').toString('utf8').includes('پیش‌نویس تست'),'draft in getDialogs')

// channel: create, toggle settings, admin log, delete (owner only)
r=await tl('tok-a',{method:'channels.createChannel',title:'کانال تست',about:'',members:[]})
assert.equal(r.status,200,JSON.stringify(r.body))
const room=db.prepare("SELECT id FROM rooms WHERE title='کانال تست'").get().id
for(const [method,body] of [
 ['channels.toggleSignatures',{room,enabled:true}],
 ['channels.toggleJoinToSend',{room,enabled:true}],
 ['channels.toggleSlowMode',{room,seconds:60}],
 ['channels.editLocation',{room,address:'تبریز'}],
 ['channels.setStickers',{room}],
 ['channels.getAdminLog',{room}],
 ['messages.getOnlines',{room}],
 ['messages.editExportedChatInvite',{room}],
]){
 r=await tl('tok-a',{method,...body})
 assert.equal(r.status,200,method+' '+JSON.stringify(r.body).slice(0,120))
}
r=await tl('tok-b',{method:'channels.deleteChannel',room})
assert.equal(r.status,403,'non-owner cannot delete channel')
r=await tl('tok-a',{method:'channels.deleteChannel',room})
assert.equal(r.status,200)
assert.equal(db.prepare('SELECT count(*) n FROM rooms WHERE id=?').get(room).n,0)
console.log('PASS new Settings/channel handlers, draft+pin in dialogs, owner-only channel delete')

console.log('ALL PASS profanity-phone-test')
