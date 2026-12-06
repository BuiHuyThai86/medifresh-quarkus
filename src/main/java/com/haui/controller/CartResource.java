package com.haui.controller;

import com.haui.model.Cart;
import com.haui.model.CartProduct;
import com.haui.model.User;
import com.haui.service.CartService;
import com.haui.service.OrderService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.text.DecimalFormat;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@Path("/cart")
public class CartResource {

    @Inject
    SecurityIdentity securityIdentity;

    @Inject
    UserService userService;

    @Inject
    CartService cartService;

    @Inject
    @Location("client/cart.html")
    Template cartTemplate;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public Response viewCart(@RestQuery String error) {
        User user = userService.getCurrentUser(securityIdentity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        Cart cart = cartService.getCartByUserId(user.id);
        List<CartProduct> products = (cart != null && cart.cartProducts != null)
                ? cart.cartProducts
                : Collections.emptyList();

        double total = products.stream().mapToDouble(cp -> cp.price * cp.quantity).sum();
        int cartCount = cart != null && cart.sum != null ? cart.sum : 0;

        DecimalFormat formatter = new DecimalFormat("#,###");
        String formattedSubtotal = formatter.format(total);
        String formattedFinalTotal = formatter.format(total + OrderService.SHIPPING_FEE);

        TemplateInstance instance = cartTemplate
                .data("cartProducts", products)
                .data("total", total)
                .data("formattedSubtotal", formattedSubtotal)
                .data("formattedFinalTotal", formattedFinalTotal)
                .data("cartCount", cartCount)
                .data("error", error)
                .data("identity", securityIdentity)
                .data("user", user)
                .data("activeNav", "cart");

        return Response.ok(instance).build();
    }

    @POST
    @Path("/api/add")
    @Produces(MediaType.APPLICATION_JSON)
    public Response addToCartAjax(
            @RestForm("id") int idProduct,
            @RestForm("quantity") Integer quantityParam
    ) {
        User user = userService.getCurrentUser(securityIdentity);
        if (user == null) {
            return Response.status(Response.Status.UNAUTHORIZED)
                    .entity(Map.of(
                            "success", false,
                            "redirect", "/login",
                            "message", "Vui lòng đăng nhập để thêm sản phẩm vào giỏ hàng."
                    ))
                    .build();
        }

        int qtyToAdd = (quantityParam != null && quantityParam > 0) ? quantityParam : 1;
        try {
            cartService.addToCart(user, idProduct, qtyToAdd);
            int updatedCount = cartService.getCartCount(user);

            return Response.ok(Map.of(
                    "success", true,
                    "cartCount", updatedCount,
                    "message", "Đã thêm sản phẩm vào giỏ hàng!"
            )).build();
        } catch (CartService.CartValidationException e) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of(
                            "success", false,
                            "message", e.getMessage()
                    ))
                    .build();
        }
    }

    @POST
    @Path("/add")
    public Response addToCart(
            @RestForm("id") int idProduct,
            @RestForm("quantity") Integer quantityParam,
            @RestForm("unit") String unitParam
    ) {
        User user = userService.getCurrentUser(securityIdentity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        int qtyToAdd = (quantityParam != null && quantityParam > 0) ? quantityParam : 1;
        try {
            cartService.addToCart(user, idProduct, qtyToAdd);
            return Response.seeOther(URI.create("/cart")).build();
        } catch (CartService.CartValidationException e) {
            String encoded = java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
            return Response.seeOther(URI.create("/cart?error=" + encoded)).build();
        }
    }

    @POST
    @Path("/update")
    public Response updateCart(@RestForm("id") int idProduct, @RestForm("quantity") int quantity) {
        User user = userService.getCurrentUser(securityIdentity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        try {
            cartService.updateQuantity(user, idProduct, quantity);
            return Response.seeOther(URI.create("/cart")).build();
        } catch (CartService.CartValidationException e) {
            String encoded = java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
            return Response.seeOther(URI.create("/cart?error=" + encoded)).build();
        }
    }

    @POST
    @Path("/cancel")
    public Response cancel(@RestForm("id") int idProduct) {
        User user = userService.getCurrentUser(securityIdentity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        cartService.removeItem(user, idProduct);
        return Response.seeOther(URI.create("/cart")).build();
    }

    @POST
    @Path("/clear")
    public Response clearCart() {
        User user = userService.getCurrentUser(securityIdentity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        cartService.clearCart(user);
        return Response.seeOther(URI.create("/cart")).build();
    }

    @GET
    @Path("/checkout")
    public Response goToCheckout() {
        if (securityIdentity.isAnonymous()) {
            return Response.seeOther(URI.create("/login")).build();
        }
        return Response.seeOther(URI.create("/checkout")).build();
    }
}
