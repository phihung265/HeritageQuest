/* HeritageQuest — Tourist UI (Progress Service)
 * Gọi API public /api/v1/progress/... với header X-User-Id.
 * Khi chạy qua Gateway, Gateway tự inject header này từ JWT; ở bản demo
 * local, user nhập mã user vào ô trên đầu trang.
 *
 * LƯU Ý: Progress Service chỉ lưu ID (theo contract v1.0 — không JOIN chéo DB),
 * nên tên tour / tên nhiệm vụ / tên nội dung ở đây là bảng tra cứu demo.
 * Khi ghép với Tour Service và POI Service, frontend chính sẽ lấy tên thật
 * từ API của 2 service đó.
 */
(function () {
  'use strict';

  var API_BASE = ''; // cùng origin với service (chạy ở cổng 8083)

  // Bảng tra cứu demo — tên hiển thị cho các ID trong dữ liệu seed.
  var TOUR_NAMES = {
    'tour-101': 'Khám phá Văn Miếu – Quốc Tử Giám',
    'tour-102': 'Hoàng thành Thăng Long',
    'tour-103': 'Chùa Một Cột'
  };
  var QUEST_NAMES = {
    'quest-201': ['Khuê Văn Các', 'poi-001', 50],
    'quest-202': ['Nhà Bia Tiến sĩ', 'poi-002', 40],
    'quest-203': ['Văn Miếu Môn', 'poi-003', 40],
    'quest-204': ['Khu Thái Học', 'poi-004', 50],
    'quest-211': ['Điện Kính Thiên', 'poi-011'],
    'quest-212': ['Cột cờ Hà Nội', 'poi-012'],
    'quest-213': ['Hậu Lâu', 'poi-013'],
    'quest-221': ['Chùa Một Cột', 'poi-021'],
    'quest-222': ['Tháp đá', 'poi-022']
  };
  var CONTENT_NAMES = {
    'cnt-001-secret-audio': 'Audio bí mật: Khuê Văn Các',
    'cnt-002-audio-bia-tien-si': 'Audio: 82 bia Tiến sĩ',
    'cnt-003-anh-van-mieu-xua': 'Ảnh tư liệu: Văn Miếu xưa',
    'cnt-004-audio-khu-thai-hoc': 'Audio: Khu Thái Học',
    'cnt-101-chung-nhan-van-mieu': 'Chứng nhận hoàn thành tour Văn Miếu',
    'cnt-011-audio-dien-kinh-thien': 'Audio: Điện Kính Thiên',
    'cnt-012-anh-cot-co-ha-noi': 'Ảnh tư liệu: Cột cờ Hà Nội',
    'cnt-013-audio-hau-lau': 'Audio: Hậu Lâu',
    'cnt-102-chung-nhan-hoang-thanh': 'Chứng nhận hoàn thành tour Hoàng thành',
    'cnt-021-audio-chua-mot-cot': 'Audio: Chùa Một Cột',
    'cnt-022-anh-thap-da': 'Ảnh tư liệu: Tháp đá',
    'cnt-103-chung-nhan-chua-mot-cot': 'Chứng nhận hoàn thành tour Chùa Một Cột'
  };
  var STATUS_LABEL = {
    NOT_STARTED: 'Chưa bắt đầu',
    IN_PROGRESS: 'Đang thực hiện',
    COMPLETED: 'Đã hoàn thành'
  };

  var state = { userId: 'usr-888', tours: [], currentTourId: null, historyPage: 0, historyHasMore: false };

  var $ = function (id) { return document.getElementById(id); };

  function showError(message) {
    var box = $('errorBox');
    if (!message) { box.classList.add('hidden'); box.textContent = ''; return; }
    box.textContent = message;
    box.classList.remove('hidden');
  }

  function headers() {
    return { 'X-User-Id': state.userId, 'Content-Type': 'application/json' };
  }

  var requests = new AbortController();

  function clearTour() {
    requests.abort();
    requests = new AbortController();
    state.currentTourId = null;
    state.historyPage = 0;
    state.historyHasMore = false;
    $('tourSummary').classList.add('hidden');
    $('tourName').textContent = '';
    $('tourMeta').textContent = '';
    $('moreHistoryBtn').classList.add('hidden');
    $('moreHistoryBtn').disabled = false;
    $('questList').replaceChildren();
    $('unlockList').replaceChildren();
    $('historyList').replaceChildren();
    showError(null);
  }

  function api(path) {
    return fetch(API_BASE + path, { headers: headers(), signal: requests.signal }).then(function (resp) {
      return resp.json().then(function (body) {
        if (!resp.ok || body.success === false) {
          var msg = (body.error && body.error.message) || ('Lỗi HTTP ' + resp.status);
          throw new Error(msg);
        }
        return body.data;
      });
    });
  }

  function formatTime(iso) {
    if (!iso) return '';
    var d = new Date(iso);
    if (isNaN(d.getTime())) return iso;
    return d.toLocaleString('vi-VN', { day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit' });
  }

  function chipClass(status) {
    if (status === 'COMPLETED') return 'chip chip-done';
    if (status === 'IN_PROGRESS') return 'chip chip-progress';
    return 'chip chip-todo';
  }

  // ---- Tải danh sách tour ----
  function loadTours() {
    clearTour();
    $('tourSelect').replaceChildren(new Option('Đang tải danh sách tour…', ''));
    $('tourSelect').disabled = true;
    return api('/api/v1/progress/tours').then(function (tours) {
      state.tours = tours || [];
      var select = $('tourSelect');
      select.innerHTML = '';
      if (state.tours.length === 0) {
        select.innerHTML = '<option value="">Chưa tham gia tour nào</option>';
        $('questList').innerHTML = '<li class="empty">Chưa có tour nào</li>';
        return;
      }
      select.disabled = false;
      state.tours.forEach(function (t) {
        var opt = document.createElement('option');
        opt.value = t.tourId;
        opt.textContent = t.progressPercent + '% · ' + (TOUR_NAMES[t.tourId] || t.tourId);
        select.appendChild(opt);
      });
      selectTour(state.tours[0].tourId);
    }).catch(function (err) {
      if (err.name === 'AbortError') return;
      $('tourSelect').replaceChildren(new Option('Chưa tải được danh sách', ''));
      showError('Không tải được danh sách tour: ' + err.message);
    });
  }

  // ---- Chọn tour: chi tiết + nhiệm vụ + nội dung + lịch sử ----
  function selectTour(tourId) {
    clearTour();
    state.currentTourId = tourId;
    $('tourSelect').value = tourId;
    if (!tourId) return;
    api('/api/v1/progress/tours/' + encodeURIComponent(tourId)).then(function (detail) {
      renderTourSummary(detail);
      renderQuests(detail.quests || []);
    }).catch(function (err) {
      if (err.name === 'AbortError') return;
      showError('Không tải được chi tiết tour: ' + err.message);
    });
    loadUnlocked(tourId);
    loadHistory(tourId, 0, true);
  }

  function renderTourSummary(detail) {
    $('tourSummary').classList.remove('hidden');
    $('tourName').textContent = TOUR_NAMES[detail.tourId] || detail.tourId;
    $('tourMeta').textContent = 'Mã tour: ' + detail.tourId
      + (detail.startedAt ? ' · Bắt đầu: ' + formatTime(detail.startedAt) : '')
      + (detail.completedAt ? ' · Hoàn thành: ' + formatTime(detail.completedAt) : '');
    var chip = $('tourStatusChip');
    chip.textContent = STATUS_LABEL[detail.status] || detail.status;
    chip.className = chipClass(detail.status);
    $('progressFill').style.transform = 'scaleX(' + detail.progressPercent / 100 + ')';
    $('progressFill').parentElement.setAttribute('aria-valuenow', detail.progressPercent);
    $('progressText').textContent = detail.completedQuests + '/' + detail.totalQuests + ' nhiệm vụ';
    $('progressPercent').textContent = detail.progressPercent + '%';
  }

  function renderQuests(quests) {
    var list = $('questList');
    if (quests.length === 0) {
      list.innerHTML = '<li class="empty">Tour này chưa có nhiệm vụ nào được ghi nhận</li>';
      return;
    }
    list.innerHTML = '';
    quests.forEach(function (q) {
      var info = QUEST_NAMES[q.questId] || [q.questId, q.poiId || ''];
      var li = document.createElement('li');
      li.className = 'quest-item';
      var left = document.createElement('div');
      var name = document.createElement('div');
      name.className = 'quest-name';
      name.textContent = info[0];
      var sub = document.createElement('div');
      sub.className = 'quest-sub';
      var points = q.earnedPoints ? '+' + q.earnedPoints : info[2];
      sub.textContent = [info[1], points && points + ' điểm', formatTime(q.completedAt)]
        .filter(Boolean).join(' · ');
      left.appendChild(name);
      left.appendChild(sub);
      var chip = document.createElement('span');
      chip.className = chipClass(q.status);
      chip.textContent = STATUS_LABEL[q.status] || q.status;
      li.appendChild(left);
      li.appendChild(chip);
      list.appendChild(li);
    });
  }

  function loadUnlocked(tourId) {
    api('/api/v1/progress/unlocked-content?tourId=' + encodeURIComponent(tourId)).then(function (items) {
      var box = $('unlockList');
      if (!items || items.length === 0) {
        box.innerHTML = '<p class="empty">Hoàn thành nhiệm vụ để mở khóa nội dung của tour</p>';
        return;
      }
      box.innerHTML = '';
      items.forEach(function (u) {
        var card = document.createElement('div');
        card.className = 'unlock-card';
        var title = document.createElement('div');
        title.className = 'unlock-id';
        title.textContent = CONTENT_NAMES[u.contentId] || u.contentId;
        var meta = document.createElement('div');
        meta.className = 'unlock-meta';
        meta.textContent = 'Mã: ' + u.contentId + ' · Mở khóa: ' + formatTime(u.unlockedAt)
          + ' · ' + (u.source === 'TOUR_COMPLETED' ? 'Hoàn thành tour' : 'Hoàn thành nhiệm vụ');
        card.appendChild(title);
        card.appendChild(meta);
        box.appendChild(card);
      });
    }).catch(function (err) {
      if (err.name === 'AbortError') return;
      showError('Không tải được nội dung đã mở khóa: ' + err.message);
    });
  }

  function loadHistory(tourId, page, reset) {
    $('moreHistoryBtn').disabled = true;
    api('/api/v1/progress/history?tourId=' + encodeURIComponent(tourId) + '&page=' + page + '&size=20')
      .then(function (data) {
        var list = $('historyList');
        if (reset) list.innerHTML = '';
        var items = data.items || [];
        if (items.length === 0 && reset) {
          list.innerHTML = '<li class="empty">Chưa có sự kiện nào</li>';
        }
        items.forEach(function (h) {
          var li = document.createElement('li');
          li.className = 'history-item';
          var title = document.createElement('div');
          title.className = 'history-title';
          title.textContent = h.title;
          var detail = document.createElement('div');
          detail.className = 'history-detail';
          detail.textContent = h.detail || '';
          var time = document.createElement('div');
          time.className = 'history-time';
          time.textContent = formatTime(h.createdAt);
          li.appendChild(title);
          li.appendChild(detail);
          li.appendChild(time);
          list.appendChild(li);
        });
        state.historyPage = page;
        $('moreHistoryBtn').disabled = false;
        state.historyHasMore = data.page + 1 < data.totalPages;
        $('moreHistoryBtn').classList.toggle('hidden', !state.historyHasMore);
      }).catch(function (err) {
        if (err.name === 'AbortError') return;
        $('moreHistoryBtn').disabled = false;
        showError('Không tải được lịch sử: ' + err.message);
      });
  }

  // ---- Sự kiện ----
  $('userForm').addEventListener('submit', function (event) {
    event.preventDefault();
    var value = $('userIdInput').value.trim();
    if (!value) { showError('Nhập mã người dùng, ví dụ usr-888'); return; }
    state.userId = value;
    loadTours();
  });
  $('tourSelect').addEventListener('change', function (e) { selectTour(e.target.value); });
  $('moreHistoryBtn').addEventListener('click', function () {
    showError(null);
    loadHistory(state.currentTourId, state.historyPage + 1, false);
  });

  // Tải lần đầu với user mặc định usr-888 (dữ liệu demo trong data.sql).
  loadTours();
})();
