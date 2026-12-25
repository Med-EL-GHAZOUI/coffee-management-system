-- La photo vit en base : elle est ainsi incluse dans les sauvegardes pg_dump.
CREATE TABLE product_photos (
    product_id UUID PRIMARY KEY REFERENCES products(id),
    content_type VARCHAR(20) NOT NULL,
    data BYTEA NOT NULL
);
