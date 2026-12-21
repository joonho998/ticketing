/**
 * 좌석 배치도 화면 (seats.html)
 * GET /performances/{id}/seats 를 호출해 좌석을 열(A, B, ...) 단위로 그리고,
 * 등급별 색상과 상태(선점/예매 좌석은 비활성)를 표시한다.
 * 회차는 주소의 performanceId 파라미터로 지정한다. (없으면 1)
 */
(function () {
    var STATUS_LABEL = { AVAILABLE: '예매 가능', HELD: '선점됨', RESERVED: '예매됨' };

    var performanceId = readPerformanceId();
    var apiPath = '/performances/' + performanceId + '/seats';
    var selectedSeatId = null;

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

    function formatPrice(price) {
        return price.toLocaleString('ko-KR') + '원';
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
                btn.title = seat.seatNo + ' · ' + seat.grade + ' · ' + formatPrice(seat.price) +
                    ' · ' + (STATUS_LABEL[seat.status] || seat.status);
                btn.disabled = seat.status !== 'AVAILABLE';
                if (seat.seatId === selectedSeatId) btn.classList.add('selected');
                btn.addEventListener('click', function () { selectSeat(seat, btn); });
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
            item.appendChild(document.createTextNode(seat.grade + ' ' + formatPrice(seat.price)));
            legend.appendChild(item);
        });

        var unavailable = el('span', 'legend-item');
        unavailable.appendChild(el('span', 'legend-swatch unavailable'));
        unavailable.appendChild(document.createTextNode('선점됨 / 예매됨'));
        legend.appendChild(unavailable);
    }

    function selectSeat(seat, btn) {
        var prev = document.querySelector('.seat.selected');
        if (prev) prev.classList.remove('selected');

        if (selectedSeatId === seat.seatId) {
            // 같은 좌석을 다시 누르면 선택 해제
            selectedSeatId = null;
            document.getElementById('selectedSeat').textContent = '없음';
            return;
        }

        selectedSeatId = seat.seatId;
        btn.classList.add('selected');
        document.getElementById('selectedSeat').textContent =
            seat.seatNo + ' (' + seat.grade + ', ' + formatPrice(seat.price) + ')';
    }

    function clearSelectionIfUnavailable(seats) {
        if (selectedSeatId === null) return;
        var stillAvailable = seats.some(function (s) {
            return s.seatId === selectedSeatId && s.status === 'AVAILABLE';
        });
        if (!stillAvailable) {
            selectedSeatId = null;
            document.getElementById('selectedSeat').textContent = '없음';
        }
    }

    function load() {
        showError('');
        fetch(apiPath, { cache: 'no-store' })
            .then(function (res) {
                return res.json().then(function (body) {
                    if (!res.ok) {
                        // 서버 공통 오류 응답 { code, message }. 이 메시지만 화면에 그대로 노출한다.
                        var apiError = new Error(body && body.message ? body.message : '좌석 정보를 가져오지 못했습니다.');
                        apiError.isApiError = true;
                        throw apiError;
                    }
                    return body;
                });
            })
            .then(function (data) {
                renderSummary(data);
                clearSelectionIfUnavailable(data.seats);
                renderSeatMap(data.seats);
                renderLegend(data.seats);
            })
            .catch(function (e) {
                document.getElementById('concertTitle').textContent = '좌석 정보를 불러오지 못했습니다';
                // 네트워크 실패(앱 미실행)나 JSON이 아닌 응답은 브라우저 내부 메시지 대신 안내 문구 표시
                showError(e.isApiError ? e.message : '좌석 정보를 가져오지 못했습니다. 애플리케이션이 실행 중인지 확인하세요.');
            });
    }

    document.getElementById('apiPath').textContent = apiPath;
    document.getElementById('refreshBtn').addEventListener('click', load);
    load();
})();
