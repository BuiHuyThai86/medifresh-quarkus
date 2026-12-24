package com.haui.ai;

import com.haui.model.Category;
import com.haui.model.Product;
import com.haui.service.ProductService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LocalPharmacyRagServiceTest {

    private LocalPharmacyRagService ragService;
    private StubProductService stubProductService;

    @BeforeEach
    void setUp() {
        ragService = new LocalPharmacyRagService();
        stubProductService = new StubProductService();
        ragService.productService = stubProductService;
    }

    @Test
    void consultMatchesCoughMedicineAndAvoidsHoTroFalsePositive() {
        Product cough = product(
                1,
                "Thuốc ho OPC người lớn",
                45000.0,
                12,
                "Thuốc ho & Cảm cúm",
                "Hỗ trợ giảm ho, đau rát họng, bổ phế",
                "Giảm ho khan, ho có đờm, dịu đau rát họng",
                "Người lớn uống 15ml x 3 lần/ngày sau bữa ăn",
                "Không dùng cho người mẫn cảm với bất kỳ thành phần nào của thuốc"
        );
        Product vitamin = product(
                2,
                "Viên sủi Kudos Vitamin C",
                65000.0,
                20,
                "Vitamin & Khoáng chất",
                "Hỗ trợ tăng cường sức đề kháng",
                "Bổ sung vitamin C giúp hỗ trợ tăng đề kháng",
                "Hòa tan 1 viên vào 200ml nước mỗi ngày",
                "Không dùng quá liều khuyến cáo hàng ngày"
        );
        Product pain = product(
                3,
                "Paracetamol Stada 500mg",
                25000.0,
                30,
                "Thuốc giảm đau, hạ sốt",
                "Giảm đau, hạ sốt nhanh chóng",
                "Điều trị đau đầu, đau răng, hạ sốt",
                "Người lớn uống 1 viên mỗi 4-6 giờ, tối đa 4g/ngày",
                "Thận trọng ở người suy gan, không uống rượu bia khi dùng thuốc"
        );
        stubProductService.catalog = List.of(cough, vitamin, pain);

        LocalPharmacyRagService.RagConsultationResult result =
                ragService.consult("Tư vấn thuốc đau họng, ho nhẹ");

        assertFalse(stubProductService.lastKeywords.isEmpty());
        assertEquals(1, result.products().size(),
                () -> "Unexpected products: " + result.products().stream().map(p -> p.id + ":" + p.name).toList()
                        + " | keywords=" + result.extractedKeywords());
        assertEquals(1, result.products().get(0).id);
        assertTrue(result.reply().contains("Thuốc ho OPC người lớn"));
        assertTrue(result.reply().contains("45,000₫"));
        assertTrue(result.reply().contains("/product/1"));
        assertTrue(result.reply().contains("Công dụng:"));
        assertTrue(result.reply().contains("Liều dùng:"));
        assertTrue(result.reply().contains("Lưu ý an toàn:"));
    }

    @Test
    void consultHandlesUnaccentedQueryAndSymptomSynonymsWithFallbackCatalog() {
        Product pain = product(
                3,
                "Paracetamol Stada 500mg",
                25000.0,
                30,
                "Thuốc giảm đau, hạ sốt",
                "Giảm đau, hạ sốt hiệu quả",
                "Hạ sốt, giảm đau đầu, đau cơ",
                "Uống 1 viên/lần, cách nhau tối thiểu 4 giờ",
                "Không dùng cho người suy gan nặng"
        );
        Product mask = product(
                4,
                "Khẩu trang y tế 4 lớp Hamita",
                35000.0,
                50,
                "Bảo hộ & Vật tư y tế",
                "Ngăn ngừa khói bụi và giọt bắn",
                "Khẩu trang kháng khuẩn 4 lớp",
                "Đeo che kín mũi và miệng khi ra ngoài",
                "Chỉ sử dụng 1 lần, thay mới khi ẩm"
        );
        stubProductService.simulateSqlMiss = true;
        stubProductService.catalog = List.of(pain, mask);

        LocalPharmacyRagService.RagConsultationResult result =
                ragService.consult("toi bi nhuc dau va sot cao");

        assertFalse(result.products().isEmpty());
        assertEquals(3, result.products().get(0).id);
        assertTrue(result.reply().contains("Paracetamol Stada 500mg"));
        assertTrue(result.reply().contains("25,000₫"));
        assertTrue(result.reply().contains("Uống 1 viên/lần"));
        assertTrue(result.reply().contains("Không dùng cho người suy gan nặng"));
    }

    @Test
    void consultReturnsHonestNoMatchWhenNoCatalogProductFits() {
        Product mask = product(
                4,
                "Khẩu trang y tế 4 lớp Hamita",
                35000.0,
                50,
                "Bảo hộ & Vật tư y tế",
                "Ngăn ngừa khói bụi",
                "Khẩu trang kháng khuẩn",
                "Đeo che kín mũi và miệng",
                "Chỉ sử dụng 1 lần"
        );
        stubProductService.catalog = List.of(mask);

        LocalPharmacyRagService.RagConsultationResult result =
                ragService.consult("Thuốc tiêm insulin điều trị tiểu đường");

        assertTrue(result.products().isEmpty());
        assertTrue(result.reply().contains("chưa tìm thấy sản phẩm còn hàng"));
        assertTrue(result.reply().contains("1800 6868"));
    }

    @Test
    void consultAsksClarificationOnGreetingOnly() {
        LocalPharmacyRagService.RagConsultationResult result = ragService.consult("Xin chào bạn");

        assertTrue(result.products().isEmpty());
        assertTrue(result.reply().contains("triệu chứng"));
    }

    private static Product product(
            int id,
            String name,
            double price,
            int quantity,
            String categoryName,
            String shortDesc,
            String uses,
            String dosage,
            String precautions
    ) {
        Product p = new Product();
        p.id = id;
        p.name = name;
        p.price = price;
        p.quantity = quantity;
        p.isActive = true;
        p.shortDesc = shortDesc;
        p.usesAndEffects = uses;
        p.dosageAndUsage = dosage;
        p.precautions = precautions;
        Category cat = new Category();
        cat.name = categoryName;
        p.category = cat;
        return p;
    }

    private static class StubProductService extends ProductService {
        List<Product> catalog = List.of();
        List<String> lastKeywords = new ArrayList<>();
        boolean simulateSqlMiss = false;

        @Override
        public List<Product> searchAvailableInStockByKeywords(List<String> keywords) {
            this.lastKeywords = new ArrayList<>(keywords);
            if (simulateSqlMiss) {
                return List.of();
            }
            return catalog.stream()
                    .filter(p -> {
                        String hay = ((p.name != null ? p.name : "") + " "
                                + (p.shortDesc != null ? p.shortDesc : "") + " "
                                + (p.usesAndEffects != null ? p.usesAndEffects : "") + " "
                                + (p.dosageAndUsage != null ? p.dosageAndUsage : "") + " "
                                + p.getCategoryName()).toLowerCase();
                        return keywords.stream().anyMatch(kw -> hay.contains(kw.toLowerCase()));
                    })
                    .toList();
        }

        @Override
        public List<Product> getInStockAvailableProductsForCustomer() {
            return catalog;
        }
    }
}
