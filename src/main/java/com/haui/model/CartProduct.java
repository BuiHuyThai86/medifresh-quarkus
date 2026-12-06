package com.haui.model;

import jakarta.persistence.*;
import java.text.DecimalFormat;

@Entity
@Table(name = "cart_product")
public class CartProduct {

    @EmbeddedId
    public CartProductId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("cartId")
    @JoinColumn(name = "cart_id")
    public Cart cart;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("productId")
    @JoinColumn(name = "product_id")
    public Product product;

    @Column(name = "quantity", nullable = false)
    public Integer quantity;

    @Column(name = "price")
    public Double price;

    public CartProduct() {
    }

    // Constructor
    public CartProduct(Cart cart, Product product, Integer quantity, Double price) {
        this.cart = cart;
        this.product = product;
        this.quantity = quantity;
        this.price = price;
        this.id = new CartProductId(cart.id, product.id);
    }

    // ========================================================================
    // MA THUẬT 3: Các hàm xử lý giao diện Qute (Thay thế JSTL)
    // ========================================================================

    // Tự động tính Thành tiền cho 1 món và format (VD: 150,000)
    public String getFormattedTotal() {
        if (price == null || quantity == null) return "0";
        DecimalFormat formatter = new DecimalFormat("#,###");
        return formatter.format(price * quantity);
    }

    // Tự động format Đơn giá
    public String getFormattedPrice() {
        if (price == null) return "0";
        DecimalFormat formatter = new DecimalFormat("#,###");
        return formatter.format(price);
    }
    // Thêm hàm này để tính Thành tiền của từng sản phẩm
    // Trả về chuỗi đã được format thay vì số Double
    public String getFormattedLineTotal() {
        double total = this.product.price * this.quantity;
        java.text.DecimalFormat formatter = new java.text.DecimalFormat("#,###");
        return formatter.format(total);
    }
}