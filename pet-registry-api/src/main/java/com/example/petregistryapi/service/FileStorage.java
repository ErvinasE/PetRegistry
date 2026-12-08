package com.example.petregistryapi.service;

import com.example.petregistryapi.exception.InvalidInputException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;

// Saves uploaded pictures in a folder on the server disk (app.uploads.dir, default "uploads", not in Git).
// The client never chooses a file name: the server makes a random one, so "../../x" tricks do nothing.
// Only real JPEG / PNG / WEBP pictures up to 5 MB are accepted. The type is read from the first bytes of the
// file, not from the name or the Content-Type header (both can be faked).
@Component
public class FileStorage {

    static final long MAX_BYTES = 5L * 1024 * 1024;

    private final Path root;

    public FileStorage(@Value("${app.uploads.dir:uploads}") String directory) {
        this.root = Path.of(directory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot create the uploads folder " + root, e);
        }
    }

    // What was saved: the file name on disk and the real content type
    public record Stored(String fileName, String contentType) {
    }

    public Stored save(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidInputException(Map.of("file", "Pasirinkite failą"));
        }
        if (file.getSize() > MAX_BYTES) {
            throw new InvalidInputException(Map.of("file", "Failas per didelis (daugiausia 5 MB)"));
        }
        try {
            byte[] bytes = file.getBytes();
            String[] type = detect(bytes);
            if (type == null) {
                throw new InvalidInputException(Map.of("file", "Leidžiami tik JPEG, PNG ar WEBP paveikslėliai"));
            }
            String name = UUID.randomUUID() + "." + type[1];
            Files.write(root.resolve(name), bytes);
            return new Stored(name, type[0]);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public byte[] read(String fileName) {
        try {
            return Files.readAllBytes(resolve(fileName));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void delete(String fileName) {
        try {
            Files.deleteIfExists(resolve(fileName));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // Stays inside the uploads folder even if a bad name is somehow in the database
    private Path resolve(String fileName) {
        Path path = root.resolve(fileName).normalize();
        if (!path.startsWith(root)) {
            throw new IllegalArgumentException("Bad file name");
        }
        return path;
    }

    // [content type, extension] from the first bytes, or null when it is not an allowed picture
    private static String[] detect(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return new String[]{"image/jpeg", "jpg"};
        }
        if (b.length >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return new String[]{"image/png", "png"};
        }
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return new String[]{"image/webp", "webp"};
        }
        return null;
    }
}
