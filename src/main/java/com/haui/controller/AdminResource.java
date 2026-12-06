package com.haui.controller;

import com.haui.model.Order;
import com.haui.model.Product;
import com.haui.model.User;
import com.haui.service.OrderService;
import com.haui.service.ProductService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Path("/admin")
@RolesAllowed("ADMIN")
public class AdminResource {

    @Inject
    SecurityIdentity securityIdentity;

    @Inject
    UserService userService;

    @Inject
    OrderService orderService;

    @Inject
    ProductService productService;

    @Inject
    @Location("admin/admin.html")
    Template adminDashboard;

    @Inject
    @Location("admin/revenue.html")
    Template revenueTemplate;

    public static class DailyStat {
        public String date;
        public String rawDate;
        public int orderCount;
        public double dailyTotal;
        public String formattedDailyTotal;

        public DailyStat(String date, String rawDate, int orderCount, double dailyTotal, String formattedDailyTotal) {
            this.date = date;
            this.rawDate = rawDate;
            this.orderCount = orderCount;
            this.dailyTotal = dailyTotal;
            this.formattedDailyTotal = formattedDailyTotal;
        }

        public String getDate() { return date; }
        public String getRawDate() { return rawDate; }
        public int getOrderCount() { return orderCount; }
        public double getDailyTotal() { return dailyTotal; }
        public String getFormattedDailyTotal() { return formattedDailyTotal; }
    }

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance dashboard() {
        User currentUser = userService.getCurrentUser(securityIdentity);

        long newUsers = userService.getAllUsers().size();
        long totalOrders = orderService.countByStatus("PENDING");

        java.util.Calendar cal = java.util.Calendar.getInstance();
        cal.add(java.util.Calendar.DAY_OF_MONTH, 30);
        java.util.Date next30Days = cal.getTime();

        long expiringSoon = productService.countExpiringBefore(next30Days);

        double revenue = orderService.getCompletedRevenue();
        DecimalFormat df = new DecimalFormat("#,###");
        String formattedRevenue = df.format(revenue);

        List<Product> alertProducts = productService.findAlertProducts(next30Days);
        List<Order> recentOrders = orderService.getRecentOrders(3);

        return adminDashboard
                .data("formattedRevenue", formattedRevenue)
                .data("newUsers", newUsers)
                .data("totalOrders", totalOrders)
                .data("expiringSoon", expiringSoon)
                .data("alertProducts", alertProducts)
                .data("recentOrders", recentOrders)
                .data("currentUser", currentUser);
    }

