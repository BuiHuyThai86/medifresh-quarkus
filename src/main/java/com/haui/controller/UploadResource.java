package com.haui.controller;

import com.haui.service.UploadService;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;

@Path("/uploads")
public class UploadResource {

    private static final Logger LOG = Logger.getLogger(UploadResource.class);

    @Inject
    UploadService uploadService;

    @GET
    @Path("/{folder}/{fileName}")
    public Response getUploadedFile(
            @PathParam("folder") String folder,
            @PathParam("fileName") String fileName
    ) {
        try {
            java.nio.file.Path filePath = uploadService.resolveUploadPath(folder, fileName);
            if (Files.exists(filePath) && Files.isRegularFile(filePath)) {
                String contentType = Files.probeContentType(filePath);
                return Response.ok(Files.readAllBytes(filePath))
                        .type(contentType != null ? contentType : "application/octet-stream")
                        .build();
            }
        } catch (IllegalArgumentException e) {
            LOG.warnf("Rejected invalid upload path: %s/%s", folder, fileName);
            return Response.status(Response.Status.BAD_REQUEST).build();
        } catch (IOException e) {
            LOG.errorf(e, "Failed to read uploaded file: %s/%s", folder, fileName);
            return Response.serverError().build();
        }

        // Fallback to bundled classpath resources for legacy seeded images
        String resourcePath = "META-INF/resources/uploads/" + folder + "/" + fileName;
        try (InputStream is = Thread.currentThread().getContextClassLoader().getResourceAsStream(resourcePath)) {
            if (is != null) {
                byte[] bytes = is.readAllBytes();
                String contentType = guessContentType(fileName);
                return Response.ok(bytes).type(contentType).build();
            }
        } catch (IOException e) {
            LOG.errorf(e, "Failed to read bundled resource: %s", resourcePath);
        }

        return Response.status(Response.Status.NOT_FOUND).build();
    }

    private String guessContentType(String fileName) {
        String lower = fileName.toLowerCase();
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) return "image/jpeg";
        if (lower.endsWith(".webp")) return "image/webp";
        if (lower.endsWith(".gif")) return "image/gif";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        return "application/octet-stream";
    }
}
