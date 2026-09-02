ALTER TABLE contas_bancarias ADD of_item_id VARCHAR(80);
ALTER TABLE contas_bancarias ADD of_account_id VARCHAR(80);
ALTER TABLE contas_bancarias ADD of_saldo_centavos BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE contas_bancarias ADD of_entrada_centavos BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE contas_bancarias ADD of_retirada_centavos BIGINT DEFAULT 0 NOT NULL;
ALTER TABLE contas_bancarias ADD of_sincronizado_em TIMESTAMP;
ALTER TABLE contas_bancarias ADD of_sync_slot BIGINT DEFAULT 0 NOT NULL;

ALTER TABLE lancamentos ADD origem VARCHAR(16) DEFAULT 'CLINICA' NOT NULL;
ALTER TABLE lancamentos ADD of_tx_id VARCHAR(80);
ALTER TABLE lancamentos ADD CONSTRAINT ck_lanc_origem CHECK (origem IN ('CLINICA', 'OPEN_FINANCE'));
CREATE INDEX ix_lanc_of_tx ON lancamentos (of_tx_id);
