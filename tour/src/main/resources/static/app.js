const $ = selector => document.querySelector(selector)
const msg = text => { $('#msg').textContent = text }
const path = id => encodeURIComponent(id)
const admin = '/api/v1/admin/tours'
const tours = '/api/v1/tours'

async function api(url, method = 'GET', data) {
  const headers = {'Content-Type':'application/json', 'X-User-Id':$('#userId').value,
    'X-User-Role':$('#role').value, 'Idempotency-Key':crypto.randomUUID()}
  const response = await fetch(url, {method, headers, body:JSON.stringify(data)})
  const result = await response.json()
  if (!result.success) throw new Error(result.error?.message || response.status)
  return result.data
}

function run(action) {
  return async event => {
    event.preventDefault()
    msg('')
    try { await action(event) } catch (error) { msg(error.message) }
  }
}

function element(tag, text = '') {
  const node = document.createElement(tag)
  node.textContent = text
  return node
}

function button(label, action) {
  const node = element('button', label)
  node.onclick = run(action)
  return node
}

function card() {
  const node = element('div')
  node.className = 'card'
  return node
}

async function loadTours() {
  const list = await api(tours)
  $('#tours').replaceChildren(...list.map(tour => {
    const item = card()
    const url = tours + '/' + path(tour.id)
    item.append(element('h3', tour.name), element('p', tour.description),
      element('p', [tour.location, tour.questCount+' nhiệm vụ', tour.participantCount+' người tham gia'].filter(Boolean).join(' · ')),
      button('Xem chi tiết', async () => {
        const quests = await api(url+'/quests')
        const detail = card()
        const entries = element('ol')
        for (const q of quests) entries.append(element('li', q.title+' ('+(q.poiId || '–')+') — '+q.points+' điểm'))
        detail.append(element('h3', tour.name), entries)
        $('#detail').replaceChildren(detail)
      }),
      button('Tham gia', async () => {
        await api(url+'/join', 'POST')
        msg('Đã tham gia '+tour.name)
        await loadTours()
      }))
    return item
  }))
  if (!list.length) msg('Chưa có tour')
}

async function loadAdmin() {
  $('#adminTours').replaceChildren()
  const list = await api(admin)
  $('#adminTours').replaceChildren(...list.map(tour => {
    const item = card()
    const url = admin + '/' + path(tour.id)
    const entries = element('ol')
    async function change(suffix, method = 'POST') {
      await api(url+suffix, method)
      await loadAdmin()
    }
    async function showQuests() {
      const quests = await api(url+'/quests')
      entries.replaceChildren(...quests.map(q => {
        const entry = element('li', q.title+' ('+q.id+'/'+(q.poiId || '–')+') '+q.points+' điểm ')
        entry.append(button('Xóa', () => change('/quests/'+path(q.id), 'DELETE')))
        return entry
      }))
    }
    item.append(element('b', tour.id), ' '+tour.name+' ['+tour.status+'] '+tour.questCount+' nhiệm vụ ',
      button('Xuất bản', () => change('/publish')), button('Gỡ', () => change('/unpublish')),
      button('Lưu trữ', () => change('/archive')), button('Xóa', () => change('', 'DELETE')),
      button('Nhiệm vụ', showQuests), entries)
    return item
  }))
}

function switchTab(editing) {
  $('#tourist').hidden = editing
  $('#admin').hidden = !editing
  $('#tabTourist').classList.toggle('on', !editing)
  $('#tabAdmin').classList.toggle('on', editing)
  $('#role').value = editing ? 'ADMIN' : 'TOURIST'
  $('#detail').replaceChildren()
  return editing ? loadAdmin() : loadTours()
}
$('#tabTourist').onclick = run(() => switchTab(false))
$('#tabAdmin').onclick = run(() => switchTab(true))
$('#tourForm').onsubmit = run(async event => {
  await api(admin, 'POST', Object.fromEntries(new FormData(event.target)))
  await loadAdmin()
})
$('#questForm').onsubmit = run(async event => {
  const {tourId, ...data} = Object.fromEntries(new FormData(event.target))
  data.questOrder = Number(data.questOrder)
  data.points = Number(data.points)
  await api(admin+'/'+path(tourId)+'/quests', 'POST', data)
  await loadAdmin()
})
loadTours().catch(error => msg(error.message))
