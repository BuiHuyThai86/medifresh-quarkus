/**
 * MediFresh - AJAX Add-to-Cart + Toast Notification
 */
function showMediFreshToast(message, isSuccess = true) {
    const container = document.getElementById('medifreshToastContainer');
    if (!container) return;

    const toastEl = document.createElement('div');
    toastEl.className = 'toast align-items-center border-0 shadow-lg rounded-4 ' +
        (isSuccess ? 'text-bg-success' : 'text-bg-danger');
    toastEl.setAttribute('role', 'alert');
    toastEl.setAttribute('aria-live', 'assertive');
    toastEl.setAttribute('aria-atomic', 'true');

    toastEl.innerHTML =
        '<div class="d-flex">' +
        '  <div class="toast-body fw-semibold d-flex align-items-center gap-2 py-3 px-3">' +
        '    <i class="bi ' + (isSuccess ? 'bi-check-circle-fill' : 'bi-exclamation-triangle-fill') + ' fs-5"></i>' +
        '    <span>' + message + '</span>' +
        '  </div>' +
        '  <button type="button" class="btn-close btn-close-white me-2 m-auto" data-bs-dismiss="toast" aria-label="Đóng"></button>' +
        '</div>';

    container.appendChild(toastEl);
    const toast = new bootstrap.Toast(toastEl, { delay: 3000 });
    toast.show();
    toastEl.addEventListener('hidden.bs.toast', () => toastEl.remove());
}

async function addToCartAjax(productId, quantity = 1, buttonEl = null) {
    const originalHtml = buttonEl ? buttonEl.innerHTML : null;
    if (buttonEl) {
        buttonEl.disabled = true;
        buttonEl.innerHTML = '<span class="spinner-border spinner-border-sm"></span>';
    }

    try {
        const body = new URLSearchParams();
        body.append('id', productId);
        body.append('quantity', quantity);

        const res = await fetch('/cart/api/add', {
            method: 'POST',
            headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
            body: body.toString()
        });

        const data = await res.json();
        if (res.status === 401 && data.redirect) {
            window.location.href = data.redirect;
            return;
        }

        if (data.success) {
            const badge = document.getElementById('cart-count');
            if (badge && typeof data.cartCount !== 'undefined') {
                badge.textContent = data.cartCount;
            }
            showMediFreshToast(data.message || 'Đã thêm sản phẩm vào giỏ hàng!', true);
        } else {
            showMediFreshToast(data.message || 'Không thể thêm vào giỏ hàng.', false);
        }
    } catch (err) {
        showMediFreshToast('Có lỗi kết nối, vui lòng thử lại.', false);
    } finally {
        if (buttonEl && originalHtml !== null) {
            buttonEl.disabled = false;
            buttonEl.innerHTML = originalHtml;
        }
    }
}

document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('form.ajax-cart-form').forEach(form => {
        form.addEventListener('submit', function (e) {
            e.preventDefault();
            const idInput = form.querySelector('input[name="id"]');
            const qtyInput = form.querySelector('input[name="quantity"]');
            const submitBtn = form.querySelector('button[type="submit"]');
            if (idInput) {
                const qty = qtyInput ? parseInt(qtyInput.value || '1', 10) : 1;
                addToCartAjax(idInput.value, qty, submitBtn);
            }
        });
    });
});
