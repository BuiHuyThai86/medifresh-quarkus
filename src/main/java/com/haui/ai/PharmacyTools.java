package com.haui.ai;

import com.haui.model.Product;
import com.haui.service.ProductService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

@ApplicationScoped
public class PharmacyTools {

    private static final Pattern DIACRITICS = Pattern.compile("[\\p{InCombiningDiacriticalMarks}\\p{IsM}]+");
    private static final Set<String> STOP_WORDS = Set.of(
            "thuoc", "san", "pham", "cho", "nguoi", "lon", "tre", "em", "tu", "van",
            "bi", "nhe", "va", "hoac", "de", "tang", "giup", "tri", "loai", "nao"
    );

    @Inject
    ProductService productService;

    @Tool("Tìm kiếm thuốc hoặc sản phẩm y tế trong cửa hàng MediFresh theo tên, công dụng hoặc triệu chứng")
    @Transactional
    public String searchProducts(
            @P("Từ khóa tìm kiếm tên thuốc, công dụng hoặc triệu chứng (ví dụ: ho, hạ sốt, giảm đau, vitamin, khẩu trang)") String keyword
    ) {
        if (keyword == null || keyword.isBlank()) {
            return "Vui lòng cung cấp từ khóa tìm kiếm sản phẩm.";
        }

        List<Product> inStockProducts = productService.getAvailableProductsForCustomer().stream()
                .filter(p -> p.isAvailableForSale() && p.quantity != null && p.quantity > 0)
                .toList();

        if (inStockProducts.isEmpty()) {
            return "Hiện kho MediFresh không có sản phẩm nào còn hàng.";
        }

        String kwNorm = removeAccents(keyword.trim().toLowerCase());
        List<Product> exactMatches = inStockProducts.stream()
                .filter(p -> matchesFullText(p, kwNorm))
                .toList();

        List<Product> matched = exactMatches;
        if (matched.isEmpty()) {
            List<String> tokens = extractSearchTokens(kwNorm);
            if (!tokens.isEmpty()) {
                matched = inStockProducts.stream()
                        .map(p -> new ScoredProduct(p, scoreProduct(p, tokens)))
                        .filter(sp -> sp.score > 0)
                        .sorted(Comparator.comparingInt((ScoredProduct sp) -> sp.score).reversed())
                        .map(sp -> sp.product)
                        .toList();
            }
        }

        if (matched.isEmpty()) {
            return "Không tìm thấy sản phẩm nào khớp từ khóa '" + keyword + "' còn hàng trong kho MediFresh.";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("Danh sách sản phẩm còn hàng tại MediFresh khớp với '").append(keyword).append("':\n");
        int limit = Math.min(8, matched.size());
        for (int i = 0; i < limit; i++) {
            Product p = matched.get(i);
            sb.append("- ID: ").append(p.id)
                    .append(" | Tên: ").append(p.name)
                    .append(" | Giá: ").append(p.getFormattedPrice()).append("₫")
                    .append(" | Đơn vị: Hộp")
                    .append(" | Tồn kho: ").append(p.quantity)
                    .append(" | Danh mục: ").append(p.getCategoryName())
                    .append(" | Mô tả/Công dụng: ").append(p.shortDesc != null ? p.shortDesc : "")
                    .append(" | Link: /product/").append(p.id)
                    .append("\n");
        }
        return sb.toString();
    }

    @Tool("Lấy thông tin chi tiết của một sản phẩm thuốc theo ID để tư vấn cách dùng và lưu ý")
    @Transactional
    public String getProductDetails(@P("ID của sản phẩm thuốc") int productId) {
        Product p = productService.getProductById(productId);
        if (p == null) {
            return "Không tìm thấy sản phẩm có ID = " + productId + " trong hệ thống MediFresh.";
        }
        if (p.isExpired() || !p.isActiveFlag()) {
            return "Sản phẩm '" + p.name + "' (ID: " + p.id + ") hiện đã hết hạn sử dụng hoặc ngừng kinh doanh tại MediFresh, không thể tư vấn bán hàng. Vui lòng dùng công cụ tìm kiếm để gợi ý thuốc khác còn hạn và còn hàng.";
        }

        String status = (p.quantity != null && p.quantity > 0)
                ? "Còn hàng (" + p.quantity + " hộp)"
                : "Tạm hết hàng";

        return "Chi tiết sản phẩm tại MediFresh:\n"
                + "- ID: " + p.id + "\n"
                + "- Tên thuốc: " + p.name + "\n"
                + "- Giá bán: " + p.getFormattedPrice() + "₫ / " + p.getDisplayUnit() + "\n"
                + "- Tình trạng: " + status + "\n"
                + "- Danh mục: " + p.getCategoryName() + "\n"
                + "- Hạn dùng: " + p.getFormattedExpireDate() + "\n"
                + "- Mô tả ngắn: " + (p.shortDesc != null ? p.shortDesc : "Đang cập nhật") + "\n"
                + "- Công dụng: " + p.getDisplayUsesAndEffects() + "\n"
                + "- Liều dùng & cách dùng: " + p.getDisplayDosageAndUsage() + "\n"
                + "- Lưu ý an toàn: " + p.getDisplayPrecautions() + "\n"
                + "- Thông tin chi tiết: " + (p.detailDesc != null && !p.detailDesc.isBlank() ? p.detailDesc : "Đọc kỹ hướng dẫn sử dụng kèm theo hộp thuốc.") + "\n"
                + "- Link sản phẩm: /product/" + p.id;
    }

    private boolean matchesFullText(Product p, String kwNorm) {
        String hay = buildSearchableText(p);
        return hay.contains(kwNorm);
    }

    private int scoreProduct(Product p, List<String> tokens) {
        String hay = buildSearchableText(p);
        int score = 0;
        for (String token : tokens) {
            if (hay.contains(token)) {
                score++;
            }
        }
        return score;
    }

    private String buildSearchableText(Product p) {
        String combined = (p.name != null ? p.name : "") + " "
                + (p.shortDesc != null ? p.shortDesc : "") + " "
                + (p.usesAndEffects != null ? p.usesAndEffects : "") + " "
                + (p.dosageAndUsage != null ? p.dosageAndUsage : "") + " "
                + (p.detailDesc != null ? p.detailDesc : "") + " "
                + p.getCategoryName();
        return removeAccents(combined.toLowerCase());
    }

    private List<String> extractSearchTokens(String kwNorm) {
        String[] parts = kwNorm.split("[\\s,;:.!?/+-]+");
        List<String> tokens = new ArrayList<>();
        for (String part : parts) {
            if (part.length() >= 2 && !STOP_WORDS.contains(part)) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    private static String removeAccents(String s) {
        if (s == null) return "";
        String normalized = Normalizer.normalize(s, Normalizer.Form.NFD);
        return DIACRITICS.matcher(normalized).replaceAll("")
                .replace('đ', 'd')
                .replace('Đ', 'D');
    }

    private record ScoredProduct(Product product, int score) {}
}