    // ==========================================
    // BÁO CÁO & THỐNG KÊ DOANH THU CHI TIẾT
    // ==========================================
    @GET
    @Path("/revenue")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance revenue(
            @RestQuery @DefaultValue("30days") String range,
            @RestQuery String startDate,
            @RestQuery String endDate
    ) {
        User currentUser = userService.getCurrentUser(securityIdentity);

        List<Order> allCompletedOrders = orderService.getAllCompletedOrdersDesc();

        LocalDate today = LocalDate.now();
        LocalDateTime startOfToday = today.atStartOfDay();
        LocalDateTime endOfToday = today.atTime(23, 59, 59, 999999999);

        LocalDate sevenDaysAgo = today.minusDays(6);
        LocalDateTime startOf7Days = sevenDaysAgo.atStartOfDay();

        LocalDate thirtyDaysAgo = today.minusDays(29);
        LocalDateTime startOf30Days = thirtyDaysAgo.atStartOfDay();

        double todayRevenue = 0.0;
        int todayOrderCount = 0;

        double last7DaysRevenue = 0.0;
        int last7DaysOrderCount = 0;

        double last30DaysRevenue = 0.0;
        int last30DaysOrderCount = 0;

        double totalRevenue = 0.0;
        int totalOrderCount = allCompletedOrders.size();

        for (Order o : allCompletedOrders) {
            double price = (o.totalPrice != null) ? o.totalPrice : 0.0;
            totalRevenue += price;

            LocalDateTime dt = (o.updatedDate != null) ? o.updatedDate : o.createdDate;
            if (dt == null) dt = LocalDateTime.now();

            if (!dt.isBefore(startOfToday) && !dt.isAfter(endOfToday)) {
                todayRevenue += price;
                todayOrderCount++;
            }

            if (!dt.isBefore(startOf7Days) && !dt.isAfter(endOfToday)) {
                last7DaysRevenue += price;
                last7DaysOrderCount++;
            }

            if (!dt.isBefore(startOf30Days) && !dt.isAfter(endOfToday)) {
                last30DaysRevenue += price;
                last30DaysOrderCount++;
            }
        }

        // Xử lý bộ lọc khoảng thời gian
        LocalDateTime filterStart = null;
        LocalDateTime filterEnd = null;
        String activeRange = range != null ? range.toLowerCase().trim() : "30days";

        if (startDate != null && !startDate.trim().isEmpty() && endDate != null && !endDate.trim().isEmpty()) {
            try {
                LocalDate sDate = LocalDate.parse(startDate.trim());
                LocalDate eDate = LocalDate.parse(endDate.trim());
                filterStart = sDate.atStartOfDay();
                filterEnd = eDate.atTime(23, 59, 59, 999999999);
                activeRange = "custom";
            } catch (Exception ignored) {
                activeRange = "30days";
            }
        }

        if (filterStart == null && filterEnd == null) {
            if ("today".equalsIgnoreCase(activeRange)) {
                filterStart = startOfToday;
                filterEnd = endOfToday;
                startDate = today.toString();
                endDate = today.toString();
            } else if ("7days".equalsIgnoreCase(activeRange)) {
                filterStart = startOf7Days;
                filterEnd = endOfToday;
                startDate = sevenDaysAgo.toString();
                endDate = today.toString();
            } else if ("all".equalsIgnoreCase(activeRange)) {
                filterStart = null;
                filterEnd = null;
                startDate = "";
                endDate = "";
            } else {
                activeRange = "30days";
                filterStart = startOf30Days;
                filterEnd = endOfToday;
                startDate = thirtyDaysAgo.toString();
                endDate = today.toString();
            }
        }

        final LocalDateTime finalStart = filterStart;
        final LocalDateTime finalEnd = filterEnd;

        // Lọc danh sách các đơn hàng hoàn thành trong khoảng thời gian lọc
        List<Order> revenueOrders = allCompletedOrders.stream()
                .filter(o -> {
                    LocalDateTime dt = (o.updatedDate != null) ? o.updatedDate : o.createdDate;
                    if (dt == null) dt = LocalDateTime.now();
                    if (finalStart != null && dt.isBefore(finalStart)) return false;
                    if (finalEnd != null && dt.isAfter(finalEnd)) return false;
                    return true;
                })
                .sorted((o1, o2) -> {
                    LocalDateTime dt1 = (o1.updatedDate != null) ? o1.updatedDate : o1.createdDate;
                    LocalDateTime dt2 = (o2.updatedDate != null) ? o2.updatedDate : o2.createdDate;
                    if (dt1 == null) dt1 = LocalDateTime.MIN;
                    if (dt2 == null) dt2 = LocalDateTime.MIN;
                    int cmp = dt2.compareTo(dt1);
                    return cmp != 0 ? cmp : Long.compare(o2.id != null ? o2.id : 0L, o1.id != null ? o1.id : 0L);
                })
                .collect(Collectors.toList());

        DecimalFormat df = new DecimalFormat("#,###");

        double filteredRevenue = revenueOrders.stream().mapToDouble(o -> o.totalPrice != null ? o.totalPrice : 0.0).sum();
        int filteredOrderCount = revenueOrders.size();
        double filteredAvg = (filteredOrderCount > 0) ? (filteredRevenue / filteredOrderCount) : 0.0;

        // Thống kê theo ngày
        Map<LocalDate, double[]> dailyMap = new TreeMap<>(); // key: LocalDate, value: [orderCount, totalAmount]

        // Nếu là khoảng có ngày bắt đầu và kết thúc xác định (today, 7days, 30days, custom <= 62 ngày)
        // điền trước các ngày để biểu đồ liên tục
        if (finalStart != null && finalEnd != null) {
            LocalDate cur = finalStart.toLocalDate();
            LocalDate endLd = finalEnd.toLocalDate();
            long daysBetween = java.time.temporal.ChronoUnit.DAYS.between(cur, endLd);
            if (daysBetween >= 0 && daysBetween <= 62) {
                while (!cur.isAfter(endLd)) {
                    dailyMap.put(cur, new double[]{0, 0.0});
                    cur = cur.plusDays(1);
                }
            }
        }

        for (Order o : revenueOrders) {
            LocalDateTime dt = (o.updatedDate != null) ? o.updatedDate : o.createdDate;
            if (dt == null) dt = LocalDateTime.now();
            LocalDate d = dt.toLocalDate();
            double[] stat = dailyMap.computeIfAbsent(d, k -> new double[]{0, 0.0});
            stat[0] += 1;
            stat[1] += (o.totalPrice != null ? o.totalPrice : 0.0);
        }

        // Tạo dữ liệu cho Chart.js (theo thứ tự thời gian tăng dần từ cũ đến mới)
        DateTimeFormatter chartDateFmt = DateTimeFormatter.ofPattern("dd/MM");
        DateTimeFormatter fullDateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        List<String> chartLabels = new ArrayList<>();
        List<Double> chartData = new ArrayList<>();
        List<DailyStat> chartStats = new ArrayList<>();

        for (Map.Entry<LocalDate, double[]> entry : dailyMap.entrySet()) {
            LocalDate d = entry.getKey();
            double count = entry.getValue()[0];
            double total = entry.getValue()[1];
            chartLabels.add(d.format(chartDateFmt));
            chartData.add(total);
            chartStats.add(new DailyStat(
                    d.format(fullDateFmt),
                    d.toString(),
                    (int) count,
                    total,
                    df.format(total)
            ));
        }

        // Tạo dailyStats cho bảng (sắp xếp ngày mới nhất lên đầu)
        List<DailyStat> dailyStats = new ArrayList<>(chartStats);
        Collections.reverse(dailyStats);

        // Chuẩn bị JSON string cho Chart.js để nhúng trực tiếp an toàn
        StringBuilder sbLabels = new StringBuilder("[");
        StringBuilder sbData = new StringBuilder("[");
        for (int i = 0; i < chartLabels.size(); i++) {
            if (i > 0) {
                sbLabels.append(",");
                sbData.append(",");
            }
            sbLabels.append('"').append(chartLabels.get(i)).append('"');
            sbData.append(String.format(java.util.Locale.US, "%.0f", chartData.get(i)));
        }
        sbLabels.append("]");
        sbData.append("]");

        return revenueTemplate
                .data("todayRevenue", todayRevenue)
                .data("formattedTodayRevenue", df.format(todayRevenue))
                .data("todayOrderCount", todayOrderCount)

                .data("last7DaysRevenue", last7DaysRevenue)
                .data("formattedLast7DaysRevenue", df.format(last7DaysRevenue))
                .data("last7DaysOrderCount", last7DaysOrderCount)

                .data("last30DaysRevenue", last30DaysRevenue)
                .data("formattedLast30DaysRevenue", df.format(last30DaysRevenue))
                .data("last30DaysOrderCount", last30DaysOrderCount)

                .data("totalRevenue", totalRevenue)
                .data("formattedTotalRevenue", df.format(totalRevenue))
                .data("totalOrderCount", totalOrderCount)

                .data("filteredRevenue", filteredRevenue)
                .data("formattedFilteredRevenue", df.format(filteredRevenue))
                .data("filteredOrderCount", filteredOrderCount)
                .data("formattedFilteredAvg", df.format(filteredAvg))

                .data("dailyStats", dailyStats)
                .data("revenueOrders", revenueOrders)
                .data("chartLabelsJson", sbLabels.toString())
                .data("chartDataJson", sbData.toString())

                .data("range", activeRange)
                .data("startDate", startDate != null ? startDate : "")
                .data("endDate", endDate != null ? endDate : "")
                .data("currentUser", currentUser);
    }

    // ==========================================
    // CHUYỂN HƯỚNG /admin/category SANG /admin/categories
    // ==========================================
    @GET
    @Path("/category")
    @Produces(MediaType.TEXT_HTML)
    public Response redirectToCategories() {
        return Response.seeOther(URI.create("/admin/categories")).build();
    }
}
