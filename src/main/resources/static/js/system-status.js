/**
 * 시스템 상태 화면 (index.html)
 * /actuator/health 를 호출해 Application, MySQL, Redis 상태를 카드에 표시한다.
 */
(function () {
    var LABEL = { UP: '정상', DOWN: '장애', OUT_OF_SERVICE: '중지', UNKNOWN: '알 수 없음' };

    function setBadge(id, status) {
        var el = document.getElementById(id);
        el.textContent = LABEL[status] || status || '알 수 없음';
        el.className = 'badge' + (status === 'UP' ? ' up' : (status === 'DOWN' || status === 'OUT_OF_SERVICE' ? ' down' : ''));
    }

    function setText(id, text) {
        document.getElementById(id).textContent = text;
    }

    function showError(message) {
        var box = document.getElementById('errorBox');
        box.textContent = message;
        box.style.display = message ? 'block' : 'none';
    }

    function describe(component) {
        if (!component) return '정보 없음';
        var d = component.details || {};
        if (d.error) return d.error;
        var parts = [];
        if (d.database) parts.push(d.database);
        if (d.version) parts.push('version ' + d.version);
        return parts.length ? parts.join(' · ') : '-';
    }

    function render(health) {
        var c = health.components || {};
        setBadge('appBadge', health.status);
        setText('appDetail', 'Spring Boot · 전체 상태 ' + health.status);
        setBadge('dbBadge', c.db && c.db.status);
        setText('dbDetail', describe(c.db));
        setBadge('redisBadge', c.redis && c.redis.status);
        setText('redisDetail', describe(c.redis));
    }

    function load() {
        setText('checkedAt', '확인 중...');
        // 구성 요소 중 하나라도 DOWN이면 HTTP 503이지만 본문은 동일한 JSON이므로 상태 코드와 무관하게 파싱
        fetch('/actuator/health', { cache: 'no-store' })
            .then(function (res) { return res.json(); })
            .then(function (health) {
                render(health);
                showError(health.status === 'UP' ? '' : '일부 구성 요소에 장애가 있습니다. docker compose 상태를 확인하세요.');
            })
            .catch(function () {
                ['appBadge', 'dbBadge', 'redisBadge'].forEach(function (id) { setBadge(id, 'UNKNOWN'); });
                showError('상태 정보를 가져오지 못했습니다. 애플리케이션이 실행 중인지 확인하세요.');
            })
            .then(function () {
                setText('checkedAt', '마지막 확인 ' + new Date().toLocaleTimeString('ko-KR'));
            });
    }

    document.getElementById('refreshBtn').addEventListener('click', load);
    load();
})();
