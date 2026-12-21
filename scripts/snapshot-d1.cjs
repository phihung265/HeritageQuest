// Operator CLI only. Read schema, counts and rows in ONE SQLite statement so
// concurrent writes cannot produce a mixture of snapshots across tables.
const assert = require('node:assert/strict')
const {DatabaseSync} = require('node:sqlite')
const {spawnSync} = require('node:child_process')
const path = require('node:path')

const tables = {
  d1_migrations: 'id name applied_at',
  accounts: 'userId name email verifier role',
  sessions: 'id owner refresh expires',
  catalog: 'kind id doc',
  journeys: 'player tour joined_at',
  visits: 'player tour quest points checked_at attempt request_hash distance_m checkin_id',
  awards: 'player code earned_at'
}
const maxRows = 5000
const parts = [
  "(SELECT json_group_array(json_array(type,name,sql)) FROM sqlite_schema WHERE sql IS NOT NULL AND name NOT GLOB 'sqlite_*' AND name NOT GLOB '_cf_*') AS ddl",
  "(SELECT seq FROM sqlite_sequence WHERE name='d1_migrations') AS migrationSeq"
]
for (const [table, fields] of Object.entries(tables)) {
  const values = fields.split(' ').map(col => {
    if (col === 'distance_m') return "printf('%!.17g', distance_m)"
    return col
  })
  parts.push('(SELECT count(*) FROM ' + table + ') AS n_' + table)
  parts.push('(SELECT json_group_array(json_array(' + values.join(',') +
    ')) FROM (SELECT * FROM ' + table + ' LIMIT ' + (maxRows + 1) + ')) AS ' + table)
}
// Scalar subqueries share one read transaction without exceeding D1's five UNION terms.
const query = 'SELECT ' + parts.join(', ')

function literal(value) {
  if (value === null) return 'NULL'
  if (typeof value === 'number') {
    assert.ok(Number.isSafeInteger(value))
    return String(value)
  }
  assert.equal(typeof value, 'string')
  // No SQL delimiters, embedded NUL, CRLF or non-ASCII data on the CLI boundary.
  return "CAST(X'" + Buffer.from(value).toString('hex') + "' AS TEXT)"
}

function render(rows) {
  assert.equal(rows.length, 1)
  const [row] = rows
  const schema = JSON.parse(row.ddl)
  const ddl = type => schema.filter(r => r[0] === type).sort((a,b) => a[1].localeCompare(b[1], 'en'))
  assert.deepEqual(ddl('table').map(r => r[1]).sort(), Object.keys(tables).sort())
  assert.ok(schema.every(([type]) => ['table','index','trigger','view'].includes(type)))
  assert.ok(ddl('trigger').some(r => r[1] === 'visit_awards'))
  const lines = ['PRAGMA defer_foreign_keys=TRUE']
  for (const [table, fields] of Object.entries(tables)) {
    lines.push(schema.find(r => r[0] === 'table' && r[1] === table)[2])
    const data = JSON.parse(row[table])
    assert.ok(data.length <= maxRows)
    assert.equal(data.length, row['n_' + table])
    const names = fields.split(' ')
    const inserts = data.map(values => {
      assert.equal(values.length, names.length)
      return 'INSERT INTO ' + table + '(' + names.join(',') + ') VALUES(' + values.map(literal).join(',') + ')'
    })
    assert.ok(inserts.every(line => Buffer.byteLength(line) < 100000))
    lines.push(...inserts.sort())
    if (table === 'd1_migrations') {
      assert.ok(data.length > 0)
      assert.equal(row.migrationSeq, Math.max(...data.map(record => record[0])))
    }
  }
  // Recreate the award trigger only AFTER restoring historical visits.
  for (const type of ['index','view','trigger']) lines.push(...ddl(type).map(row => row[2]))
  return lines.join(';\n') + ';\n'
}

function snapshot(rows) {
  const sql = render(rows)
  const db = new DatabaseSync(':memory:')
  try {
    db.exec(sql)
    for (const [table, fields] of Object.entries(tables)) {
      const columns = db.prepare('PRAGMA table_xinfo(' + table + ')').all().map(c => c.name)
      assert.deepEqual(columns, fields.split(' '))
    }
    assert.equal(db.prepare('PRAGMA integrity_check').get().integrity_check, 'ok')
    assert.equal(db.prepare('PRAGMA foreign_key_check').all().length, 0)
    assert.equal(render(db.prepare(query).all()), sql)
    return sql
  } finally { db.close() }
}

function capture() {
  const cwd = path.resolve(__dirname, '../edge')
  const cli = path.join(cwd, 'node_modules/wrangler/bin/wrangler.js')
  const proc = spawnSync(process.execPath, [cli, 'd1', 'execute', 'heritagequest-hanoi',
    '--remote', '--json', '--command', query], {
    cwd, encoding: 'utf8', maxBuffer: 16 * 1024 * 1024, timeout: 90000,
    env: {...process.env, WRANGLER_WRITE_LOGS:'false', WRANGLER_LOG_SANITIZE:'true',
      WRANGLER_SEND_METRICS:'false', WRANGLER_HIDE_BANNER:'true'}
  })
  assert.equal(proc.status, 0)
  const response = JSON.parse(proc.stdout)
  assert.equal(response.length, 1)
  const [result] = response
  assert.equal(result.success, true)
  assert.equal(result.meta.rows_written, 0)
  const sql = snapshot(result.results)
  console.error('Verified read-only D1 snapshot, rows read:', result.meta.rows_read, 'SQL ms:', result.meta.duration)
  return sql
}

if (require.main === module) {
  try {
    if (process.argv[2] !== '--pipe' || process.stdout.isTTY) throw Error()
    process.stdout.write(capture())
  } catch {
    // SQLite, assertions and Wrangler can include row contents in exceptions.
    console.error('Snapshot failed. Check Wrangler access, schema, size and restore integrity.')
    process.exitCode = 1
  }
}
module.exports = {query, snapshot}
