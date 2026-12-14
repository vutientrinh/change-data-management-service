CREATE TABLE products (
    product_id     BIGSERIAL     PRIMARY KEY,
    sku            VARCHAR(64)   NOT NULL UNIQUE,
    partner_sku    VARCHAR(64)   NOT NULL UNIQUE,
    product_name   VARCHAR(255)  NOT NULL,
    asset_type     VARCHAR(32)   NOT NULL DEFAULT 'Single',
    has_serial     BOOLEAN       NOT NULL DEFAULT FALSE,
    has_expiration BOOLEAN       NOT NULL DEFAULT FALSE,
    color          VARCHAR(64),
    size           VARCHAR(64),
    description    VARCHAR(1000),
    is_active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at     TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE TABLE product_units (
    product_id    BIGINT           NOT NULL REFERENCES products (product_id) ON DELETE CASCADE,
    unit_code     VARCHAR(20)      NOT NULL,
    unit_name     VARCHAR(64),
    base_unit_qty INTEGER          NOT NULL DEFAULT 1,
    is_base_unit  BOOLEAN          NOT NULL DEFAULT FALSE,
    weight        DOUBLE PRECISION,
    length        DOUBLE PRECISION,
    width         DOUBLE PRECISION,
    height        DOUBLE PRECISION,
    cost_price    DOUBLE PRECISION,
    selling_price DOUBLE PRECISION,
    PRIMARY KEY (product_id, unit_code)
);

CREATE TABLE product_categories (
    product_id    BIGINT       NOT NULL REFERENCES products (product_id) ON DELETE CASCADE,
    category_code VARCHAR(50)  NOT NULL,
    category_name VARCHAR(100),
    PRIMARY KEY (product_id, category_code)
);
