const form = document.getElementById('law-chat');
const messages = document.getElementById('law-messages');
const status = document.getElementById('law-chat-status');
const reset = document.getElementById('law-chat-reset');
const input = document.getElementById('law-question');
const send = form.querySelector('button[type="submit"],button:not([type])');
let conversation = [];
let scope = '';
const welcome = document.getElementById('law-chat-welcome');
const history = document.getElementById('law-chat-history');
const historyEmpty = document.getElementById('law-history-empty');
const saveButton = document.getElementById('law-chat-save');
const deleteButton = document.getElementById('law-chat-delete');
const sessionField = document.getElementById('law-session-id');
const savedList = document.getElementById('law-saved-chats');
const savedEmpty = document.getElementById('law-saved-empty');
const notebook = document.getElementById('law-notebook');
const turns = [];
let messageId = 0;
let dirty = false;
function updateWelcome() {
    if (welcome) welcome.hidden = messages.childElementCount > 0 || !!document.querySelector('.initial-answer');
    if (historyEmpty) historyEmpty.hidden = history.childElementCount > 0;
}
function clearMessages() {
    messages.replaceChildren();
    history?.replaceChildren();
    document.querySelector('.initial-answer')?.remove();
    updateWelcome();
}
document.querySelectorAll('[data-chat-prompt], [data-document-prompt]').forEach(button => button.addEventListener('click', () => {
    const prompt = button.dataset.documentPrompt;
    if (prompt && !form.querySelector('input[name="documents"]')?.files?.length) {
        status.textContent = '먼저 PDF를 첨부해 주세요.';
        form.querySelector('input[name="documents"]')?.focus();
        return;
    }
    input.value = prompt || button.dataset.chatPrompt;
    status.textContent = prompt ? '문서 검토 질문을 채웠어요. 내용을 확인하고 보내 주세요.' : '';
    input.focus();
    input.scrollIntoView({block: 'nearest'});
}));
updateWelcome();
reset.hidden = false;
scope = (notebook?.value || '') + ':' + !!form.querySelector('input[name="consent"]')?.checked;

notebook?.addEventListener('change', () => {
    const oldNotebook = scope.split(':')[0];
    if (!oldNotebook && notebook.value) {
        scope = notebook.value + ':' + !!form.querySelector('input[name="consent"]')?.checked;
        status.textContent = '사건 노트를 선택했습니다. 현재 대화를 저장할 수 있습니다.';
        return;
    }
    if (dirty && !window.confirm('노트를 바꾸면 저장하지 않은 대화가 초기화됩니다. 계속할까요?')) {
        window.location.reload();
        return;
    }
    window.location.assign(notebook.value ? '/legal-ai?notebookId=' + encodeURIComponent(notebook.value) : '/legal-ai');
});

function message(label, text, user = false) {
    const card = document.createElement('article');
    card.className = user ? 'law-message law-message-user' : 'law-message';
    card.dataset.role = user ? '사용자' : 'AI';
    card.dataset.text = text;
    const heading = document.createElement('strong');
    heading.textContent = label;
    const body = document.createElement('p');
    body.textContent = text;
    card.append(heading, body);
    messages.append(card);
    updateWelcome();
    return card;
}

// 모델이 새로 만들어낸 사실 대신 사용자가 실제로 입력한 문장과 답변 속 확인 질문만 표시합니다.
function appendFactCheck(card, answer) {
    if (!answer.situationSummary) return;
    const panel = document.createElement('section');
    panel.className = 'fact-check-card';
    const title = document.createElement('strong');
    title.textContent = '말씀해 주신 내용';
    const summary = document.createElement('p');
    summary.textContent = answer.situationSummary;
    panel.append(title, summary);
    if (answer.followUpQuestion) {
        const followUp = document.createElement('p');
        const label = document.createElement('strong');
        label.textContent = '확인하면 좋을 점';
        const question = document.createElement('span');
        question.textContent = answer.followUpQuestion;
        followUp.append(label, question);
        panel.append(followUp);
    }
    card.append(panel);
}

