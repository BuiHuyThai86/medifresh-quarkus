package com.haui.repository;

import com.haui.model.CartProduct;
import com.haui.model.CartProductId;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class CartProductRepository implements PanacheRepositoryBase<CartProduct, CartProductId> {

    public CartProduct findByCartAndProduct(Integer cartId, Integer productId) {
        return find("cart.id = ?1 and product.id = ?2", cartId, productId).firstResult();
    }

    public long deleteByProductId(Integer productId) {
        return delete("product.id", productId);
    }
}
