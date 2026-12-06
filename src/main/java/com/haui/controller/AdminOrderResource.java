package com.haui.controller;

import com.haui.model.Order;
import com.haui.model.OrderProduct;
import com.haui.service.OrderService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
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
    public Response createOrder(
            @RestForm("userId") Integer userId,
            @RestForm("totalProduct") Integer totalProduct,
            @RestForm("totalPrice") Double totalPrice,
            @RestForm("status") String status
    ) {
        orderService.createManualOrder(userId, totalProduct, totalPrice, status);
        return Response.seeOther(URI.create("/admin/orders")).build();
    }

    @POST
    @Path("/{id}/status")
    @Consumes({MediaType.APPLICATION_FORM_URLENCODED, MediaType.MULTIPART_FORM_DATA})
    public Response updateStatusByPath(
            @PathParam("id") Long id,
            @RestForm("status") String status,
            @RestForm("orderId") Long formOrderId
    ) {
        Long orderId = (id != null) ? id : formOrderId;
        return processStatusUpdate(orderId, status);
    }

    @POST
    @Path("/update-status")
    @Consumes({MediaType.APPLICATION_FORM_URLENCODED, MediaType.MULTIPART_FORM_DATA})
    public Response updateStatusByForm(
            @RestForm("orderId") Long orderId,
            @RestForm("status") String status
    ) {
        return processStatusUpdate(orderId, status);
    }

    private Response processStatusUpdate(Long orderId, String newStatus) {
        OrderService.StatusUpdateOutcome outcome = orderService.updateOrderStatusWithValidation(orderId, newStatus);
        return switch (outcome) {
            case INVALID_DATA -> Response.seeOther(URI.create("/admin/orders?error=invalid_data")).build();
            case NOT_FOUND -> Response.seeOther(URI.create("/admin/orders?error=order_not_found")).build();
            case INVALID_TRANSITION -> Response.seeOther(URI.create("/admin/orders?error=invalid_transition")).build();
            case UPDATED -> Response.seeOther(URI.create("/admin/orders?status_updated=true")).build();
        };
    }

    @POST
    @Path("/{id}/delete")
    public Response cancelOrderPost(@PathParam("id") Long id) {
        orderService.cancelOrder(id);
        return Response.seeOther(URI.create("/admin/orders?deleted=true")).build();
    }

    @GET
    @Path("/delete/{id}")
    public Response cancelOrderGet(@PathParam("id") Long id) {
        orderService.cancelOrder(id);
        return Response.seeOther(URI.create("/admin/orders?deleted=true")).build();
    }
}
