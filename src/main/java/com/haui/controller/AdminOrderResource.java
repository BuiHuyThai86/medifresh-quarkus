package com.haui.controller;

import com.haui.model.Order;
import com.haui.model.OrderProduct;
import com.haui.service.OrderService;
import com.haui.service.ProductService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HeaderParam;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Path("/admin/orders")
@RolesAllowed("ADMIN")
public class AdminOrderResource {

    @Inject
    @Location("admin/admin-orders.html")
    Template adminOrdersTemplate;

    @Inject
    @Location("admin/order-detail.html")
    Template orderDetailTemplate;

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    OrderService orderService;

    @Inject
    ProductService productService;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance orderList(
            @RestQuery String status,
            @RestQuery String search,
            @RestQuery Integer page,
            @RestQuery Integer size
    ) {
        long totalAll = orderService.countAll();
        long pending = orderService.countByStatus("PENDING");
        long processing = orderService.countByStatus("PROCESSING");
        long completed = orderService.countByStatus("COMPLETED");
        long cancelled = orderService.countByStatus("CANCELLED");

        List<Order> allOrders = orderService.getAllOrdersDesc();

        if (status != null && !status.trim().isEmpty() && !"ALL".equalsIgnoreCase(status.trim())) {
            String filterStatus = status.trim();
            allOrders = allOrders.stream()
                    .filter(o -> filterStatus.equalsIgnoreCase(o.status))
                    .collect(Collectors.toList());
        }

        if (search != null && !search.trim().isEmpty()) {
            String term = search.trim().toLowerCase().replace("#", "");
            allOrders = allOrders.stream()
                    .filter(o -> {
                        boolean matchId = o.id != null && String.valueOf(o.id).contains(term);
                        boolean matchName = o.user != null && o.user.fullName != null && o.user.fullName.toLowerCase().contains(term);
                        boolean matchUsername = o.user != null && o.user.username != null && o.user.username.toLowerCase().contains(term);
                        boolean matchPhone = o.user != null && o.user.phone != null && o.user.phone.contains(term);
                        boolean matchAddress = o.user != null && o.user.address != null && o.user.address.toLowerCase().contains(term);
                        return matchId || matchName || matchUsername || matchPhone || matchAddress;
                    })
                    .collect(Collectors.toList());
        }

        int pageSize = (size != null && size > 0) ? size : 10;
        int totalItems = allOrders.size();
        int totalPages = Math.max(1, (int) Math.ceil((double) totalItems / pageSize));
        int pageNum = (page != null && page > 0) ? page : 1;
        int currentPage = Math.max(1, Math.min(pageNum, totalPages));
        int fromIndex = (currentPage - 1) * pageSize;
        int toIndex = Math.min(fromIndex + pageSize, totalItems);

        List<Order> pagedOrders = (fromIndex < totalItems) ? allOrders.subList(fromIndex, toIndex) : Collections.emptyList();

        List<Integer> pageNumbers = new ArrayList<>();
        for (int i = 1; i <= totalPages; i++) {
            pageNumbers.add(i);
        }

        return adminOrdersTemplate
                .data("orders", pagedOrders)
                .data("allOrdersCount", totalAll)
                .data("totalOrders", totalItems)
                .data("pendingCount", pending)
                .data("processingCount", processing)
                .data("completedCount", completed)
                .data("cancelledCount", cancelled)
                .data("searchParam", search != null ? search.trim() : "")
                .data("statusParam", status != null ? status.trim() : "")
                .data("currentPage", currentPage)
                .data("totalPages", totalPages)
                .data("pageSize", pageSize)
                .data("pageNumbers", pageNumbers)
                .data("hasPrev", currentPage > 1)
                .data("hasNext", currentPage < totalPages)
                .data("prevPage", currentPage - 1)
                .data("nextPage", currentPage + 1)
                .data("startItem", totalItems > 0 ? fromIndex + 1 : 0)
                .data("endItem", toIndex)
                .data("users", userService.getAllUsers())
                .data("products", productService.getAllProducts())
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @GET
    @Path("/{id}")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance getOrderDetail(@PathParam("id") Long id) {
        Order order = orderService.getOrderById(id);
        if (order == null) {
            throw new NotFoundException("Không tìm thấy đơn hàng #" + id);
        }

        List<OrderProduct> orderDetails = orderService.getOrderProducts(id);
        DecimalFormat formatter = new DecimalFormat("#,###");
        String formattedTotal = (order.totalPrice != null) ? formatter.format(order.totalPrice) : "0";

        return orderDetailTemplate
                .data("order", order)
                .data("orderDetails", orderDetails)
                .data("formatter", formatter)
                .data("formattedTotal", formattedTotal)
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @POST
    @Path("/create")
    @Consumes({MediaType.APPLICATION_FORM_URLENCODED, MediaType.MULTIPART_FORM_DATA})
    public Response createOrder(
            @RestForm("userId") Integer userId,
            @RestForm("productIds") List<Integer> productIds,
            @RestForm("quantities") List<Integer> quantities,
            @RestForm("status") String status,
            @RestForm("customerPhone") String customerPhone,
            @RestForm("shippingAddress") String shippingAddress,
            @RestForm("paymentMethod") String paymentMethod,
            @RestForm("note") String note,
            @HeaderParam("Accept") String acceptHeader
    ) {
        boolean wantsJson = acceptHeader != null && acceptHeader.contains(MediaType.APPLICATION_JSON);

        if (productIds == null || quantities == null || productIds.isEmpty() || productIds.size() != quantities.size()) {
            String err = "Vui lòng chọn ít nhất 1 sản phẩm và nhập số lượng hợp lệ";
            if (wantsJson) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(java.util.Map.of("success", false, "error", err))
                        .type(MediaType.APPLICATION_JSON).build();
            }
            String encoded = java.net.URLEncoder.encode(err, java.nio.charset.StandardCharsets.UTF_8);
            return Response.seeOther(URI.create("/admin/orders?error=" + encoded)).build();
        }

        List<OrderService.ManualOrderItem> items = new ArrayList<>();
        for (int i = 0; i < productIds.size(); i++) {
            Integer pid = productIds.get(i);
            Integer qty = quantities.get(i);
            if (pid != null && qty != null && qty > 0) {
                items.add(new OrderService.ManualOrderItem(pid, qty));
            }
        }

        try {
            Order created = orderService.createManualOrder(
                    userId, items, status, customerPhone, shippingAddress, paymentMethod, note
            );
            if (wantsJson) {
                return Response.ok(java.util.Map.of("success", true, "orderId", created.id))
                        .type(MediaType.APPLICATION_JSON).build();
            }
            return Response.seeOther(URI.create("/admin/orders?created=true")).build();
        } catch (OrderService.InsufficientStockException | OrderService.ExpiredProductException | IllegalArgumentException e) {
            if (wantsJson) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(java.util.Map.of("success", false, "error", e.getMessage()))
                        .type(MediaType.APPLICATION_JSON).build();
            }
            String encoded = java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
            return Response.seeOther(URI.create("/admin/orders?error=" + encoded)).build();
        }
    }

