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
        if (user != null) {
            return user.phone;
        }
        return null;
    }

    public String getShippingAddress() {
        if (user != null) {
            return user.address;
        }
        return null;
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
        LocalDateTime dt = (updatedDate != null) ? updatedDate : createdDate;
        if (dt == null) return "Chưa có ngày";
        return dt.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    // ==========================================
    //CẬP NHẬT THỜI GIAN VÀ TRẠNG THÁI
    // ==========================================

    @PrePersist
    protected void onCreate() {
        if (createdDate == null) {
            createdDate = LocalDateTime.now();
        }
        if (updatedDate == null) {
            updatedDate = LocalDateTime.now();
        }
        if (status == null) {
            status = "PENDING";
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedDate = LocalDateTime.now();
    }
}