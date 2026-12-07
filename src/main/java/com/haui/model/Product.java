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

    @Column(name = "origin_country", length = 100)
    public String originCountry;

    @Column(name = "original_price")
    public Long originalPrice;

    @Column(name = "discount_percent")
    public Integer discountPercent;

    @Column(name = "packaging_spec", length = 120)
    public String packagingSpec;

    @Column(name = "dosage_form", columnDefinition = "TEXT")
    public String dosageForm;

    @Column(name = "registration_number", columnDefinition = "TEXT")
    public String registrationNumber;

    @Column(name = "uses_and_effects", columnDefinition = "TEXT")
    public String usesAndEffects;

    @Column(name = "dosage_and_usage", columnDefinition = "TEXT")
    public String dosageAndUsage;

    @Column(name = "precautions", columnDefinition = "TEXT")
    public String precautions;

    @Column(name = "storage_and_expiry", columnDefinition = "TEXT")
    public String storageAndExpiry;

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

    public String getFormattedPriceDots() {
        if (this.price == null) return "0";
        return String.format("%,.0f", this.price).replace(',', '.');
    }

    public String getPriceInputValue() {
        if (this.price == null) return "";
        return String.valueOf(Math.round(this.price));
    }

    public String getDisplayOriginCountry() {
        if (originCountry != null && !originCountry.trim().isEmpty()) {
            return originCountry.trim();
        }
        return "Việt Nam";
    }

    public String getOriginCode() {
        String c = getDisplayOriginCountry().toLowerCase();
        if (c.contains("nhật")) return "JP";
        if (c.contains("pháp")) return "FR";
        if (c.contains("đức")) return "DE";
        if (c.contains("mỹ") || c.contains("hoa kỳ")) return "US";
        if (c.contains("hàn")) return "KR";
        if (c.contains("úc")) return "AU";
        if (c.contains("thụy sĩ")) return "CH";
        if (c.contains("việt")) return "VN";
        return "GL";
    }

    public String getDisplayPackagingSpec() {
        if (packagingSpec != null && !packagingSpec.trim().isEmpty()) {
            return packagingSpec.trim();
        }
        return "Hộp";
    }

    public String getDisplayUnit() {
        String spec = getDisplayPackagingSpec().toLowerCase();
        if (spec.startsWith("tuýp")) return "Tuýp";
        if (spec.startsWith("chai")) return "Chai";
        if (spec.startsWith("lọ")) return "Lọ";
        if (spec.startsWith("gói")) return "Gói";
        if (spec.startsWith("vỉ")) return "Vỉ";
        if (spec.startsWith("ống")) return "Ống";
        return "Hộp";
    }

    public boolean hasDiscount() {
        return originalPrice != null
                && price != null
                && originalPrice > price
                && discountPercent != null
                && discountPercent > 0;
    }

    public int getEffectiveDiscountPercent() {
        return hasDiscount() ? discountPercent : 0;
    }

    public Long getEffectiveOriginalPrice() {
        return hasDiscount() ? originalPrice : null;
    }

    public String getFormattedOriginalPrice() {
        if (!hasDiscount()) return "";
        return String.format("%,.0f", (double) originalPrice).replace(',', '.');
    }

    public String getDisplayDosageForm() {
        return (dosageForm != null && !dosageForm.isBlank())
                ? dosageForm.trim()
                : "Đang cập nhật theo thông tin nhà sản xuất";
    }

    public String getDisplayRegistrationNumber() {
        return (registrationNumber != null && !registrationNumber.isBlank())
                ? registrationNumber.trim()
                : "Đang cập nhật / Xem trên bao bì sản phẩm";
    }

    public String getDisplayUsesAndEffects() {
        return (usesAndEffects != null && !usesAndEffects.isBlank())
                ? usesAndEffects.trim()
                : "Đang cập nhật thông tin từ nhà sản xuất / Xem trên tờ hướng dẫn sử dụng kèm theo.";
    }

    public String getDisplayDosageAndUsage() {
        return (dosageAndUsage != null && !dosageAndUsage.isBlank())
                ? dosageAndUsage.trim()
                : "Đang cập nhật thông tin từ nhà sản xuất / Xem trên tờ hướng dẫn sử dụng kèm theo hoặc tham khảo ý kiến bác sĩ, dược sĩ.";
    }

    public String getDisplayPrecautions() {
        return (precautions != null && !precautions.isBlank())
                ? precautions.trim()
                : "Đọc kỹ hướng dẫn sử dụng trước khi dùng. Để xa tầm tay trẻ em. Tham khảo ý kiến bác sĩ hoặc dược sĩ nếu bạn có tiền sử dị ứng với thành phần của sản phẩm.";
    }

    public String getDisplayStorageAndExpiry() {
        return (storageAndExpiry != null && !storageAndExpiry.isBlank())
                ? storageAndExpiry.trim()
                : "Đang cập nhật thông tin từ nhà sản xuất / Xem chi tiết điều kiện bảo quản và hạn sử dụng in trên bao bì sản phẩm.";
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
