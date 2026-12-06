package com.haui.repository;

import com.haui.model.OrderProduct;
import com.haui.model.OrderProductId;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

import java.util.List;

@ApplicationScoped
public class OrderProductRepository implements PanacheRepositoryBase<OrderProduct, OrderProductId> {

    public List<OrderProduct> findByOrderId(Long orderId) {
        return list("order.id", orderId);
    }

    public long deleteByProductId(Integer productId) {
        return delete("product.id", productId);
    }
}
