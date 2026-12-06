package com.haui.service;

import com.haui.model.Cart;
import com.haui.model.CartProduct;
import com.haui.model.Order;
import com.haui.model.OrderProduct;
import com.haui.model.Product;
import com.haui.model.User;
import com.haui.repository.CartProductRepository;
import com.haui.repository.CartRepository;
import com.haui.repository.OrderProductRepository;
import com.haui.repository.OrderRepository;
import com.haui.repository.UserRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@ApplicationScoped
public class OrderService {

    public static final double SHIPPING_FEE = 29000.0;

    @Inject
    OrderRepository orderRepository;

    @Inject
    OrderProductRepository orderProductRepository;

    @Inject
    CartRepository cartRepository;

    @Inject
    CartProductRepository cartProductRepository;

    @Inject
    UserRepository userRepository;

    @Inject
    com.haui.repository.ProductRepository productRepository;

    public List<Order> getAllOrdersDesc() {
        return orderRepository.findAllOrderedDesc();
    }

    public long countAll() {
        return orderRepository.count();
    }

    public long countByStatus(String status) {
        return orderRepository.countByStatus(status);
    }

    public Order getOrderById(Long id) {
        if (id == null) {
            return null;
        }
        return orderRepository.findById(id);
    }

    public List<OrderProduct> getOrderProducts(Long orderId) {
        if (orderId == null) {
            return List.of();
        }
        return orderProductRepository.findByOrderId(orderId);
    }

    public double getCompletedRevenue() {
        Double raw = orderRepository.sumCompletedRevenue();
        return raw != null ? raw : 0.0;
    }

    public List<Order> getRecentOrders(int limit) {
        return orderRepository.findRecentOrders(limit);
    }

    public List<Order> getAllCompletedOrdersDesc() {
        return orderRepository.findAllCompletedDesc();
    }

    public List<Order> getOrdersByUserId(Integer userId) {
        if (userId == null) {
            return List.of();
        }
        return orderRepository.findByUserIdOrderedDesc(userId);
    }

    @Transactional
    public boolean cancelOwnPendingOrder(Long orderId, Integer userId) {
        return cancelOwnPendingOrder(orderId, userId, null);
    }

    @Transactional
    public boolean cancelOwnPendingOrder(Long orderId, Integer userId, String cancelReason) {
        if (orderId == null || userId == null) {
            return false;
        }
        Order order = orderRepository.findById(orderId);
        if (order == null || !userId.equals(order.userId)) {
            return false;
        }
        if (!"PENDING".equalsIgnoreCase(order.status)) {
            return false;
        }
        restoreStockForOrder(order.id);
        LocalDateTime now = LocalDateTime.now();
        order.status = "CANCELLED";
        order.cancelReason = (cancelReason != null && !cancelReason.isBlank())
                ? cancelReason.trim()
                : "Khách hàng tự hủy đơn";
        order.updatedAt = now;
        order.updatedDate = now;
        return true;
    }

    public static class ManualOrderItem {
        public final Integer productId;
        public final Integer quantity;

        public ManualOrderItem(Integer productId, Integer quantity) {
            this.productId = productId;
            this.quantity = quantity;
        }
    }

    @Transactional
    public Order createManualOrder(
            Integer userId,
            List<ManualOrderItem> items,
            String status,
            String customerPhone,
            String shippingAddress,
            String paymentMethod,
            String note
    ) {
        if (userId == null) {
            throw new IllegalArgumentException("Vui lòng chọn khách hàng");
        }
        User managedUser = userRepository.findById(userId);
        if (managedUser == null) {
            throw new IllegalArgumentException("Không tìm thấy khách hàng #" + userId);
        }

        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 sản phẩm cho đơn hàng");
        }

        // Gộp các dòng trùng sản phẩm và sắp xếp theo productId tăng dần để khóa dòng nhất quán
        Map<Integer, Integer> mergedQtyByProductId = new TreeMap<>();
        for (ManualOrderItem item : items) {
            if (item == null || item.productId == null || item.quantity == null || item.quantity <= 0) {
                throw new IllegalArgumentException("Thông tin sản phẩm hoặc số lượng không hợp lệ");
            }
            mergedQtyByProductId.merge(item.productId, item.quantity, Integer::sum);
        }

