package uz.shop.catalog.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import uz.shop.common.error.ApiException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.security.SecureRandom;
import java.util.regex.Pattern;

/**
 * Mahsulot rasmlarini UPLOAD_DIR papkasida saqlaydi.
 * Fayl turi Content-Type sarlavhasiga emas, faylning birinchi baytlariga (magic bytes) qarab aniqlanadi —
 * .jpg deb nomlangan boshqa faylni yuklab bo'lmaydi. Fayl nomini server o'zi beradi (path traversal yo'q).
 */
@Service
public class ImageStorageService {

    private static final Logger log = LoggerFactory.getLogger(ImageStorageService.class);
    public static final long MAX_SIZE_BYTES = 5L * 1024 * 1024;
    private static final Pattern FILE_NAME = Pattern.compile("^\\d+-[0-9a-f]{12}\\.(jpg|png|webp)$");

    private final Path dir;
    private final SecureRandom random = new SecureRandom();

    public ImageStorageService(@Value("${app.upload-dir:./uploads}") String uploadDir) throws IOException {
        this.dir = Path.of(uploadDir).toAbsolutePath().normalize();
        Files.createDirectories(dir);
    }

    public String store(Long productId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw ApiException.validation("file", "Fayl bo'sh");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw ApiException.validation("file", "Fayl hajmi 5 MB dan oshmasligi kerak");
        }
        ImageType type = detect(file).orElseThrow(
                () -> ApiException.validation("file", "Faqat JPG, PNG yoki WEBP rasm yuklash mumkin"));

        byte[] suffix = new byte[6];
        random.nextBytes(suffix);
        String fileName = productId + "-" + HexFormat.of().formatHex(suffix) + "." + type.extension;
        try (InputStream in = file.getInputStream()) {
            Files.copy(in, dir.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException("Rasmni saqlab bo'lmadi", e);
        }
        return fileName;
    }

    /** GET /images/{fileName}: nom qat'iy shablonga mos bo'lmasa yoki fayl yo'q bo'lsa — 404. */
    public StoredImage load(String fileName) {
        if (!FILE_NAME.matcher(fileName).matches()) {
            throw ApiException.notFound("Rasm topilmadi");
        }
        Path path = dir.resolve(fileName);
        if (!Files.isRegularFile(path)) {
            throw ApiException.notFound("Rasm topilmadi");
        }
        String ext = fileName.substring(fileName.lastIndexOf('.') + 1);
        MediaType mediaType = Arrays.stream(ImageType.values())
                .filter(t -> t.extension.equals(ext))
                .findFirst()
                .orElseThrow()
                .mediaType;
        return new StoredImage(new FileSystemResource(path), mediaType);
    }

    public void deleteQuietly(String fileName) {
        if (!FILE_NAME.matcher(fileName).matches()) {
            return;
        }
        try {
            Files.deleteIfExists(dir.resolve(fileName));
        } catch (IOException e) {
            log.warn("Eski rasmni o'chirib bo'lmadi: {}", fileName, e);
        }
    }

    private static Optional<ImageType> detect(MultipartFile file) {
        byte[] head = new byte[12];
        int read;
        try (InputStream in = file.getInputStream()) {
            read = in.readNBytes(head, 0, head.length);
        } catch (IOException e) {
            return Optional.empty();
        }
        if (read >= 3 && (head[0] & 0xFF) == 0xFF && (head[1] & 0xFF) == 0xD8 && (head[2] & 0xFF) == 0xFF) {
            return Optional.of(ImageType.JPEG);
        }
        if (read >= 8 && (head[0] & 0xFF) == 0x89 && head[1] == 'P' && head[2] == 'N' && head[3] == 'G'
                && head[4] == 0x0D && head[5] == 0x0A && head[6] == 0x1A && head[7] == 0x0A) {
            return Optional.of(ImageType.PNG);
        }
        if (read >= 12 && head[0] == 'R' && head[1] == 'I' && head[2] == 'F' && head[3] == 'F'
                && head[8] == 'W' && head[9] == 'E' && head[10] == 'B' && head[11] == 'P') {
            return Optional.of(ImageType.WEBP);
        }
        return Optional.empty();
    }

    private enum ImageType {
        JPEG("jpg", MediaType.IMAGE_JPEG),
        PNG("png", MediaType.IMAGE_PNG),
        WEBP("webp", MediaType.parseMediaType("image/webp"));

        private final String extension;
        private final MediaType mediaType;

        ImageType(String extension, MediaType mediaType) {
            this.extension = extension;
            this.mediaType = mediaType;
        }
    }

    public record StoredImage(Resource resource, MediaType mediaType) {
    }
}