    @POST
    @Path("/{id}/status")
    @Consumes({MediaType.APPLICATION_FORM_URLENCODED, MediaType.MULTIPART_FORM_DATA})
    public Response updateStatusByPath(
            @PathParam("id") Long id,
            @RestForm("status") String status,
            @RestForm("orderId") Long formOrderId,
            @RestForm("cancelReason") String cancelReason,
            @HeaderParam("Accept") String acceptHeader
    ) {
        Long orderId = (id != null) ? id : formOrderId;
        return processStatusUpdate(orderId, status, cancelReason, acceptHeader);
    }

    @POST
    @Path("/update-status")
    @Consumes({MediaType.APPLICATION_FORM_URLENCODED, MediaType.MULTIPART_FORM_DATA})
    public Response updateStatusByForm(
            @RestForm("orderId") Long orderId,
            @RestForm("status") String status,
            @RestForm("cancelReason") String cancelReason,
            @HeaderParam("Accept") String acceptHeader
    ) {
        return processStatusUpdate(orderId, status, cancelReason, acceptHeader);
    }

    private Response processStatusUpdate(Long orderId, String newStatus, String cancelReason, String acceptHeader) {
        OrderService.StatusUpdateResult result = orderService.updateOrderStatus(orderId, newStatus, cancelReason);
        boolean wantsJson = acceptHeader != null && acceptHeader.contains(MediaType.APPLICATION_JSON);

        if (result.isSuccess()) {
            if (wantsJson) {
                return Response.ok(java.util.Map.of("success", true, "message", result.message))
                        .type(MediaType.APPLICATION_JSON).build();
            }
            return Response.seeOther(URI.create("/admin/orders?status_updated=true")).build();
        }

        if (wantsJson) {
            Response.Status httpStatus = (result.outcome == OrderService.StatusUpdateOutcome.NOT_FOUND)
                    ? Response.Status.NOT_FOUND
                    : Response.Status.BAD_REQUEST;
            return Response.status(httpStatus)
                    .entity(java.util.Map.of("success", false, "error", result.message))
                    .type(MediaType.APPLICATION_JSON).build();
        }

        String encodedError = java.net.URLEncoder.encode(result.message, java.nio.charset.StandardCharsets.UTF_8);
        String redirectUrl = "/admin/orders?error=" + encodedError + (orderId != null ? "&orderId=" + orderId : "");
        return Response.seeOther(URI.create(redirectUrl)).build();
    }

    @POST
    @Path("/{id}/delete")
    @Consumes({MediaType.APPLICATION_FORM_URLENCODED, MediaType.MULTIPART_FORM_DATA})
    public Response cancelOrderPost(
            @PathParam("id") Long id,
            @RestForm("cancelReason") String cancelReason,
            @HeaderParam("Accept") String acceptHeader
    ) {
        OrderService.StatusUpdateResult result = orderService.cancelOrder(id, cancelReason);
        boolean wantsJson = acceptHeader != null && acceptHeader.contains(MediaType.APPLICATION_JSON);

        if (result.isSuccess()) {
            if (wantsJson) {
                return Response.ok(java.util.Map.of("success", true, "message", "Đã hủy đơn hàng thành công"))
                        .type(MediaType.APPLICATION_JSON).build();
            }
            return Response.seeOther(URI.create("/admin/orders?deleted=true")).build();
        }

        if (wantsJson) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(java.util.Map.of("success", false, "error", result.message))
                    .type(MediaType.APPLICATION_JSON).build();
        }

        String encodedError = java.net.URLEncoder.encode(result.message, java.nio.charset.StandardCharsets.UTF_8);
        return Response.seeOther(URI.create("/admin/orders?error=" + encodedError + (id != null ? "&cancelOrderId=" + id : ""))).build();
    }

    @GET
    @Path("/delete/{id}")
    public Response cancelOrderGet(@PathParam("id") Long id) {
        OrderService.StatusUpdateResult result = orderService.cancelOrder(id, "Hủy bởi quản trị viên");
        if (!result.isSuccess()) {
            String encodedError = java.net.URLEncoder.encode(result.message, java.nio.charset.StandardCharsets.UTF_8);
            return Response.seeOther(URI.create("/admin/orders?error=" + encodedError)).build();
        }
        return Response.seeOther(URI.create("/admin/orders?deleted=true")).build();
    }
}
