const $ = selector => document.querySelector(selector)
function msg(text, error = false) {
  $('#msg').textContent = text
  $('#msg').classList.toggle('error', error)
}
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
    try { await action(event) } catch (error) { msg(error.message, true) }
  }
}

function element(tag, text = '') {
  const node = document.createElement(tag)
  node.textContent = text
  return node
}

function button(label, action, style = '') {
  const node = element('button', label)
  node.className = style
  node.onclick = run(action)
  return node
}

function card() {
  const node = element('div')
  node.className = 'card'
  return node
}

function actions(...buttons) {
  const group = element('div')
  group.className = 'actions'
  group.append(...buttons)
  return group
}

function summary(tour, details, showDescription = true) {
  const group = element('div')
  group.className = 'summary'
  const meta = element('p', details.filter(Boolean).join(' · '))
  meta.className = 'meta'
  group.append(element('h3', tour.name))
  if (tour.description && showDescription) group.append(element('p', tour.description))
  group.append(meta)
  return group
}

function questEntry(q, remove) {
  const entry = element('li')
  const info = element('div')
  const meta = element('p', [remove && q.id, q.poiId, q.points+' điểm'].filter(Boolean).join(' · '))
  meta.className = 'meta'
  info.append(element('strong', q.title), meta)
  entry.append(info)
  if (remove) entry.append(button('Xóa', remove, 'delete'))
  return entry
}

async function loadTours() {
  const list = await api(tours)
  $('#tours').replaceChildren(...list.map(tour => {
    const item = card()
    const url = tours + '/' + path(tour.id)
    const details = [tour.location, tour.questCount+' nhiệm vụ', tour.participantCount+' người tham gia']
    item.append(summary(tour, details), actions(
      button('Xem chi tiết', async () => {
        const quests = await api(url+'/quests')
        const entries = element('ol')
        entries.append(...quests.map(q => questEntry(q)))
        const detail = $('#detail')
        detail.replaceChildren(element('h3', tour.name), quests.length ? entries : element('p','Chưa có nhiệm vụ'))
        detail.focus()
      }),
      button('Tham gia', async () => {
        await api(url+'/join', 'POST')
        msg('Đã tham gia '+tour.name)
        await loadTours()
      }, 'primary')))
    return item
  }))
  if (!list.length) msg('Chưa có tour')
}

const statuses = {PUBLISHED:'Đã xuất bản', DRAFT:'Bản nháp', ARCHIVED:'Đã lưu trữ'}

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
      entries.replaceChildren(...quests.map(q =>
        questEntry(q, () => change('/quests/'+path(q.id), 'DELETE'))))
      if (!quests.length) msg('Tour này chưa có nhiệm vụ')
    }
    const details = [tour.id, statuses[tour.status] || tour.status, tour.questCount+' nhiệm vụ']
    item.append(summary(tour, details, false), actions(
      button('Xuất bản', () => change('/publish')), button('Gỡ xuất bản', () => change('/unpublish')),
      button('Lưu trữ', () => change('/archive')), button('Xóa', () => change('', 'DELETE'), 'delete'),
      button('Nhiệm vụ', showQuests)), entries)
    return item
  }))
}

function switchTab(editing) {
  $('#tourist').hidden = editing
  $('#admin').hidden = !editing
  $('#tabTourist').setAttribute('aria-pressed', !editing)
  $('#tabAdmin').setAttribute('aria-pressed', editing)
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
loadTours().catch(error => msg(error.message, true))