// 답변의 [번호] 표기를 해당 출처 카드로 연결하고, 닫힌 출처 상자는 이동 전에 엽니다.
let citationTargetId = 0;
function linkCitations(card) {
    const body = card.querySelector('.pre') || card.querySelector(':scope > p');
    const sourceItems = [...card.querySelectorAll('.source-cards > li')];
    if (!body || !sourceItems.length) return;
    const targets = sourceItems.map(item => {
        if (!item.id) item.id = 'law-source-' + (++citationTargetId);
        return item.id;
    });
    const text = body.textContent || '';
    const pattern = /\[(\d+)\]/g;
    const fragment = document.createDocumentFragment();
    let previous = 0;
    for (const match of text.matchAll(pattern)) {
        const number = Number(match[1]);
        const target = targets[number - 1];
        if (!target) continue;
        fragment.append(document.createTextNode(text.slice(previous, match.index)));
        const citation = document.createElement('a');
        citation.className = 'inline-citation';
        citation.href = '#' + target;
        citation.textContent = match[0];
        citation.setAttribute('aria-label', '근거 자료 ' + number + '로 이동');
        citation.addEventListener('click', () => document.getElementById(target)?.closest('details')?.setAttribute('open', ''));
        fragment.append(citation);
        previous = match.index + match[0].length;
    }
    if (previous === 0) return;
    fragment.append(document.createTextNode(text.slice(previous)));
    body.replaceChildren(fragment);
}

// 로컬 실제 판례 검색 결과를 단순 출처와 구분하고, 검색에 걸린 단서를 보여줍니다.
function labelSimilarPrecedents(card, question = '') {
    for (const item of card.querySelectorAll('.source-cards > li')) {
        const link = item.querySelector('a');
        const sourceId = link?.dataset.id || '';
        if (!sourceId.startsWith('prec-') || sourceId.startsWith('prec-api-') || item.querySelector('.similar-case-label')) continue;
        const label = document.createElement('small');
        label.className = 'similar-case-label';
        label.textContent = '관련 실제 판례 후보';
        const disclaimer = document.createElement('small');
        disclaimer.className = 'similar-case-disclaimer';
        disclaimer.textContent = '검색어와 판시사항이 관련된 후보입니다. 사실관계나 결론이 같다는 뜻은 아닙니다.';
        item.insertBefore(disclaimer, item.children[1] || null);
        item.insertBefore(label, disclaimer);
        const terms = (link.dataset.keywords || '').split('|').filter(term => term && question.includes(term));
        if (terms.length) {
            const reason = document.createElement('small');
            reason.className = 'similar-case-reason';
            reason.textContent = '겹친 검색 단서 · ' + [...new Set(terms)].slice(0, 3).join(' · ');
            item.insertBefore(reason, disclaimer);
        }
    }
}

function bindFeedback(panel) {
    if (panel.dataset.feedbackBound) return;
    panel.dataset.feedbackBound = 'true';
    const helpful = panel.querySelector('[data-rating="helpful"]');
    const review = panel.querySelector('[data-rating="review"]');
    const reason = panel.querySelector('[data-feedback-reason]');
    const submit = panel.querySelector('[data-feedback-submit]');
    const statusLine = panel.querySelector('[data-feedback-status]');
    async function send(rating) {
        helpful.disabled = review.disabled = submit.disabled = true;
        const payload = new URLSearchParams({rating, reason: rating === 'review' ? reason.value : 'none', feedbackToken: panel.dataset.feedbackToken || ''});
        const csrf = form.querySelector('input[name="_csrf"]');
        if (csrf) payload.set('_csrf', csrf.value);
        try {
            const response = await fetch('/legal-ai/feedback', {method: 'POST', headers: {'Content-Type': 'application/x-www-form-urlencoded;charset=UTF-8'}, body: payload});
            if (!response.ok) throw new Error('feedback request failed');
            panel.replaceChildren(document.createTextNode('평가를 반영했어요. 고맙습니다.'));
        } catch {
            helpful.disabled = review.disabled = submit.disabled = false;
            statusLine.textContent = '평가를 보내지 못했어요. 잠시 후 다시 시도해 주세요.';
        }
    }
    helpful.addEventListener('click', () => send('helpful'));
    review.addEventListener('click', () => { reason.hidden = false; submit.hidden = false; review.disabled = true; });
    submit.addEventListener('click', () => send('review'));
}

