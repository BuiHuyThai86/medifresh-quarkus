package com.haui.controller;

import com.haui.model.Cart;
import com.haui.model.CartProduct;
import com.haui.model.Order;
import com.haui.model.User;
import com.haui.service.CartService;
import com.haui.service.OrderService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.RestForm;

import java.net.URI;
import java.text.DecimalFormat;
import java.util.List;

@Path("/checkout")
public class CheckoutResource {

    private static final Logger LOG = Logger.getLogger(CheckoutResource.class);

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    CartService cartService;

    @Inject
    OrderService orderService;

    @Inject
    @Location("client/checkout.html")
    Template checkoutTemplate;

    @Inject
    @Location("client/order-success.html")
    Template orderSuccessTemplate;

    @ConfigProperty(name = "app.payment.simulate-paid-enabled", defaultValue = "false")
    boolean simulatePaidEnabled;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public Response checkoutPage() {
        if (identity.isAnonymous()) {
            return Response.seeOther(URI.create("/login")).build();
        }

        try {
            User user = userService.getCurrentUser(identity);
            if (user == null) {
                return Response.ok(checkoutTemplate.data("error", "Không tìm thấy thông tin người dùng")).build();
            }

            Cart cart = cartService.getCartByUserId(user.id);
            if (cart == null || cart.cartProducts == null || cart.cartProducts.isEmpty()) {
                return Response.seeOther(URI.create("/cart")).build();
            }

            List<CartProduct> cartProducts = cart.cartProducts;
            double subtotal = cartProducts.stream()
                    .mapToDouble(cp -> cp.quantity * cp.product.price)
                    .sum();
            double total = subtotal + OrderService.SHIPPING_FEE;

            DecimalFormat formatter = new DecimalFormat("#,###");

            return Response.ok(checkoutTemplate
                    .data("user", user)
                    .data("cartProducts", cartProducts)
                    .data("cartCount", cart.sum != null ? cart.sum : 0)
                    .data("subtotal", formatter.format(subtotal))
                    .data("shipping", formatter.format(OrderService.SHIPPING_FEE))
                    .data("total", formatter.format(total))
                    .data("identity", identity)
                    .data("activeNav", "cart")
                    .data("error", null)).build();
        } catch (Exception e) {
            LOG.error("Error rendering checkout page", e);
            return Response.ok(checkoutTemplate
                    .data("identity", identity)
                    .data("user", userService.getCurrentUser(identity))
                    .data("cartCount", 0)
                    .data("activeNav", "cart")
                    .data("error", "Có lỗi xảy ra: " + e.getMessage())).build();
        }
    }

    @POST
    @Consumes(MediaType.APPLICATION_FORM_URLENCODED)
    @Produces(MediaType.TEXT_HTML)
    public Response processCheckout(
            @RestForm("shippingAddress") String shippingAddress,
            @RestForm("customerPhone") String customerPhone,
            @RestForm("paymentMethod") @DefaultValue("COD") String paymentMethod
    ) {
        if (identity.isAnonymous()) {
            return Response.seeOther(URI.create("/login")).build();
        }

        try {
            User user = userService.getCurrentUser(identity);
            if (user == null) {
                return Response.ok(checkoutTemplate.data("error", "Không tìm thấy người dùng")).build();
            }

            Cart cart = cartService.getCartByUserId(user.id);
            if (cart == null || cart.cartProducts == null || cart.cartProducts.isEmpty()) {
                return Response.seeOther(URI.create("/cart")).build();
            }

            OrderService.CheckoutResult result = orderService.placeOrder(user, shippingAddress, customerPhone, paymentMethod);
            if (!result.isSuccess()) {
                return renderCheckoutError(user, cart, result.errorMessage);
            }

            Order order = result.order;
            LOG.infof("Order created successfully: #%d", order.id);
            long finalAmount = Math.round(order.totalPrice);

            boolean canSimulatePaid = simulatePaidEnabled || identity.hasRole("ADMIN");

            return Response.ok(orderSuccessTemplate
                    .data("order", order)
                    .data("successMessage", "Đặt hàng thành công!")
                    .data("user", user)
                    .data("cartCount", 0)
                    .data("paymentMethod", paymentMethod)
                    .data("canSimulatePaid", canSimulatePaid)
                    .data("finalAmount", finalAmount)
                    .data("identity", identity)
                    .data("activeNav", "orders")).build();
        } catch (OrderService.InsufficientStockException | OrderService.ExpiredProductException e) {
            LOG.warnf("Checkout blocked: %s", e.getMessage());
            User currentUser = userService.getCurrentUser(identity);
            Cart cart = currentUser != null ? cartService.getCartByUserId(currentUser.id) : null;
            return renderCheckoutError(currentUser, cart, e.getMessage());
        } catch (Exception e) {
            LOG.error("Error processing checkout", e);
            User currentUser = userService.getCurrentUser(identity);
            Cart cart = currentUser != null ? cartService.getCartByUserId(currentUser.id) : null;
            return renderCheckoutError(currentUser, cart, "Có lỗi xảy ra khi đặt hàng, vui lòng thử lại.");
        }
    }

    private Response renderCheckoutError(User user, Cart cart, String errorMessage) {
        if (cart != null && cart.cartProducts != null && !cart.cartProducts.isEmpty()) {
            DecimalFormat formatter = new DecimalFormat("#,###");
            double subtotal = cart.cartProducts.stream()
                    .mapToDouble(item -> item.quantity * item.product.price)
                    .sum();
            double total = subtotal + OrderService.SHIPPING_FEE;

            return Response.ok(checkoutTemplate
                    .data("user", user)
                    .data("cartProducts", cart.cartProducts)
                    .data("cartCount", cart.sum != null ? cart.sum : 0)
                    .data("subtotal", formatter.format(subtotal))
                    .data("shipping", formatter.format(OrderService.SHIPPING_FEE))
                    .data("total", formatter.format(total))
                    .data("identity", identity)
                    .data("activeNav", "cart")
                    .data("error", errorMessage)).build();
        }

        return Response.ok(checkoutTemplate
                .data("identity", identity)
                .data("user", user)
                .data("cartCount", 0)
                .data("activeNav", "cart")
                .data("error", errorMessage)).build();
    }
}
