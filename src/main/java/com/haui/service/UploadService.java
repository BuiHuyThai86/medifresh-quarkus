package com.haui.service;

import jakarta.enterprise.context.ApplicationScoped;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;
import org.jboss.resteasy.reactive.multipart.FileUpload;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

@ApplicationScoped
public class UploadService {

    private static final Logger LOG = Logger.getLogger(UploadService.class);

    @ConfigProperty(name = "app.upload.dir", defaultValue = "uploads")
    String uploadDir;

    public Path resolveUploadPath(String subFolder, String fileName) {
        Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path target = base.resolve(subFolder).resolve(fileName).normalize();
        if (!target.startsWith(base)) {
            throw new IllegalArgumentException("Invalid upload path");
        }
        return target;
    }

    public String handleSaveUploadFile(String subFolder, FileUpload file) {
        if (file == null || file.size() == 0) {
            return "";
        }

        try {
            Path base = Paths.get(uploadDir).toAbsolutePath().normalize();
            Path folderPath = base.resolve(subFolder).normalize();
            if (!folderPath.startsWith(base)) {
                throw new IllegalArgumentException("Invalid upload folder: " + subFolder);
            }
            if (!Files.exists(folderPath)) {
                Files.createDirectories(folderPath);
            }

            String originalName = Paths.get(file.fileName()).getFileName().toString()
                    .replaceAll("[^a-zA-Z0-9._-]", "_");
            String finalName = UUID.randomUUID() + "-" + originalName;
            Path targetLocation = folderPath.resolve(finalName);

            Files.copy(file.filePath(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            return finalName;
        } catch (IOException e) {
            LOG.errorf(e, "Failed to save upload file %s in folder %s", file.fileName(), subFolder);
            return "";
        }
    }
}
