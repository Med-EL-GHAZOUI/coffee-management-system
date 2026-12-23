package com.cafe.catalog;

import com.cafe.audit.AuditService;
import com.cafe.common.ApiException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class CatalogController {
    private static final String MANAGE = "hasAuthority('PRODUCT_MANAGE')";

    private final CategoryRepository categories;
    private final ProductRepository products;
    private final SupplementRepository supplements;
    private final AuditService audit;
    private final Clock clock;

    public record CategoryRequest(@NotBlank String name, int position, boolean active) {
    }

    public record VariantRequest(UUID id, @NotBlank String name, @NotNull BigDecimal priceDelta, boolean active) {
    }

    public record ProductRequest(@NotNull UUID categoryId, @NotBlank String name, String description,
                                 @NotNull @PositiveOrZero BigDecimal salePrice,
                                 @PositiveOrZero BigDecimal purchasePrice,
                                 @PositiveOrZero BigDecimal promoPrice, LocalDate promoUntil,
                                 String imageUrl, boolean available, List<@Valid VariantRequest> variants) {
    }

    public record SupplementRequest(@NotBlank String name, @NotNull @PositiveOrZero BigDecimal price,
                                    boolean active) {
    }

    public record VariantDto(UUID id, String name, BigDecimal priceDelta, boolean active) {
    }

    public record ProductDto(UUID id, UUID categoryId, String categoryName, String name, String description,
                             BigDecimal salePrice, BigDecimal currentPrice, BigDecimal purchasePrice,
                             BigDecimal promoPrice, LocalDate promoUntil, String imageUrl, boolean available,
                             List<VariantDto> variants) {
    }

    @GetMapping("/categories")
    List<Category> categories() {
        return categories.findAllByOrderByPositionAscNameAsc();
    }

    @PostMapping("/categories")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.CREATED)
    Category createCategory(@Valid @RequestBody CategoryRequest request) {
        return save(new Category(), request);
    }

    @PutMapping("/categories/{id}")
    @PreAuthorize(MANAGE)
    Category updateCategory(@PathVariable UUID id, @Valid @RequestBody CategoryRequest request) {
        return save(categories.findById(id).orElseThrow(() -> ApiException.notFound("Catégorie")), request);
    }

    @DeleteMapping("/categories/{id}")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteCategory(@PathVariable UUID id) {
        categories.deleteById(id); // refusé par la base si des produits l'utilisent (409)
    }

    private Category save(Category category, CategoryRequest request) {
        category.setName(request.name().trim());
        category.setPosition(request.position());
        category.setActive(request.active());
        return categories.save(category);
    }

    @GetMapping("/products")
    @Transactional(readOnly = true)
    public List<ProductDto> products() {
        return products.findByArchivedFalseOrderByNameAsc().stream().map(this::dto).toList();
    }

    @PostMapping("/products")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ProductDto createProduct(@Valid @RequestBody ProductRequest request) {
        Product product = new Product();
        apply(product, request);
        products.save(product);
        audit.log("PRODUCT_CREATE", product.getName());
        return dto(product);
    }

    @PutMapping("/products/{id}")
    @PreAuthorize(MANAGE)
    @Transactional
    public ProductDto updateProduct(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        Product product = product(id);
        BigDecimal before = product.getSalePrice();
        apply(product, request);
        products.flush();
        audit.log("PRODUCT_UPDATE", product.getName() + " " + before + " -> " + product.getSalePrice());
        return dto(product);
    }

    /** Archivage : les ventes passées gardent leur référence. */
    @DeleteMapping("/products/{id}")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteProduct(@PathVariable UUID id) {
        Product product = product(id);
        product.setArchived(true);
        audit.log("PRODUCT_DELETE", product.getName());
    }

    @GetMapping("/supplements")
    List<Supplement> supplements() {
        return supplements.findAll();
    }

    @PostMapping("/supplements")
    @PreAuthorize(MANAGE)
    @ResponseStatus(HttpStatus.CREATED)
    Supplement createSupplement(@Valid @RequestBody SupplementRequest request) {
        return save(new Supplement(), request);
    }

    @PutMapping("/supplements/{id}")
    @PreAuthorize(MANAGE)
    Supplement updateSupplement(@PathVariable UUID id, @Valid @RequestBody SupplementRequest request) {
        return save(supplements.findById(id).orElseThrow(() -> ApiException.notFound("Supplément")), request);
    }

    private Supplement save(Supplement supplement, SupplementRequest request) {
        supplement.setName(request.name().trim());
        supplement.setPrice(request.price());
        supplement.setActive(request.active());
        return supplements.save(supplement);
    }

    private Product product(UUID id) {
        return products.findById(id).filter(p -> !p.isArchived())
                .orElseThrow(() -> ApiException.notFound("Produit"));
    }

    private void apply(Product product, ProductRequest r) {
        product.setCategory(categories.findById(r.categoryId())
                .orElseThrow(() -> ApiException.badRequest("Catégorie inconnue")));
        product.setName(r.name().trim());
        product.setDescription(r.description());
        product.setSalePrice(r.salePrice());
        product.setPurchasePrice(r.purchasePrice());
        product.setPromoPrice(r.promoPrice());
        product.setPromoUntil(r.promoUntil());
        product.setImageUrl(r.imageUrl());
        product.setAvailable(r.available());
        if (r.variants() == null) {
            return;
        }
        // Les variantes absentes de la requête sont désactivées, jamais supprimées.
        product.getVariants().forEach(v -> v.setActive(false));
        for (VariantRequest vr : r.variants()) {
            ProductVariant variant = product.getVariants().stream()
                    .filter(v -> v.getId() != null && v.getId().equals(vr.id()))
                    .findFirst()
                    .orElseGet(() -> {
                        ProductVariant created = new ProductVariant();
                        created.setProduct(product);
                        product.getVariants().add(created);
                        return created;
                    });
            variant.setName(vr.name());
            variant.setPriceDelta(vr.priceDelta());
            variant.setActive(vr.active());
        }
    }

    private ProductDto dto(Product p) {
        return new ProductDto(p.getId(), p.getCategory().getId(), p.getCategory().getName(), p.getName(),
                p.getDescription(), p.getSalePrice(), p.priceOn(LocalDate.now(clock)), p.getPurchasePrice(),
                p.getPromoPrice(), p.getPromoUntil(), p.getImageUrl(), p.isAvailable(),
                p.getVariants().stream().filter(ProductVariant::isActive)
                        .map(v -> new VariantDto(v.getId(), v.getName(), v.getPriceDelta(), true)).toList());
    }
}
