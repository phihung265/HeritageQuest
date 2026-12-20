// Read a trusted HeritageQuest export only. No row values or SQL fragments in logs.
const {DatabaseSync}=require('node:sqlite')
const fs=require('node:fs')
const assert=require('node:assert/strict')
const db=new DatabaseSync(':memory:')
try{
  db.exec(fs.readFileSync(0,'utf8'))
  assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check,'ok')
  assert.equal(db.prepare('PRAGMA foreign_key_check').all().length,0)
  const counts={}
  for(const table of ['catalog','journeys','accounts','sessions','visits','awards']){
    counts[table]=db.prepare('SELECT count(*) AS n FROM '+table).get().n
  }
  assert.ok(counts.catalog>=15)
  assert.equal(db.prepare("SELECT count(*) AS n FROM catalog WHERE NOT json_valid(doc)").get().n,0)
  if(db.prepare("SELECT 1 FROM pragma_table_info('visits') WHERE name='checkin_id'").get()){
    assert.ok(db.prepare("SELECT 1 FROM sqlite_schema WHERE type='trigger' AND name='visit_awards'").get())
  }
  console.log('PASS D1 restore, integrity, foreign keys',counts)
}catch{
  console.error('D1 export validation failed')
  process.exitCode=1
}finally{db.close()}