        if (mergedQtyByProductId.isEmpty()) {
            throw new IllegalArgumentException("Vui lòng chọn ít nhất 1 sản phẩm cho đơn hàng");
        }

        String normalizedStatus = (status != null && !status.isBlank()) ? status.trim().toUpperCase() : "PENDING";
        if (!"PENDING".equals(normalizedStatus)
                && !"PROCESSING".equals(normalizedStatus)
                && !"COMPLETED".equals(normalizedStatus)) {
            throw new IllegalArgumentException("Trạng thái khởi tạo đơn hàng không hợp lệ");
        }

        String normalizedPayment = "BANK_TRANSFER".equalsIgnoreCase(paymentMethod) ? "BANK_TRANSFER" : "COD";
        String resolvedPhone = (customerPhone != null && !customerPhone.isBlank()) ? customerPhone.trim() : managedUser.phone;
        String resolvedAddress = (shippingAddress != null && !shippingAddress.isBlank()) ? shippingAddress.trim() : managedUser.address;

        Order order = new Order();
        order.user = managedUser;
        order.userId = managedUser.id;
        order.status = normalizedStatus;
        order.customerPhone = resolvedPhone;
        order.shippingAddress = resolvedAddress;
        order.paymentMethod = normalizedPayment;
        order.note = (note != null && !note.isBlank()) ? note.trim() : null;
        order.totalPrice = 0.0;
        order.totalProduct = 0;
        orderRepository.persist(order);

        double subtotal = 0.0;
        int totalProduct = 0;

        for (Map.Entry<Integer, Integer> entry : mergedQtyByProductId.entrySet()) {
            Integer productId = entry.getKey();
            Integer qty = entry.getValue();
            Product p = productRepository.findById(productId);
            if (p == null) {
                throw new IllegalArgumentException("Không tìm thấy sản phẩm #" + productId);
            }
            if (p.isExpired()) {
                throw new ExpiredProductException("Thuốc [" + p.name + "] đã hết hạn sử dụng, không thể đặt hàng");
            }
            if (!p.isActiveFlag()) {
                throw new ExpiredProductException("Sản phẩm [" + p.name + "] đã ngừng kinh doanh, không thể đặt hàng");
            }

            int updatedRows = productRepository.decrementStockAtomically(p.id, qty);
            if (updatedRows == 0) {
                throw new InsufficientStockException("Sản phẩm " + p.name + " không đủ số lượng tồn kho");
            }

            double unitPrice = (p.price != null) ? p.price : 0.0;
            OrderProduct op = new OrderProduct(order, p, qty, unitPrice);
            orderProductRepository.persist(op);

            subtotal += (unitPrice * qty);
            totalProduct += qty;
        }

