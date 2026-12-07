package com.haui.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.haui.ai.ProductAutofillAiService;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.util.Optional;

@Path("/admin/api/products")
@RolesAllowed("ADMIN")
public class AdminProductAiResource {

    private static final Logger LOG = Logger.getLogger(AdminProductAiResource.class);

    @Inject
    ProductAutofillAiService autofillAiService;

    @Inject
    ObjectMapper objectMapper;

    @ConfigProperty(name = "quarkus.langchain4j.ai.gemini.api-key")
    Optional<String> geminiApiKey;

    public static class AutofillRequest {
        public String productName;
        public String referenceText;
    }

    public static class ProductAutofillData {
        public String dosageForm;
        public String registrationNumber;
        public String usesAndEffects;
        public String dosageAndUsage;
        public String precautions;
        public String storageAndExpiry;

        public ProductAutofillData() {
        }

        public ProductAutofillData(
                String dosageForm,
                String registrationNumber,
                String usesAndEffects,
                String dosageAndUsage,
                String precautions,
                String storageAndExpiry
        ) {
            this.dosageForm = dosageForm;
            this.registrationNumber = registrationNumber;
            this.usesAndEffects = usesAndEffects;
            this.dosageAndUsage = dosageAndUsage;
            this.precautions = precautions;
            this.storageAndExpiry = storageAndExpiry;
        }
    }

    public static class AutofillResponse {
        public boolean success;
        public String message;
        public ProductAutofillData data;

        public AutofillResponse(boolean success, String message, ProductAutofillData data) {
            this.success = success;
            this.message = message;
            this.data = data;
        }
    }

    @POST
    @Path("/ai-autofill")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response aiAutofill(AutofillRequest request) {
        if (request == null || request.productName == null || request.productName.trim().isEmpty()) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(new AutofillResponse(false, "Vui lòng nhập Tên sản phẩm / Thuốc trước khi bấm AI gợi ý.", null))
                    .build();
        }

        if (geminiApiKey.isEmpty() || geminiApiKey.get().isBlank()) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(new AutofillResponse(false, "Chưa cấu hình GEMINI_API_KEY cho tính năng AI. Vui lòng kiểm tra file .env hoặc application.properties.", null))
                    .build();
        }

        String productName = request.productName.trim();
        String referenceText = (request.referenceText != null) ? request.referenceText.trim() : "";

        StringBuilder prompt = new StringBuilder();
        prompt.append("Tên thuốc / sản phẩm: ").append(productName).append("\n");
        if (!referenceText.isEmpty()) {
            prompt.append("Nội dung tham khảo từ tờ hướng dẫn sử dụng:\n").append(referenceText).append("\n");
        } else {
            prompt.append("Không có tài liệu tham khảo đính kèm. Hãy gợi ý dựa trên kiến thức dược lý chuẩn xác cho tên sản phẩm trên và để trống registrationNumber nếu không chắc chắn 100%.\n");
        }

        try {
            String rawReply = autofillAiService.autofill(prompt.toString());
            ProductAutofillData data = parseAiJson(rawReply);
            return Response.ok(new AutofillResponse(true, "AI đã gợi ý thông tin dược phẩm thành công.", data)).build();
        } catch (Exception e) {
            LOG.errorf(e, "AI autofill failed for product '%s'", productName);
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(new AutofillResponse(false, resolveFriendlyErrorMessage(e), null))
                    .build();
        }
    }

    private ProductAutofillData parseAiJson(String rawReply) throws Exception {
        if (rawReply == null || rawReply.isBlank()) {
            throw new IllegalStateException("Phản hồi từ AI rỗng.");
        }
        String cleaned = rawReply.trim();
        if (cleaned.startsWith("```")) {
            int firstNewline = cleaned.indexOf('\n');
            if (firstNewline > 0) {
                cleaned = cleaned.substring(firstNewline + 1);
            }
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.substring(0, cleaned.length() - 3);
            }
            cleaned = cleaned.trim();
        }

        int start = cleaned.indexOf('{');
        int end = cleaned.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new IllegalStateException("AI không trả về định dạng JSON hợp lệ.");
        }
        String jsonStr = cleaned.substring(start, end + 1);
        JsonNode root = objectMapper.readTree(jsonStr);

        return new ProductAutofillData(
                readText(root, "dosageForm"),
                readText(root, "registrationNumber"),
                readText(root, "usesAndEffects"),
                readText(root, "dosageAndUsage"),
                readText(root, "precautions"),
                readText(root, "storageAndExpiry")
        );
    }

    private String readText(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return "";
        }
        if (node.isArray()) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode item : node) {
                String val = item.asText("").trim();
                if (!val.isEmpty()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(val.startsWith("-") ? val : "- " + val);
                }
            }
            return sb.toString();
        }
        return node.asText("").trim();
    }

    private String resolveFriendlyErrorMessage(Exception e) {
        String msg = e.getMessage() != null ? e.getMessage().toLowerCase() : "";
        Throwable cause = e.getCause();
        String causeMsg = (cause != null && cause.getMessage() != null) ? cause.getMessage().toLowerCase() : "";
        String combined = msg + " " + causeMsg;

        if (combined.contains("401") || combined.contains("403") || combined.contains("api key") || combined.contains("permission")) {
            return "Không thể xác thực với Google Gemini API. Vui lòng kiểm tra lại GEMINI_API_KEY.";
        }
        if (combined.contains("429") || combined.contains("quota") || combined.contains("rate limit")) {
            return "Hệ thống AI đang quá tải hoặc hết hạn mức tạm thời. Vui lòng thử lại sau ít phút.";
        }
        if (combined.contains("timeout") || combined.contains("connect") || combined.contains("unknownhost")) {
            return "Không thể kết nối tới máy chủ Gemini API. Vui lòng kiểm tra kết nối mạng và thử lại.";
        }
        if (combined.contains("json")) {
            return "Phản hồi từ AI chưa đúng định dạng dữ liệu. Vui lòng bấm thử lại.";
        }
        return "Không thể gọi AI gợi ý lúc này. Vui lòng thử lại sau hoặc nhập thủ công.";
    }
}
