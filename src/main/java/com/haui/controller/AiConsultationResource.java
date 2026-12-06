package com.haui.controller;

import com.haui.ai.PharmacistAiService;
import com.haui.model.Product;
import com.haui.service.ProductService;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Path("/api/ai")
public class AiConsultationResource {

    private static final Logger LOG = Logger.getLogger(AiConsultationResource.class);
    private static final Pattern PRODUCT_LINK_PATTERN = Pattern.compile("/product/(\\d+)");

    @Inject
    PharmacistAiService pharmacistAiService;

    @Inject
    ProductService productService;

    @ConfigProperty(name = "quarkus.langchain4j.ai.gemini.api-key")
    Optional<String> geminiApiKey;

    public static class ConsultRequest {
        public String message;
        public String sessionId;
    }

    public static class RecommendedProductDto {
        public Integer id;
        public String name;
        public String formattedPrice;
        public String image;
        public Integer quantity;

        public RecommendedProductDto(Product p) {
            this.id = p.id;
            this.name = p.name;
            this.formattedPrice = p.getFormattedPrice();
            this.image = p.image;
            this.quantity = p.quantity != null ? p.quantity : 0;
        }
    }

    public static class ConsultResponse {
        public boolean success;
        public String reply;
        public String sessionId;
        public List<RecommendedProductDto> products;

        public ConsultResponse(boolean success, String reply, String sessionId, List<RecommendedProductDto> products) {
            this.success = success;
            this.reply = reply;
            this.sessionId = sessionId;
            this.products = products != null ? products : List.of();
        }
    }

    @POST
    @Path("/consult")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response consult(ConsultRequest request) {
        if (request == null || request.message == null || request.message.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(new ConsultResponse(false, "Vui lòng nhập triệu chứng hoặc câu hỏi cần tư vấn.", null, List.of()))
                    .build();
        }

        String sessionId = (request.sessionId != null && !request.sessionId.isBlank())
                ? request.sessionId.trim()
                : UUID.randomUUID().toString();

        if (geminiApiKey.isEmpty() || geminiApiKey.get().isBlank()) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(new ConsultResponse(
                            false,
                            "Trợ lý Dược sĩ AI hiện chưa được cấu hình API key Gemini. Vui lòng liên hệ quản trị viên hoặc gọi tổng đài 1800 6868 để được tư vấn trực tiếp.",
                            sessionId,
                            List.of()))
                    .build();
        }

        try {
            String reply = pharmacistAiService.consult(sessionId, request.message.trim());
            List<RecommendedProductDto> recommendedProducts = extractRecommendedProducts(reply);
            return Response.ok(new ConsultResponse(true, reply, sessionId, recommendedProducts)).build();
        } catch (Exception e) {
            LOG.errorf(e, "AI Pharmacist consultation failed for session %s", sessionId);
            String friendlyMsg = resolveFriendlyErrorMessage(e);
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(new ConsultResponse(false, friendlyMsg, sessionId, List.of()))
                    .build();
        }
    }

    private List<RecommendedProductDto> extractRecommendedProducts(String reply) {
        if (reply == null || reply.isBlank()) {
            return List.of();
        }
        Set<Integer> ids = new LinkedHashSet<>();
        Matcher matcher = PRODUCT_LINK_PATTERN.matcher(reply);
        while (matcher.find()) {
            try {
                ids.add(Integer.parseInt(matcher.group(1)));
            } catch (NumberFormatException ignored) {
            }
        }
        List<RecommendedProductDto> list = new ArrayList<>();
        for (Integer id : ids) {
            Product p = productService.getProductById(id);
            if (p != null) {
                list.add(new RecommendedProductDto(p));
            }
        }
        return list;
    }

    private String resolveFriendlyErrorMessage(Throwable e) {
        String msg = e.getMessage() != null ? e.getMessage() : "";
        Throwable cause = e.getCause();
        while (cause != null) {
            if (cause.getMessage() != null) {
                msg += " " + cause.getMessage();
            }
            cause = cause.getCause();
        }
        String lower = msg.toLowerCase();
        if (lower.contains("api_key") || lower.contains("api key") || lower.contains("401") || lower.contains("403")) {
            return "Khóa API Google Gemini không hợp lệ hoặc chưa được cấp quyền. Vui lòng kiểm tra lại cấu hình GEMINI_API_KEY.";
        }
        if (lower.contains("429") || lower.contains("quota") || lower.contains("rate")) {
            return "Trợ lý Dược sĩ AI đang quá tải lượt tư vấn. Bạn vui lòng thử lại sau ít phút hoặc gọi tổng đài 1800 6868.";
        }
        if (lower.contains("404") || lower.contains("not_found") || lower.contains("no longer available")) {
            return "Model AI cấu hình hiện không khả dụng trên Gemini API. Vui lòng cập nhật model-id trong application.properties.";
        }
        return "Không thể kết nối tới Trợ lý Dược sĩ AI lúc này (lỗi mạng hoặc dịch vụ tạm gián đoạn). Vui lòng thử lại sau.";
    }
}
