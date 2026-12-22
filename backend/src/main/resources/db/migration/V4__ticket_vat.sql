-- Bổ sung thuế VAT (%) và số tiền VAT (đồng) cho phiếu sửa chữa
ALTER TABLE tickets
    ADD COLUMN vat_rate   NUMERIC(5, 2) NOT NULL DEFAULT 0 CHECK (vat_rate >= 0 AND vat_rate <= 100),
    ADD COLUMN vat_amount BIGINT        NOT NULL DEFAULT 0 CHECK (vat_amount >= 0);