        order.totalPrice = subtotal;
        order.totalProduct = totalProduct;
        return order;
    }

    @Transactional
    public Order createManualOrder(Integer userId, Integer totalProduct, Double totalPrice, String status) {
        Order order = new Order();
        if (userId != null) {
            order.user = userRepository.findById(userId);
            order.userId = userId;
        }
        order.totalProduct = totalProduct != null ? totalProduct : 0;
        order.totalPrice = totalPrice != null ? totalPrice : 0.0;
        order.status = (status != null && !status.isBlank()) ? status : "PENDING";
        orderRepository.persist(order);
        return order;
    }

    public enum StatusUpdateOutcome {
        UPDATED, INVALID_DATA, NOT_FOUND, FINALIZED, INVALID_TRANSITION, MISSING_CANCEL_REASON
    }

    public static class StatusUpdateResult {
        public final StatusUpdateOutcome outcome;
        public final String message;

        public StatusUpdateResult(StatusUpdateOutcome outcome, String message) {
            this.outcome = outcome;
            this.message = message;
        }

        public boolean isSuccess() {
            return outcome == StatusUpdateOutcome.UPDATED;
        }
    }

    @Transactional
    public StatusUpdateOutcome updateOrderStatusWithValidation(Long orderId, String newStatus) {
        return updateOrderStatus(orderId, newStatus, null).outcome;
    }

    @Transactional
    public StatusUpdateResult updateOrderStatus(Long orderId, String newStatus, String cancelReason) {
        if (orderId == null || newStatus == null || newStatus.trim().isEmpty()) {
            return new StatusUpdateResult(StatusUpdateOutcome.INVALID_DATA, "Dữ liệu cập nhật trạng thái không hợp lệ");
        }
        Order order = orderRepository.findById(orderId);
        if (order == null) {
            return new StatusUpdateResult(StatusUpdateOutcome.NOT_FOUND, "Không tìm thấy đơn hàng #" + orderId);
        }

        String currentStatus = (order.status != null) ? order.status.trim().toUpperCase() : "PENDING";
        String targetStatus = newStatus.trim().toUpperCase();

        // Đơn đã hoàn thành hoặc đã hủy thì khóa cứng, không cho phép thay đổi dưới mọi hình thức
        if ("COMPLETED".equals(currentStatus) || "CANCELLED".equals(currentStatus)) {
            return new StatusUpdateResult(
                    StatusUpdateOutcome.FINALIZED,
                    "Đơn hàng đã chốt, không thể thay đổi trạng thái"
            );
        }

        // Chặn chuyển lùi từ PROCESSING về PENDING
        if ("PROCESSING".equals(currentStatus) && "PENDING".equals(targetStatus)) {
            return new StatusUpdateResult(
                    StatusUpdateOutcome.INVALID_TRANSITION,
                    "Không thể chuyển lùi đơn hàng từ Đang xử lý về Chờ xử lý"
            );
        }

        // Ràng buộc chuyển trạng thái một chiều: PENDING -> PROCESSING | CANCELLED, PROCESSING -> COMPLETED | CANCELLED
        boolean validTransition =
                ("PENDING".equals(currentStatus) && ("PROCESSING".equals(targetStatus) || "CANCELLED".equals(targetStatus)))
                || ("PROCESSING".equals(currentStatus) && ("COMPLETED".equals(targetStatus) || "CANCELLED".equals(targetStatus)));

        if (!validTransition) {
            return new StatusUpdateResult(
                    StatusUpdateOutcome.INVALID_TRANSITION,
                    "Chuyển trạng thái không hợp lệ (" + toDisplayStatus(currentStatus) + " -> " + toDisplayStatus(targetStatus) + ")"
            );
        }

        if ("CANCELLED".equals(targetStatus)) {
            String trimmedReason = (cancelReason != null) ? cancelReason.trim() : "";
            if (trimmedReason.isEmpty()) {
                return new StatusUpdateResult(
                        StatusUpdateOutcome.MISSING_CANCEL_REASON,
                        "Vui lòng nhập lý do hủy đơn"
                );
            }
            restoreStockForOrder(order.id);
            order.cancelReason = trimmedReason;
        }

        LocalDateTime now = LocalDateTime.now();
        order.status = targetStatus;
        order.updatedAt = now;
        order.updatedDate = now;
        return new StatusUpdateResult(StatusUpdateOutcome.UPDATED, "Cập nhật trạng thái đơn hàng thành công");
    }

    private String toDisplayStatus(String status) {
        if ("PENDING".equals(status)) return "Chờ xử lý";
        if ("PROCESSING".equals(status)) return "Đang xử lý";
        if ("COMPLETED".equals(status)) return "Hoàn thành";
        if ("CANCELLED".equals(status)) return "Đã hủy";
        return status;
    }

    @Transactional
    public void cancelOrder(Long id) {
        cancelOrder(id, "Hủy bởi quản trị viên");
    }

    @Transactional
    public StatusUpdateResult cancelOrder(Long id, String cancelReason) {
        if (id == null) {
            return new StatusUpdateResult(StatusUpdateOutcome.INVALID_DATA, "Mã đơn hàng không hợp lệ");
        }
        return updateOrderStatus(id, "CANCELLED", cancelReason);
    }

    private void restoreStockForOrder(Long orderId) {
        if (orderId == null) return;
        List<OrderProduct> items = orderProductRepository.findByOrderId(orderId);
        for (OrderProduct item : items) {
            if (item.product != null && item.quantity != null && item.quantity > 0) {
                productRepository.incrementStockAtomically(item.product.id, item.quantity);
            }
        }
    }

    public static class InsufficientStockException extends RuntimeException {
        public InsufficientStockException(String message) {
            super(message);
        }
    }

    public static class ExpiredProductException extends RuntimeException {
        public ExpiredProductException(String message) {
            super(message);
        }
    }

    public static class CheckoutResult {
        public final Order order;
        public final String errorMessage;

        private CheckoutResult(Order order, String errorMessage) {
            this.order = order;
            this.errorMessage = errorMessage;
        }

        public static CheckoutResult success(Order order) {
            return new CheckoutResult(order, null);
        }

        public static CheckoutResult error(String message) {
            return new CheckoutResult(null, message);
        }

        public boolean isSuccess() {
            return errorMessage == null && order != null;
        }
    }

    @Transactional
    public CheckoutResult placeOrder(User user, String shippingAddress, String customerPhone) {
        Cart cart = cartRepository.findByUserId(user.id);
        if (cart == null || cart.cartProducts == null || cart.cartProducts.isEmpty()) {
            return CheckoutResult.error("Giỏ hàng trống");
        }

        User managedUser = userRepository.findById(user.id);
        if (shippingAddress != null && !shippingAddress.isBlank()) {
            managedUser.address = shippingAddress.trim();
        }
        if (customerPhone != null && !customerPhone.isBlank()) {
            managedUser.phone = customerPhone.trim();
        }

        // Sắp xếp theo product.id để khóa dòng nhất quán, tránh deadlock khi nhiều người đặt cùng lúc
        List<CartProduct> orderedItems = cart.cartProducts.stream()
                .filter(cp -> cp != null && cp.product != null && cp.quantity != null && cp.quantity > 0)
                .sorted((a, b) -> Integer.compare(a.product.id, b.product.id))
                .toList();

        if (orderedItems.isEmpty()) {
            return CheckoutResult.error("Giỏ hàng trống");
        }

        Order order = new Order();
        order.userId = managedUser.id;
        order.status = "PENDING";
        order.totalPrice = 0.0;
        order.totalProduct = 0;
        orderRepository.persist(order);

        double subtotal = 0.0;
        int totalProduct = 0;

        for (CartProduct cp : orderedItems) {
            Product p = productRepository.findById(cp.product.id);
            if (p == null || !p.isActiveFlag()) {
                String name = (p != null) ? p.name : cp.product.name;
                throw new ExpiredProductException("Sản phẩm [" + name + "] đã ngừng kinh doanh, không thể đặt hàng");
            }
            if (p.isExpired()) {
                throw new ExpiredProductException("Thuốc [" + p.name + "] đã hết hạn sử dụng, không thể đặt hàng");
            }

            int updatedRows = productRepository.decrementStockAtomically(p.id, cp.quantity);
            if (updatedRows == 0) {
                throw new InsufficientStockException("Sản phẩm " + p.name + " không đủ số lượng tồn kho");
            }

            OrderProduct op = new OrderProduct(order, p, cp.quantity, p.price);
            orderProductRepository.persist(op);

            subtotal += (p.price * cp.quantity);
            totalProduct += cp.quantity;
        }

        order.totalPrice = subtotal + SHIPPING_FEE;
        order.totalProduct = totalProduct;

        cartProductRepository.delete("cart.id", cart.id);
        cart.sum = 0;

        return CheckoutResult.success(order);
    }

    @Transactional
    public boolean updateOrderStatus(Long orderId, String newStatus) {
        Order order = orderRepository.findById(orderId);
        if (order == null || newStatus == null || newStatus.isBlank()) {
            return false;
        }
        order.status = newStatus.trim();
        order.updatedDate = LocalDateTime.now();
        return true;
    }
}
