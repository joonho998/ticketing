/**
 * 화면 공통: 사용자 번호와 API 호출 도우미. 다른 화면 스크립트보다 먼저 불러온다.
 *
 * 사용자 번호: 로그인이 없는 1단계의 임시 식별자. 브라우저마다 임의 번호를 만들어 localStorage에 저장하고
 * 모든 요청의 X-User-Id 헤더로 보낸다. 다른 브라우저나 시크릿 창은 다른 사용자가 된다.
 * WARNING: 누구나 값을 바꿔 보낼 수 있다. 3단계(인증)에서 로그인 정보로 대체해야 한다.
 */
window.TicketingApi = (function () {
    var USER_KEY = 'ticketing.userId';

    function loadUserId() {
        try {
            var saved = window.localStorage.getItem(USER_KEY);
            if (/^[1-9]\d{0,8}$/.test(saved || '')) return saved;
            var created = String(100000 + Math.floor(Math.random() * 900000));   // 6자리
            window.localStorage.setItem(USER_KEY, created);
            return created;
        } catch (e) {
            // localStorage를 쓸 수 없는 환경: 이 페이지에서만 쓰는 임시 번호
            return String(100000 + Math.floor(Math.random() * 900000));
        }
    }

    var userId = loadUserId();

    /**
     * JSON API 호출. 성공하면 응답 본문, 실패하면 Error를 던진다.
     * - 서버 공통 오류 응답 { code, message }: error.isApiError = true, error.code, error.message
     * - 네트워크 실패나 JSON이 아닌 응답: isApiError 없음 (화면은 안내 문구로 대체)
     */
    function request(method, path, body) {
        var options = {
            method: method,
            cache: 'no-store',
            headers: { 'X-User-Id': userId }
        };
        if (body !== undefined) {
            options.headers['Content-Type'] = 'application/json';
            options.body = JSON.stringify(body);
        }
        return fetch(path, options).then(function (res) {
            if (res.status === 204) return null;   // 본문 없음 (예: 결제 대기 중인 예매 없음)
            return res.json().then(function (data) {
                if (!res.ok) {
                    var apiError = new Error(data && data.message ? data.message : '요청을 처리하지 못했습니다.');
                    apiError.isApiError = true;
                    apiError.code = data && data.code;
                    throw apiError;
                }
                return data;
            });
        });
    }

    /** 오류를 화면에 보여 줄 문구로 변환 */
    function errorMessage(error, fallback) {
        return error && error.isApiError ? error.message
            : (fallback || '서버에 연결하지 못했습니다. 애플리케이션이 실행 중인지 확인하세요.');
    }

    /** 헤더에 사용자 번호 표시 (요소가 있을 때만) */
    function renderUserBadge() {
        var badge = document.getElementById('userBadge');
        if (badge) badge.textContent = '사용자 #' + userId;
    }

    function formatPrice(price) {
        return price.toLocaleString('ko-KR') + '원';
    }

    renderUserBadge();

    return {
        userId: userId,
        get: function (path) { return request('GET', path); },
        post: function (path, body) { return request('POST', path, body); },
        errorMessage: errorMessage,
        formatPrice: formatPrice
    };
})();
