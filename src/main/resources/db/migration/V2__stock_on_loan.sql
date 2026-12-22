-- Track units currently on loan so stock_entries can enforce
-- reserved + on_loan <= on_hand at the database level.

ALTER TABLE stock_entries ADD COLUMN on_loan INTEGER NOT NULL DEFAULT 0;

ALTER TABLE stock_entries DROP CONSTRAINT chk_stock_entries_reserved_le_on_hand;

ALTER TABLE stock_entries ADD CONSTRAINT chk_stock_entries_on_loan_non_negative CHECK (on_loan >= 0);

ALTER TABLE stock_entries ADD CONSTRAINT chk_stock_entries_reserved_le_on_hand CHECK (reserved <= on_hand);

ALTER TABLE stock_entries ADD CONSTRAINT chk_stock_entries_allocated_le_on_hand CHECK (reserved + on_loan <= on_hand);
