package com.cafe.catalog;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.io.InputStream;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.UUID;

/** Photo d'un produit : envoyée en corps brut, JPEG ou PNG. */
@RestController
@RequestMapping("/api/products/{id}/photo")
@RequiredArgsConstructor
public class PhotoController {
    private static final int MAX_BYTES = 5 * 1024 * 1024;
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G'};

    private final ProductRepository products;
    private final JdbcTemplate jdbc;
    private final AuditService audit;
    private final Clock clock;

    private record Photo(String contentType, byte[] data) {
    }

    @GetMapping
    ResponseEntity<byte[]> photo(@PathVariable UUID id) {
        Photo photo = jdbc.query("SELECT content_type, data FROM product_photos WHERE product_id = ?",
                        (rs, row) -> new Photo(rs.getString(1), rs.getBytes(2)), id)
                .stream().findFirst().orElseThrow(() -> ApiException.notFound("Photo"));
        // L'URL change à chaque envoi (?v=…) : le client peut garder l'image.
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(photo.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePrivate())
                .body(photo.data());
    }

    @PutMapping
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void upload(@PathVariable UUID id, InputStream body) throws IOException {
        Product product = product(id);
        byte[] data = body.readNBytes(MAX_BYTES + 1);
        if (data.length > MAX_BYTES) {
            throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "Photo trop lourde (5 Mo maximum)");
        }
        jdbc.update("""
                INSERT INTO product_photos(product_id, content_type, data) VALUES (?, ?, ?)
                ON CONFLICT (product_id) DO UPDATE
                SET content_type = EXCLUDED.content_type, data = EXCLUDED.data""", id, contentType(data), data);
        product.setImageUrl("/api/products/" + id + "/photo?v=" + clock.millis());
        audit.log("PRODUCT_PHOTO", product.getName());
    }

    @DeleteMapping
    @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void delete(@PathVariable UUID id) {
        Product product = product(id);
        jdbc.update("DELETE FROM product_photos WHERE product_id = ?", id);
        product.setImageUrl(null);
        audit.log("PRODUCT_PHOTO_DELETE", product.getName());
    }

    private Product product(UUID id) {
        return products.findById(id).filter(p -> !p.isArchived())
                .orElseThrow(() -> ApiException.notFound("Produit"));
    }

    /** Le type est lu dans le fichier : l'en-tête envoyé par le client n'est pas fiable. */
    private static String contentType(byte[] data) {
        if (startsWith(data, JPEG)) {
            return MediaType.IMAGE_JPEG_VALUE;
        }
        if (startsWith(data, PNG)) {
            return MediaType.IMAGE_PNG_VALUE;
        }
        throw ApiException.badRequest("Format non pris en charge (JPEG ou PNG)");
    }

    private static boolean startsWith(byte[] data, byte[] prefix) {
        return data.length >= prefix.length && Arrays.equals(data, 0, prefix.length, prefix, 0, prefix.length);
    }
}
