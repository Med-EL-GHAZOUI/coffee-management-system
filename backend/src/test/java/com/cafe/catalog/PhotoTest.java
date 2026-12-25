package com.cafe.catalog;

import com.cafe.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

class PhotoTest extends IntegrationTest {
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    private int upload(String id, String token, byte[] data) throws Exception {
        return send(put("/api/products/" + id + "/photo")
                .contentType(MediaType.APPLICATION_OCTET_STREAM).content(data), token, null).status();
    }

    private String imageUrl(String id, String token) throws Exception {
        for (var p : fetch("/api/products", token).body()) {
            if (p.get("id").asText().equals(id)) {
                return p.get("imageUrl").isNull() ? null : p.get("imageUrl").asText();
            }
        }
        throw new AssertionError("Produit absent");
    }

    @Test
    void managerUploadsReadsAndRemovesPhoto() throws Exception {
        String manager = employee("MANAGER");
        String waiter = employee("WAITER");
        String id = newProduct(12);

        assertThat(upload(id, waiter, PNG)).isEqualTo(403);
        assertThat(upload(id, manager, "pas une image".getBytes())).isEqualTo(400);
        assertThat(upload(id, manager, new byte[5 * 1024 * 1024 + 1])).isEqualTo(413);
        assertThat(upload(id, manager, PNG)).isEqualTo(204);

        String url = imageUrl(id, manager);
        assertThat(url).startsWith("/api/products/" + id + "/photo?v=");

        var response = mvc.perform(get(url).header("Authorization", "Bearer " + waiter)).andReturn().getResponse();
        assertThat(response.getContentType()).isEqualTo("image/png");
        assertThat(response.getContentAsByteArray()).isEqualTo(PNG);
        assertThat(fetch(url, null).status()).isEqualTo(401);

        assertThat(send(delete("/api/products/" + id + "/photo"), manager, null).status()).isEqualTo(204);
        assertThat(imageUrl(id, manager)).isNull();
        assertThat(fetch(url, manager).status()).isEqualTo(404);
    }
}
