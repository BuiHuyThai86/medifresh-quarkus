package com.haui.repository;

import com.haui.model.Cart;
import io.quarkus.hibernate.orm.panache.PanacheRepositoryBase;
import jakarta.enterprise.context.ApplicationScoped;

@ApplicationScoped
public class CartRepository implements PanacheRepositoryBase<Cart, Integer> {

    public Cart findByUserId(Integer userId) {
        return find("user.id", userId).firstResult();
    }
}
