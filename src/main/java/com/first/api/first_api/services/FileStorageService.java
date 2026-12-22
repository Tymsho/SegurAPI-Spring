package com.first.api.first_api.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Service
@SuppressWarnings("null")
public class FileStorageService {

    private final Path fileStorageLocation;

    @Value("${supabase.url:}")
    private String supabaseUrl;

    @Value("${supabase.service-key:}")
    private String supabaseServiceKey;

    @Value("${supabase.bucket:polizas-pdfs}")
    private String supabaseBucket;

    public FileStorageService(@Value("${file.upload-dir:uploads/}") String uploadDir) {
        this.fileStorageLocation = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.fileStorageLocation);
        } catch (Exception ex) {
            throw new RuntimeException("No se pudo crear el directorio donde se guardarán los archivos subidos.", ex);
        }
    }

    public String guardarArchivo(MultipartFile file) {
        if (file.isEmpty() || file.getOriginalFilename() == null) {
            throw new RuntimeException("El archivo está vacío");
        }
        
        String fileName = StringUtils.cleanPath(file.getOriginalFilename());
        
        if (fileName.contains("..")) {
            throw new IllegalArgumentException("El archivo contiene una secuencia de ruta inválida " + fileName);
        }

        // Validación de extensión segura
        int dotIndex = fileName.lastIndexOf(".");
        String fileExtension = (dotIndex != -1) ? fileName.substring(dotIndex + 1).toLowerCase() : "";
        List<String> allowedExtensions = Arrays.asList("pdf", "jpg", "jpeg", "png");
        
        if (!allowedExtensions.contains(fileExtension)) {
            throw new IllegalArgumentException("Tipo de archivo no permitido. Solo se permiten: " + allowedExtensions);
        }

        // Generar nombre unico sin espacios
        String uniqueFileName = UUID.randomUUID().toString() + "_" + fileName.replaceAll("\\s+", "_");

        // 1. Almacenamiento en Supabase Storage (Cloud Run / Producción)
        if (supabaseUrl != null && !supabaseUrl.isBlank() && supabaseServiceKey != null && !supabaseServiceKey.isBlank()) {
            try {
                String baseUrl = supabaseUrl.endsWith("/") ? supabaseUrl.substring(0, supabaseUrl.length() - 1) : supabaseUrl;
                String contentType = file.getContentType() != null ? file.getContentType() : "application/octet-stream";

                RestClient restClient = RestClient.create();
                restClient.post()
                        .uri(baseUrl + "/storage/v1/object/" + supabaseBucket + "/" + uniqueFileName)
                        .header("Authorization", "Bearer " + supabaseServiceKey)
                        .header("apikey", supabaseServiceKey)
                        .header("Content-Type", contentType)
                        .body(file.getBytes())
                        .retrieve()
                        .toBodilessEntity();

                return baseUrl + "/storage/v1/object/public/" + supabaseBucket + "/" + uniqueFileName;
            } catch (Exception ex) {
                throw new RuntimeException("Error al subir archivo a Supabase Storage: " + ex.getMessage(), ex);
            }
        }

        // 2. Almacenamiento en disco local (Desarrollo local y fallback)
        try {
            Path targetLocation = this.fileStorageLocation.resolve(uniqueFileName).normalize();
            if (!targetLocation.startsWith(this.fileStorageLocation)) {
                throw new IllegalArgumentException("El archivo contiene una secuencia de ruta inválida " + fileName);
            }
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);

            return "/archivos/" + uniqueFileName;
        } catch (IOException ex) {
            throw new RuntimeException("No se pudo guardar el archivo " + fileName + ". Por favor intenta de nuevo!", ex);
        }
    }

    // Métodos auxiliares para tests unitarios
    public void setSupabaseConfig(String url, String serviceKey, String bucket) {
        this.supabaseUrl = url;
        this.supabaseServiceKey = serviceKey;
        this.supabaseBucket = bucket;
    }
}
