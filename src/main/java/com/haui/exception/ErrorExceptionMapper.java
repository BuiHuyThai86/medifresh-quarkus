package com.haui.exception;

import io.quarkus.qute.Location;
import io.quarkus.qute.Template;
import io.quarkus.security.ForbiddenException;
import io.quarkus.security.UnauthorizedException;
import jakarta.inject.Inject;
import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.Map;

public class ErrorExceptionMapper {

    private static final Logger LOG = Logger.getLogger(ErrorExceptionMapper.class);

    @Inject
    @Location("error.html")
    Template errorTemplate;

    @Context
    UriInfo uriInfo;

    @ServerExceptionMapper
    public Response handleNotFound(NotFoundException ex) {
        if (isApiRequest()) {
            return Response.status(Response.Status.NOT_FOUND)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(Map.of("error", "Not Found", "message", ex.getMessage() != null ? ex.getMessage() : "Resource not found"))
                    .build();
        }
        return Response.status(Response.Status.NOT_FOUND)
                .type(MediaType.TEXT_HTML)
                .entity(errorTemplate
                        .data("statusCode", 404)
                        .data("errorIcon", "bi-search")
                        .data("errorTitle", "Không tìm thấy trang")
                        .data("errorMessage", ex.getMessage() != null && !ex.getMessage().isBlank()
                                ? ex.getMessage()
                                : "Đường dẫn hoặc sản phẩm bạn tìm kiếm không tồn tại hoặc đã được gỡ bỏ."))
                .build();
    }

    @ServerExceptionMapper
    public Response handleJaxRsForbidden(jakarta.ws.rs.ForbiddenException ex) {
        return buildForbiddenResponse();
    }

    @ServerExceptionMapper
    public Response handleQuarkusForbidden(ForbiddenException ex) {
        return buildForbiddenResponse();
    }

    @ServerExceptionMapper
    public Response handleServerError(Throwable ex) {
        if (ex instanceof WebApplicationException wae) {
            return wae.getResponse();
        }
        if (ex instanceof UnauthorizedException ue) {
            throw ue;
        }
        if (ex instanceof ForbiddenException fe) {
            return buildForbiddenResponse();
        }
        LOG.error("Unhandled server error", ex);
        if (isApiRequest()) {
            return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(Map.of("error", "Internal Server Error", "message", "Đã xảy ra lỗi hệ thống, vui lòng thử lại sau."))
                    .build();
        }
        return Response.status(Response.Status.INTERNAL_SERVER_ERROR)
                .type(MediaType.TEXT_HTML)
                .entity(errorTemplate
                        .data("statusCode", 500)
                        .data("errorIcon", "bi-exclamation-octagon")
                        .data("errorTitle", "Đã xảy ra lỗi hệ thống")
                        .data("errorMessage", "Hệ thống đang gặp sự cố tạm thời. Vui lòng thử tải lại trang hoặc quay về trang chủ."))
                .build();
    }

    private Response buildForbiddenResponse() {
        if (isApiRequest()) {
            return Response.status(Response.Status.FORBIDDEN)
                    .type(MediaType.APPLICATION_JSON)
                    .entity(Map.of("error", "Forbidden", "message", "Bạn không có quyền truy cập tài nguyên này"))
                    .build();
        }
        return Response.status(Response.Status.FORBIDDEN)
                .type(MediaType.TEXT_HTML)
                .entity(errorTemplate
                        .data("statusCode", 403)
                        .data("errorIcon", "bi-shield-lock")
                        .data("errorTitle", "Không có quyền truy cập")
                        .data("errorMessage", "Tài khoản của bạn không có quyền thực hiện thao tác này."))
                .build();
    }

    private boolean isApiRequest() {
        return uriInfo != null && uriInfo.getPath() != null && (uriInfo.getPath().startsWith("/api/") || uriInfo.getPath().startsWith("/cart/api/"));
    }
}
