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
        order.status = "CANCELLED";
        order.updatedDate = LocalDateTime.now();
        return true;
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
        UPDATED, INVALID_DATA, NOT_FOUND, INVALID_TRANSITION
    }

    @Transactional
    public StatusUpdateOutcome updateOrderStatusWithValidation(Long orderId, String newStatus) {
        if (orderId == null || newStatus == null || newStatus.trim().isEmpty()) {
            return StatusUpdateOutcome.INVALID_DATA;
        }
        Order order = orderRepository.findById(orderId);
        if (order == null) {
            return StatusUpdateOutcome.NOT_FOUND;
        }

        String currentStatus = (order.status != null) ? order.status.trim().toUpperCase() : "PENDING";
        String targetStatus = newStatus.trim().toUpperCase();

        boolean validTransition = false;
        if ("PENDING".equals(currentStatus)) {
            validTransition = "PROCESSING".equals(targetStatus) || "COMPLETED".equals(targetStatus) || "CANCELLED".equals(targetStatus);
        } else if ("PROCESSING".equals(currentStatus)) {
            validTransition = "COMPLETED".equals(targetStatus) || "CANCELLED".equals(targetStatus);
        } else if ("COMPLETED".equals(currentStatus)) {
            validTransition = "CANCELLED".equals(targetStatus);
        }

        if (!validTransition && !currentStatus.equals(targetStatus)) {
            return StatusUpdateOutcome.INVALID_TRANSITION;
        }

        if ("CANCELLED".equals(targetStatus) && !"CANCELLED".equals(currentStatus)) {
            restoreStockForOrder(order.id);
        }

        order.status = targetStatus;
        order.updatedDate = LocalDateTime.now();
        return StatusUpdateOutcome.UPDATED;
    }

    @Transactional
    public void cancelOrder(Long id) {
        if (id == null) {
            return;
        }
        Order order = orderRepository.findById(id);
        if (order != null) {
            if (!"CANCELLED".equalsIgnoreCase(order.status)) {
                restoreStockForOrder(order.id);
            }
            order.status = "CANCELLED";
            order.updatedDate = LocalDateTime.now();
        }
    }

    private void restoreStockForOrder(Long orderId) {
        if (orderId == null) return;
        List<OrderProduct> items = orderProductRepository.findByOrderId(orderId);
        for (OrderProduct item : items) {
            if (item.product != null && item.quantity != null && item.quantity > 0) {
                Product p = productRepository.findById(item.product.id);
                if (p != null) {
                    p.quantity = (p.quantity != null ? p.quantity : 0) + item.quantity;
                }
            }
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

        for (CartProduct cp : cart.cartProducts) {
            Product p = cp.product;
            if (cp.quantity > p.quantity) {
                return CheckoutResult.error("Sản phẩm [" + p.name + "] hiện chỉ còn " + p.quantity + " hộp trong kho. Vui lòng giảm số lượng để tiếp tục!");
            }
        }

        Order order = new Order();
        order.userId = managedUser.id;
        order.status = "PENDING";
        order.totalPrice = 0.0;
        order.totalProduct = 0;
        orderRepository.persist(order);

        double subtotal = 0.0;
        int totalProduct = 0;

        for (CartProduct cp : cart.cartProducts) {
            OrderProduct op = new OrderProduct(order, cp.product, cp.quantity, cp.product.price);
            orderProductRepository.persist(op);

            Product p = cp.product;
            p.quantity = p.quantity - cp.quantity;

            subtotal += (cp.product.price * cp.quantity);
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
