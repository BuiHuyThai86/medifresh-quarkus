package com.haui.model;

import jakarta.persistence.*;

@Entity
@Table(name = "order_product")
public class OrderProduct {

    @EmbeddedId
    public OrderProductId id; // Mở khóa public

    @ManyToOne
    @MapsId("orderId")
    @JoinColumn(name = "order_id")
    public Order order;

    @ManyToOne
    @MapsId("productId")
    @JoinColumn(name = "product_id")
    public Product product;

    public Integer quantity;
    public Double price;

    // Constructor
    public OrderProduct() {
    }

    // Constructor
    public OrderProduct(Order order, Product product, Integer quantity, Double price) {
        this.order = order;
        this.product = product;
        this.quantity = quantity;
        this.price = price;

        // Tạo ID ghép
        if (order != null && order.id != null && product != null && product.id != null) {
            this.id = new OrderProductId(order.id, product.id);
        } else {
            this.id = new OrderProductId();
        }
    }
    //hàm tính thành tiền
    public Double getLineTotal() {
        if (price != null && quantity != null) {
            return price * quantity;
        }
        return 0.0;
    }
}