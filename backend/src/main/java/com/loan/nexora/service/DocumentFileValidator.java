package com.loan.nexora.service;

import com.loan.nexora.exception.BadRequestException;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Upload validation: size, extension, declared MIME type and real file signature (not just the name). */
public final class DocumentFileValidator {

    private DocumentFileValidator() {}

    public static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final Map<String, Set<String>> EXT_TO_MIME = Map.of(
            "pdf", Set.of("application/pdf"),
            "jpg", Set.of("image/jpeg", "image/jpg"),
            "jpeg", Set.of("image/jpeg", "image/jpg"),
            "png", Set.of("image/png"));

    /** Returns the sanitised display file name. Throws BadRequestException when the file is unacceptable. */
    public static String validate(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new BadRequestException("Please attach a file to upload");
        if (file.getSize() > MAX_BYTES) throw new BadRequestException("File is too large. The maximum size is 10 MB");

        String name = sanitize(file.getOriginalFilename());
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
        Set<String> mimes = EXT_TO_MIME.get(ext);
        if (mimes == null) throw new BadRequestException("Unsupported file type. Please upload a PDF, JPG or PNG");

        String mime = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT).split(";")[0].trim();
        if (!mimes.contains(mime)) throw new BadRequestException("The file type does not match its extension");

        byte[] head = new byte[8];
        int n;
        try (InputStream in = file.getInputStream()) {
            n = in.readNBytes(head, 0, 8);
        } catch (IOException e) {
            throw new BadRequestException("The file could not be read");
        }
        boolean ok = switch (ext) {
            case "pdf" -> n >= 4 && head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F';
            case "png" -> n >= 8 && (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G';
            default -> n >= 3 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF;
        };
        if (!ok) throw new BadRequestException("The file appears to be corrupted or is not a valid " + ext.toUpperCase(Locale.ROOT));
        return name;
    }

    static String sanitize(String original) {
        String n = original == null ? "document" : original;
        n = n.replace('\\', '/');
        n = n.substring(n.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        if (n.isBlank() || n.startsWith(".")) n = "document" + n;
        return n.length() > 100 ? n.substring(n.length() - 100) : n;
    }
}
