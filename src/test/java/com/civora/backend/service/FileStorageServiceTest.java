package com.civora.backend.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FileStorageServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void storesValidImageAndReturnsRelativePath() {
        FileStorageService storageService = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "image",
                "drain.jpg",
                "image/jpeg",
                new byte[]{10, 20, 30, 40}
        );

        String path = storageService.storeComplaintImage(file);

        assertNotNull(path);
        assertTrue(path.startsWith("/uploads/"));
        assertTrue(path.endsWith(".jpg"));
        String filename = path.substring("/uploads/".length());
        assertTrue(Files.exists(tempDir.resolve(filename)));
    }

    @Test
    void returnsNullWhenFileIsNull() {
        FileStorageService storageService = new FileStorageService(tempDir.toString());
        assertNull(storageService.storeComplaintImage(null));
    }

    @Test
    void rejectsNonImageFile() {
        FileStorageService storageService = new FileStorageService(tempDir.toString());
        MockMultipartFile file = new MockMultipartFile(
                "image",
                "notes.pdf",
                "application/pdf",
                new byte[]{1, 2, 3}
        );

        ComplaintException ex = assertThrows(
                ComplaintException.class,
                () -> storageService.storeComplaintImage(file)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }

    @Test
    void rejectsOversizedImageFile() {
        FileStorageService storageService = new FileStorageService(tempDir.toString());
        byte[] oversized = new byte[(int) FileStorageService.MAX_IMAGE_SIZE_BYTES + 1];
        MockMultipartFile file = new MockMultipartFile(
                "image",
                "huge.png",
                "image/png",
                oversized
        );

        ComplaintException ex = assertThrows(
                ComplaintException.class,
                () -> storageService.storeComplaintImage(file)
        );
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatus());
    }
}
