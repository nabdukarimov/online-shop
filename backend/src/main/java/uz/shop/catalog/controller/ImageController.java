package uz.shop.catalog.controller;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import uz.shop.catalog.service.ImageStorageService;

import java.time.Duration;

@RestController
public class ImageController {

    private final ImageStorageService images;

    public ImageController(ImageStorageService images) {
        this.images = images;
    }

    /** Fayl nomi har yuklashda yangi bo'ladi, shuning uchun rasmni uzoq keshlash xavfsiz. */
    @GetMapping("/images/{fileName:.+}")
    public ResponseEntity<Resource> image(@PathVariable String fileName) {
        ImageStorageService.StoredImage image = images.load(fileName);
        return ResponseEntity.ok()
                .contentType(image.mediaType())
                .cacheControl(CacheControl.maxAge(Duration.ofDays(30)).cachePublic())
                .body(image.resource());
    }
}
