/**
 * MediFresh - Search Suggest Autocomplete & Header Search (Long Châu Style)
 */

let suggestDebounceTimer = null;
let currentCategory = 'all';

document.addEventListener('DOMContentLoaded', () => {
    const searchInput = document.getElementById('searchInput');
    const dropdown = document.getElementById('searchSuggestDropdown');
    const searchWrapper = document.getElementById('searchWrapper');
    const searchToggleBtn = document.getElementById('headerSearchToggle');
    const headerSearchBar = document.getElementById('headerSearchBar');

    if (searchToggleBtn && headerSearchBar) {
        searchToggleBtn.addEventListener('click', () => {
            const isOpen = headerSearchBar.classList.toggle('open');
            searchToggleBtn.setAttribute('aria-expanded', isOpen ? 'true' : 'false');
            if (isOpen && searchInput) {
                searchInput.focus();
            } else {
                closeSuggestDropdown();
            }
        });
    }

    // Xác định category ban đầu nếu có nút active
    const activeBtn = document.querySelector('.category-filter-btn.active, .category-pill.active');
    if (activeBtn) {
        currentCategory = activeBtn.getAttribute('data-cat') || activeBtn.getAttribute('data-category') || 'all';
    }

    if (!searchInput || !dropdown) return;

    // 1. Lắng nghe gõ phím với debounce 280ms
    searchInput.addEventListener('input', (e) => {
        clearTimeout(suggestDebounceTimer);
        const keyword = e.target.value.trim();

        if (!keyword) {
            closeSuggestDropdown();
            if (typeof applyFilter === 'function') {
                applyFilter();
            }
            return;
        }

        suggestDebounceTimer = setTimeout(() => {
            fetchSuggestions(keyword);
        }, 280);
    });

    // 2. Click ra ngoài để ẩn popup
    document.addEventListener('click', (e) => {
        if (searchWrapper && !searchWrapper.contains(e.target)) {
            closeSuggestDropdown();
        }
    });

    // 3. Khi focus vào input và đã có chữ thì hiện lại
    searchInput.addEventListener('focus', () => {
        const val = searchInput.value.trim();
        if (val && dropdown.innerHTML.trim() !== '') {
            dropdown.style.display = 'block';
        }
    });
});

/**
 * Xử lý khi nhấn nút "Tìm" hoặc phím Enter trên Header Search Form
 */
function handleHeaderSearch(e) {
    if (e) e.preventDefault();
    const searchInput = document.getElementById('searchInput');
    const keyword = searchInput ? searchInput.value.trim() : '';

    if (!keyword) {
        if (window.location.pathname.startsWith('/category')) {
            applyFilter();
        }
        return false;
    }

    closeSuggestDropdown();

    // Nếu đang ở trang /category và có danh sách thẻ sản phẩm
    if (window.location.pathname.startsWith('/category') && document.querySelectorAll('.product-card-wrapper').length > 0) {
        applyFilter();
        return false;
    }

    // Ở trang khác: chuyển hướng về /category?search=...
    window.location.href = '/category?search=' + encodeURIComponent(keyword);
    return false;
}

/**
 * Gọi REST API lấy dữ liệu gợi ý
 */
async function fetchSuggestions(keyword) {
    const dropdown = document.getElementById('searchSuggestDropdown');
    if (!dropdown) return;

    try {
        const response = await fetch('/api/search/suggest?keyword=' + encodeURIComponent(keyword));
        if (!response.ok) {
            closeSuggestDropdown();
            return;
        }

        const data = await response.json();
        renderSuggestDropdown(data, keyword);
    } catch (err) {
        console.error('Lỗi tìm kiếm gợi ý:', err);
        closeSuggestDropdown();
    }
}

/**
 * Render giao diện dropdown gợi ý phong cách Long Châu
 */
