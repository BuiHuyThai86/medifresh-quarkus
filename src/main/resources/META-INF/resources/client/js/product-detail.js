/**
 * =========================================================================
 * CHI TIẾT SẢN PHẨM - LOGIC TƯƠNG TÁC PHONG CÁCH NHÀ THUỐC LONG CHÂU
 * =========================================================================
 */

document.addEventListener('DOMContentLoaded', function () {
    initQuantityPickers();
    initUnitSelectors();
    initStickyBottomBar();
    initScrollSpyAndSmoothScroll();
});

/**
 * 1. Logic tăng giảm số lượng (+ / -) đồng bộ cả 2 nơi (Form chính & Sticky Bottom Bar)
 */
function initQuantityPickers() {
    const mainQtyInput = document.getElementById('buyQuantity');
    const stickyQtyInput = document.getElementById('stickyQuantity');
    const hiddenFormQty = document.getElementById('hiddenFormQuantity');

    const btnMainMinus = document.querySelector('.btn-qty-minus');
    const btnMainPlus = document.querySelector('.btn-qty-plus');
    const btnStickyMinus = document.querySelector('.btn-sticky-minus');
    const btnStickyPlus = document.querySelector('.btn-sticky-plus');

    function syncQuantity(newVal) {
        let val = parseInt(newVal, 10);
        if (isNaN(val) || val < 1) val = 1;

        const max = mainQtyInput ? parseInt(mainQtyInput.getAttribute('max') || '999', 10) : 999;
        if (val > max) val = max;

        if (mainQtyInput) mainQtyInput.value = val;
        if (stickyQtyInput) stickyQtyInput.value = val;
        if (hiddenFormQty) hiddenFormQty.value = val;
    }

    if (btnMainMinus && mainQtyInput) {
        btnMainMinus.addEventListener('click', function () {
            syncQuantity(parseInt(mainQtyInput.value || '1', 10) - 1);
        });
    }

    if (btnMainPlus && mainQtyInput) {
        btnMainPlus.addEventListener('click', function () {
            syncQuantity(parseInt(mainQtyInput.value || '1', 10) + 1);
        });
    }

    if (btnStickyMinus && stickyQtyInput) {
        btnStickyMinus.addEventListener('click', function () {
            syncQuantity(parseInt(stickyQtyInput.value || '1', 10) - 1);
        });
    }

    if (btnStickyPlus && stickyQtyInput) {
        btnStickyPlus.addEventListener('click', function () {
            syncQuantity(parseInt(stickyQtyInput.value || '1', 10) + 1);
        });
    }

    if (mainQtyInput) {
        mainQtyInput.addEventListener('change', function () {
            syncQuantity(this.value);
        });
    }

    if (stickyQtyInput) {
        stickyQtyInput.addEventListener('change', function () {
            syncQuantity(this.value);
        });
    }
}

/**
 * 2. Đơn vị tính mặc định là "Hộp"
 */
function initUnitSelectors() {
    const formUnit = document.getElementById('formUnit');
    if (formUnit) {
        formUnit.value = 'Hộp';
    }
    const unitButtons = document.querySelectorAll('.btn-unit');
    unitButtons.forEach(btn => {
        btn.classList.add('active', 'btn-primary');
        btn.classList.remove('btn-outline-secondary');
        btn.addEventListener('click', function () {
            if (formUnit) {
                formUnit.value = 'Hộp';
            }
        });
    });
}

/**
 * 3. Hiển thị / Ẩn Thanh mua hàng nổi (Sticky Bottom Bar) khi cuộn chuột
 */
function initStickyBottomBar() {
    const stickyBar = document.getElementById('stickyBottomBar');
    const overviewSection = document.getElementById('productOverviewSection');

    if (!stickyBar || !overviewSection) return;

    window.addEventListener('scroll', function () {
        const rect = overviewSection.getBoundingClientRect();
        // Khi phần dưới của khung overview cuộn lên gần mép trên viewport
        if (rect.bottom < 150) {
            stickyBar.classList.add('show-bar');
        } else {
            stickyBar.classList.remove('show-bar');
        }
    }, { passive: true });
}

/**
 * 4. Kích hoạt cuộn mượt và ScrollSpy cho menu tab chi tiết
 */
function initScrollSpyAndSmoothScroll() {
    const navLinks = document.querySelectorAll('.detail-nav-links .nav-link');
    const sections = [];

    navLinks.forEach(link => {
        const href = link.getAttribute('href');
        if (href && href.startsWith('#')) {
            const sec = document.querySelector(href);
            if (sec) {
                sections.push({ id: href, element: sec, link: link });
            }
        }

        link.addEventListener('click', function (e) {
            e.preventDefault();
            const targetId = this.getAttribute('href');
            const targetElement = document.querySelector(targetId);
            if (targetElement) {
                const headerOffset = 80;
                const elementPosition = targetElement.getBoundingClientRect().top;
                const offsetPosition = elementPosition + window.pageYOffset - headerOffset;

                window.scrollTo({
                    top: offsetPosition,
                    behavior: 'smooth'
                });
            }
        });
    });

    // ScrollSpy: highlight tab đang xem khi cuộn trang
    window.addEventListener('scroll', function () {
        const scrollPosition = window.pageYOffset + 120;

        sections.forEach(item => {
            const top = item.element.offsetTop;
            const height = item.element.offsetHeight;

            if (scrollPosition >= top && scrollPosition < top + height) {
                navLinks.forEach(l => l.classList.remove('active'));
                item.link.classList.add('active');
            }
        });
    }, { passive: true });
}

/**
 * 5. Kích hoạt nút mua hàng từ thanh Sticky Bottom Bar
 */
function triggerMainAddToCart() {
    const form = document.getElementById('mainAddToCartForm');
    if (form) {
        if (typeof form.requestSubmit === 'function') {
            form.requestSubmit();
        } else {
            form.submit();
        }
    }
}

