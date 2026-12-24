package com.haui.controller;

import com.haui.ai.LocalPharmacyRagService;
import com.haui.ai.PharmacistAiService;
import com.haui.model.Product;
import com.haui.service.ProductService;
import jakarta.ws.rs.core.Response;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class AiConsultationResourceTest {

    private AiConsultationResource resource;
    private Product sampleProduct;
    private boolean geminiCalled;

    @BeforeEach
    void setUp() {
        resource = new AiConsultationResource();
        geminiCalled = false;

        sampleProduct = new Product();
        sampleProduct.id = 10;
        sampleProduct.name = "Paracetamol Stada 500mg";
        sampleProduct.price = 25000.0;
        sampleProduct.quantity = 15;
        sampleProduct.isActive = true;
        sampleProduct.usesAndEffects = "Giảm đau, hạ sốt";
        sampleProduct.dosageAndUsage = "Người lớn uống 1 viên mỗi 4-6 giờ";
        sampleProduct.precautions = "Thận trọng với người suy gan";

        resource.productService = new ProductService() {
            @Override
            public Product getProductById(Integer id) {
                return (id != null && id == 10) ? sampleProduct : null;
            }

            @Override
            public List<Product> searchAvailableInStockByKeywords(List<String> keywords) {
                return List.of(sampleProduct);
            }

            @Override
            public List<Product> getInStockAvailableProductsForCustomer() {
                return List.of(sampleProduct);
            }
        };

        LocalPharmacyRagService ragService = new LocalPharmacyRagService() {
            @Override
            public RagConsultationResult consult(String userMessage) {
                return new RagConsultationResult(
                        "Gợi ý **Paracetamol Stada 500mg** - Giá **25,000₫** [Xem sản phẩm](/product/10)",
                        List.of(sampleProduct),
                        List.of("hạ sốt")
                );
            }
        };
        resource.localPharmacyRagService = ragService;
    }

    @Test
    void emptyMessageReturnsBadRequest() {
        AiConsultationResource.ConsultRequest req = new AiConsultationResource.ConsultRequest();
        req.message = "   ";

        Response res = resource.consult(req);
        assertEquals(400, res.getStatus());
        AiConsultationResource.ConsultResponse body = (AiConsultationResource.ConsultResponse) res.getEntity();
        assertFalse(body.success);
    }

    @Test
    void missingApiKeySwitchesAutomaticallyToLocalRag() {
        resource.geminiApiKey = Optional.empty();
        resource.pharmacistAiService = (sessionId, userMessage) -> {
            geminiCalled = true;
            return "Gemini response";
        };

        AiConsultationResource.ConsultRequest req = new AiConsultationResource.ConsultRequest();
        req.message = "Tôi bị sốt nhẹ";
        req.sessionId = "sess-1";

        Response res = resource.consult(req);
        assertEquals(200, res.getStatus());
        AiConsultationResource.ConsultResponse body = (AiConsultationResource.ConsultResponse) res.getEntity();
        assertTrue(body.success);
        assertEquals("LOCAL_RAG", body.mode);
        assertEquals("sess-1", body.sessionId);
        assertEquals(1, body.products.size());
        assertEquals(10, body.products.get(0).id);
        assertFalse(geminiCalled);
    }

    @Test
    void blankApiKeySwitchesAutomaticallyToLocalRag() {
        resource.geminiApiKey = Optional.of("   ");
        resource.pharmacistAiService = (sessionId, userMessage) -> {
            geminiCalled = true;
            return "Gemini response";
        };

        AiConsultationResource.ConsultRequest req = new AiConsultationResource.ConsultRequest();
        req.message = "Thuốc hạ sốt";

        Response res = resource.consult(req);
        assertEquals(200, res.getStatus());
        AiConsultationResource.ConsultResponse body = (AiConsultationResource.ConsultResponse) res.getEntity();
        assertTrue(body.success);
        assertEquals("LOCAL_RAG", body.mode);
        assertFalse(geminiCalled);
    }

    @Test
    void geminiFailureFallsBackAutomaticallyToLocalRag() {
        resource.geminiApiKey = Optional.of("test-api-key");
        resource.pharmacistAiService = (sessionId, userMessage) -> {
            geminiCalled = true;
            throw new RuntimeException("429 Too Many Requests");
        };

        AiConsultationResource.ConsultRequest req = new AiConsultationResource.ConsultRequest();
        req.message = "Tư vấn thuốc hạ sốt";
        req.sessionId = "sess-2";

        Response res = resource.consult(req);
        assertEquals(200, res.getStatus());
        AiConsultationResource.ConsultResponse body = (AiConsultationResource.ConsultResponse) res.getEntity();
        assertTrue(geminiCalled);
        assertTrue(body.success);
        assertEquals("LOCAL_RAG", body.mode);
        assertEquals(1, body.products.size());
        assertTrue(body.reply.contains("Paracetamol Stada 500mg"));
    }

    @Test
    void geminiSuccessUsesGeminiModeAndExtractsProducts() {
        resource.geminiApiKey = Optional.of("valid-key");
        resource.pharmacistAiService = (sessionId, userMessage) -> {
            geminiCalled = true;
            return "Bạn có thể tham khảo **Paracetamol Stada 500mg** [Xem sản phẩm](/product/10).";
        };

        AiConsultationResource.ConsultRequest req = new AiConsultationResource.ConsultRequest();
        req.message = "Tôi bị đau đầu";
        req.sessionId = "sess-3";

        Response res = resource.consult(req);
        assertEquals(200, res.getStatus());
        AiConsultationResource.ConsultResponse body = (AiConsultationResource.ConsultResponse) res.getEntity();
        assertTrue(geminiCalled);
        assertTrue(body.success);
        assertEquals("GEMINI", body.mode);
        assertEquals(1, body.products.size());
        assertEquals(10, body.products.get(0).id);
    }
}
