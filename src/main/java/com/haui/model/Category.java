package com.haui.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.NotBlank;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Entity
@Table(name = "categories")
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(nullable = false, length = 150)
    @NotBlank(message = "Tên danh mục không được để trống")
    public String name;

    @Column(length = 100)
    public String slug;

    @Column(length = 500)
    public String description;

    @Column(length = 50)
    public String icon;

    @Column(name = "is_active")
    public Boolean isActive = true;

    @Column(name = "display_order")
    public Integer displayOrder = 0;

    @Column(name = "created_date")
    public LocalDateTime createdDate;

    @Transient
    public long productCount = 0;

    @PrePersist
    public void prePersist() {
        if (createdDate == null) {
            createdDate = LocalDateTime.now();
        }
        if (slug == null || slug.trim().isEmpty()) {
            slug = generateSlug(name);
        }
        if (icon == null || icon.trim().isEmpty()) {
            icon = "bi-grid";
        }
        if (isActive == null) {
            isActive = true;
        }
        if (displayOrder == null) {
            displayOrder = 0;
        }
    }

    public static String generateSlug(String input) {
        if (input == null || input.trim().isEmpty()) return "";
        String slug = input.trim().toLowerCase()
                .replaceAll("[áàảãạăắằẳẵặâấầẩẫậ]", "a")
                .replaceAll("[éèẻẽẹêếềểễệ]", "e")
                .replaceAll("[íìỉĩị]", "i")
                .replaceAll("[óòỏõọôốồổỗộơớờởỡợ]", "o")
                .replaceAll("[úùủũụưứừửữự]", "u")
                .replaceAll("[ýỳỷỹỵ]", "y")
                .replaceAll("đ", "d")
                .replaceAll("[^a-z0-9\\s-]", "")
                .replaceAll("\\s+", "-")
                .replaceAll("-+", "-")
                .replaceAll("^-|-$", "");
        return slug;
    }

    public String getFormattedCreatedDate() {
        if (createdDate == null) return "Chưa cập nhật";
        return createdDate.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
    }

    public long getProductCount() {
        return productCount;
    }

    public boolean isActiveFlag() {
        return isActive == null || isActive;
    }

    public int getDisplayOrderValue() {
        return displayOrder != null ? displayOrder : 0;
    }
}
