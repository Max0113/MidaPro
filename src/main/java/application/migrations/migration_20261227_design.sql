-- Migration 002: design update (descriptions + checkout/payment fields)
-- Run this once on an existing restaurant_db database:
--   mysql -u root restaurant_db < migration_20261227_design.sql
USE restaurant_db;

-- Short description shown under the dish name on the menu card.
ALTER TABLE menu_items
    ADD COLUMN description VARCHAR(255) DEFAULT NULL;

-- Payment / checkout information saved when an order is marked as paid.
ALTER TABLE orders
    ADD COLUMN is_paid BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN payment_method VARCHAR(20) DEFAULT NULL,
    ADD COLUMN discount_percent DECIMAL(5,2) NOT NULL DEFAULT 0,
    ADD COLUMN tip_percent DECIMAL(5,2) NOT NULL DEFAULT 0,
    ADD COLUMN split_bill INT NOT NULL DEFAULT 1,
    ADD COLUMN cash_tendered DECIMAL(10,2) DEFAULT NULL;
