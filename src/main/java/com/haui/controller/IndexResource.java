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
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.util.List;

@Path("/")
public class IndexResource {

    @Inject
    SecurityIdentity securityIdentity;

    @Inject
    UserService userService;

    @Inject
    CartService cartService;

    @Inject
    CategoryService categoryService;

    @Inject
    ProductService productService;

    @Inject
    @Location("client/index.html")
    Template indexTemplate;

    @Inject
    @Location("client/login.html")
    Template loginTemplate;

    @Inject
    @Location("client/register.html")
    Template registerTemplate;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance index(
            @RestQuery String category,
            @RestQuery String slug,
            @RestQuery Integer categoryId,
            @RestQuery String search
    ) {
        List<Category> categories = categoryService.getActiveCategories();
        String selectedCat = (slug != null && !slug.trim().isEmpty())
                ? slug.trim()
                : (category != null ? category.trim() : null);

        List<Product> products = productService.filterProducts(categoryId, selectedCat, search);
        User currentUser = userService.getCurrentUser(securityIdentity);
        int cartCount = cartService.getCartCount(currentUser);

        return indexTemplate
                .data("products", products)
                .data("categories", categories)
                .data("selectedCategory", selectedCat != null ? selectedCat : "all")
                .data("searchParam", search != null ? search.trim() : "")
                .data("user", currentUser)
                .data("cartCount", cartCount)
                .data("identity", securityIdentity)
                .data("activeNav", "home");
    }

    @GET
    @Path("/login")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance login() {
        User currentUser = userService.getCurrentUser(securityIdentity);
        return loginTemplate
                .data("identity", securityIdentity)
                .data("user", currentUser)
                .data("cartCount", cartService.getCartCount(currentUser))
                .data("activeNav", "login");
    }

    @GET
    @Path("/register")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance register() {
        User currentUser = userService.getCurrentUser(securityIdentity);
        return registerTemplate
                .data("identity", securityIdentity)
                .data("user", currentUser)
                .data("cartCount", cartService.getCartCount(currentUser))
                .data("activeNav", "register")
                .data("error", null)
                .data("fullName", "")
                .data("username", "")
                .data("email", "")
                .data("phone", "")
                .data("address", "");
    }

    @POST
    @Path("/register/create")
    @Produces(MediaType.TEXT_HTML)
    public Response createAccount(
            @RestForm String username,
            @RestForm String password,
            @RestForm String confirmPassword,
            @RestForm String email,
            @RestForm String phone,
            @RestForm String address,
            @RestForm String fullName
    ) {
        String error = userService.registerUser(username, fullName, email, password, confirmPassword, phone, address);
        if (error != null) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(registerTemplate
                            .data("identity", securityIdentity)
                            .data("user", null)
                            .data("cartCount", 0)
                            .data("activeNav", "register")
                            .data("error", error)
                            .data("fullName", fullName != null ? fullName : "")
                            .data("username", username != null ? username : "")
                            .data("email", email != null ? email : "")
                            .data("phone", phone != null ? phone : "")
                            .data("address", address != null ? address : ""))
                    .build();
        }
        return Response.seeOther(URI.create("/login?registered=true")).build();
    }
}