function attachFeedback(card, token) {
    const panel = document.createElement('section');
    panel.className = 'answer-feedback';
    panel.setAttribute('aria-label', '답변 평가');
    panel.dataset.feedbackToken = token || '';
    const title = document.createElement('strong');
    title.textContent = '이 답변이 도움이 됐나요?';
    const helpful = document.createElement('button');
    helpful.type = 'button'; helpful.className = 'text-button'; helpful.dataset.rating = 'helpful'; helpful.textContent = '도움 됨';
    const review = document.createElement('button');
    review.type = 'button'; review.className = 'text-button'; review.dataset.rating = 'review'; review.textContent = '다시 확인 필요';
    const reason = document.createElement('select');
    reason.hidden = true; reason.dataset.feedbackReason = '';
    for (const [value, label] of [['source', '공식 근거가 부족하거나 맞지 않음'], ['accuracy', '내용의 정확성을 다시 확인하고 싶음'], ['clarity', '설명이 이해하기 어려움'], ['relevance', '질문과 답변이 잘 맞지 않음']]) {
        const option = document.createElement('option'); option.value = value; option.textContent = label; reason.append(option);
    }
    const submit = document.createElement('button');
    submit.type = 'button'; submit.className = 'text-button'; submit.textContent = '의견 보내기'; submit.hidden = true; submit.dataset.feedbackSubmit = '';
    const note = document.createElement('small');
    note.textContent = '평가만 집계하며 질문·답변 원문과 회원 정보는 저장하지 않습니다.';
    const statusLine = document.createElement('p'); statusLine.setAttribute('role', 'status'); statusLine.setAttribute('aria-live', 'polite'); statusLine.dataset.feedbackStatus = '';
    panel.append(title, helpful, review, reason, submit, note, statusLine);
    card.append(panel);
    bindFeedback(panel);
}

document.querySelectorAll('.answer-feedback').forEach(bindFeedback);

for (const card of messages.querySelectorAll('.law-message')) {
    const role = card.dataset.role;
    const text = card.dataset.text || '';
    const sources = [...card.querySelectorAll('.saved-chat-source')].map(link => ({
        id: link.dataset.id, title: link.dataset.title, url: link.dataset.url,
        checkedAt: link.dataset.checkedAt, text: link.parentElement.querySelector('p')?.textContent || ''
    }));
    turns.push({role, text, sources, situationSummary: card.dataset.situationSummary || '', followUpQuestion: card.dataset.followUpQuestion || ''});
    conversation.push({role, text});
    if (role === '사용자') {
        const item = document.createElement('li');
        const link = document.createElement('a');
        link.href = '#saved-turn-' + (++messageId);
        link.textContent = text;
        card.id = link.hash.slice(1);
        item.append(link);
        history?.append(item);
    }
}
document.querySelectorAll('.law-message:not(.law-message-user), .initial-answer').forEach(card => {
    const question = card.dataset.question || card.previousElementSibling?.dataset.text || (card.classList.contains('initial-answer') ? input.value : '');
    labelSimilarPrecedents(card, question);
    linkCitations(card);
});
conversation = conversation.slice(-6);
updateWelcome();

function updateSavedList(summary) {
    if (!savedList) return;
    const item = document.createElement('li');
    const link = document.createElement('a');
    const url = new URL('/legal-ai', window.location.origin);
    url.searchParams.set('notebookId', notebook.value);
    url.searchParams.set('sessionId', summary.id);
    link.href = url;
    link.textContent = summary.title;
    item.append(link);
    savedList.prepend(item);
    if (savedEmpty) savedEmpty.hidden = true;
}

saveButton?.addEventListener('click', async () => {
    if (!notebook?.value) {
        document.querySelector('.note-options').open = true;
        notebook?.focus();
        status.textContent = '먼저 추가 설정에서 저장할 사건 노트를 선택해 주세요.';
        return;
    }
    if (!turns.length) { status.textContent = '저장할 대화가 아직 없습니다.'; return; }
    const payload = new URLSearchParams();
    const csrf = form.querySelector('input[name="_csrf"]')?.value;
    if (csrf) payload.set('_csrf', csrf);
    payload.set('notebookId', notebook.value);
    if (sessionField.value) payload.set('sessionId', sessionField.value);
    payload.set('turns', JSON.stringify(turns));
    saveButton.disabled = true;
    status.textContent = '대화를 암호화해 저장하고 있습니다.';
    try {
        const response = await fetch('/legal-ai/sessions', {method: 'POST', body: payload});
        if (!response.ok) throw new Error();
        const summary = await response.json();
        const isNew = !sessionField.value;
        sessionField.value = summary.id;
        dirty = false;
        if (isNew) updateSavedList(summary);
        const url = new URL(window.location.href);
        url.searchParams.set('notebookId', notebook.value);
        url.searchParams.set('sessionId', summary.id);
        window.history.replaceState({}, '', url);
        status.textContent = '선택한 사건 노트에 대화를 저장했습니다.';
    } catch {
        status.textContent = '저장하지 못했습니다. 노트 선택과 연결 상태를 확인해 주세요.';
    } finally { saveButton.disabled = false; }
});

