package com.haui.service;

import com.haui.model.Order;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OrderServiceRevenueTest {

    private Order buildOrder(Long id, String status, String paymentMethod, Double totalPrice, LocalDateTime updatedAt) {
        Order o = new Order();
        o.id = id;
        o.status = status;
        o.paymentMethod = paymentMethod;
        o.totalPrice = totalPrice;
        o.updatedAt = updatedAt;
        o.updatedDate = updatedAt;
        o.createdDate = updatedAt;
        return o;
    }

    @Test
    void testSplitRevenueOnlyCountsCompletedOrders() {
        LocalDateTime now = LocalDateTime.now();
        List<Order> orders = List.of(
                buildOrder(1L, "COMPLETED", "COD", 100_000.0, now),
                buildOrder(2L, "COMPLETED", null, 200_000.0, now),            // null defaults to cash/COD
                buildOrder(3L, "COMPLETED", "BANK_TRANSFER", 300_000.0, now),
                buildOrder(4L, "COMPLETED", "QR", 100_000.0, now),
                buildOrder(5L, "COMPLETED", "vnpay", 50_000.0, now),
                buildOrder(6L, "COMPLETED", "TRANSFER", 50_000.0, now),
                buildOrder(7L, "PENDING", "COD", 999_000.0, now),             // excluded
                buildOrder(8L, "PROCESSING", "QR", 888_000.0, now),           // excluded
                buildOrder(9L, "CANCELLED", "BANK_TRANSFER", 777_000.0, now)  // excluded
        );

        OrderService.RevenueBreakdown result = OrderService.calculateRevenueBreakdown(orders, null, null, "all");

        assertEquals(300_000.0, result.cashRevenue, 0.001);
        assertEquals(2L, result.cashOrderCount);
        assertEquals(500_000.0, result.transferRevenue, 0.001);
        assertEquals(4L, result.transferOrderCount);
        assertEquals(800_000.0, result.totalRevenue, 0.001);
        assertEquals(6L, result.totalOrderCount);
        assertEquals(38, result.cashPercent);
        assertEquals(62, result.transferPercent);
    }

    @Test
    void testSplitRevenueFiltersByDateRange() {
        LocalDate today = LocalDate.now();
        LocalDateTime todayNoon = today.atTime(12, 0);
        LocalDateTime yesterdayNoon = today.minusDays(1).atTime(12, 0);
        LocalDateTime lastMonth = today.withDayOfMonth(1).minusDays(2).atTime(12, 0);

        List<Order> orders = List.of(
                buildOrder(1L, "COMPLETED", "COD", 150_000.0, todayNoon),
                buildOrder(2L, "COMPLETED", "QR", 350_000.0, todayNoon),
                buildOrder(3L, "COMPLETED", "COD", 200_000.0, yesterdayNoon),
                buildOrder(4L, "COMPLETED", "BANK_TRANSFER", 400_000.0, lastMonth)
        );

        OrderService.RevenueBreakdown todayBreakdown = OrderService.calculateRevenueBreakdown(
                orders,
                today.atStartOfDay(),
                today.atTime(23, 59, 59, 999999999),
                "today"
        );
        assertEquals(150_000.0, todayBreakdown.cashRevenue, 0.001);
        assertEquals(1L, todayBreakdown.cashOrderCount);
        assertEquals(350_000.0, todayBreakdown.transferRevenue, 0.001);
        assertEquals(1L, todayBreakdown.transferOrderCount);
        assertEquals(30, todayBreakdown.cashPercent);
        assertEquals(70, todayBreakdown.transferPercent);

        OrderService.RevenueBreakdown monthBreakdown = OrderService.calculateRevenueBreakdown(
                orders,
                today.withDayOfMonth(1).atStartOfDay(),
                today.atTime(23, 59, 59, 999999999),
                "month"
        );
        // Includes today (150k cash + 350k transfer) and yesterday only if yesterday is in the same month
        if (yesterdayNoon.toLocalDate().getMonth() == today.getMonth()) {
            assertEquals(350_000.0, monthBreakdown.cashRevenue, 0.001);
            assertEquals(2L, monthBreakdown.cashOrderCount);
            assertEquals(350_000.0, monthBreakdown.transferRevenue, 0.001);
            assertEquals(1L, monthBreakdown.transferOrderCount);
            assertEquals(50, monthBreakdown.cashPercent);
            assertEquals(50, monthBreakdown.transferPercent);
        } else {
            assertEquals(150_000.0, monthBreakdown.cashRevenue, 0.001);
            assertEquals(350_000.0, monthBreakdown.transferRevenue, 0.001);
        }
    }

    @Test
    void testEmptyOrdersReturnZeroPercentages() {
        OrderService.RevenueBreakdown result = OrderService.calculateRevenueBreakdown(List.of(), null, null, "all");
        assertEquals(0.0, result.cashRevenue, 0.001);
        assertEquals(0.0, result.transferRevenue, 0.001);
        assertEquals(0.0, result.totalRevenue, 0.001);
        assertEquals(0L, result.totalOrderCount);
        assertEquals(0, result.cashPercent);
        assertEquals(0, result.transferPercent);
    }

    @Test
    void testSimulatePaidTransitionsOrderIntoTransferRevenue() {
        LocalDateTime now = LocalDateTime.now();
        Order pendingQr = buildOrder(10L, "PENDING", "QR", 250_000.0, now);
        pendingQr.paymentStatus = "UNPAID";
        pendingQr.isPaid = false;

        OrderService.RevenueBreakdown before = OrderService.calculateRevenueBreakdown(List.of(pendingQr), null, null, "all");
        assertEquals(0.0, before.transferRevenue, 0.001);
        assertEquals(0L, before.transferOrderCount);

        // Simulate successful payment confirmation: ONLY paymentStatus changes, status stays PENDING
        pendingQr.paymentStatus = "PAID";
        pendingQr.isPaid = true;
        pendingQr.paidAt = now;

        assertEquals("PENDING", pendingQr.status);
        OrderService.RevenueBreakdown after = OrderService.calculateRevenueBreakdown(List.of(pendingQr), null, null, "all");
        assertEquals(250_000.0, after.transferRevenue, 0.001);
        assertEquals(1L, after.transferOrderCount);
        assertEquals(100, after.transferPercent);
        assertEquals(0.0, after.cashRevenue, 0.001);
    }

    @Test
    void testPaidTransferOrdersCountWithoutCompletedButCancelledAndUnpaidExcluded() {
        LocalDateTime now = LocalDateTime.now();

        Order unpaidPendingQr = buildOrder(11L, "PENDING", "QR", 100_000.0, now);
        unpaidPendingQr.paymentStatus = "UNPAID";
        unpaidPendingQr.isPaid = false;

        Order paidPendingQr = buildOrder(12L, "PENDING", "QR", 200_000.0, now);
        paidPendingQr.paymentStatus = "PAID";
        paidPendingQr.isPaid = true;
        paidPendingQr.paidAt = now;

        Order paidProcessingTransfer = buildOrder(13L, "PROCESSING", "BANK_TRANSFER", 300_000.0, now);
        paidProcessingTransfer.paymentStatus = "PAID";
        paidProcessingTransfer.isPaid = true;
        paidProcessingTransfer.paidAt = now;

        Order cancelledPaidQr = buildOrder(14L, "CANCELLED", "QR", 400_000.0, now);
        cancelledPaidQr.paymentStatus = "PAID";
        cancelledPaidQr.isPaid = true;
        cancelledPaidQr.paidAt = now;

        Order paidPendingCod = buildOrder(15L, "PENDING", "COD", 500_000.0, now);
        paidPendingCod.paymentStatus = "PAID";
        paidPendingCod.isPaid = true;

        OrderService.RevenueBreakdown result = OrderService.calculateRevenueBreakdown(
                List.of(unpaidPendingQr, paidPendingQr, paidProcessingTransfer, cancelledPaidQr, paidPendingCod),
                null,
                null,
                "all"
        );

        assertEquals(500_000.0, result.transferRevenue, 0.001);
        assertEquals(2L, result.transferOrderCount);
        assertEquals(0.0, result.cashRevenue, 0.001);
        assertEquals(0L, result.cashOrderCount);
        assertEquals(500_000.0, result.totalRevenue, 0.001);
        assertEquals(2L, result.totalOrderCount);
    }
}
