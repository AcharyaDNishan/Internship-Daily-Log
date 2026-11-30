-- ==========================================
-- Shubham Power Connect - First Run Database Setup
-- ==========================================

-- 1. Create Custom Enums Safely
DO $$ BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'app_role') THEN
        CREATE TYPE app_role AS ENUM ('CUSTOMER', 'ADMIN', 'SUPERADMIN');
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_type WHERE typname = 'order_status') THEN
        CREATE TYPE order_status AS ENUM (
            'ORDER_RECEIVED',
            'ITEM_NOT_IN_STOCK',
            'PACKING',
            'ON_DELIVERY_ROUTE',
            'DELIVERED',
            'CANCELLED',
            'COMPLETED'
        );
    END IF;
END $$;

-- 2. Users Table
CREATE TABLE IF NOT EXISTS public.users (
    uid VARCHAR(128) PRIMARY KEY,
    representative_name VARCHAR(255) NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    vat_number VARCHAR(9) UNIQUE NOT NULL CHECK (length(vat_number) = 9),
    phone_number VARCHAR(20) UNIQUE NOT NULL,
    location_latitude DOUBLE PRECISION DEFAULT 0.0,
    location_longitude DOUBLE PRECISION DEFAULT 0.0,
    location_address TEXT NOT NULL,
    role app_role DEFAULT 'CUSTOMER',
    account_status VARCHAR(50) DEFAULT 'ACTIVE',
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 3. Brands Table
CREATE TABLE IF NOT EXISTS public.brands (
    brand_id VARCHAR(128) PRIMARY KEY,
    brand_name VARCHAR(255) NOT NULL,
    country_of_origin VARCHAR(255),
    is_active BOOLEAN DEFAULT TRUE,
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 4. Categories Table
CREATE TABLE IF NOT EXISTS public.categories (
    category_id VARCHAR(128) PRIMARY KEY,
    category_name VARCHAR(255) NOT NULL,
    is_brand_exclusive BOOLEAN DEFAULT FALSE,
    associated_brand_id VARCHAR(128) REFERENCES public.brands(brand_id) ON DELETE SET NULL,
    is_active BOOLEAN DEFAULT TRUE
);

-- 5. Grades Table
CREATE TABLE IF NOT EXISTS public.grades (
    grade_id VARCHAR(128) PRIMARY KEY,
    grade_name VARCHAR(255) NOT NULL,
    is_brand_exclusive BOOLEAN DEFAULT FALSE,
    associated_brand_id VARCHAR(128) REFERENCES public.brands(brand_id) ON DELETE SET NULL,
    is_active BOOLEAN DEFAULT TRUE
);

-- 6. Products Table
CREATE TABLE IF NOT EXISTS public.products (
    product_id VARCHAR(128) PRIMARY KEY,
    brand_id VARCHAR(128) REFERENCES public.brands(brand_id) ON DELETE SET NULL,
    product_name VARCHAR(255) NOT NULL,
    category_id VARCHAR(128) REFERENCES public.categories(category_id) ON DELETE SET NULL,
    grade_id VARCHAR(128) REFERENCES public.grades(grade_id) ON DELETE SET NULL,
    description TEXT,
    image_urls TEXT[],
    variants JSONB DEFAULT '[]'::jsonb,
    stock_quantity INT DEFAULT 0,
    is_available BOOLEAN DEFAULT TRUE,
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint,
    updated_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 7. Banners Table
CREATE TABLE IF NOT EXISTS public.banners (
    banner_id VARCHAR(128) PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    image_url TEXT NOT NULL,
    target_url TEXT,
    is_active BOOLEAN DEFAULT TRUE,
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 8. Deals Table
CREATE TABLE IF NOT EXISTS public.deals (
    deal_id VARCHAR(128) PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    discount_percentage NUMERIC(5, 2) DEFAULT 0.00,
    product_id VARCHAR(128) REFERENCES public.products(product_id) ON DELETE CASCADE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 9. Carts Table
CREATE TABLE IF NOT EXISTS public.carts (
    cart_id VARCHAR(128) PRIMARY KEY,
    customer_id VARCHAR(128) REFERENCES public.users(uid) ON DELETE CASCADE,
    items JSONB DEFAULT '[]'::jsonb,
    updated_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 10. Orders Table
CREATE TABLE IF NOT EXISTS public.orders (
    order_id VARCHAR(128) PRIMARY KEY,
    customer_id VARCHAR(128) REFERENCES public.users(uid) ON DELETE SET NULL,
    customer_name VARCHAR(255) NOT NULL,
    customer_phone VARCHAR(20) NOT NULL,
    items JSONB DEFAULT '[]'::jsonb,
    delivery_location_address TEXT NOT NULL,
    delivery_latitude DOUBLE PRECISION DEFAULT 0.0,
    delivery_longitude DOUBLE PRECISION DEFAULT 0.0,
    delivery_distance_km NUMERIC(10, 2) DEFAULT 0.00,
    delivery_rate_per_km NUMERIC(10, 2) DEFAULT 0.00,
    delivery_fee NUMERIC(10, 2) DEFAULT 0.00,
    subtotal NUMERIC(12, 2) DEFAULT 0.00,
    vat_included NUMERIC(12, 2) DEFAULT 0.00,
    total_amount NUMERIC(12, 2) DEFAULT 0.00,
    order_status order_status DEFAULT 'ORDER_RECEIVED',
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint,
    updated_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint,
    delivered_at BIGINT,
    customer_confirmed_at BIGINT
);

-- 11. Conversations Table
CREATE TABLE IF NOT EXISTS public.conversations (
    conversation_id VARCHAR(128) PRIMARY KEY,
    order_id VARCHAR(128) REFERENCES public.orders(order_id) ON DELETE CASCADE,
    customer_id VARCHAR(128) REFERENCES public.users(uid) ON DELETE CASCADE,
    admin_id VARCHAR(128) REFERENCES public.users(uid) ON DELETE SET NULL,
    status VARCHAR(50) DEFAULT 'ACTIVE',
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 12. Messages Table
CREATE TABLE IF NOT EXISTS public.messages (
    message_id VARCHAR(128) PRIMARY KEY,
    conversation_id VARCHAR(128) REFERENCES public.conversations(conversation_id) ON DELETE CASCADE,
    sender_id VARCHAR(128) REFERENCES public.users(uid) ON DELETE CASCADE,
    sender_name VARCHAR(255) NOT NULL,
    sender_role app_role NOT NULL,
    message_text TEXT NOT NULL,
    timestamp BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint,
    is_read BOOLEAN DEFAULT FALSE
);

-- 13. Delivery Settings Table
CREATE TABLE IF NOT EXISTS public.delivery_settings (
    setting_id VARCHAR(128) PRIMARY KEY DEFAULT 'default',
    delivery_rate_per_km NUMERIC(10, 2) NOT NULL DEFAULT 50.00,
    business_latitude DOUBLE PRECISION DEFAULT 27.7172,
    business_longitude DOUBLE PRECISION DEFAULT 85.3240,
    updated_by VARCHAR(128) REFERENCES public.users(uid) ON DELETE SET NULL,
    updated_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 14. Inventory Table
CREATE TABLE IF NOT EXISTS public.inventory (
    inventory_id VARCHAR(128) PRIMARY KEY,
    product_id VARCHAR(128) REFERENCES public.products(product_id) ON DELETE CASCADE,
    variant_liters INT NOT NULL,
    stock_quantity INT DEFAULT 0,
    updated_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 15. Notifications Table
CREATE TABLE IF NOT EXISTS public.notifications (
    notification_id VARCHAR(128) PRIMARY KEY,
    user_id VARCHAR(128) REFERENCES public.users(uid) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    body TEXT NOT NULL,
    type VARCHAR(50) DEFAULT 'ORDER_UPDATE',
    is_read BOOLEAN DEFAULT FALSE,
    created_at BIGINT NOT NULL DEFAULT (extract(epoch from now()) * 1000)::bigint
);

-- 16. Default Seed Data (Runs safely on first run)
INSERT INTO public.delivery_settings (setting_id, delivery_rate_per_km, business_latitude, business_longitude)
VALUES ('default', 50.00, 27.7172, 85.3240)
ON CONFLICT (setting_id) DO NOTHING;

INSERT INTO public.brands (brand_id, brand_name, country_of_origin, is_active)
VALUES ('brand_1', 'Shubham Power', 'Nepal', TRUE)
ON CONFLICT (brand_id) DO NOTHING;

INSERT INTO public.categories (category_id, category_name, is_brand_exclusive, associated_brand_id, is_active)
VALUES ('cat_1', 'Engine Oil', FALSE, 'brand_1', TRUE)
ON CONFLICT (category_id) DO NOTHING;

INSERT INTO public.grades (grade_id, grade_name, is_brand_exclusive, associated_brand_id, is_active)
VALUES ('grade_1', 'Grade A1', FALSE, 'brand_1', TRUE)
ON CONFLICT (grade_id) DO NOTHING;
