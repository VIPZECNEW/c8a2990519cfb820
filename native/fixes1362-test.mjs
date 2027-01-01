import { DatabaseSync } from 'node:sqlite'
import fs from 'node:fs'
import assert from 'node:assert/strict'
import {createHash} from 'node:crypto'
import worker from './worker.mjs'
const db=new DatabaseSync(':memory:')
db.exec(fs.readFileSync('schema.sql','utf8'))
const digest=t=>createHash('sha256').update(t).digest('hex')
const now=Date.now()
db.exec(`INSERT INTO users VALUES(101,'alice@example.org','alice'),(102,'bob@example.org','bob'),(103,'bot:fixture','fixture_bot');
INSERT INTO sessions VALUES('${digest('alice-token')}',101,9999999999999);
INSERT INTO ig_bots VALUES(103,101,'${digest('bottoken')}',${now});
INSERT INTO messages VALUES(1,101,102,'hi',${now-5000},'a'),(2,102,101,'one',${now-4000},'b'),(3,102,101,'two',${now-3000},'c'),(4,103,102,'start',${now-2000},'d');
INSERT INTO ig_pref VALUES('wallet',101,'stars','42');
INSERT INTO ig_control VALUES('users',102,${now});
INSERT INTO ig_suspension VALUES(102,${now+86400000},'test')`)
const DB={prepare(sql){return{bind(...args){let s=db.prepare(sql);return{all:()=>({results:s.all(...args)}),first:()=>s.get(...args),run:()=>s.run(...args)}}}},batch(a){db.exec('BEGIN');try{const r=a.map(s=>s.all());db.exec('COMMIT');return r}catch(e){db.exec('ROLLBACK');throw e}}}
async function call(path,token,body){
 const r=await worker.fetch(new Request('https://irogram.cv/api/'+path,{method:'POST',headers:{authorization:'Bearer '+token,'content-type':'application/json'},body:JSON.stringify(body)}),{DB,PEPPER:'test'})
 return {status:r.status,json:await r.json()}
}
const tl=async(body)=>{const r=await call('tl','alice-token',body);assert.equal(r.status,200,JSON.stringify(r));return r.json}
const ints=b64=>{const b=Buffer.from(b64,'base64');const out=[];for(let i=0;i+4<=b.length;i+=4)out.push(b.readInt32LE(i));return out}

// payments.getPremiumGiftCodeOptions: Vector of 6 premiumGiftCodeOption (IRR+XTR x 3/6/12)
let r=await tl({method:'payments.getPremiumGiftCodeOptions'})
let v=ints(r.tl);assert.equal(v[0],0x1cb5c415);assert.equal(v[1],6);assert.equal(v[2],629052971)
assert.ok(Buffer.from(r.tl,'base64').includes('IRR')&&Buffer.from(r.tl,'base64').includes('XTR'))
// payments.getStarGifts: payments.starGifts, empty gifts/chats/users
r=await tl({method:'payments.getStarGifts',hash:0});v=ints(r.tl)
assert.deepEqual(v.slice(0,2),[785918357,1]);assert.equal(v[2],0x1cb5c415);assert.equal(v[3],0)
// payments.getStarsStatus: balance from wallet
r=await tl({method:'payments.getStarsStatus',self:true});v=ints(r.tl)
assert.equal(v[0],1822222573);assert.equal(v[2],-1145654109);assert.equal(v[3],42)
// payments.checkCanSendGift: valid Fail result, no hang
r=await tl({method:'payments.checkCanSendGift',gift_id:123});v=ints(r.tl)
assert.equal(v[0],-706379148)
console.log('PASS payments options/starGifts/starsStatus/checkCanSendGift')

// iro.poll carries suspensions of private counterparts; getFullUser carries dialog state
r=await tl({method:'iro.poll',cursor:-1})
assert.deepEqual(r.suspensions,[102]);assert.ok(Array.isArray(r.blocks))
r=await tl({method:'users.getFullUser',peer:102})
assert.equal(r.dialog,102);assert.equal(r.suspended,true);assert.equal(r.readonly,false)
console.log('PASS poll suspensions + getFullUser dialog state')

// alerts: after is 15 minutes (not hours), count is the real number of new messages
r=await call('alerts','alice-token',{since:now-60000})
assert.equal(r.status,200);assert.equal(r.json.after,900000);assert.equal(r.json.count,2)
console.log('PASS alerts after=900000 count=2')

// bot sendMessage to a suspended recipient is denied
r=await call('bot/sendMessage','bottoken',{chat_id:102,text:'hello'})
assert.equal(r.status,403)
console.log('PASS bot sendMessage to suspended recipient denied')

// search counters + empty-q search still answer
r=await tl({method:'messages.getSearchCounters',peer:102,filters:['inputmessagesfilterphotos','inputmessagesfilterurl','inputmessagesfilterpoll','inputmessagesfilterdocument']})
v=ints(r.tl);assert.equal(v[0],0x1cb5c415);assert.equal(v[1],4)
r=await tl({method:'messages.search',peer:102,q:'',filterType:'inputmessagesfilterempty'})
assert.equal(ints(r.tl)[0],494135274)
console.log('PASS search counters + empty-q search')
