-- Test-only: Flyway is disabled in tests, so create the invoice sequence that
-- V1__init.sql would otherwise provide in production.
CREATE SEQUENCE IF NOT EXISTS invoice_number_seq START WITH 1 INCREMENT BY 1;
