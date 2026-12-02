import { test } from 'node:test'
import assert from 'node:assert/strict'
import { randomUUID } from 'node:crypto'

// Isolated demo project. All requests target the local Auth and Firestore emulators.
const project = 'demo-reciclaje'
const root = 'http://127.0.0.1:8080/v1/projects/' + project + '/databases/(default)/documents'
const documentName = path => 'projects/' + project + '/databases/(default)/documents/' + path

async function account() {
  const reply = await fetch('http://127.0.0.1:9099/identitytoolkit.googleapis.com/v1/accounts:signUp?key=demo', {
    method: 'POST', headers: {'Content-Type': 'application/json'},
    body: JSON.stringify({email: randomUUID() + '@example.test', password: 'Testing123!', returnSecureToken: true})
  })
  assert.equal(reply.status, 200, await reply.clone().text())
  return reply.json()
}
function value(v) {
  if (v === null) return {nullValue: null}
  if (Array.isArray(v)) return {arrayValue: {values: v.map(value)}}
  if (typeof v === 'object') return {mapValue: {fields: fields(v)}}
  if (typeof v === 'boolean') return {booleanValue: v}
  if (typeof v === 'number') return Number.isInteger(v) ? {integerValue: String(v)} : {doubleValue: v}
  return {stringValue: v}
}
const fields = obj => Object.fromEntries(Object.entries(obj).map(([k, v]) => [k, value(v)]))
function write(path, data, update = false) {
  const entry = {update: {name: documentName(path), fields: fields(data)}}
  if (update) entry.updateMask = {fieldPaths: Object.keys(data)}
  return entry
}
function commit(account, ...writes) {
  return fetch(root + ':commit', {method:'POST', headers:{Authorization:'Bearer ' + account.idToken,
    'Content-Type':'application/json'}, body: JSON.stringify({writes})})
}
function read(account, path) {
  return fetch(root + '/' + path, {headers:{Authorization:'Bearer ' + account.idToken}})
}
async function expectStatus(response, status) {
  const r = await response
  assert.equal(r.status, status, await r.text())
}

test('signup, exclusive claim, conversation, completion and cancellation', async () => {
  const [owner, a, b] = await Promise.all([account(), account(), account()])
  const doc = String(Date.now())
  const profile = {documentType:'CC',documentNumber:doc,email:owner.email,name:'Generador'}
  await expectStatus(commit(owner,
    write('documents/CC_' + doc, {uid:owner.localId}), write('users/' + owner.localId, profile),
    write('publicProfiles/' + owner.localId, {name:'Generador',roles:['GENERATOR','RECYCLER']})), 200)
  await expectStatus(read(a, 'users/' + owner.localId), 403)
  await expectStatus(read(a, 'publicProfiles/' + owner.localId), 200)

  const id = randomUUID()
  const path = 'requests/' + id
  const pickup = {generatorId:owner.localId, recyclerId:null, status:'AVAILABLE', createdAt:Date.now(),
    cancellationReason:'', material:'PAPER', extraMaterials:['METAL'], weightKg:6,
    quantities:[{type:'PAPER',mode:'EXACT',minimum:2,maximum:2},{type:'METAL',mode:'RANGE',minimum:3,maximum:5}],
    address:'Calle de prueba', neighborhood:'El Recreo', notes:'', availability:'',
    latitude:4.60,longitude:-74.1,flexible:true,pickupDate:'',fromTime:'',untilTime:''}
  await expectStatus(commit(owner, write(path, pickup)), 200)
  await expectStatus(commit(owner, write(path,{notes:'Tocar el timbre'},true)), 200)
  const claims = await Promise.all([a,b].map(u => commit(u,write(path,{status:'ACCEPTED',recyclerId:u.localId},true))))
  assert.deepEqual(claims.map(r=>r.status).sort(), [200,403])
  const [winner, other] = claims[0].ok ? [a,b] : [b,a]
  await expectStatus(read(other,path),403)
  await expectStatus(commit(owner,write(path,{notes:'Cambio tardío'},true)),403)

  const chat = 'conversations/c-' + id
  await expectStatus(commit(winner,write(chat,{requestId:id,participantIds:[owner.localId,winner.localId],
    lastRead:{[owner.localId]:0,[winner.localId]:0},messages:[]})),200)
  const message = who => {
    const entry = write(chat+'/messages/'+randomUUID(),{senderId:who.localId,text:'Voy en camino',sentAt:Date.now()})
    entry.updateTransforms = [{fieldPath:'createdAt',setToServerValue:'REQUEST_TIME'}]
    return commit(who,entry)
  }
  await expectStatus(message(winner),200)
  await expectStatus(message(other),403)
  await expectStatus(commit(winner,write(path,{status:'ON_THE_WAY'},true)),200)
  await expectStatus(commit(winner,write(path,{status:'COMPLETED'},true)),200)
  const finished = await read(owner,path)
  assert.equal((await finished.json()).fields.status.stringValue,'COMPLETED')

  const cancelled = 'requests/'+randomUUID()
  await expectStatus(commit(owner,write(cancelled,pickup)),200)
  await expectStatus(commit(a,write(cancelled,{status:'ACCEPTED',recyclerId:a.localId},true)),200)
  await expectStatus(commit(a,write(cancelled,{status:'CANCELLED',cancellationReason:'   '},true)),403)
  await expectStatus(commit(a,write(cancelled,{status:'CANCELLED',cancellationReason:'Lluvia'},true)),200)
  const history = await read(owner,cancelled)
  assert.equal((await history.json()).fields.cancellationReason.stringValue,'Lluvia')
})

test('direct messages require an accepted connection and stay readable after removal', async () => {
  const [alice, bob, outsider] = await Promise.all([account(), account(), account()])
  const ids = [alice.localId, bob.localId]
  const connectionId = [...ids].sort().join('_')
  const link = 'connections/' + connectionId
  const chat = 'conversations/direct-' + connectionId
  const header = {connectionId, participantIds: ids, messages: [], lastRead: {}}
  const messagePath = chat + '/messages/first'
  const send = (who, path) => {
    const entry = write(path, {senderId: who.localId, text: 'Hola', sentAt: Date.now()})
    entry.updateTransforms = [{fieldPath: 'createdAt', setToServerValue: 'REQUEST_TIME'}]
    return commit(who, entry)
  }
  await expectStatus(commit(alice, write(link, {
    requesterId: alice.localId, receiverId: bob.localId, userIds: ids, status: 'PENDING'
  })), 200)
  await expectStatus(commit(alice, write(chat, header)), 403)
  await expectStatus(commit(bob, write(link, {status: 'ACCEPTED'}, true)), 200)
  await expectStatus(commit(outsider, write(chat, header)), 403)
  await expectStatus(commit(alice, write(chat, {...header, participantIds: [alice.localId, outsider.localId]})), 403)
  await expectStatus(commit(bob, write(chat, header)), 200)
  await expectStatus(send(alice, messagePath), 200)
  await expectStatus(send(bob, chat + '/messages/reply'), 200)
  await expectStatus(read(outsider, messagePath), 403)
  await expectStatus(send(outsider, chat + '/messages/outsider'), 403)
  await expectStatus(commit(alice, {delete: documentName(link)}), 200)
  await expectStatus(read(bob, messagePath), 200)
  await expectStatus(send(alice, chat + '/messages/after-removal'), 403)
})
