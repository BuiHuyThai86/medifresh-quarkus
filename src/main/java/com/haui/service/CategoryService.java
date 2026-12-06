package com.haui.service;

import com.haui.model.Category;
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

    public List<Category> getAllCategoriesWithCounts() {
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
            createCat("Thuốc giảm đau, hạ sốt", "giam-dau", "bi-capsule", "Các nhóm thuốc giảm đau, hạ sốt phổ biến: Paracetamol, Panadol, Voltogel...");
            createCat("Vitamin & Khoáng chất", "vitamin", "bi-heart-pulse", "Bổ sung vitamin tổng hợp, canxi, khoáng chất tăng cường đề kháng");
            createCat("Thuốc ho & Cảm cúm", "ho-cam", "bi-lungs", "Siro ho, viên ngậm, thảo dược điều trị ho và cảm cúm");
            createCat("Bảo hộ & Vật tư y tế", "bao-ho", "bi-shield-plus", "Khẩu trang y tế, găng tay, nước rửa tay và vật tư bảo vệ");
            createCat("Dược phẩm & Thuốc đặc trị", "duoc-pham", "bi-prescription2", "Các nhóm thuốc kháng sinh, tiêu hóa, da liễu và dược phẩm khác");
        }
    }

    private void createCat(String name, String slug, String icon, String desc) {
        Category c = new Category();
        c.name = name;
        c.slug = slug;
        c.icon = icon;
        c.description = desc;
        categoryRepository.persist(c);
    }

    @Transactional
    public Category saveCategory(Integer id, String name, String description, String icon) {
        Category category = (id != null) ? categoryRepository.findById(id) : null;
        if (category == null) {
            category = new Category();
        }
        category.name = name.trim();
        category.slug = Category.generateSlug(name);
        category.description = description != null ? description.trim() : "";
        category.icon = (icon != null && !icon.isBlank()) ? icon.trim() : "bi-grid";

        if (category.id == null) {
            categoryRepository.persist(category);
        }
        return category;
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