function renderSuggestDropdown(data, keyword) {
    const dropdown = document.getElementById('searchSuggestDropdown');
    if (!dropdown) return;

    const keywords = (data && data.keywords) ? data.keywords : [];
    const categories = (data && data.categories) ? data.categories : [];
    const products = (data && data.products) ? data.products : [];

    if (keywords.length === 0 && categories.length === 0 && products.length === 0) {
        closeSuggestDropdown();
        if (typeof applyFilter === 'function') {
            applyFilter();
        }
        return;
    }

    let html = '';

    // KHU VỰC 1: TỪ KHÓA GỢI Ý
    if (keywords.length > 0) {
        html += '<div class="suggest-section-title"><i class="bi bi-clock-history me-1"></i>Từ khóa gợi ý</div>';
        keywords.forEach(kw => {
            html += '<div class="suggest-keyword-item" onclick="selectSuggestKeyword(\'' + escapeForAttr(kw) + '\')">';
            html += '  <i class="bi bi-search"></i>';
            html += '  <span>' + highlightKeyword(kw, keyword) + '</span>';
            html += '</div>';
        });
    }

    if (keywords.length > 0 && (categories.length > 0 || products.length > 0)) {
        html += '<div class="suggest-divider"></div>';
    }

    // KHU VỰC 2: DANH MỤC LIÊN QUAN
    if (categories.length > 0) {
        html += '<div class="suggest-section-title"><i class="bi bi-grid me-1"></i>Danh mục liên quan</div>';
        categories.forEach(cat => {
            html += '<div class="suggest-category-item" onclick="selectSuggestCategory(\'' + escapeForAttr(cat) + '\')">';
            html += '  <span class="cat-name"><i class="bi bi-folder2-open"></i> ' + escapeHtml(cat) + '</span>';
            html += '  <i class="bi bi-arrow-up-right ms-auto"></i>';
            html += '</div>';
        });
    }

    if (categories.length > 0 && products.length > 0) {
        html += '<div class="suggest-divider"></div>';
    }

    // KHU VỰC 3: SẢN PHẨM KHỚP NHẤT
    if (products.length > 0) {
        html += '<div class="suggest-section-title"><i class="bi bi-capsule me-1"></i>Sản phẩm xem nhanh</div>';
        products.forEach(p => {
            html += '<div class="suggest-product-item" onclick="viewProductDetail(' + p.id + ')">';
            html += '  <img src="' + escapeHtml(p.image) + '" alt="' + escapeHtml(p.name) + '" onerror="this.src=\'https://via.placeholder.com/46\'">';
            html += '  <div class="suggest-product-info">';
            html += '    <div class="suggest-product-name" title="' + escapeHtml(p.name) + '">' + highlightKeyword(p.name, keyword) + '</div>';
            html += '    <div class="suggest-product-price">' + escapeHtml(p.price) + '</div>';
            html += '  </div>';
            html += '</div>';
        });
    }

    dropdown.innerHTML = html;
    dropdown.style.display = 'block';

    if (typeof applyFilter === 'function') {
        applyFilter();
    }
}

function closeSuggestDropdown() {
    const dropdown = document.getElementById('searchSuggestDropdown');
    if (dropdown) {
        dropdown.style.display = 'none';
    }
}

function selectSuggestKeyword(keyword) {
    const input = document.getElementById('searchInput');
    if (input) {
        input.value = keyword;
    }
    closeSuggestDropdown();

    if (window.location.pathname.startsWith('/category') && document.querySelectorAll('.product-card-wrapper').length > 0) {
        applyFilter();
    } else {
        window.location.href = '/category?search=' + encodeURIComponent(keyword);
    }
}

function selectSuggestCategory(categoryName) {
    const cleanName = categoryName.replace(/^Danh mục\s*/i, '').trim();
    const input = document.getElementById('searchInput');
    if (input) {
        input.value = cleanName;
    }
    closeSuggestDropdown();

    if (window.location.pathname.startsWith('/category') && document.querySelectorAll('.product-card-wrapper').length > 0) {
        applyFilter();
    } else {
        window.location.href = '/category?category=' + encodeURIComponent(cleanName);
    }
}

