CREATE TABLE store_users (
    id BIGSERIAL PRIMARY KEY,
    phone VARCHAR(20) NOT NULL UNIQUE,
    email VARCHAR(320) UNIQUE,
    password_hash VARCHAR(255),
    display_name VARCHAR(120) NOT NULL,
    role VARCHAR(20) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(160) NOT NULL,
    description VARCHAR(4000) NOT NULL,
    price NUMERIC(12,2) NOT NULL,
    stock INTEGER NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    sku VARCHAR(80),
    category VARCHAR(120),
    image_url VARCHAR(500)
);

CREATE TABLE cart_items (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES store_users(id),
    product_id BIGINT NOT NULL REFERENCES products(id),
    quantity INTEGER NOT NULL,
    CONSTRAINT uq_cart_user_product UNIQUE (user_id, product_id)
);

CREATE TABLE store_orders (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES store_users(id),
    status VARCHAR(24) NOT NULL,
    total NUMERIC(12,2) NOT NULL,
    shipping_address VARCHAR(500) NOT NULL,
    created_at TIMESTAMP NOT NULL,
    idempotency_key VARCHAR(120) UNIQUE,
    invoice_email VARCHAR(320),
    invoice_number VARCHAR(64)
);

CREATE TABLE order_lines (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES store_orders(id),
    product_name VARCHAR(160) NOT NULL,
    unit_price NUMERIC(12,2) NOT NULL,
    quantity INTEGER NOT NULL
);

CREATE TABLE otp_codes (
    id BIGSERIAL PRIMARY KEY,
    phone VARCHAR(20) NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    consumed_at TIMESTAMP,
    request_ip VARCHAR(64),
    created_at TIMESTAMP NOT NULL
);

CREATE TABLE product_images (
    id BIGSERIAL PRIMARY KEY,
    product_id BIGINT NOT NULL UNIQUE REFERENCES products(id),
    content_type VARCHAR(100) NOT NULL,
    data BYTEA NOT NULL,
    updated_at TIMESTAMP NOT NULL
);

CREATE TABLE invoices (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE REFERENCES store_orders(id),
    invoice_number VARCHAR(64) NOT NULL UNIQUE,
    issued_at TIMESTAMP NOT NULL,
    issued_by VARCHAR(120),
    subtotal NUMERIC(12,2) NOT NULL,
    gst_percent NUMERIC(5,2) NOT NULL,
    gst_amount NUMERIC(12,2) NOT NULL,
    total NUMERIC(12,2) NOT NULL
);

CREATE TABLE audit_log (
    id BIGSERIAL PRIMARY KEY,
    actor VARCHAR(120),
    action VARCHAR(120) NOT NULL,
    entity_type VARCHAR(80) NOT NULL,
    entity_id VARCHAR(80),
    created_at TIMESTAMP NOT NULL
);

CREATE SEQUENCE invoice_number_seq START WITH 1 INCREMENT BY 1;

CREATE INDEX idx_products_active_category ON products (active, category);
CREATE INDEX idx_products_name ON products (name);
CREATE INDEX idx_orders_user_created ON store_orders (user_id, created_at DESC);
CREATE INDEX idx_orders_status ON store_orders (status);
CREATE INDEX idx_otp_phone_created ON otp_codes (phone, created_at DESC);
CREATE INDEX idx_otp_ip_created ON otp_codes (request_ip, created_at DESC);
CREATE INDEX idx_audit_created ON audit_log (created_at DESC);
