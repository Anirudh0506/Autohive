-- PARTIALLY_REFUNDED (18 characters) did not fit the original varchar(12) column.
ALTER TABLE payments ALTER COLUMN status TYPE varchar(20);
ALTER TABLE refunds ALTER COLUMN status TYPE varchar(20);
