package com.haui.controller;

import com.haui.model.Category;
import com.haui.model.Product;
import com.haui.service.CategoryService;
import com.haui.service.ProductService;
import com.haui.service.UploadService;
import com.haui.service.UserService;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.RestQuery;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.net.URI;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.stream.Collectors;

@Path("/admin/products")
@RolesAllowed("ADMIN")
public class AdminProductResource {

    private static final Logger LOG = Logger.getLogger(AdminProductResource.class);

    @Inject
    @Location("admin/admin-products.html")
    Template adminProductsTemplate;

    @Inject
    @Location("admin/product-form.html")
    Template productFormTemplate;

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    ProductService productService;

    @Inject
    CategoryService categoryService;

    @Inject
    UploadService uploadService;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance showProducts(
            @RestQuery String search,
            @RestQuery String category,
            @RestQuery String stockStatus,
            @RestQuery String warning,
            @RestQuery String success,
            @RestQuery Integer id
    ) {
        List<Product> products = productService.getAllProducts();
        List<Category> categories = categoryService.getAllCategories();

        if (search != null && !search.trim().isEmpty()) {
            String term = search.trim().toLowerCase();
            products = products.stream()
                    .filter(p -> (p.name != null && p.name.toLowerCase().contains(term)) ||
                            (p.shortDesc != null && p.shortDesc.toLowerCase().contains(term)))
                    .collect(Collectors.toList());
        }

        if (category != null && !category.trim().isEmpty() && !"all".equalsIgnoreCase(category.trim())) {
            String cat = category.trim();
            products = products.stream()
                    .filter(p -> cat.equalsIgnoreCase(p.getCategorySlug()) ||
                            (p.category != null && cat.equals(String.valueOf(p.category.id))))
                    .collect(Collectors.toList());
        }

        if (stockStatus != null && !stockStatus.trim().isEmpty() && !"all".equalsIgnoreCase(stockStatus.trim())) {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.add(Calendar.DAY_OF_MONTH, 30);
            Date thirtyDaysLater = cal.getTime();

            if ("low_stock".equalsIgnoreCase(stockStatus)) {
                products = products.stream()
                        .filter(p -> p.quantity != null && p.quantity <= 10 && p.quantity > 0)
                        .collect(Collectors.toList());
            } else if ("out_of_stock".equalsIgnoreCase(stockStatus)) {
                products = products.stream()
                        .filter(p -> p.quantity == null || p.quantity <= 0)
                        .collect(Collectors.toList());
            } else if ("expiring_soon".equalsIgnoreCase(stockStatus)) {
                products = products.stream()
                        .filter(p -> p.expireDate != null && p.expireDate.before(thirtyDaysLater))
                        .collect(Collectors.toList());
            }
        }

        Calendar cal = Calendar.getInstance();
        Date currentDate = cal.getTime();
        cal.add(Calendar.DAY_OF_MONTH, 30);
        Date warningExpireDate = cal.getTime();

        return adminProductsTemplate
                .data("listProducts", products)
                .data("categories", categories)
                .data("totalCount", productService.countAll())
                .data("searchParam", search != null ? search.trim() : "")
                .data("categoryParam", category != null ? category.trim() : "")
                .data("stockStatusParam", stockStatus != null ? stockStatus.trim() : "")
                .data("warningParam", warning)
                .data("idParam", id)
                .data("successParam", success)
                .data("currentDate", currentDate)
                .data("warningExpireDate", warningExpireDate)
                .data("product", new Product())
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @POST
    @Path("/save")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response saveProduct(
            @RestForm("id") Integer id,
            @RestForm("name") String name,
            @RestForm("price") Double price,
            @RestForm("originalPrice") Long originalPrice,
            @RestForm("discountPercent") Integer discountPercent,
            @RestForm("originCountry") String originCountry,
            @RestForm("packagingSpec") String packagingSpec,
            @RestForm("shortDesc") String shortDesc,
            @RestForm("isHot") boolean isHot,
            @RestForm("isNew") boolean isNew,
            @RestForm("imageFile") FileUpload imageFile,
            @RestForm("quantity") Integer quantity,
            @RestForm("detailDesc") String detailDesc,
            @RestForm("dosageForm") String dosageForm,
            @RestForm("registrationNumber") String registrationNumber,
            @RestForm("usesAndEffects") String usesAndEffects,
            @RestForm("dosageAndUsage") String dosageAndUsage,
            @RestForm("precautions") String precautions,
            @RestForm("storageAndExpiry") String storageAndExpiry,
            @RestForm("expireDate") String expireDate,
            @RestForm("categoryId") Integer categoryId,
            @RestForm("category") String categoryParam
    ) {
        Product product = (id != null) ? productService.getProductById(id) : null;
        if (product == null) {
            product = new Product();
        }

        product.name = name;
        product.price = (price != null && price >= 0) ? (double) Math.round(price) : 0.0;
        product.originalPrice = (originalPrice != null && originalPrice > 0) ? originalPrice : null;
        if (product.originalPrice != null && product.originalPrice > product.price) {
            if (discountPercent != null && discountPercent > 0) {
                product.discountPercent = Math.min(99, discountPercent);
            } else {
                int computed = (int) Math.round(((product.originalPrice - product.price) / (double) product.originalPrice) * 100.0);
                product.discountPercent = (computed > 0 && computed < 100) ? computed : null;
            }
        } else {
            product.discountPercent = null;
        }
        product.originCountry = (originCountry != null && !originCountry.trim().isEmpty()) ? originCountry.trim() : null;
        product.packagingSpec = (packagingSpec != null && !packagingSpec.trim().isEmpty()) ? packagingSpec.trim() : null;
        product.shortDesc = shortDesc;
        product.isHot = isHot;
        product.isNew = isNew;
        product.quantity = (quantity != null) ? quantity : 0;
        product.detailDesc = (detailDesc != null) ? detailDesc : "";
        product.dosageForm = (dosageForm != null && !dosageForm.trim().isEmpty()) ? dosageForm.trim() : null;
        product.registrationNumber = (registrationNumber != null && !registrationNumber.trim().isEmpty()) ? registrationNumber.trim() : null;
        product.usesAndEffects = (usesAndEffects != null && !usesAndEffects.trim().isEmpty()) ? usesAndEffects.trim() : null;
        product.dosageAndUsage = (dosageAndUsage != null && !dosageAndUsage.trim().isEmpty()) ? dosageAndUsage.trim() : null;
        product.precautions = (precautions != null && !precautions.trim().isEmpty()) ? precautions.trim() : null;
        product.storageAndExpiry = (storageAndExpiry != null && !storageAndExpiry.trim().isEmpty()) ? storageAndExpiry.trim() : null;

        if (categoryId != null) {
            product.category = productService.findCategoryById(categoryId);
        } else if (categoryParam != null && !categoryParam.trim().isEmpty()) {
            Category c = productService.findCategoryBySlugOrName(categoryParam);
            if (c != null) {
                product.category = c;
            }
        }

        if (expireDate != null && !expireDate.trim().isEmpty()) {
            try {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd");
                product.expireDate = sdf.parse(expireDate);
            } catch (ParseException e) {
                LOG.warnf("Invalid expireDate format: %s", expireDate);
            }
        }

        String savedImage = uploadService.handleSaveUploadFile("user", imageFile);
        if (!savedImage.isEmpty()) {
            product.image = savedImage;
        }

        productService.saveProduct(product);
        return Response.seeOther(URI.create("/admin/products?success=saved")).build();
    }

    @GET
    @Path("/edit/{id}")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance editProduct(@PathParam("id") Integer id) {
        Product product = productService.getProductById(id);
        if (product == null) {
            throw new NotFoundException("Không tìm thấy sản phẩm");
        }

        return productFormTemplate
                .data("product", product)
                .data("categories", categoryService.getAllCategories())
                .data("listProducts", productService.getAllProducts())
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @GET
    @Path("/delete/{id}")
    public Response deleteProduct(@PathParam("id") Integer id) {
        if (id == null) {
            return Response.seeOther(URI.create("/admin/products")).build();
        }
        boolean deleted = productService.safeDeleteOrDiscontinue(id);
        if (!deleted) {
            return Response.seeOther(URI.create("/admin/products?warning=in_use&id=" + id)).build();
        }
        return Response.seeOther(URI.create("/admin/products?success=deleted")).build();
    }
}
