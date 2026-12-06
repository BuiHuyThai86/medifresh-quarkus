package com.haui.service;

import com.haui.model.Cart;
import com.haui.model.CartProduct;
import com.haui.model.Product;
import com.haui.model.User;
import com.haui.repository.CartProductRepository;
import com.haui.repository.CartRepository;
import com.haui.repository.ProductRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

@ApplicationScoped
public class CartService {

    @Inject
    CartRepository cartRepository;

    @Inject
    CartProductRepository cartProductRepository;

    @Inject
    ProductRepository productRepository;

    public Cart getCartByUserId(Integer userId) {
        if (userId == null) {
            return null;
        }
        return cartRepository.findByUserId(userId);
    }

    public int getCartCount(User user) {
        if (user == null) {
            return 0;
        }
        Cart cart = cartRepository.findByUserId(user.id);
        return cart != null && cart.sum != null ? cart.sum : 0;
    }

    @Transactional
    public void addToCart(User user, int productId, int quantity) {
        Cart cart = cartRepository.findByUserId(user.id);
        if (cart == null) {
            cart = new Cart();
            cart.user = user;
            cart.sum = 0;
            cartRepository.persist(cart);
        }

        Product product = productRepository.findById(productId);
        if (product == null) {
            return;
        }

        CartProduct existing = cartProductRepository.findByCartAndProduct(cart.id, product.id);
        int qtyToAdd = Math.max(1, quantity);

        if (existing != null) {
            existing.quantity += qtyToAdd;
        } else {
            cart.sum = (cart.sum != null ? cart.sum : 0) + 1;
            CartProduct newCP = new CartProduct(cart, product, qtyToAdd, product.price);
            cartProductRepository.persist(newCP);
        }
    }

    @Transactional
    public void updateQuantity(User user, int productId, int quantity) {
        Cart cart = cartRepository.findByUserId(user.id);
        if (cart == null) {
            return;
        }
        CartProduct cartProduct = cartProductRepository.findByCartAndProduct(cart.id, productId);
        if (cartProduct != null) {
            cartProduct.quantity = Math.max(1, quantity);
        }
    }

    @Transactional
    public void removeItem(User user, int productId) {
        Cart cart = cartRepository.findByUserId(user.id);
        if (cart == null) {
            return;
        }
        long deleted = cartProductRepository.delete("cart.id = ?1 and product.id = ?2", cart.id, productId);
        if (deleted > 0) {
            cart.sum = Math.max(0, (cart.sum != null ? cart.sum : 0) - 1);
        }
    }

    @Transactional
    public void clearCart(User user) {
        Cart cart = cartRepository.findByUserId(user.id);
        if (cart == null) {
            return;
        }
        cartProductRepository.delete("cart.id", cart.id);
        cart.sum = 0;
    }
}
