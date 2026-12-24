package com.haui.service;

import com.haui.model.Category;
import com.haui.model.Product;
import com.haui.repository.CartProductRepository;
import com.haui.repository.CategoryRepository;
import com.haui.repository.OrderProductRepository;
import com.haui.repository.ProductRepository;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@ApplicationScoped
public class ProductService {

    @Inject
    ProductRepository productRepository;

    @Inject
    CategoryRepository categoryRepository;

    @Inject
    CartProductRepository cartProductRepository;

    @Inject
    OrderProductRepository orderProductRepository;

    public List<Product> getAllProducts() {
        return productRepository.listAll();
    }

    public List<Product> getAvailableProductsForCustomer() {
        return productRepository.findAllAvailableForCustomer().stream()
                .filter(Product::isAvailableForSale)
                .collect(Collectors.toList());
    }

    public List<Product> getInStockAvailableProductsForCustomer() {
        return productRepository.findAllInStockAvailableForCustomer().stream()
                .filter(p -> p.isAvailableForSale() && p.quantity != null && p.quantity > 0)
                .collect(Collectors.toList());
    }

    public List<Product> searchAvailableInStockByKeywords(List<String> keywords) {
        return productRepository.searchAvailableInStockByKeywords(keywords).stream()
                .filter(p -> p.isAvailableForSale() && p.quantity != null && p.quantity > 0)
                .collect(Collectors.toList());
    }

    public Product getProductById(Integer id) {
        if (id == null) {
            return null;
        }
        return productRepository.findById(id);
    }

    public List<Product> searchByKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return productRepository.listAll();
        }
        return productRepository.searchByKeyword(keyword.trim());
    }

    public List<Product> searchAvailableByKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return getAvailableProductsForCustomer();
        }
        return productRepository.searchAvailableByKeyword(keyword.trim()).stream()
                .filter(Product::isAvailableForSale)
                .collect(Collectors.toList());
    }

    public List<Product> getRelatedAvailableProducts(Integer excludeProductId, int limit) {
        List<Product> related = productRepository.findRelatedAvailableProducts(excludeProductId).stream()
                .filter(Product::isAvailableForSale)
                .collect(Collectors.toList());
        if (related.size() > limit && limit > 0) {
            java.util.Collections.shuffle(related);
            return related.subList(0, limit);
        }
        return related;
    }

    public List<Product> filterProducts(Integer categoryId, String slugOrCategory, String search) {
        List<Product> products;
        if (categoryId != null) {
            products = productRepository.findAvailableByCategoryId(categoryId);
        } else if (search != null && !search.isBlank()) {
            products = productRepository.searchAvailableByKeyword(search.trim());
        } else {
            products = productRepository.findAllAvailableForCustomer();
        }

        products = products.stream()
                .filter(Product::isAvailableForSale)
                .collect(Collectors.toList());

        if (categoryId == null && slugOrCategory != null && !slugOrCategory.isBlank() && !"all".equalsIgnoreCase(slugOrCategory.trim())) {
            String sc = slugOrCategory.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> {
                        String pSlug = p.getCategorySlug();
                        return pSlug != null && (pSlug.equalsIgnoreCase(sc) || (sc.contains("ho") && pSlug.contains("ho")));
                    })
                    .collect(Collectors.toList());
        }

        if (categoryId != null && search != null && !search.isBlank()) {
            String s = search.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> (p.name != null && p.name.toLowerCase().contains(s)) ||
                            (p.shortDesc != null && p.shortDesc.toLowerCase().contains(s)))
                    .collect(Collectors.toList());
        }

        return products;
    }

    public long countAll() {
        return productRepository.count();
    }

    public long countExpiringBefore(Date date) {
        return productRepository.countExpiringBefore(date);
    }

    public List<Product> findAlertProducts(Date expireThreshold) {
        return productRepository.findAlertProducts(expireThreshold);
    }

    public Category findCategoryById(Integer categoryId) {
        if (categoryId == null) {
            return null;
        }
        return categoryRepository.findById(categoryId);
    }

    public Category findCategoryBySlugOrName(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return categoryRepository.findBySlugOrName(value.trim());
    }

    @Transactional
    public Product saveProduct(Product product) {
        if (product.id == null) {
            productRepository.persist(product);
            return product;
        }
        return productRepository.getEntityManager().merge(product);
    }

    @Transactional
    public boolean safeDeleteOrDiscontinue(Integer id) {
        if (id == null) {
            return true;
        }
        long orderProductCount = orderProductRepository.count("product.id", id);
        if (orderProductCount > 0) {
            Product product = productRepository.findById(id);
            if (product != null) {
                product.quantity = 0;
                product.isHot = false;
                product.isNew = false;
                product.isActive = false;
                if (product.shortDesc == null || !product.shortDesc.startsWith("[NGỪNG KINH DOANH]")) {
                    product.shortDesc = "[NGỪNG KINH DOANH] " + (product.shortDesc != null ? product.shortDesc : "");
                }
            }
            return false;
        }
        cartProductRepository.deleteByProductId(id);
        productRepository.deleteById(id);
        return true;
    }
}
