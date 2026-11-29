-- business-core schema. Every table carries tenant_id; composite (tenant_id, id) keys let
-- foreign keys guarantee that an order can only reference rows of its own tenant.

CREATE TABLE customer (
    id         UUID PRIMARY KEY,
    tenant_id  UUID         NOT NULL,
    type       VARCHAR(20)  NOT NULL CHECK (type IN ('COMPANY', 'INDIVIDUAL')),
    name       VARCHAR(200) NOT NULL,
    ice        VARCHAR(15) CHECK (ice ~ '^[0-9]{15}$'),
    email      VARCHAR(254),
    phone      VARCHAR(30),
    city       VARCHAR(100),
    address    VARCHAR(500),
    active     BOOLEAN      NOT NULL DEFAULT TRUE,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL,
    updated_at TIMESTAMPTZ  NOT NULL,
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT ux_customer_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT ck_customer_company_ice CHECK (type <> 'COMPANY' OR ice IS NOT NULL)
);
CREATE INDEX ix_customer_tenant_name ON customer (tenant_id, lower(name));
CREATE UNIQUE INDEX ux_customer_tenant_ice ON customer (tenant_id, ice) WHERE ice IS NOT NULL;

CREATE TABLE product (
    id          UUID PRIMARY KEY,
    tenant_id   UUID          NOT NULL,
    sku         VARCHAR(64)   NOT NULL,
    name        VARCHAR(200)  NOT NULL,
    description VARCHAR(2000),
    unit        VARCHAR(20)   NOT NULL,
    unit_price  NUMERIC(14, 2) NOT NULL CHECK (unit_price >= 0),
    vat_rate    NUMERIC(5, 2) NOT NULL CHECK (vat_rate IN (0, 7, 10, 14, 20)),
    currency    VARCHAR(3)    NOT NULL DEFAULT 'MAD',
    active      BOOLEAN       NOT NULL DEFAULT TRUE,
    created_by  VARCHAR(100)  NOT NULL,
    created_at  TIMESTAMPTZ   NOT NULL,
    updated_at  TIMESTAMPTZ   NOT NULL,
    version     BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT ux_product_tenant_id UNIQUE (tenant_id, id)
);
CREATE UNIQUE INDEX ux_product_tenant_sku ON product (tenant_id, lower(sku));
CREATE INDEX ix_product_tenant_name ON product (tenant_id, lower(name));

CREATE TABLE sales_order (
    id            UUID PRIMARY KEY,
    tenant_id     UUID           NOT NULL,
    number        VARCHAR(30)    NOT NULL,
    customer_id   UUID           NOT NULL,
    status        VARCHAR(20)    NOT NULL CHECK (status IN ('DRAFT', 'CONFIRMED', 'FULFILLED', 'CANCELLED')),
    currency      VARCHAR(3)     NOT NULL DEFAULT 'MAD',
    notes         VARCHAR(2000),
    subtotal      NUMERIC(14, 2) NOT NULL,
    tax_total     NUMERIC(14, 2) NOT NULL,
    total         NUMERIC(14, 2) NOT NULL,
    confirmed_at  TIMESTAMPTZ,
    fulfilled_at  TIMESTAMPTZ,
    cancelled_at  TIMESTAMPTZ,
    cancel_reason VARCHAR(500),
    created_by    VARCHAR(100)   NOT NULL,
    created_at    TIMESTAMPTZ    NOT NULL,
    updated_at    TIMESTAMPTZ    NOT NULL,
    version       BIGINT         NOT NULL DEFAULT 0,
    CONSTRAINT ux_sales_order_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT fk_sales_order_customer FOREIGN KEY (tenant_id, customer_id) REFERENCES customer (tenant_id, id)
);
CREATE UNIQUE INDEX ux_sales_order_tenant_number ON sales_order (tenant_id, number);
CREATE INDEX ix_sales_order_tenant_created ON sales_order (tenant_id, created_at DESC);
CREATE INDEX ix_sales_order_tenant_status ON sales_order (tenant_id, status);
CREATE INDEX ix_sales_order_tenant_customer ON sales_order (tenant_id, customer_id);

CREATE TABLE sales_order_line (
    id               UUID PRIMARY KEY,
    order_id         UUID           NOT NULL,
    tenant_id        UUID           NOT NULL,
    position         INT            NOT NULL CHECK (position > 0),
    product_id       UUID           NOT NULL,
    sku              VARCHAR(64)    NOT NULL,
    name             VARCHAR(200)   NOT NULL,
    quantity         INT            NOT NULL CHECK (quantity > 0),
    unit_price       NUMERIC(14, 2) NOT NULL,
    discount_percent NUMERIC(5, 2)  NOT NULL CHECK (discount_percent BETWEEN 0 AND 100),
    vat_rate         NUMERIC(5, 2)  NOT NULL,
    net_amount       NUMERIC(14, 2) NOT NULL,
    tax_amount       NUMERIC(14, 2) NOT NULL,
    total_amount     NUMERIC(14, 2) NOT NULL,
    CONSTRAINT fk_line_order FOREIGN KEY (tenant_id, order_id) REFERENCES sales_order (tenant_id, id) ON DELETE CASCADE,
    CONSTRAINT fk_line_product FOREIGN KEY (tenant_id, product_id) REFERENCES product (tenant_id, id)
);
CREATE INDEX ix_sales_order_line_order ON sales_order_line (order_id);

-- Per-tenant counters for human-readable document numbers (SO-2026-000001).
CREATE TABLE document_sequence (
    tenant_id  UUID        NOT NULL,
    name       VARCHAR(20) NOT NULL,
    period     INT         NOT NULL,
    last_value BIGINT      NOT NULL,
    PRIMARY KEY (tenant_id, name, period)
);
