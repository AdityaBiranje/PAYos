-- V2__seed_initial_data.sql
-- Seed Initial Accounts and Double-Entry Ledger Records

-- Seed System Settlement Account
INSERT INTO accounts (id, account_number, owner_name, account_type, currency, balance, version, status, created_at)
VALUES ('00000000-0000-0000-0000-000000000001', 'SYS-SETTLEMENT-001', 'PayOS Federal Reserve Settlement Pool', 'VIRTUAL', 'USD', 0.00, 0, 'ACTIVE', CURRENT_TIMESTAMP);

-- Seed Customer Accounts
INSERT INTO accounts (id, account_number, owner_name, account_type, currency, balance, version, status, created_at)
VALUES ('a1b2c3d4-0001-4000-8000-000000000001', 'ACC-10001', 'Acme Corporation Operating', 'CHECKING', 'USD', 250000.00, 0, 'ACTIVE', CURRENT_TIMESTAMP);

INSERT INTO accounts (id, account_number, owner_name, account_type, currency, balance, version, status, created_at)
VALUES ('a1b2c3d4-0002-4000-8000-000000000002', 'ACC-10002', 'Stripe Treasury Vault', 'VIRTUAL', 'USD', 1200000.00, 0, 'ACTIVE', CURRENT_TIMESTAMP);

INSERT INTO accounts (id, account_number, owner_name, account_type, currency, balance, version, status, created_at)
VALUES ('a1b2c3d4-0003-4000-8000-000000000003', 'ACC-10003', 'John Doe Personal Checking', 'CHECKING', 'USD', 15420.50, 0, 'ACTIVE', CURRENT_TIMESTAMP);

INSERT INTO accounts (id, account_number, owner_name, account_type, currency, balance, version, status, created_at)
VALUES ('a1b2c3d4-0004-4000-8000-000000000004', 'ACC-10004', 'Jane Smith High Yield Savings', 'SAVINGS', 'USD', 48900.00, 0, 'ACTIVE', CURRENT_TIMESTAMP);

INSERT INTO accounts (id, account_number, owner_name, account_type, currency, balance, version, status, created_at)
VALUES ('a1b2c3d4-0005-4000-8000-000000000005', 'ACC-10005', 'Fintech Payroll Master', 'CHECKING', 'USD', 750000.00, 0, 'ACTIVE', CURRENT_TIMESTAMP);

-- Seed Balanced Initial Ledger Entries for Seed Accounts
-- Acme Corp Initial Deposit ($250,000)
INSERT INTO transactions (id, request_key, from_account_id, to_account_id, amount, currency, rail, status, type, created_at, settled_at)
VALUES ('d1111111-0001-4000-8000-000000000001', 'INIT-SEED-001', NULL, 'a1b2c3d4-0001-4000-8000-000000000001', 250000.00, 'USD', 'WIRE', 'SETTLED', 'DEPOSIT', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '1 day');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0001-4000-8000-000000000001', 'd1111111-0001-4000-8000-000000000001', '00000000-0000-0000-0000-000000000001', 'DEBIT', 250000.00, 0.00, CURRENT_TIMESTAMP - INTERVAL '1 day');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0002-4000-8000-000000000002', 'd1111111-0001-4000-8000-000000000001', 'a1b2c3d4-0001-4000-8000-000000000001', 'CREDIT', 250000.00, 250000.00, CURRENT_TIMESTAMP - INTERVAL '1 day');

-- Stripe Treasury Vault Initial Deposit ($1,200,000)
INSERT INTO transactions (id, request_key, from_account_id, to_account_id, amount, currency, rail, status, type, created_at, settled_at)
VALUES ('d1111111-0002-4000-8000-000000000002', 'INIT-SEED-002', NULL, 'a1b2c3d4-0002-4000-8000-000000000002', 1200000.00, 'USD', 'WIRE', 'SETTLED', 'DEPOSIT', CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '1 day');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0003-4000-8000-000000000003', 'd1111111-0002-4000-8000-000000000002', '00000000-0000-0000-0000-000000000001', 'DEBIT', 1200000.00, 0.00, CURRENT_TIMESTAMP - INTERVAL '1 day');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0004-4000-8000-000000000004', 'd1111111-0002-4000-8000-000000000002', 'a1b2c3d4-0002-4000-8000-000000000002', 'CREDIT', 1200000.00, 1200000.00, CURRENT_TIMESTAMP - INTERVAL '1 day');

