package com.haui.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Long id;

    @Column(name = "user_id")
    public Integer userId;

    @Column(name = "total_price")
    public Double totalPrice;

    @Column(name = "total_product")
    public Integer totalProduct;

    @Column(name = "status")
    public String status;

    @Column(name = "created_date")
    public LocalDateTime createdDate;

    @Column(name = "updated_date")
    public LocalDateTime updatedDate;

    @Column(name = "updated_at")
    public LocalDateTime updatedAt;

    @Column(name = "cancel_reason", length = 500)
    public String cancelReason;

    @Column(name = "customer_phone", length = 30)
    public String customerPhone;

    @Column(name = "shipping_address", length = 500)
    public String shippingAddress;

    @Column(name = "payment_method", length = 30)
    public String paymentMethod;

    @Column(name = "payment_status", length = 20)
    public String paymentStatus = "UNPAID";

    @Column(name = "is_paid")
    public Boolean isPaid = false;

    @Column(name = "paid_at")
    public LocalDateTime paidAt;

    @Column(name = "note", length = 500)
    public String note;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    public List<OrderProduct> orderProducts = new ArrayList<>();

    // Quan hệ với User để lấy thông tin khách hàng
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    public User user;

    // ==========================================
    // HELPER METHODS
    // ==========================================

    public String getCustomerName() {
        if (user != null) {
            return user.fullName;
        }
        return null;
    }

    public String getCustomerPhone() {
        if (customerPhone != null && !customerPhone.isBlank()) {
            return customerPhone;
        }
        if (user != null) {
            return user.phone;
        }
        return null;
    }

    public String getShippingAddress() {
        if (shippingAddress != null && !shippingAddress.isBlank()) {
            return shippingAddress;
        }
        if (user != null) {
            return user.address;
        }
        return null;
    }

    public boolean isBankTransfer() {
        if (paymentMethod == null) {
            return false;
        }
        String pm = paymentMethod.trim().toUpperCase();
        return "BANK_TRANSFER".equals(pm)
                || "QR".equals(pm)
                || "VNPAY".equals(pm)
                || "TRANSFER".equals(pm);
    }

    public String getPaymentMethodLabel() {
        if (isBankTransfer()) {
            return "Chuyển khoản";
        }
        return "Tiền mặt / COD";
    }
    public String getFormattedTotal() {
        if (this.totalPrice == null) return "0";
        java.text.DecimalFormat formatter = new java.text.DecimalFormat("#,###");
        return formatter.format(this.totalPrice);
    }

    public String getFormattedCreatedDate() {
        if (createdDate == null) return "Chưa có ngày";
        return createdDate.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    public String getFormattedCompletedDate() {
        LocalDateTime dt = (updatedAt != null) ? updatedAt : ((updatedDate != null) ? updatedDate : createdDate);
        if (dt == null) return "Chưa có ngày";
        return dt.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    public String getFormattedUpdatedAt() {
        LocalDateTime dt = (updatedAt != null) ? updatedAt : updatedDate;
        if (dt == null) return "Chưa cập nhật";
        return dt.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    public boolean isPaidFlag() {
        return "PAID".equalsIgnoreCase(paymentStatus) || Boolean.TRUE.equals(isPaid);
    }

    public String getPaymentStatusLabel() {
        return isPaidFlag() ? "Đã thanh toán" : "Chưa thanh toán";
    }

    public String getFormattedPaidAt() {
        if (paidAt == null) return "";
        return paidAt.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    // ==========================================
    //CẬP NHẬT THỜI GIAN VÀ TRẠNG THÁI
    // ==========================================

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdDate == null) {
            createdDate = now;
        }
        if (updatedDate == null) {
            updatedDate = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (status == null) {
            status = "PENDING";
        }
        if (paymentStatus == null || paymentStatus.isBlank()) {
            paymentStatus = "UNPAID";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        LocalDateTime now = LocalDateTime.now();
        updatedDate = now;
        updatedAt = now;
    }
}