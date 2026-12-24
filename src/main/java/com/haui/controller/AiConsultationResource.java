package com.haui.controller;

import com.haui.ai.LocalPharmacyRagService;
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
    LocalPharmacyRagService localPharmacyRagService;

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
        public String mode;

        public ConsultResponse(boolean success, String reply, String sessionId, List<RecommendedProductDto> products) {
            this(success, reply, sessionId, products, null);
        }

        public ConsultResponse(boolean success, String reply, String sessionId, List<RecommendedProductDto> products, String mode) {
            this.success = success;
            this.reply = reply;
            this.sessionId = sessionId;
            this.products = products != null ? products : List.of();
            this.mode = mode;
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
        String userMessage = request.message.trim();

        boolean hasGeminiKey = geminiApiKey != null && geminiApiKey.isPresent() && !geminiApiKey.get().isBlank();
        if (hasGeminiKey) {
            try {
                String reply = pharmacistAiService.consult(sessionId, userMessage);
                if (reply != null && !reply.isBlank()) {
                    List<RecommendedProductDto> recommendedProducts = extractRecommendedProducts(reply);
                    return Response.ok(new ConsultResponse(true, reply, sessionId, recommendedProducts, "GEMINI")).build();
                }
                LOG.warnf("Gemini AI returned empty reply for session %s; switching to local RAG mode", sessionId);
            } catch (Exception e) {
                LOG.warnf(e, "Gemini AI consultation failed for session %s; switching to local RAG mode", sessionId);
            }
        } else {
            LOG.infof("Gemini API key is not configured; using local RAG mode for session %s", sessionId);
        }

        return consultWithLocalRag(sessionId, userMessage);
    }

    private Response consultWithLocalRag(String sessionId, String userMessage) {
        try {
            LocalPharmacyRagService.RagConsultationResult result = localPharmacyRagService.consult(userMessage);
            List<RecommendedProductDto> recommendedProducts = result.products().stream()
                    .map(RecommendedProductDto::new)
                    .toList();
            return Response.ok(new ConsultResponse(true, result.reply(), sessionId, recommendedProducts, "LOCAL_RAG")).build();
        } catch (Exception e) {
            LOG.errorf(e, "Local RAG consultation failed for session %s", sessionId);
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(new ConsultResponse(
                            false,
                            "Không thể tra cứu kho thuốc lúc này. Vui lòng thử lại sau hoặc gọi tổng đài 1800 6868 để được dược sĩ tư vấn trực tiếp.",
                            sessionId,
                            List.of(),
                            "LOCAL_RAG"))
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
}