-- John Doe Initial Deposit ($15,420.50)
INSERT INTO transactions (id, request_key, from_account_id, to_account_id, amount, currency, rail, status, type, created_at, settled_at)
VALUES ('d1111111-0003-4000-8000-000000000003', 'INIT-SEED-003', NULL, 'a1b2c3d4-0003-4000-8000-000000000003', 15420.50, 'USD', 'ACH', 'SETTLED', 'DEPOSIT', CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '2 days');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0005-4000-8000-000000000005', 'd1111111-0003-4000-8000-000000000003', '00000000-0000-0000-0000-000000000001', 'DEBIT', 15420.50, 0.00, CURRENT_TIMESTAMP - INTERVAL '2 days');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0006-4000-8000-000000000006', 'd1111111-0003-4000-8000-000000000003', 'a1b2c3d4-0003-4000-8000-000000000003', 'CREDIT', 15420.50, 15420.50, CURRENT_TIMESTAMP - INTERVAL '2 days');

-- Jane Smith Initial Deposit ($48,900.00)
INSERT INTO transactions (id, request_key, from_account_id, to_account_id, amount, currency, rail, status, type, created_at, settled_at)
VALUES ('d1111111-0004-4000-8000-000000000004', 'INIT-SEED-004', NULL, 'a1b2c3d4-0004-4000-8000-000000000004', 48900.00, 'USD', 'ACH', 'SETTLED', 'DEPOSIT', CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '2 days');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0007-4000-8000-000000000007', 'd1111111-0004-4000-8000-000000000004', '00000000-0000-0000-0000-000000000001', 'DEBIT', 48900.00, 0.00, CURRENT_TIMESTAMP - INTERVAL '2 days');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0008-4000-8000-000000000008', 'd1111111-0004-4000-8000-000000000004', 'a1b2c3d4-0004-4000-8000-000000000004', 'CREDIT', 48900.00, 48900.00, CURRENT_TIMESTAMP - INTERVAL '2 days');

-- Fintech Payroll Initial Deposit ($750,000.00)
INSERT INTO transactions (id, request_key, from_account_id, to_account_id, amount, currency, rail, status, type, created_at, settled_at)
VALUES ('d1111111-0005-4000-8000-000000000005', 'INIT-SEED-005', NULL, 'a1b2c3d4-0005-4000-8000-000000000005', 750000.00, 'USD', 'WIRE', 'SETTLED', 'DEPOSIT', CURRENT_TIMESTAMP - INTERVAL '3 days', CURRENT_TIMESTAMP - INTERVAL '3 days');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0009-4000-8000-000000000009', 'd1111111-0005-4000-8000-000000000005', '00000000-0000-0000-0000-000000000001', 'DEBIT', 750000.00, 0.00, CURRENT_TIMESTAMP - INTERVAL '3 days');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0010-4000-8000-000000000010', 'd1111111-0005-4000-8000-000000000005', 'a1b2c3d4-0005-4000-8000-000000000005', 'CREDIT', 750000.00, 750000.00, CURRENT_TIMESTAMP - INTERVAL '3 days');

-- Seed Sample Seed Inter-Account Transfer via RTP
INSERT INTO transactions (id, request_key, from_account_id, to_account_id, amount, currency, rail, status, type, created_at, settled_at)
VALUES ('d1111111-0006-4000-8000-000000000006', 'TX-SEED-RTP-001', 'a1b2c3d4-0001-4000-8000-000000000001', 'a1b2c3d4-0003-4000-8000-000000000003', 5000.00, 'USD', 'RTP', 'SETTLED', 'TRANSFER', CURRENT_TIMESTAMP - INTERVAL '5 hours', CURRENT_TIMESTAMP - INTERVAL '5 hours');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0011-4000-8000-000000000011', 'd1111111-0006-4000-8000-000000000006', 'a1b2c3d4-0001-4000-8000-000000000001', 'DEBIT', 5000.00, 245000.00, CURRENT_TIMESTAMP - INTERVAL '5 hours');

INSERT INTO ledger_entries (id, transaction_id, account_id, entry_type, amount, running_balance, created_at)
VALUES ('e1111111-0012-4000-8000-000000000012', 'd1111111-0006-4000-8000-000000000006', 'a1b2c3d4-0003-4000-8000-000000000003', 'CREDIT', 5000.00, 20420.50, CURRENT_TIMESTAMP - INTERVAL '5 hours');

-- Seed Anomaly Flag for Demo
INSERT INTO anomaly_flags (id, transaction_id, flag_type, severity, reason, status, created_at)
VALUES ('f1111111-0001-4000-8000-000000000001', 'd1111111-0002-4000-8000-000000000002', 'LARGE_AMOUNT', 'HIGH', 'High-value transaction: $1200000.00 exceeds threshold of $10000.00 (Rail: WIRE)', 'OPEN', CURRENT_TIMESTAMP - INTERVAL '1 day');
