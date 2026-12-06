package com.haui.controller;

import com.haui.dto.search.SearchSuggestResponseDto;
import com.haui.dto.search.SearchSuggestResponseDto.ProductSuggestDto;
import com.haui.model.Category;
import com.haui.model.Product;
import com.haui.service.CategoryService;
import com.haui.service.ProductService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

@Path("/api/search")
public class SearchResource {

    @Inject
    ProductService productService;

    @Inject
    CategoryService categoryService;

    // Danh sách các từ khóa nhà thuốc phổ biến phục vụ autocomplete
    private static final List<String> COMMON_KEYWORDS = List.of(
            "canxi", "canxi cho bé", "canxi hữu cơ", "canxi corbiere", "canxi bầu", "canxi d3",
            "paracetamol", "paracetamol 500mg", "paracetamol sủi", "panactol", "panactol extra",
            "panadol", "panadol extra", "panadol đỏ", "panadol xanh", "tatanol",
            "vitamin c", "vitamin d3", "vitamin tổng hợp", "vitamin e", "vitamin c 1000mg",
            "kudos bone", "viên sủi kudos", "viên sủi vitamin",
            "khẩu trang", "khẩu trang y tế", "khẩu trang n95", "khẩu trang 4 lớp", "khẩu trang hamita",
            "thuốc ho", "thuốc ho người lớn", "thuốc ho opc", "siro ho", "siro ho trường phúc", "siro ho bổ phế",
            "giảm đau", "giảm đau hạ sốt", "thuốc giảm đau", "thuốc giảm đau tk3", "voltogel", "kem bôi giảm đau",
            "nước muối sinh lý", "dầu gió", "berberin", "omega 3", "glucosamine", "nmn pqq", "viên uống chống lão hóa"
    );

    // Danh sách danh mục chính trong cửa hàng
    private static final List<CategoryMapping> CATEGORY_LIST = List.of(
            new CategoryMapping("Danh mục Giảm đau", List.of("giam dau", "ha sot", "paracetamol", "panadol", "panactol", "tatanol", "voltogel", "dau co", "giam-dau")),
            new CategoryMapping("Danh mục Vitamin", List.of("vitamin", "canxi", "khoang chat", "kudos", "d3", "k2", "scorbut", "chong lao hoa", "nmn", "vitamin")),
            new CategoryMapping("Danh mục Ho / Cảm", List.of("ho", "cam", "siro", "bo phe", "tieu dom", "tru ho", "ho gio", "ho-hen")),
            new CategoryMapping("Danh mục Bảo hộ", List.of("bao ho", "khau trang", "hamita", "n95", "sat khuan", "gel", "bao-ho")),
            new CategoryMapping("Danh mục Dược phẩm", List.of("duoc pham", "thuoc", "khang sinh")),
            new CategoryMapping("Danh mục Thực phẩm chức năng", List.of("thuc pham chuc nang", "tpcn", "bo tro", "suc khoe"))
    );

    private static class CategoryMapping {
        final String displayName;
        final List<String> matchKeywords;

        CategoryMapping(String displayName, List<String> matchKeywords) {
            this.displayName = displayName;
            this.matchKeywords = matchKeywords;
        }
    }

