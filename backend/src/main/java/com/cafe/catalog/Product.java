package com.cafe.catalog;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "products")
@Getter
@Setter
public class Product {
    @Id
    @GeneratedValue
    private UUID id;
    @ManyToOne(optional = false)
    private Category category;
    private String name;
    private String description;
    private BigDecimal salePrice;
    private BigDecimal purchasePrice;
    private BigDecimal promoPrice;
    private LocalDate promoUntil;
    private String imageUrl;
    private boolean available = true;
    private boolean archived;
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL)
    @OrderBy("priceDelta")
    private List<ProductVariant> variants = new ArrayList<>();

    /** Prix applicable à la date donnée, promotion comprise. */
    public BigDecimal priceOn(LocalDate day) {
        boolean promo = promoPrice != null && (promoUntil == null || !day.isAfter(promoUntil));
        return promo ? promoPrice : salePrice;
    }
}