deleteButton?.addEventListener('click', async () => {
    if (!sessionField.value || !notebook?.value || !window.confirm('이 저장 대화를 삭제할까요?')) return;
    const payload = new URLSearchParams({notebookId: notebook.value});
    const csrf = form.querySelector('input[name="_csrf"]')?.value;
    if (csrf) payload.set('_csrf', csrf);
    deleteButton.disabled = true;
    try {
        const response = await fetch('/legal-ai/sessions/' + encodeURIComponent(sessionField.value) + '/delete', {method: 'POST', body: payload});
        if (!response.ok) throw new Error();
        const url = new URL('/legal-ai', window.location.origin);
        url.searchParams.set('notebookId', notebook.value);
        window.location.assign(url);
    } catch {
        status.textContent = '저장 대화를 삭제하지 못했습니다. 다시 시도해 주세요.';
        deleteButton.disabled = false;
    }
});

reset.addEventListener('click', () => {
    clearMessages();
    conversation = [];
    turns.length = 0;
    dirty = false;
    sessionField.value = '';
    const url = new URL(window.location.href);
    url.searchParams.delete('sessionId');
    window.history.replaceState({}, '', url);
    status.textContent = '';
    input.value = '';
    input.focus();
});

form.addEventListener('submit', async event => {
    event.preventDefault();
    if (send.disabled || !input.value.trim()) return;
    const data = new FormData(form);
    const nextScope = data.get('notebookId') + ':' + data.has('consent');
    if (nextScope !== scope) { conversation = []; turns.length = 0; sessionField.value = ''; dirty = false; clearMessages(); }
    scope = nextScope;
    if (turns.length + 2 > 50) {
        status.textContent = '이 대화는 25회까지 저장할 수 있습니다. 대화를 저장한 뒤 새 대화를 시작해 주세요.';
        return;
    }
    const question = input.value.trim();
    const documentFiles = [...(form.querySelector('input[name="documents"]')?.files || [])];
    if (documentFiles.length > 3) {
        status.textContent = '비교할 PDF는 최대 3개까지 첨부할 수 있습니다.';
        return;
    }
    if (documentFiles.reduce((total, file) => total + file.size, 0) > 10 * 1024 * 1024) {
        status.textContent = '첨부 PDF의 총 용량은 10MB 이하로 맞춰 주세요.';
        return;
    }
    data.set('question', question);
    data.set('context', conversation.slice(-6).map(turn => turn.role + ': ' + turn.text).join('\n').slice(-12000));
    const pending = message('나', question, true);
    send.disabled = reset.disabled = true;
    input.disabled = true;
    const deepAnalysis = data.get('mode') === 'deep';
    status.textContent = deepAnalysis ? '관련 근거와 조건을 확인해 자세한 답변을 준비하고 있습니다.' : '관련 근거를 찾아 핵심을 정리하고 있습니다.';
    try {
        const response = await fetch(form.action + '/chat', {method: 'POST', body: data});
        if (response.redirected) {
            window.location.assign(response.url);
            return;
        }
        if (!response.ok) {
            status.textContent = {
                429: '요청 한도에 도달했거나 AI가 답변 중입니다. 잠시 후 다시 시도해 주세요.',
                413: '요청 또는 첨부 PDF가 너무 큽니다. PDF는 10MB 이하로 줄여 다시 올려 주세요.',
                400: '질문·사건 노트 동의 또는 PDF 파일을 확인해 주세요.',
                503: '로컬 AI가 연결되지 않았습니다.'
            }[response.status] || '답변을 받지 못했습니다. 다시 시도해 주세요.';
            return;
        }
        const answer = await response.json();

        const card = message('법률 AI · ' + (deepAnalysis ? '생각 모드 · 자세한 답변' : '빠른 답변'), answer.text);
        card.dataset.question = question;
        appendFactCheck(card, answer);
        if (answer.generated) attachFeedback(card, answer.feedbackToken);
        if (answer.searchNotice) {
            // 검색을 껐거나 검색 연결이 실패한 이유를 답변과 구분해 표시합니다.
            const notice = document.createElement('p');
            notice.className = 'search-notice muted';
            notice.setAttribute('role', 'status');
            notice.textContent = answer.searchNotice;
            card.append(notice);
        }
        const comparing = /비교|차이/.test(question) && answer.sources.length > 1;
        if (comparing) card.classList.add('law-message-comparison');
        if (answer.sources.length) {
            const details = document.createElement('details');
            const summary = document.createElement('summary');
            const liveCount = answer.sources.filter(source => source.id.startsWith('web-search-')).length;
            const officialApiCount = answer.sources.filter(source => source.id.startsWith('law-api-') || source.id.startsWith('prec-api-')).length;
            const linkCount = answer.sources.filter(source => source.id.startsWith('online-search-')).length;
            const hasHistoricalLaw = answer.sources.some(source => source.id.startsWith('law-api-asof-'));
            const hasCurrentLaw = answer.sources.some(source => source.id.startsWith('law-api-') && !source.id.startsWith('law-api-asof-'));
            const similarCaseCount = answer.sources.filter(source => source.id.startsWith('prec-') && !source.id.startsWith('prec-api-')).length;
            const sourceHint = (hasHistoricalLaw && hasCurrentLaw ? ' · 당시·현행 법령 비교 자료' : officialApiCount ? ' · 법제처 원문 조회 포함' : liveCount ? ' · 실시간 검색 미리보기 포함' : '') + (similarCaseCount ? ' · 관련 실제 판례 후보 ' + similarCaseCount + '건' : '');
            summary.textContent = linkCount === answer.sources.length
                ? '공식 검색 페이지 ' + linkCount + '개'
                : '관련 법률 자료 ' + answer.sources.length + '건' + sourceHint;
            const list = document.createElement('ol');
            for (const source of answer.sources) {
                const item = document.createElement('li');
                const link = document.createElement('a');
                link.href = source.url;
                link.target = '_blank';
                link.rel = 'noopener noreferrer';
                link.textContent = source.title;
                link.dataset.id = source.id;
                link.dataset.keywords = (source.keywords || []).join('|');
                const text = document.createElement('p');
                text.textContent = source.text;
                const checked = document.createElement('small');
                checked.textContent = source.id.startsWith('law-api-asof-') ? '법제처 API 사건일 기준 시행 법령 본문 · 조회일 ' + source.checkedAt : source.id.startsWith('law-api-') ? '법제처 API 현행 법령 본문 · 확인일 ' + source.checkedAt : source.id.startsWith('prec-api-') ? '법제처 API 공식 판례 본문 · 확인일 ' + source.checkedAt : source.id.startsWith('web-search-') ? '실시간 공식 웹 검색 미리보기 · 원문 열기' : source.id.startsWith('online-search-') ? '공식 검색 페이지 · 클릭하면 최신 검색 결과' : '저장 자료 확인일 ' + source.checkedAt;
                item.append(link, checked, text);
                list.append(item);
            }
            details.className = 'source-details';
            details.open = comparing || !answer.generated;
            list.className = 'source-cards';
            details.append(summary, list);
            card.append(details);
        }
        labelSimilarPrecedents(card, question);
        linkCitations(card);
        turns.push({role: '사용자', text: question, sources: []}, {role: 'AI', text: answer.text, sources: answer.sources || [], situationSummary: answer.situationSummary || '', followUpQuestion: answer.followUpQuestion || ''});
        dirty = true;
        conversation = [...conversation.slice(-4), {role: '사용자', text: question}, {role: 'AI', text: answer.text.slice(0, 3000)}];
        pending.dataset.sent = 'true';
        pending.id = 'law-turn-' + (++messageId);
        const item = document.createElement('li');
        const link = document.createElement('a');
        link.href = '#' + pending.id;
        link.textContent = question;
        link.title = question;
        item.append(link);
        history?.append(item);
        updateWelcome();
        if (input.value.trim() === question) input.value = '';
        status.textContent = '';
        card.scrollIntoView({block: 'nearest'});
        input.focus({preventScroll: true});
    } catch {
        status.textContent = '연결이 끊겼습니다. 다시 시도해 주세요.';
    } finally {
        if (!pending.dataset.sent) pending.remove();
        updateWelcome();
        send.disabled = reset.disabled = false;
        input.disabled = false;
        input.focus({preventScroll: true});
    }
});
