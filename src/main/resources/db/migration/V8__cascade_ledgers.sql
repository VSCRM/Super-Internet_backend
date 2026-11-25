-- Deleting an account or a contract now removes its ledger rows as well.
-- Without ON DELETE CASCADE the foreign keys of V5 and V6 would block the deletion.

ALTER TABLE payments DROP CONSTRAINT payments_user_id_fkey;
ALTER TABLE payments
    ADD CONSTRAINT payments_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

ALTER TABLE charges DROP CONSTRAINT charges_user_id_fkey;
ALTER TABLE charges
    ADD CONSTRAINT charges_user_id_fkey
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;

ALTER TABLE charges DROP CONSTRAINT charges_contract_id_fkey;
ALTER TABLE charges
    ADD CONSTRAINT charges_contract_id_fkey
        FOREIGN KEY (contract_id) REFERENCES contracts (id) ON DELETE CASCADE;
