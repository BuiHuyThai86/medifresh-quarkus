package com.haui.controller;

import com.haui.model.Category;
import com.haui.model.Product;
import com.haui.model.User;
import com.haui.service.CartService;
import com.haui.service.CategoryService;
import com.haui.service.ProductService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.jboss.resteasy.reactive.RestQuery;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Path("/")
public class ClientProductResource {

    @Inject
    @Location("client/category.html")
    Template categoryTemplate;

    @Inject
    @Location("client/product-detail.html")
    Template productDetailTemplate;

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    CartService cartService;

    @Inject
    CategoryService categoryService;

    @Inject
    ProductService productService;

    @GET
    @Path("/category")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance showCategories(
            @RestQuery String category,
            @RestQuery String slug,
            @RestQuery Integer categoryId,
            @RestQuery String search
    ) {
        User user = userService.getCurrentUser(identity);
        int cartCount = cartService.getCartCount(user);
        List<Category> categories = categoryService.getAllCategories();

        String selectedCat = (slug != null && !slug.trim().isEmpty())
                ? slug.trim()
                : (category != null ? category.trim() : null);

        List<Product> products = productService.filterProducts(categoryId, selectedCat, search);

        return categoryTemplate
                .data("products", products)
                .data("categories", categories)
                .data("selectedCategory", selectedCat != null ? selectedCat : "all")
                .data("searchParam", search != null ? search.trim() : "")
                .data("identity", identity)
                .data("user", user)
                .data("cartCount", cartCount)
                .data("activeNav", "category");
    }

    @GET
    @Path("/categories")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance showCategoriesPlural(
            @RestQuery String category,
            @RestQuery String slug,
            @RestQuery Integer categoryId,
            @RestQuery String search
    ) {
        return showCategories(category, slug, categoryId, search);
    }

    @GET
    @Path("/product/{id}")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance getProductDetail(@PathParam("id") Integer id) {
        if (id == null) {
            throw new NotFoundException("Mã sản phẩm không hợp lệ");
        }

        Product product = productService.getProductById(id);
        if (product == null) {
            throw new NotFoundException("Không tìm thấy sản phẩm có ID: " + id);
        }

        User user = userService.getCurrentUser(identity);
        int cartCount = cartService.getCartCount(user);

        List<Product> relatedProducts = productService.getAllProducts().stream()
                .filter(p -> !p.id.equals(product.id))
                .collect(Collectors.toList());
        if (relatedProducts.size() > 4) {
            Collections.shuffle(relatedProducts);
            relatedProducts = relatedProducts.subList(0, 4);
        }

        double priceVal = (product.price != null && product.price > 0) ? product.price : 25000;
        int discountPercent = 15;
        double origPrice = Math.round((priceVal / (1.0 - (discountPercent / 100.0))) / 1000.0) * 1000.0;
        String originalPrice = String.format("%,.0f", origPrice);

        return productDetailTemplate
                .data("product", product)
                .data("originalPrice", originalPrice)
                .data("discountPercent", discountPercent)
                .data("relatedProducts", relatedProducts)
                .data("identity", identity)
                .data("user", user)
                .data("cartCount", cartCount)
                .data("activeNav", "category");
    }
}
