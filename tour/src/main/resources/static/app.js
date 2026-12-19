const $=s=>document.querySelector(s);
const hdrs=()=>({'Content-Type':'application/json','X-User-Id':$('#userId').value,'X-User-Role':$('#role').value,'Idempotency-Key':crypto.randomUUID()});
async function api(url,opt={}){const r=await fetch(url,{...opt,headers:hdrs()});const j=await r.json();if(!j.success)throw new Error(j.error?.message||r.status);return j.data;}
function msg(t){$('#msg').textContent=t;}
async function loadTours(){try{const ts=await api('/api/v1/tours');
 $('#tours').innerHTML=ts.map(t=>`<div class="card"><h3>${t.name}</h3><p>${t.description||''}</p><p>${t.location||''} · ${t.questCount} nhiệm vụ · ${t.participantCount} người tham gia</p><button onclick="detail('${t.id}')">Xem chi tiết</button> <button onclick="joinTour('${t.id}')">Tham gia</button></div>`).join('')||'Chưa có tour.';}catch(e){msg(e.message)}}
async function detail(id){const t=await api('/api/v1/tours/'+id);const qs=await api(`/api/v1/tours/${id}/quests`);
 $('#detail').innerHTML=`<div class="card"><h3>${t.name}</h3><ol>${qs.map(q=>`<li>${q.title} (${q.poiId||'-'}) — ${q.points} điểm</li>`).join('')}</ol></div>`;}
async function joinTour(id){try{await api(`/api/v1/tours/${id}/join`,{method:'POST'});msg('Đã tham gia '+id);loadTours();}catch(e){msg(e.message)}}
async function loadAdmin(){try{const ts=await api('/api/v1/admin/tours');
 $('#adminTours').innerHTML=ts.map(t=>`<div class="card"><b>${t.id}</b> ${t.name} [${t.status}] ${t.questCount} quest
 <button onclick="act('${t.id}','publish')">Xuất bản</button><button onclick="act('${t.id}','unpublish')">Gỡ</button>
 <button onclick="act('${t.id}','archive')">Lưu trữ</button><button onclick="delTour('${t.id}')">Xóa</button>
 <button onclick="adminQuests('${t.id}')">Nhiệm vụ</button><div id="q-${t.id}"></div></div>`).join('');}catch(e){msg(e.message)}}
async function act(id,a){try{await api(`/api/v1/admin/tours/${id}/${a}`,{method:'POST'});loadAdmin();loadTours();}catch(e){msg(e.message)}}
async function delTour(id){try{await api('/api/v1/admin/tours/'+id,{method:'DELETE'});loadAdmin();}catch(e){msg(e.message)}}
async function adminQuests(id){const qs=await api(`/api/v1/admin/tours/${id}/quests`);
 document.getElementById('q-'+id).innerHTML='<ol>'+qs.map(q=>`<li>${q.questOrder}. ${q.title} (${q.id}/${q.poiId||'-'}) ${q.points}đ <button onclick="delQuest('${id}','${q.id}')">Xóa</button></li>`).join('')+'</ol>';}
async function delQuest(t,q){await api(`/api/v1/admin/tours/${t}/quests/${q}`,{method:'DELETE'});adminQuests(t);loadAdmin();}
$('#tabTourist').onclick=()=>{$('#tourist').hidden=false;$('#admin').hidden=true;$('#tabTourist').classList.add('on');$('#tabAdmin').classList.remove('on');loadTours();};
$('#tabAdmin').onclick=()=>{$('#tourist').hidden=true;$('#admin').hidden=false;$('#tabAdmin').classList.add('on');$('#tabTourist').classList.remove('on');$('#role').value='ADMIN';loadAdmin();};
$('#tourForm').onsubmit=async e=>{e.preventDefault();const f=Object.fromEntries(new FormData(e.target));try{await api('/api/v1/admin/tours',{method:'POST',body:JSON.stringify(f)});loadAdmin();}catch(err){msg(err.message)}};
$('#questForm').onsubmit=async e=>{e.preventDefault();const f=Object.fromEntries(new FormData(e.target));f.questOrder=+f.questOrder;f.points=+f.points;const t=f.tourId;delete f.tourId;try{await api(`/api/v1/admin/tours/${t}/quests`,{method:'POST',body:JSON.stringify(f)});loadAdmin();}catch(err){msg(err.message)}};
loadTours();
