/**
 * 결제 대기 화면 (reservation.html?reservationId=N)
 * GET /reservations/{id} 로 선점한 좌석과 남은 시간을 보여 주고,
 * [결제하기] → POST /reservations/{id}/confirm, [취소] → POST /reservations/{id}/cancel
 * 공통 도우미: api.js (TicketingApi)
 */
(function () {
    var api = window.TicketingApi;
    var STATUS = {
        HELD: { label: '결제 대기', badge: '' },
        CONFIRMED: { label: '예매 완료', badge: 'up' },
        CANCELLED: { label: '취소됨', badge: 'down' },
        EXPIRED: { label: '시간 초과', badge: 'down' }
    };

    var reservationId = readReservationId();
    var deadline = null;     // 브라우저 시각(ms) 기준 만료 시점
    var timer = null;
    var busy = false;
    var performanceId = null;  // 좌석 배치도로 돌아갈 때 사용

    function readReservationId() {
        var raw = new URLSearchParams(window.location.search).get('reservationId');
        return /^[1-9]\d*$/.test(raw || '') ? raw : null;
    }

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function showError(message) {
        var box = document.getElementById('errorBox');
        box.textContent = message || '';
        box.style.display = message ? 'block' : 'none';
    }

    function showMessage(message) {
        var box = document.getElementById('messageBox');
        box.textContent = message || '';
        box.style.display = message ? 'block' : 'none';
    }

    function setButtons(enabled) {
        document.getElementById('confirmBtn').disabled = !enabled;
        document.getElementById('cancelBtn').disabled = !enabled;
        document.getElementById('reselectBtn').disabled = !enabled;
    }

    /** 결제 대기 중에는 [좌석 다시 선택]을 쓰도록 단순 링크를 숨긴다 (링크로 나가면 선점이 남음) */
    function showBackLink(visible) {
        document.getElementById('backLink').style.display = visible ? '' : 'none';
    }

    function seatsUrl() {
        return '/seats.html' + (performanceId ? '?performanceId=' + encodeURIComponent(performanceId) : '');
    }

    function formatRemaining(seconds) {
        var m = Math.floor(seconds / 60);
        var s = seconds % 60;
        return (m < 10 ? '0' : '') + m + ':' + (s < 10 ? '0' : '') + s;
    }

    // ---------- 카운트다운 ----------
    // 서버가 준 남은 초(remainingSeconds)로 시작한다. 브라우저 시계로 expiresAt을 직접 계산하지 않는다.

    function startCountdown(remainingSeconds) {
        stopCountdown();
        deadline = Date.now() + remainingSeconds * 1000;
        tick();
        timer = window.setInterval(tick, 250);
    }

    function stopCountdown() {
        if (timer) window.clearInterval(timer);
        timer = null;
    }

    function tick() {
        var left = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
        var countdown = document.getElementById('countdown');
        countdown.textContent = formatRemaining(left);
        countdown.classList.toggle('urgent', left <= 60);
        if (left === 0) {
            stopCountdown();
            setButtons(false);
            showBackLink(true);
            showMessage('결제 시간이 지났습니다. 좌석은 잠시 후 다른 사용자에게 반환됩니다.');
        }
    }

    // ---------- 화면 그리기 ----------

    function render(r) {
        var status = STATUS[r.status] || { label: r.status, badge: '' };

        document.getElementById('title').textContent = '예매 #' + r.reservationId;
        document.getElementById('reservationMeta').textContent =
            '좌석 ' + r.seats.length + '석 · 회차 ' + r.performanceId;

        var badge = document.getElementById('statusBadge');
        badge.textContent = status.label;
        badge.className = 'badge' + (status.badge ? ' ' + status.badge : '');

        var rows = document.getElementById('seatRows');
        rows.textContent = '';
        r.seats.forEach(function (seat) {
            var tr = el('tr');
            tr.appendChild(el('td', null, seat.seatNo));
            tr.appendChild(el('td', null, seat.grade));
            tr.appendChild(el('td', 'price', api.formatPrice(seat.price)));
            rows.appendChild(tr);
        });
        document.getElementById('totalPrice').textContent = api.formatPrice(r.totalPrice);

        performanceId = r.performanceId;
        document.getElementById('backLink').href = seatsUrl();

        var held = r.status === 'HELD';
        document.getElementById('countdownBox').style.display = held ? '' : 'none';
        document.getElementById('actions').style.display = held ? '' : 'none';
        showBackLink(!held || r.remainingSeconds <= 0);

        if (held) {
            showMessage('');
            setButtons(r.remainingSeconds > 0);
            startCountdown(r.remainingSeconds);
        } else {
            stopCountdown();
            if (r.status === 'CONFIRMED') showMessage('예매가 완료되었습니다.');
            else if (r.status === 'CANCELLED') showMessage('예매를 취소했습니다. 좌석이 반환되었습니다.');
            else if (r.status === 'EXPIRED') showMessage('결제 시간이 지나 예매가 취소되었습니다.');
        }
    }

    // ---------- 동작 ----------

    function load() {
        return api.get('/reservations/' + reservationId)
            .then(render)
            .catch(function (e) {
                document.getElementById('title').textContent = '예매 정보를 불러오지 못했습니다';
                document.getElementById('countdownBox').style.display = 'none';
                document.getElementById('actions').style.display = 'none';
                showError(api.errorMessage(e));
            });
    }

    function act(action) {
        if (busy) return;
        busy = true;
        setButtons(false);
        showError('');

        api.post('/reservations/' + reservationId + '/' + action)
            .then(render)
            .catch(function (e) {
                showError(api.errorMessage(e));
                // 시간 초과, 이미 처리됨 등: 서버의 현재 상태로 다시 그림
                return load();
            })
            .then(function () { busy = false; });
    }

    /** 선점을 취소하고 좌석 배치도로 이동. 이미 만료/처리된 예매면(서버 오류 응답) 그대로 이동한다 */
    function reselect() {
        if (busy) return;
        busy = true;
        setButtons(false);
        showError('');
        api.post('/reservations/' + reservationId + '/cancel')
            .then(function () { window.location.href = seatsUrl(); })
            .catch(function (e) {
                if (e.isApiError) {
                    window.location.href = seatsUrl();
                    return;
                }
                busy = false;
                setButtons(true);
                showError(api.errorMessage(e));
            });
    }

    document.getElementById('reselectBtn').addEventListener('click', reselect);
    document.getElementById('confirmBtn').addEventListener('click', function () { act('confirm'); });
    document.getElementById('cancelBtn').addEventListener('click', function () {
        if (window.confirm('예매를 취소할까요? 선택한 좌석이 반환됩니다.')) act('cancel');
    });

    if (reservationId) {
        load();
    } else {
        document.getElementById('title').textContent = '예매 번호가 없습니다';
        document.getElementById('countdownBox').style.display = 'none';
        document.getElementById('actions').style.display = 'none';
        showError('좌석 배치도에서 좌석을 선택해 예매해 주세요.');
    }
})();
