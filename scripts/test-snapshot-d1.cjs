const {DatabaseSync} = require('node:sqlite')
const assert = require('node:assert/strict')
const fs = require('node:fs')
const path = require('node:path')
const {query, snapshot} = require('./snapshot-d1.cjs')
const db = new DatabaseSync(':memory:')
db.exec('CREATE TABLE d1_migrations(id INTEGER PRIMARY KEY AUTOINCREMENT,name TEXT UNIQUE,applied_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL)')
const dir = path.join(__dirname,'../edge/migrations')
for (const file of fs.readdirSync(dir).filter(f => f.endsWith('.sql')).sort()) {
  db.exec(fs.readFileSync(path.join(dir,file),'utf8'))
  db.prepare('INSERT INTO d1_migrations(name) VALUES (?)').run(file)
}
db.prepare('INSERT INTO accounts(userId,name) VALUES (?,?)').run('guest',"Hà Nội, O'Neil;\n🚲")
db.exec(`
  INSERT INTO accounts VALUES('u','Thử','qa@example.invalid','example','TOURIST');
  INSERT INTO sessions VALUES('s','u','example',2100000000);
  INSERT INTO journeys VALUES('u','tour-101','2026-12-21');
  INSERT INTO visits VALUES('u','tour-101','quest-201',50,'2026-12-21','key','hash',3.141592653589793,'receipt');
  DELETE FROM awards;
  INSERT INTO awards VALUES('u','historical','2020-01-01');
`)
const rows = db.prepare(query).all()
const sql = snapshot(rows)
assert.equal(sql,snapshot([{...rows[0],accounts:JSON.stringify(JSON.parse(rows[0].accounts).reverse())}]))
const restored = new DatabaseSync(':memory:')
restored.exec(sql)
for (const table of ['accounts','sessions','catalog','journeys','visits','awards','d1_migrations']) {
  const q = 'SELECT * FROM '+table+' ORDER BY 1,2'
  assert.deepEqual(restored.prepare(q).all(),db.prepare(q).all())
}
assert.throws(()=>restored.exec("UPDATE visits SET player='missing'"))
assert.throws(()=>snapshot([{...rows[0],sessions:'[]'}]))
assert.throws(()=>snapshot([{...rows[0],sessions:JSON.stringify(Array(5001).fill([])),n_sessions:5001}]))
db.exec('ALTER TABLE accounts ADD COLUMN extra TEXT')
assert.throws(()=>snapshot(db.prepare(query).all()))
db.exec('CREATE TABLE another(id INTEGER)')
assert.throws(()=>snapshot(db.prepare(query).all()))
db.close()
restored.close()
console.log('PASS consistent snapshot, schema, receipts, Unicode, awards, foreign keys, missing rows and schema drift')
