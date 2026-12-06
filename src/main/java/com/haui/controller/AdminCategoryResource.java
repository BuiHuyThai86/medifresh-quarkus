package com.haui.controller;

import com.haui.model.Category;
import com.haui.service.CategoryService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

@Path("/admin/categories")
@RolesAllowed("ADMIN")
public class AdminCategoryResource {

    @Inject
    @Location("admin/category.html")
    Template adminCategoryTemplate;

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    CategoryService categoryService;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance listCategories(
            @RestQuery String search,
            @RestQuery String success,
            @RestQuery String error
    ) {
        categoryService.seedDefaultCategoriesIfEmpty();

        List<Category> categories = categoryService.getAllCategoriesWithCounts();
        if (search != null && !search.trim().isEmpty()) {
            String term = search.trim().toLowerCase();
            categories = categories.stream()
                    .filter(c -> (c.name != null && c.name.toLowerCase().contains(term)) ||
                            (c.description != null && c.description.toLowerCase().contains(term)) ||
                            (c.slug != null && c.slug.toLowerCase().contains(term)))
                    .collect(Collectors.toList());
        }

        return adminCategoryTemplate
                .data("listCategories", categories)
                .data("totalCount", categoryService.countCategories())
                .data("searchParam", search != null ? search.trim() : "")
                .data("successParam", success)
                .data("errorParam", error)
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @POST
    @Path("/save")
    public Response saveCategory(
            @RestForm("id") Integer id,
            @RestForm("name") String name,
            @RestForm("description") String description,
            @RestForm("icon") String icon
    ) {
        if (name == null || name.trim().isEmpty()) {
            return Response.seeOther(URI.create("/admin/categories?error=empty_name")).build();
        }

        boolean isNew = (id == null || categoryService.getCategoryById(id) == null);
        categoryService.saveCategory(id, name, description, icon);
        return Response.seeOther(URI.create("/admin/categories?success=" + (isNew ? "added" : "updated"))).build();
    }

    @GET
    @Path("/delete/{id}")
    public Response deleteCategory(@PathParam("id") Integer id) {
        categoryService.deleteCategoryIfUnused(id);
        return Response.seeOther(URI.create("/admin/categories?success=deleted")).build();
    }
}
