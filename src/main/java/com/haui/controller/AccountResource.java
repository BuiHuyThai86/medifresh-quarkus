package com.haui.controller;

import com.haui.model.Order;
import com.haui.model.User;
import com.haui.service.CartService;
import com.haui.service.OrderService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.util.List;
import java.util.Map;

@Path("/")
public class AccountResource {

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    CartService cartService;

    @Inject
    OrderService orderService;

    @Inject
    @Location("client/orders.html")
    Template ordersTemplate;

    @Inject
    @Location("client/profile.html")
    Template profileTemplate;

    @ConfigProperty(name = "app.payment.simulate-paid-enabled", defaultValue = "false")
    boolean simulatePaidEnabled;

    @GET
    @Path("/orders")
    @Produces(MediaType.TEXT_HTML)
    public Response myOrders(
            @RestQuery String cancelled,
            @RestQuery String error
    ) {
        User user = userService.getCurrentUser(identity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        List<Order> orders = orderService.getOrdersByUserId(user.id);
        int cartCount = cartService.getCartCount(user);
        boolean canSimulatePaid = simulatePaidEnabled || identity.hasRole("ADMIN");

        return Response.ok(ordersTemplate
                .data("orders", orders)
                .data("user", user)
                .data("cartCount", cartCount)
                .data("identity", identity)
                .data("activeNav", "orders")
                .data("canSimulatePaid", canSimulatePaid)
                .data("cancelled", "true".equals(cancelled))
                .data("error", error))
                .build();
    }

    @POST
    @Path("/orders/{id}/simulate-paid")
    @Produces(MediaType.APPLICATION_JSON)
    public Response simulatePaid(
            @PathParam("id") Long id,
            @HeaderParam("Accept") String acceptHeader
    ) {
        User user = userService.getCurrentUser(identity);
        boolean wantsJson = acceptHeader != null && acceptHeader.contains(MediaType.APPLICATION_JSON);

        if (user == null) {
            if (wantsJson) {
                return Response.status(Response.Status.UNAUTHORIZED)
                        .entity(Map.of("success", false, "message", "Vui lòng đăng nhập để thực hiện thao tác này."))
                        .build();
            }
            return Response.seeOther(URI.create("/login")).build();
        }

        boolean isAdmin = identity.hasRole("ADMIN");
        if (!simulatePaidEnabled && !isAdmin) {
            return Response.status(Response.Status.FORBIDDEN)
                    .entity(Map.of("success", false, "message", "Tính năng giả lập thanh toán chỉ khả dụng trong môi trường dev/test hoặc tài khoản ADMIN."))
                    .build();
        }

        OrderService.SimulatePaidResult result = orderService.simulateBankTransferPaid(id, user.id, isAdmin);
        if (result.isSuccess()) {
            if (wantsJson) {
                return Response.ok(Map.of(
                        "success", true,
                        "paymentStatus", "PAID",
                        "paymentStatusLabel", "Đã thanh toán",
                        "paidAt", result.paidAt != null ? result.paidAt : "",
                        "message", result.message
                )).build();
            }
            return Response.seeOther(URI.create("/orders")).build();
        }

        Response.Status httpStatus = switch (result.outcome) {
            case NOT_FOUND -> Response.Status.NOT_FOUND;
            case FORBIDDEN -> Response.Status.FORBIDDEN;
            default -> Response.Status.BAD_REQUEST;
        };
        return Response.status(httpStatus)
                .entity(Map.of("success", false, "message", result.message))
                .build();
    }

    @POST
    @Path("/orders/{id}/cancel")
    public Response cancelOrder(
            @PathParam("id") Long id,
            @RestForm String cancelReason
    ) {
        User user = userService.getCurrentUser(identity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        boolean ok = orderService.cancelOwnPendingOrder(id, user.id, cancelReason);
        if (!ok) {
            return Response.seeOther(URI.create("/orders?error=cannot_cancel")).build();
        }
        return Response.seeOther(URI.create("/orders?cancelled=true")).build();
    }

    @GET
    @Path("/profile")
    @Produces(MediaType.TEXT_HTML)
    public Response profile(
            @RestQuery String updated,
            @RestQuery String passwordUpdated
    ) {
        User user = userService.getCurrentUser(identity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        return Response.ok(profileTemplate
                .data("user", user)
                .data("cartCount", cartService.getCartCount(user))
                .data("identity", identity)
                .data("activeNav", "profile")
                .data("success", "true".equals(updated) ? "Cập nhật thông tin cá nhân thành công!" : null)
                .data("error", null)
                .data("pwdSuccess", "true".equals(passwordUpdated) ? "Đổi mật khẩu thành công!" : null)
                .data("pwdError", null))
                .build();
    }

    @POST
    @Path("/profile/update")
    @Produces(MediaType.TEXT_HTML)
    public Response updateProfile(
            @RestForm String fullName,
            @RestForm String phone,
            @RestForm String address
    ) {
        User user = userService.getCurrentUser(identity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        String error = userService.updateProfile(user.id, fullName, phone, address);
        if (error != null) {
            User refreshed = userService.getUserById(user.id);
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(profileTemplate
                            .data("user", refreshed)
                            .data("cartCount", cartService.getCartCount(refreshed))
                            .data("identity", identity)
                            .data("activeNav", "profile")
                            .data("success", null)
                            .data("error", error)
                            .data("pwdSuccess", null)
                            .data("pwdError", null))
                    .build();
        }
        return Response.seeOther(URI.create("/profile?updated=true")).build();
    }

    @POST
    @Path("/profile/password")
    @Produces(MediaType.TEXT_HTML)
    public Response changePassword(
            @RestForm String currentPassword,
            @RestForm String newPassword,
            @RestForm String confirmPassword
    ) {
        User user = userService.getCurrentUser(identity);
        if (user == null) {
            return Response.seeOther(URI.create("/login")).build();
        }

        String error = userService.changePassword(user.id, currentPassword, newPassword, confirmPassword);
        if (error != null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(profileTemplate
                            .data("user", user)
                            .data("cartCount", cartService.getCartCount(user))
                            .data("identity", identity)
                            .data("activeNav", "profile")
                            .data("success", null)
                            .data("error", null)
                            .data("pwdSuccess", null)
                            .data("pwdError", error))
                    .build();
        }
        return Response.seeOther(URI.create("/profile?passwordUpdated=true")).build();
    }
}
