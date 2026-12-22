package com.first.api.first_api.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        fileStorageService = new FileStorageService(tempDir.toString());
    }

    @Test
    void shouldGuardarArchivoLocalmenteRetornandoRutaArchivos() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "poliza_demo.pdf",
                "application/pdf",
                "Contenido PDF de prueba".getBytes()
        );

        String uri = fileStorageService.guardarArchivo(file);

        assertNotNull(uri);
        assertTrue(uri.startsWith("/archivos/"));
        assertTrue(uri.contains("poliza_demo.pdf"));
    }

    @Test
    void shouldReemplazarEspaciosEnNombreDeArchivo() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "poliza con espacios y detalles.png",
                "image/png",
                "imagen bytes".getBytes()
        );

        String uri = fileStorageService.guardarArchivo(file);

        assertNotNull(uri);
        assertFalse(uri.contains(" "));
        assertTrue(uri.contains("poliza_con_espacios_y_detalles.png"));
    }

    @Test
    void shouldThrowExceptionWhenArchivoVacio() {
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file",
                "empty.pdf",
                "application/pdf",
                new byte[0]
        );

        assertThrows(RuntimeException.class, () -> fileStorageService.guardarArchivo(emptyFile));
    }

    @Test
    void shouldThrowExceptionWhenExtensionNoPermitida() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "malicioso.exe",
                "application/octet-stream",
                "echo virus".getBytes()
        );

        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class, () -> fileStorageService.guardarArchivo(file));
        assertTrue(ex.getMessage().contains("Tipo de archivo no permitido"));
    }

    @Test
    void shouldThrowExceptionWhenPathTraversal() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "../escape.pdf",
                "application/pdf",
                "test".getBytes()
        );

        assertThrows(IllegalArgumentException.class, () -> fileStorageService.guardarArchivo(file));
    }
}
