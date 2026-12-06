package com.haui.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Objects;

@Embeddable // Đánh dấu đây là một phần của khóa chính bị nhúng
public class CartProductId implements Serializable {

    @Column(name = "cart_id")
    public Integer cartId; // Đổi thành public hết cho nhẹ nợ

    @Column(name = "product_id")
    public Integer productId;

    // Constructor rỗng bắt buộc
    public CartProductId() {
    }

    public CartProductId(Integer cartId, Integer productId) {
        this.cartId = cartId;
        this.productId = productId;
    }

    // Với khóa chính kép,phải có 2 hàm equals và hashCode
    // để Database so sánh 2 bản ghi có trùng nhau không.
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        CartProductId that = (CartProductId) o;
        return Objects.equals(cartId, that.cartId) && Objects.equals(productId, that.productId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(cartId, productId);
    }
}