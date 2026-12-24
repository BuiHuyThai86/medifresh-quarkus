/**
 * MediFresh - AI Pharmacist Consultation Widget Logic
 */
(function () {
    const STORAGE_KEY = 'medifresh_ai_session_id';

    function getSessionId() {
        let sid = sessionStorage.getItem(STORAGE_KEY);
        if (!sid) {
            sid = 'mf-' + Date.now() + '-' + Math.random().toString(36).slice(2, 9);
            sessionStorage.setItem(STORAGE_KEY, sid);
        }
        return sid;
    }

    function resetSessionId() {
        const sid = 'mf-' + Date.now() + '-' + Math.random().toString(36).slice(2, 9);
        sessionStorage.setItem(STORAGE_KEY, sid);
        return sid;
    }

    function escapeHtml(text) {
        const div = document.createElement('div');
        div.textContent = text;
        return div.innerHTML;
    }

    function formatAiReply(rawText) {
        let safe = escapeHtml(rawText || '');
        // Markdown links: [label](/product/123)
        safe = safe.replace(/\[([^\]]+)\]\((\/product\/\d+)\)/g, '<a href="$2">$1</a>');
        // Bold: **text**
        safe = safe.replace(/\*\*([^*]+)\*\*/g, '<strong>$1</strong>');
        // Italic: *text*
        safe = safe.replace(/\*([^*\n]+)\*/g, '<em>$1</em>');
        // Bullet list items: * item -> • item
        safe = safe.replace(/^(\s*)\*\s+/gm, '$1• ');
        // Line breaks
        safe = safe.replace(/\n/g, '<br>');
        return safe;
    }

    document.addEventListener('DOMContentLoaded', function () {
        const fabBtn = document.getElementById('aiPharmacistFab');
        const chatWindow = document.getElementById('aiChatWindow');
        const closeBtn = document.getElementById('aiChatCloseBtn');
        const resetBtn = document.getElementById('aiChatResetBtn');
        const messagesEl = document.getElementById('aiChatMessages');
        const formEl = document.getElementById('aiChatForm');
        const inputEl = document.getElementById('aiChatInput');
        const sendBtn = document.getElementById('aiChatSendBtn');
        const quickBtns = document.querySelectorAll('.ai-quick-btn');

        if (!fabBtn || !chatWindow || !messagesEl || !formEl || !inputEl) return;

        function scrollToBottom() {
            messagesEl.scrollTop = messagesEl.scrollHeight;
        }

        function appendUserMessage(text) {
            const row = document.createElement('div');
            row.className = 'ai-msg-row user';
            const bubble = document.createElement('div');
            bubble.className = 'ai-msg-bubble';
            bubble.textContent = text;
            row.appendChild(bubble);
            messagesEl.appendChild(row);
            scrollToBottom();
        }

        function appendTypingIndicator() {
            const row = document.createElement('div');
            row.className = 'ai-msg-row bot';
            row.id = 'aiTypingRow';
            row.innerHTML =
                '<div class="ai-msg-bubble">' +
                '  <div class="ai-typing-indicator">' +
                '    <span class="spinner-border spinner-border-sm text-primary"></span>' +
                '    <span>Dược sĩ AI đang tra cứu kho thuốc...</span>' +
                '  </div>' +
                '</div>';
            messagesEl.appendChild(row);
            scrollToBottom();
        }

        function removeTypingIndicator() {
            const typing = document.getElementById('aiTypingRow');
            if (typing) typing.remove();
        }

        function appendBotMessage(replyText, products) {
            const row = document.createElement('div');
            row.className = 'ai-msg-row bot';

            const bubble = document.createElement('div');
            bubble.className = 'ai-msg-bubble';
            bubble.innerHTML = formatAiReply(replyText);
            row.appendChild(bubble);

            if (Array.isArray(products) && products.length > 0) {
                const cardsContainer = document.createElement('div');
                cardsContainer.className = 'ai-product-cards';

                products.forEach(p => {
                    const card = document.createElement('div');
                    card.className = 'ai-product-card';

                    const imgSrc = p.image ? ('/uploads/user/' + encodeURIComponent(p.image)) : 'https://via.placeholder.com/60?text=Thuoc';
                    const safeName = escapeHtml(p.name || 'Sản phẩm');
                    const safePrice = escapeHtml(p.formattedPrice || '0');

                    card.innerHTML =
                        '<img src="' + imgSrc + '" alt="' + safeName + '" onerror="this.src=\'https://via.placeholder.com/60?text=No+Img\'">' +
                        '<div class="ai-product-info">' +
                        '  <div class="ai-product-name" title="' + safeName + '">' + safeName + '</div>' +
                        '  <div class="ai-product-price">' + safePrice + '₫</div>' +
                        '  <div class="ai-product-actions">' +
                        '    <a href="/product/' + p.id + '" class="btn btn-outline-primary btn-sm rounded-pill py-0 px-2" style="font-size: 0.74rem;">Xem sản phẩm</a>' +
                        '    <button type="button" class="btn btn-primary btn-sm rounded-pill py-0 px-2 ai-add-cart-btn" data-id="' + p.id + '" style="font-size: 0.74rem;">' +
                        '      <i class="bi bi-bag-plus"></i> Thêm vào giỏ' +
                        '    </button>' +
                        '  </div>' +
                        '</div>';

                    const addBtn = card.querySelector('.ai-add-cart-btn');
                    if (addBtn) {
                        addBtn.addEventListener('click', function () {
                            if (typeof addToCartAjax === 'function') {
                                addToCartAjax(p.id, 1, addBtn);
                            } else {
                                window.location.href = '/product/' + p.id;
                            }
                        });
                    }
                    cardsContainer.appendChild(card);
                });

                row.appendChild(cardsContainer);
            }

            messagesEl.appendChild(row);
            scrollToBottom();
        }

        async function sendConsultMessage(message) {
            const trimmed = (message || '').trim();
            if (!trimmed) return;

            appendUserMessage(trimmed);
            inputEl.value = '';
            inputEl.disabled = true;
            sendBtn.disabled = true;
            appendTypingIndicator();

            try {
                const res = await fetch('/api/ai/consult', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify({
                        message: trimmed,
                        sessionId: getSessionId()
                    })
                });
                const data = await res.json();
                removeTypingIndicator();
                appendBotMessage(
                    data.reply || 'Xin lỗi, hiện chưa thể phản hồi yêu cầu này.',
                    data.products || []
                );
            } catch (err) {
                removeTypingIndicator();
                appendBotMessage('Không thể kết nối tới Trợ lý Dược sĩ AI. Vui lòng kiểm tra kết nối mạng và thử lại.', []);
            } finally {
                inputEl.disabled = false;
                sendBtn.disabled = false;
                inputEl.focus();
            }
        }

        fabBtn.addEventListener('click', function () {
            chatWindow.classList.toggle('open');
            if (chatWindow.classList.contains('open')) {
                inputEl.focus();
                scrollToBottom();
            }
        });

        document.querySelectorAll('[data-open-ai-chat]').forEach(trigger => {
            trigger.addEventListener('click', function (e) {
                e.preventDefault();
                chatWindow.classList.add('open');
                inputEl.focus();
                scrollToBottom();
            });
        });

        if (closeBtn) {
            closeBtn.addEventListener('click', function () {
                chatWindow.classList.remove('open');
            });
        }

        if (resetBtn) {
            resetBtn.addEventListener('click', function () {
                resetSessionId();
                messagesEl.innerHTML =
                    '<div class="ai-msg-row bot">' +
                    '  <div class="ai-msg-bubble">' +
                    '    Xin chào! Tôi là <strong>Dược sĩ AI MediFresh</strong>. Bạn đang gặp triệu chứng gì hoặc cần tìm loại thuốc nào để tôi tra cứu kho và tư vấn giúp bạn?' +
                    '  </div>' +
                    '</div>';
            });
        }

        formEl.addEventListener('submit', function (e) {
            e.preventDefault();
            sendConsultMessage(inputEl.value);
        });

        quickBtns.forEach(btn => {
            btn.addEventListener('click', function () {
                const promptText = btn.getAttribute('data-prompt') || btn.textContent;
                sendConsultMessage(promptText);
            });
        });
    });
})();
