CREATE TABLE ingredients (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name VARCHAR(150) NOT NULL UNIQUE,
    unit VARCHAR(20) NOT NULL,
    current_quantity NUMERIC(12,3) NOT NULL DEFAULT 0,
    minimum_quantity NUMERIC(12,3) NOT NULL DEFAULT 0
);
CREATE TABLE recipes (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id UUID NOT NULL REFERENCES products(id),
    variant_id UUID REFERENCES product_variants(id)
);
CREATE UNIQUE INDEX uq_recipe_product ON recipes(product_id) WHERE variant_id IS NULL;
CREATE UNIQUE INDEX uq_recipe_variant ON recipes(variant_id) WHERE variant_id IS NOT NULL;
CREATE TABLE recipe_items (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipe_id UUID NOT NULL REFERENCES recipes(id) ON DELETE CASCADE,
    ingredient_id UUID NOT NULL REFERENCES ingredients(id),
    quantity NUMERIC(12,3) NOT NULL CHECK (quantity > 0)
);
CREATE TABLE stock_movements (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    ingredient_id UUID NOT NULL REFERENCES ingredients(id),
    user_id UUID REFERENCES users(id),
    order_id UUID REFERENCES orders(id),
    movement_type VARCHAR(30) NOT NULL CHECK (movement_type IN ('IN','OUT','ADJUSTMENT','SALE','PURCHASE')),
    quantity NUMERIC(12,3) NOT NULL,
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_stock_movements_ingredient ON stock_movements(ingredient_id, created_at);
CREATE UNIQUE INDEX uq_stock_sale ON stock_movements(order_id, ingredient_id) WHERE movement_type = 'SALE';