function viewProductDetail(productId) {
    window.location.href = '/product/' + productId;
}

function highlightKeyword(text, keyword) {
    if (!keyword) return escapeHtml(text);
    try {
        const regex = new RegExp('(' + escapeRegExp(keyword) + ')', 'gi');
        return escapeHtml(text).replace(regex, '<strong>$1</strong>');
    } catch (e) {
        return escapeHtml(text);
    }
}

function escapeRegExp(string) {
    return string.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

/**
 * Bộ lọc Category pill trên trang /category hoặc /
 */
function selectCategory(btn) {
    currentCategory = btn.getAttribute('data-cat') || btn.getAttribute('data-category') || 'all';
    document.querySelectorAll('.category-filter-btn, .category-pill').forEach(b => {
        b.classList.remove('active', 'btn-primary');
        b.classList.add('btn-outline-secondary');
    });
    btn.classList.add('active');
    btn.classList.remove('btn-outline-secondary');
    if (typeof applyFilter === 'function') {
        applyFilter();
    }
}

/**
 * Chuẩn hóa tiếng Việt bỏ dấu để tìm kiếm thông minh
 */
function removeVietnameseTones(str) {
    if (!str) return '';
    str = str.replace(/à|á|ạ|ả|ã|â|ầ|ấ|ậ|ẩ|ẫ|ă|ằ|ắ|ặ|ẳ|ẵ/g, 'a');
    str = str.replace(/è|é|ẹ|ẻ|ẽ|ê|ề|ế|ệ|ể|ễ/g, 'e');
    str = str.replace(/ì|í|ị|ỉ|ĩ/g, 'i');
    str = str.replace(/ò|ó|ọ|ỏ|õ|ô|ồ|ố|ộ|ổ|ỗ|ơ|ờ|ớ|ợ|ở|ỡ/g, 'o');
    str = str.replace(/ù|ú|ụ|ủ|ũ|ư|ừ|ứ|ự|ử|ữ/g, 'u');
    str = str.replace(/ỳ|ý|ỵ|ỷ|ỹ/g, 'y');
    str = str.replace(/đ/g, 'd');
    str = str.replace(/\u0300|\u0301|\u0303|\u0309|\u0323/g, '');
    str = str.replace(/\u02C6|\u0306|\u031B/g, '');
    return str.toLowerCase().trim();
}

/**
 * Lọc danh sách sản phẩm trên lưới (Client Filter cho /category)
 */
function applyFilter() {
    const searchInput = document.getElementById('searchInput');
    const rawKeyword = (searchInput ? searchInput.value : '').trim().toLowerCase();
    const keywordNorm = removeVietnameseTones(rawKeyword);
    const cards = document.querySelectorAll('.product-card-wrapper');
    if (cards.length === 0) return;

    let count = 0;

    cards.forEach(card => {
        const name = (card.getAttribute('data-name') || '').toLowerCase();
        const nameNorm = removeVietnameseTones(name);
        const cat = card.getAttribute('data-category') || '';

        const matchesCat = (currentCategory === 'all' || currentCategory === cat || (cat.includes(currentCategory) && currentCategory !== 'all'));

        let matchesKw = true;
        if (rawKeyword) {
            matchesKw = name.includes(rawKeyword) || nameNorm.includes(keywordNorm);
            if (!matchesKw && cat) {
                const catClean = removeVietnameseTones(cat.replace(/-/g, ' '));
                if (keywordNorm.includes(catClean) || catClean.includes(keywordNorm)) {
                    matchesKw = true;
                }
            }
        }

        const ok = matchesCat && matchesKw;
        card.style.display = ok ? '' : 'none';
        if (ok) count++;
    });

    const resultCount = document.getElementById('result-count');
    if (resultCount) {
        resultCount.textContent = count + ' sản phẩm';
    }
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

function escapeForAttr(str) {
    if (!str) return '';
    return String(str)
        .replace(/'/g, "\\'")
        .replace(/"/g, '&quot;');
}
