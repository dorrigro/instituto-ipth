ALTER TABLE lancamentos DROP CONSTRAINT IF EXISTS ck_lanc_origem;
DROP INDEX IF EXISTS ix_lanc_of_tx;
ALTER TABLE lancamentos DROP COLUMN IF EXISTS of_tx_id;
ALTER TABLE lancamentos DROP COLUMN IF EXISTS origem;

ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_item_id;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_account_id;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_saldo_centavos;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_entrada_centavos;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_retirada_centavos;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_sincronizado_em;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_sync_slot;
ALTER TABLE contas_bancarias DROP COLUMN IF EXISTS of_logo;
