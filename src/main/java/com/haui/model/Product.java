package com.haui.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "products")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    public Integer id;

    @Column(name = "name", length = 150, nullable = false)
    @NotBlank(message = "Tên sản phẩm không được để trống")
    public String name;

    @Column(nullable = false)
    @NotNull(message = "Giá không được để trống")
    @Min(value = 0, message = "Giá phải >= 0")
    public Double price;

    @Column(name = "detail_desc", columnDefinition = "TEXT")
    public String detailDesc;

    @Column(name = "short_desc", length = 600)
    public String shortDesc;

    @Column(nullable = false)
    @NotNull(message = "Số lượng không được để trống")
    @Min(value = 0, message = "Số lượng phải >= 0")
    public Integer quantity;

    @Column
    @Min(value = 0, message = "Đã bán phải >= 0")
    public Integer sold;

    @Column(length = 1000)
    public String image;

    @Column(name = "is_new")
    public Boolean isNew;

    @Column(name = "is_hot")
    public Boolean isHot;

    @Column(name = "is_active")
    public Boolean isActive = true;

    @Column(name = "created_date")
    public LocalDateTime createdDate;

    @Column(name = "expire_date")
    public Date expireDate;

    @ManyToOne
    @JoinColumn(name = "category_id")
    public Category category;

    @OneToMany(mappedBy = "product")
    public List<CartProduct> cartProduct;

    @PrePersist
    public void defaults() {
        if (createdDate == null) {
            createdDate = LocalDateTime.now();
        }
        if (sold == null) {
            sold = 0;
        }
        if (isNew == null) {
            isNew = false;
        }
        if (isHot == null) {
            isHot = false;
        }
        if (isActive == null) {
            isActive = true;
        }
    }

    public String getFormattedPrice() {
        if (this.price == null) return "0";
        return String.format("%,.0f", this.price);
    }

    public String getFormattedExpireDate() {
        if (this.expireDate == null) return "Chưa cập nhật";
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("dd/MM/yyyy");
        return sdf.format(this.expireDate);
    }

    public String getIsoExpireDate() {
        if (this.expireDate == null) return "";
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd");
        return sdf.format(this.expireDate);
    }

    public LocalDate getExpireLocalDate() {
        if (this.expireDate == null) return null;
        if (this.expireDate instanceof java.sql.Date sqlDate) {
            return sqlDate.toLocalDate();
        }
        return Instant.ofEpochMilli(this.expireDate.getTime())
                .atZone(ZoneId.systemDefault())
                .toLocalDate();
    }

    public boolean isExpired() {
        LocalDate exp = getExpireLocalDate();
        return exp != null && !exp.isAfter(LocalDate.now());
    }

    public boolean isActiveFlag() {
        return this.isActive == null || this.isActive;
    }

    public boolean isAvailableForSale() {
        return isActiveFlag() && !isExpired();
    }

    public boolean isExpiringSoonOrExpired() {
        if (this.expireDate == null) return false;
        if (isExpired()) return true;
        long diffMs = this.expireDate.getTime() - System.currentTimeMillis();
        return diffMs <= (30L * 24 * 60 * 60 * 1000);
    }

    public String getCategoryName() {
        if (this.category != null && this.category.name != null && !this.category.name.trim().isEmpty()) {
            return this.category.name;
        }
        if (this.name == null) return "Dược phẩm";
        String n = this.name.toLowerCase();
        if (n.contains("paracetamol") || n.contains("panactol") || n.contains("tk3") || n.contains("tatanol") || n.contains("voltogel") || n.contains("giảm đau")) {
            return "Thuốc giảm đau, hạ sốt";
        } else if (n.contains("vitamin") || n.contains("kudos") || n.contains("nmn") || n.contains("canxi")) {
            return "Vitamin & Khoáng chất";
        } else if (n.contains("ho") || n.contains("siro")) {
            return "Thuốc ho & Cảm cúm";
        } else if (n.contains("khẩu trang") || n.contains("gel") || n.contains("bảo hộ")) {
            return "Bảo hộ & Vật tư y tế";
        }
        return "Dược phẩm";
    }

    public String getCategorySlug() {
        if (this.category != null && this.category.slug != null && !this.category.slug.trim().isEmpty()) {
            return this.category.slug;
        }
        if (this.name == null) return "duoc-pham";
        String n = this.name.toLowerCase();
        if (n.contains("paracetamol") || n.contains("panactol") || n.contains("tk3") || n.contains("tatanol") || n.contains("voltogel") || n.contains("giảm đau")) {
            return "giam-dau";
        } else if (n.contains("vitamin") || n.contains("kudos") || n.contains("nmn") || n.contains("canxi")) {
            return "vitamin";
        } else if (n.contains("ho") || n.contains("siro")) {
            return "ho-cam";
        } else if (n.contains("khẩu trang") || n.contains("gel") || n.contains("bảo hộ")) {
            return "bao-ho";
        }
        return "duoc-pham";
    }
}
