package com.haui.service;

import com.haui.model.Category;
import com.haui.model.Product;
import com.haui.repository.CategoryRepository;
import com.haui.repository.ProductRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.List;
import java.util.Map;

@ApplicationScoped
public class CategoryService {

    @Inject
    CategoryRepository categoryRepository;

    @Inject
    ProductRepository productRepository;

    public List<Category> getAllCategories() {
        return categoryRepository.findAllOrdered();
    }

    public List<Category> getActiveCategories() {
        return categoryRepository.findAllActiveOrdered();
    }

    @Transactional
    public void ensureDefaultsAndSyncProductCategories() {
        seedDefaultCategoriesIfEmpty();

        if (categoryRepository.count("isActive IS NULL OR displayOrder IS NULL") > 0) {
            List<Category> all = categoryRepository.findAllOrdered();
            for (Category c : all) {
                if (c.isActive == null) {
                    c.isActive = true;
                }
                if (c.displayOrder == null) {
                    c.displayOrder = 0;
                }
            }
        }

        if (productRepository.count("category IS NULL") > 0) {
            List<Product> orphanProducts = productRepository.findWithoutCategory();
            for (Product p : orphanProducts) {
                String inferredSlug = p.getCategorySlug();
                Category matched = categoryRepository.findBySlug(inferredSlug);
                if (matched == null) {
                    matched = categoryRepository.findBySlug("duoc-pham");
                }
                if (matched != null) {
                    p.category = matched;
                }
            }
        }
    }

    @Transactional
    public List<Category> getAllCategoriesWithCounts() {
        ensureDefaultsAndSyncProductCategories();
        List<Category> categories = categoryRepository.findAllOrdered();
        Map<Integer, Long> counts = productRepository.countGroupedByCategory();
        for (Category c : categories) {
            c.productCount = counts.getOrDefault(c.id, 0L);
        }
        return categories;
    }

    public long countCategories() {
        return categoryRepository.count();
    }

    public Category getCategoryById(Integer id) {
        if (id == null) {
            return null;
        }
        return categoryRepository.findById(id);
    }

    @Transactional
    public void seedDefaultCategoriesIfEmpty() {
        if (categoryRepository.count() == 0) {
            createCat("Thuốc giảm đau, hạ sốt", "giam-dau", "bi-capsule", "Các nhóm thuốc giảm đau, hạ sốt phổ biến: Paracetamol, Panadol, Voltogel...", 1);
            createCat("Vitamin & Khoáng chất", "vitamin", "bi-heart-pulse", "Bổ sung vitamin tổng hợp, canxi, khoáng chất tăng cường đề kháng", 2);
            createCat("Thuốc ho & Cảm cúm", "ho-cam", "bi-lungs", "Siro ho, viên ngậm, thảo dược điều trị ho và cảm cúm", 3);
            createCat("Bảo hộ & Vật tư y tế", "bao-ho", "bi-shield-plus", "Khẩu trang y tế, găng tay, nước rửa tay và vật tư bảo vệ", 4);
            createCat("Dược phẩm & Thuốc đặc trị", "duoc-pham", "bi-prescription2", "Các nhóm thuốc kháng sinh, tiêu hóa, da liễu và dược phẩm khác", 5);
        }
    }

    private void createCat(String name, String slug, String icon, String desc, int displayOrder) {
        Category c = new Category();
        c.name = name;
        c.slug = slug;
        c.icon = icon;
        c.description = desc;
        c.isActive = true;
        c.displayOrder = displayOrder;
        categoryRepository.persist(c);
    }

    @Transactional
    public Category saveCategory(Integer id, String name, String description, String icon) {
        return saveCategory(id, name, null, description, icon, null, true);
    }

    @Transactional
    public Category saveCategory(
            Integer id,
            String name,
            String slug,
            String description,
            String icon,
            Integer displayOrder,
            boolean isActive
    ) {
        String trimmedName = (name != null) ? name.trim() : "";
        if (trimmedName.isEmpty()) {
            throw new IllegalArgumentException("Tên danh mục không được để trống");
        }

        String rawSlug = (slug != null && !slug.trim().isEmpty()) ? slug.trim() : trimmedName;
        String finalSlug = Category.generateSlug(rawSlug);
        if (finalSlug.isEmpty()) {
            throw new IllegalArgumentException("Mã slug danh mục không hợp lệ");
        }

        Category category = (id != null) ? categoryRepository.findById(id) : null;
        if (id != null && category == null) {
            throw new IllegalArgumentException("Không tìm thấy danh mục #" + id);
        }

        Integer excludeId = (category != null) ? category.id : null;
        if (categoryRepository.existsByNameIgnoreCaseExcludingId(trimmedName, excludeId)) {
            throw new IllegalArgumentException("Tên danh mục '" + trimmedName + "' đã tồn tại");
        }
        if (categoryRepository.existsBySlugIgnoreCaseExcludingId(finalSlug, excludeId)) {
            throw new IllegalArgumentException("Mã slug '" + finalSlug + "' đã tồn tại");
        }

        if (category == null) {
            category = new Category();
        }
        category.name = trimmedName;
        category.slug = finalSlug;
        category.description = description != null ? description.trim() : "";
        category.icon = (icon != null && !icon.isBlank()) ? icon.trim() : "bi-grid";
        category.displayOrder = (displayOrder != null && displayOrder >= 0) ? displayOrder : 0;
        category.isActive = isActive;

        if (category.id == null) {
            categoryRepository.persist(category);
        }
        return category;
    }

    @Transactional
    public void delete(Integer id) {
        if (id == null) {
            throw new IllegalArgumentException("Mã danh mục không hợp lệ");
        }
        Category category = categoryRepository.findById(id);
        if (category == null) {
            throw new IllegalArgumentException("Không tìm thấy danh mục #" + id);
        }
        long productCount = productRepository.countByCategoryId(id);
        if (productCount > 0) {
            throw new IllegalStateException("Không thể xóa danh mục đang có " + productCount + " sản phẩm");
        }
        categoryRepository.deleteById(id);
    }

    @Transactional
    public boolean deleteCategoryIfUnused(Integer id) {
        if (id == null) {
            return false;
        }
        if (productRepository.countByCategoryId(id) > 0) {
            return false;
        }
        return categoryRepository.deleteById(id);
    }
}
