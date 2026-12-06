package com.haui.controller;

import com.haui.model.User;
import com.haui.service.UploadService;
import com.haui.service.UserService;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.qute.TemplateInstance;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestForm;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.net.URI;

@Path("/admin/users")
@RolesAllowed("ADMIN")
public class AdminUserResource {

    @Inject @Location("admin/admin-users.html") Template adminUsers;
    @Inject @Location("admin/admin-users-add.html") Template adminUsersAdd;
    @Inject @Location("admin/admin-users-edit.html") Template adminUsersEdit;
    @Inject @Location("admin/admin-users-view.html") Template adminUsersView;

    @Inject
    SecurityIdentity identity;

    @Inject
    UserService userService;

    @Inject
    UploadService uploadService;

    @GET
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance listUsers() {
        return adminUsers
                .data("users", userService.getAllUsers())
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @GET
    @Path("/add")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance addUserPage() {
        return adminUsersAdd.data("currentUser", userService.getCurrentUser(identity));
    }

    @POST
    @Path("/create")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response createUser(
            @RestForm("username") String username,
            @RestForm("fullName") String fullName,
            @RestForm("email") String email,
            @RestForm("password") String password,
            @RestForm("phone") String phone,
            @RestForm("address") String address,
            @RestForm("roleId") Integer roleId,
            @RestForm("nhatminhFile") FileUpload file
    ) {
        User newUser = new User();
        newUser.username = username;
        newUser.fullName = fullName;
        newUser.email = email;
        newUser.phone = phone;
        newUser.address = address;
        newUser.role = userService.getRoleById(roleId);
        newUser.password = BcryptUtil.bcryptHash(password);

        String savedAvatar = uploadService.handleSaveUploadFile("user", file);
        newUser.avatar = !savedAvatar.isEmpty() ? savedAvatar : "default.png";

        userService.saveUser(newUser);
        return Response.seeOther(URI.create("/admin/users")).build();
    }

    @POST
    @Path("/delete/{id}")
    public Response deleteUser(@PathParam("id") Integer id) {
        userService.deleteUserById(id);
        return Response.seeOther(URI.create("/admin/users")).build();
    }

    @GET
    @Path("/edit/{id}")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance editUserPage(@PathParam("id") Integer id) {
        User user = userService.getUserById(id);
        return adminUsersEdit
                .data("editUser", user)
                .data("currentUser", userService.getCurrentUser(identity));
    }

    @POST
    @Path("/edit")
    @Consumes(MediaType.MULTIPART_FORM_DATA)
    public Response editUser(
            @RestForm("id") Integer id,
            @RestForm("fullName") String fullName,
            @RestForm("phone") String phone,
            @RestForm("address") String address,
            @RestForm("roleId") Integer roleId,
            @RestForm("nhatminhFile") FileUpload file
    ) {
        User entity = userService.getUserById(id);
        if (entity != null) {
            entity.fullName = fullName;
            entity.phone = phone;
            entity.address = address;
            if (roleId != null) {
                entity.role = userService.getRoleById(roleId);
            }
            String savedAvatar = uploadService.handleSaveUploadFile("user", file);
            if (!savedAvatar.isEmpty()) {
                entity.avatar = savedAvatar;
            }
            userService.saveUser(entity);
        }
        return Response.seeOther(URI.create("/admin/users")).build();
    }

    @GET
    @Path("/view/{id}")
    @Produces(MediaType.TEXT_HTML)
    public TemplateInstance viewUserPage(@PathParam("id") Integer id) {
        User user = userService.getUserById(id);
        return adminUsersView
                .data("user", user)
                .data("currentUser", userService.getCurrentUser(identity));
    }
}