    @GET
    @Path("/suggest")
    @Produces(MediaType.APPLICATION_JSON)
    public SearchSuggestResponseDto suggest(@QueryParam("keyword") String keyword) {
        if (keyword == null || keyword.trim().isEmpty()) {
            return new SearchSuggestResponseDto();
        }

        String rawKeyword = keyword.trim();
        String kwLower = rawKeyword.toLowerCase();
        String kwNormalized = removeAccents(kwLower);

        // 1. Tìm sản phẩm còn hạn và đang kinh doanh trong CSDL bằng LIKE (theo tên hoặc mô tả)
        List<Product> matchedProducts;
        try {
            matchedProducts = productService.searchAvailableByKeyword(kwLower);
        } catch (Exception e) {
            matchedProducts = Collections.emptyList();
        }

        // Nếu DB không tìm thấy bằng LIKE tiếng Việt có dấu, thử tìm theo từ không dấu trên tập sản phẩm hợp lệ
        if (matchedProducts.isEmpty()) {
            List<Product> availableProducts = productService.getAvailableProductsForCustomer();
            matchedProducts = availableProducts.stream()
                    .filter(p -> {
                        String nameNorm = removeAccents(p.name != null ? p.name.toLowerCase() : "");
                        String descNorm = removeAccents(p.shortDesc != null ? p.shortDesc.toLowerCase() : "");
                        return nameNorm.contains(kwNormalized) || descNorm.contains(kwNormalized);
                    })
                    .toList();
        }

        // 2. Lấy 1-2 sản phẩm khớp nhất để xem nhanh
        List<ProductSuggestDto> productDtos = new ArrayList<>();
        int previewCount = Math.min(2, matchedProducts.size());
        for (int i = 0; i < previewCount; i++) {
            Product p = matchedProducts.get(i);
            String formattedPrice = (p.getFormattedPrice() != null ? p.getFormattedPrice() : "0") + "đ";
            String imageUrl = p.image;
            if (imageUrl == null || imageUrl.isBlank()) {
                imageUrl = "https://via.placeholder.com/80?text=No+Image";
            } else if (!imageUrl.startsWith("http") && !imageUrl.startsWith("/")) {
                imageUrl = "/uploads/user/" + imageUrl;
            }
            productDtos.add(new ProductSuggestDto(p.id, p.name, formattedPrice, imageUrl));
        }

        // 3. Gợi ý Danh mục liên quan
        Set<String> matchedCategories = new LinkedHashSet<>();

        // 3.1. Truy vấn danh mục động từ CSDL
        try {
            List<Category> dbCategories = categoryService.getActiveCategories();
            for (Category dbCat : dbCategories) {
                if (dbCat.name == null) continue;
                String catNameNorm = removeAccents(dbCat.name.toLowerCase());
                String catSlug = dbCat.slug != null ? dbCat.slug.toLowerCase() : "";
                if (catNameNorm.contains(kwNormalized) || kwNormalized.contains(catNameNorm) || (!catSlug.isEmpty() && (catSlug.contains(kwNormalized) || kwNormalized.contains(catSlug)))) {
                    matchedCategories.add("Danh mục " + dbCat.name);
                }
            }
        } catch (Exception ignored) {
        }

        // 3.2. So khớp từ khóa với danh sách CategoryMapping tĩnh dự phòng
        for (CategoryMapping cat : CATEGORY_LIST) {
            String catNorm = removeAccents(cat.displayName.toLowerCase());
            if (catNorm.contains(kwNormalized) || kwNormalized.contains(catNorm)) {
                matchedCategories.add(cat.displayName);
                continue;
            }
            for (String tag : cat.matchKeywords) {
                if (kwNormalized.contains(tag) || tag.contains(kwNormalized)) {
                    matchedCategories.add(cat.displayName);
                    break;
                }
            }
        }

        // 3.3. Nếu sản phẩm tìm thấy có đặc trưng hoặc Category liên kết, gợi ý thêm
        for (Product p : matchedProducts) {
            if (matchedCategories.size() >= 3) break;
            if (p.category != null && p.category.name != null && !p.category.name.isBlank()) {
                matchedCategories.add("Danh mục " + p.category.name);
            } else {
                String catName = p.getCategoryName();
                if (catName != null && !catName.isBlank()) {
                    matchedCategories.add("Danh mục " + catName);
                }
            }
        }

        List<String> categoryList = new ArrayList<>(matchedCategories).stream().limit(3).toList();

        // 4. Gợi ý Từ khóa (Keywords)
        Set<String> suggestKeywords = new LinkedHashSet<>();

        // 4.1. Lọc từ COMMON_KEYWORDS
        for (String commonKw : COMMON_KEYWORDS) {
            String norm = removeAccents(commonKw);
            if (norm.startsWith(kwNormalized) || commonKw.toLowerCase().startsWith(kwLower)) {
                suggestKeywords.add(commonKw);
            }
        }
        for (String commonKw : COMMON_KEYWORDS) {
            String norm = removeAccents(commonKw);
            if (norm.contains(kwNormalized) || commonKw.toLowerCase().contains(kwLower)) {
                suggestKeywords.add(commonKw);
            }
            if (suggestKeywords.size() >= 5) break;
        }

        // 4.2. Trích xuất từ tên các sản phẩm tìm thấy trong CSDL
        for (Product p : matchedProducts) {
            if (suggestKeywords.size() >= 5) break;
            if (p.name != null && !p.name.isBlank()) {
                String shortTitle = extractKeywordFromProductName(p.name, rawKeyword);
                if (shortTitle != null && !shortTitle.isBlank()) {
                    suggestKeywords.add(shortTitle);
                }
            }
        }

        // 4.3. Nếu danh sách chưa có từ khóa người dùng gõ, thêm từ khóa người dùng vào đầu
        if (!suggestKeywords.contains(rawKeyword.toLowerCase())) {
            List<String> reordered = new ArrayList<>();
            reordered.add(rawKeyword.toLowerCase());
            reordered.addAll(suggestKeywords);
            suggestKeywords = new LinkedHashSet<>(reordered);
        }

        List<String> finalKeywords = suggestKeywords.stream().limit(5).toList();

        return new SearchSuggestResponseDto(finalKeywords, categoryList, productDtos);
    }

    private String extractKeywordFromProductName(String name, String query) {
        String clean = name.replaceAll("[\t\n\r]+", " ").trim();
        // Lấy khoảng 4-6 từ đầu tiên hoặc cắt gọn
        String[] words = clean.split("\\s+");
        if (words.length <= 5) {
            return clean;
        }
        return String.join(" ", Arrays.copyOfRange(words, 0, Math.min(5, words.length)));
    }

    private static final Pattern DIACRITICS_AND_FRIENDS = Pattern.compile("[\\p{InCombiningDiacriticalMarks}\\p{IsM}]+");

    private static String removeAccents(String s) {
        if (s == null) return "";
        String normalized = Normalizer.normalize(s, Normalizer.Form.NFD);
        String withoutAccents = DIACRITICS_AND_FRIENDS.matcher(normalized).replaceAll("");
        return withoutAccents.replace("đ", "d").replace("Đ", "D");
    }
}

