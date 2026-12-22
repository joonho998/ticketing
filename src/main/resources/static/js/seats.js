/**
 * 좌석 배치도 화면 (seats.html)
 * GET /performances/{id}/seats 를 호출해 좌석을 열(A, B, ...) 단위로 그리고,
 * 등급별 색상과 상태(선점/예매 좌석은 비활성)를 표시한다.
 * 최대 4석을 클릭 또는 드래그로 선택하고, [예매하기]로 선점한 뒤 결제 대기 화면으로 이동한다.
 * 회차는 주소의 performanceId 파라미터로 지정한다. (없으면 1)
 * 공통 도우미: api.js (TicketingApi)
 */
(function () {
    var api = window.TicketingApi;
    var MAX_SEATS = 4;
    var STATUS_LABEL = { AVAILABLE: '예매 가능', HELD: '선점됨', RESERVED: '예매됨' };

    var performanceId = readPerformanceId();
    var apiPath = '/performances/' + performanceId + '/seats';

    var seatsById = {};     // 마지막으로 불러온 좌석 (seatId → seat)
    var selected = {};      // 선택한 좌석 (seatId → seat)
    var activeHold = null;  // 이 회차에서 내가 결제 대기 중인 예매 (없으면 null)
    var mySeatIds = {};     // 내가 선점 중인 좌석 id (다시 고를 수 있음)
    var activeTimer = null;

    // 드래그 상태: 마우스를 누른 좌석이 미선택이면 'add', 선택된 좌석이면 'remove'
    var dragMode = null;
    // 마지막으로 누른 포인터 종류(mouse/pen/touch). 마우스 클릭을 click 이벤트에서 한 번 더 처리하지 않기 위해 사용
    var lastPointerType = null;
    var holding = false;

    function readPerformanceId() {
        var raw = new URLSearchParams(window.location.search).get('performanceId');
        // 양의 정수가 아니면 기본값 1 (잘못된 값으로 API를 호출하지 않도록)
        return /^[1-9]\d*$/.test(raw || '') ? raw : '1';
    }

    function el(tag, className, text) {
        var node = document.createElement(tag);
        if (className) node.className = className;
        if (text !== undefined) node.textContent = text;
        return node;
    }

    function formatDateTime(isoText) {
        // "2027-01-15T19:00:00" -> "2027-01-15 19:00"
        return isoText ? isoText.replace('T', ' ').substring(0, 16) : '';
    }

    function showError(message) {
        var box = document.getElementById('errorBox');
        box.textContent = message;
        box.style.display = message ? 'block' : 'none';
    }

    /** 고를 수 있는 좌석: 빈 좌석, 또는 내가 선점 중인 좌석 (다시 예매하면 기존 선점이 취소되고 새로 잡힘) */
    function isSelectable(seat) {
        return seat.status === 'AVAILABLE' || (seat.status === 'HELD' && !!mySeatIds[seat.seatId]);
    }

    function setNote(message) {
        document.getElementById('selectionNote').textContent = message || '';
    }

    function renderSummary(data) {
        document.getElementById('concertTitle').textContent = data.concertTitle;
        document.getElementById('performanceMeta').textContent =
            data.venue + ' · ' + formatDateTime(data.startAt) + ' · 회차 ' + data.performanceId;
        document.getElementById('remaining').textContent =
            '잔여 ' + data.availableSeats + ' / ' + data.totalSeats + '석';
    }

    /** 좌석 번호 "A-3"의 열 문자(A) 기준으로 묶는다. 응답 순서(id 오름차순)를 유지한다. */
    function groupByRow(seats) {
        var rows = [];
        var index = {};
        seats.forEach(function (seat) {
            var row = seat.seatNo.split('-')[0];
            if (!(row in index)) {
                index[row] = rows.length;
                rows.push({ row: row, seats: [] });
            }
            rows[index[row]].seats.push(seat);
        });
        return rows;
    }

    function renderSeatMap(seats) {
        var map = document.getElementById('seatMap');
        map.textContent = '';

        groupByRow(seats).forEach(function (group) {
            var rowEl = el('div', 'seat-row');
            rowEl.appendChild(el('span', 'row-label', group.row));

            group.seats.forEach(function (seat) {
                var number = seat.seatNo.split('-')[1];
                var btn = el('button', 'seat grade-' + seat.grade, number);
                btn.type = 'button';
                btn.dataset.seatId = String(seat.seatId);
                btn.title = seat.seatNo + ' · ' + seat.grade + ' · ' + api.formatPrice(seat.price) +
                    ' · ' + (STATUS_LABEL[seat.status] || seat.status);
                btn.disabled = !isSelectable(seat);
                if (mySeatIds[seat.seatId]) {
                    btn.classList.add('mine');
                    btn.title += ' (내 선점)';
                }
                if (selected[seat.seatId]) btn.classList.add('selected');
                rowEl.appendChild(btn);
            });

            map.appendChild(rowEl);
        });
    }

    function renderLegend(seats) {
        var legend = document.getElementById('legend');
        legend.textContent = '';

        // 응답에 있는 등급과 가격으로 범례 구성 (등급 등장 순서 유지)
        var seen = {};
        seats.forEach(function (seat) {
            if (seen[seat.grade]) return;
            seen[seat.grade] = true;
            var item = el('span', 'legend-item');
            item.appendChild(el('span', 'legend-swatch grade-' + seat.grade));
            item.appendChild(document.createTextNode(seat.grade + ' ' + api.formatPrice(seat.price)));
            legend.appendChild(item);
        });

        var unavailable = el('span', 'legend-item');
        unavailable.appendChild(el('span', 'legend-swatch unavailable'));
        unavailable.appendChild(document.createTextNode('선점됨 / 예매됨'));
        legend.appendChild(unavailable);

        if (activeHold) {
            var mine = el('span', 'legend-item');
            mine.appendChild(el('span', 'legend-swatch mine'));
            mine.appendChild(document.createTextNode('내 선점'));
            legend.appendChild(mine);
        }
    }

    // ---------- 선택 ----------

    function selectedList() {
        return Object.keys(selected)
            .map(function (id) { return selected[id]; })
            .sort(function (a, b) { return a.seatId - b.seatId; });
    }

    function renderSelection() {
        var list = selectedList();
        var total = list.reduce(function (sum, s) { return sum + s.price; }, 0);
        document.getElementById('selectedCount').textContent = String(list.length);
        document.getElementById('selectedSeats').textContent = list.length
            ? list.map(function (s) { return s.seatNo; }).join(', ')
            : '없음';
        document.getElementById('selectedTotal').textContent = api.formatPrice(total);
        document.getElementById('holdBtn').disabled = holding || list.length === 0;
    }

    /**
     * 좌석 하나에 추가/해제를 적용한다.
     * @return 4석이 차서 추가하지 못했으면 false
     */
    function applyToSeat(btn, mode) {
        var seat = seatsById[btn.dataset.seatId];
        if (!seat || !isSelectable(seat)) return true;   // 남이 선점/예매한 좌석은 건너뜀

        var isSelected = !!selected[seat.seatId];
        if (mode === 'add' && !isSelected) {
            if (selectedList().length >= MAX_SEATS) {
                setNote('최대 ' + MAX_SEATS + '석까지 선택할 수 있습니다.');
                return false;
            }
            selected[seat.seatId] = seat;
            btn.classList.add('selected');
        } else if (mode === 'remove' && isSelected) {
            delete selected[seat.seatId];
            btn.classList.remove('selected');
        }
        return true;
    }

    function toggleSeat(btn) {
        var seat = seatsById[btn.dataset.seatId];
        if (!seat) return;
        setNote('');
        applyToSeat(btn, selected[seat.seatId] ? 'remove' : 'add');
        renderSelection();
    }

    function seatButtonFrom(target) {
        var btn = target && target.closest ? target.closest('.seat') : null;
        return btn && !btn.disabled ? btn : null;
    }

    function clearSelection() {
        selected = {};
        document.querySelectorAll('.seat.selected').forEach(function (b) { b.classList.remove('selected'); });
        setNote('');
        renderSelection();
    }

    /** 다시 불러온 좌석 기준으로, 그 사이 다른 사람이 선점한 좌석은 선택에서 뺀다 */
    function dropUnavailableSelections() {
        var dropped = false;
        Object.keys(selected).forEach(function (id) {
            var latest = seatsById[id];
            if (!latest || !isSelectable(latest)) {
                delete selected[id];
                dropped = true;
            } else {
                selected[id] = latest;
            }
        });
        return dropped;
    }

    // ---------- 드래그 (마우스/펜) ----------
    // 터치는 드래그가 화면 스크롤과 겹치므로 pointerdown에서 처리하지 않고 click(탭)으로만 선택한다.

    function onPointerDown(e) {
        lastPointerType = e.pointerType;
        if (e.pointerType === 'touch' || e.button !== 0) return;
        var btn = seatButtonFrom(e.target);
        if (!btn) return;
        e.preventDefault();   // 드래그 중 글자 선택 방지

        var seat = seatsById[btn.dataset.seatId];
        dragMode = selected[seat.seatId] ? 'remove' : 'add';
        setNote('');
        applyToSeat(btn, dragMode);
        renderSelection();
    }

    function onPointerOver(e) {
        if (!dragMode) return;
        // 버튼을 뗀 이벤트를 놓친 경우(창 밖에서 뗌 등) 드래그 종료
        if ((e.buttons & 1) === 0) {
            dragMode = null;
            return;
        }
        var btn = seatButtonFrom(e.target);
        if (!btn) return;
        applyToSeat(btn, dragMode);
        renderSelection();
    }

    function endDrag() {
        dragMode = null;
    }

    function onClick(e) {
        var btn = seatButtonFrom(e.target);
        if (!btn) return;
        // 마우스/펜 클릭은 pointerdown에서 이미 처리함.
        // 키보드(Enter/Space)로 누른 click은 detail이 0이라 여기서 처리된다.
        if (e.detail > 0 && lastPointerType !== 'touch') return;
        toggleSeat(btn);   // 터치 탭, 키보드
    }

    // ---------- 예매하기 ----------

    function hold() {
        var seatIds = selectedList().map(function (s) { return s.seatId; });
        if (!seatIds.length || holding) return;

        holding = true;
        renderSelection();
        showError('');
        setNote('좌석을 선점하는 중...');

        api.post('/performances/' + performanceId + '/holds', { seatIds: seatIds })
            .then(function (reservation) {
                window.location.href = '/reservation.html?reservationId=' +
                    encodeURIComponent(reservation.reservationId);
            })
            .catch(function (e) {
                holding = false;
                setNote('');
                showError(api.errorMessage(e));
                // 다른 사람이 먼저 선점한 경우 등: 최신 좌석 상태로 다시 그림
                load();
            });
    }

    // ---------- 결제 대기 중인 내 예매 ----------

    function formatRemaining(seconds) {
        var m = Math.floor(seconds / 60);
        var s = seconds % 60;
        return (m < 10 ? '0' : '') + m + ':' + (s < 10 ? '0' : '') + s;
    }

    function stopActiveTimer() {
        if (activeTimer) window.clearInterval(activeTimer);
        activeTimer = null;
    }

    /** 안내 영역 표시. 남은 시간은 서버가 준 remainingSeconds 기준으로 센다 */
    function renderActiveHold() {
        var box = document.getElementById('activeHold');
        stopActiveTimer();
        if (!activeHold || activeHold.remainingSeconds <= 0) {
            box.classList.remove('show');
            return;
        }
        document.getElementById('activeHoldSeats').textContent =
            activeHold.seats.map(function (s) { return s.seatNo; }).join(', ') +
            ' · ' + api.formatPrice(activeHold.totalPrice);
        document.getElementById('activeHoldContinue').href =
            '/reservation.html?reservationId=' + encodeURIComponent(activeHold.reservationId);
        box.classList.add('show');

        var deadline = Date.now() + activeHold.remainingSeconds * 1000;
        var tick = function () {
            var left = Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
            document.getElementById('activeHoldTime').textContent = formatRemaining(left);
            if (left === 0) {
                // 시간 초과: 안내를 닫고 좌석을 다시 불러옴 (스케줄러가 곧 좌석을 반환).
                // 서버는 남은 초를 내림해서 주므로 화면이 1초 미만 먼저 0이 될 수 있다.
                // 바로 다시 부르면 서버는 아직 "시간 남음"으로 답할 수 있어 잠시 뒤에 부른다.
                stopActiveTimer();
                box.classList.remove('show');
                window.setTimeout(load, 1500);
            }
        };
        tick();
        activeTimer = window.setInterval(tick, 1000);
    }

    function cancelActiveHold() {
        if (!activeHold) return;
        if (!window.confirm('결제 대기 중인 예매를 취소할까요? 잡아 둔 좌석이 반환됩니다.')) return;
        showError('');
        api.post('/reservations/' + activeHold.reservationId + '/cancel')
            .catch(function (e) {
                // 이미 만료/처리된 경우 등: 오류를 보여 주고 최신 상태로 다시 그림
                showError(api.errorMessage(e));
            })
            .then(load);
    }

    // ---------- 불러오기 ----------

    function load() {
        // 좌석과 내 결제 대기 예매를 함께 불러온다. 내 예매 조회가 실패해도 좌석 화면은 그린다.
        var activeRequest = api.get('/performances/' + performanceId + '/reservations/active')
            .catch(function () { return null; });

        Promise.all([api.get(apiPath), activeRequest])
            .then(function (results) {
                var data = results[0];
                activeHold = results[1];
                mySeatIds = {};
                if (activeHold) {
                    activeHold.seats.forEach(function (s) { mySeatIds[s.seatId] = true; });
                }
                renderActiveHold();

                seatsById = {};
                data.seats.forEach(function (s) { seatsById[s.seatId] = s; });
                if (dropUnavailableSelections()) {
                    setNote('다른 사용자가 선점한 좌석은 선택에서 제외했습니다.');
                }
                renderSummary(data);
                renderSeatMap(data.seats);
                renderLegend(data.seats);
                renderSelection();
            })
            .catch(function (e) {
                document.getElementById('concertTitle').textContent = '좌석 정보를 불러오지 못했습니다';
                showError(api.errorMessage(e, '좌석 정보를 가져오지 못했습니다. 애플리케이션이 실행 중인지 확인하세요.'));
            });
    }

    var map = document.getElementById('seatMap');
    map.addEventListener('pointerdown', onPointerDown);
    map.addEventListener('pointerover', onPointerOver);
    map.addEventListener('click', onClick);
    window.addEventListener('pointerup', endDrag);
    window.addEventListener('pointercancel', endDrag);

    document.getElementById('apiPath').textContent = apiPath;
    document.getElementById('refreshBtn').addEventListener('click', function () {
        showError('');
        load();
    });
    document.getElementById('clearBtn').addEventListener('click', clearSelection);
    document.getElementById('holdBtn').addEventListener('click', hold);
    document.getElementById('activeHoldCancelBtn').addEventListener('click', cancelActiveHold);
    load();
})();
