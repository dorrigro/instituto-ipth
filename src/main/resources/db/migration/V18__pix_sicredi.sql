ALTER TABLE cobrancas DROP COLUMN checkout_url;
ALTER TABLE cobrancas DROP COLUMN mp_preference_id;
ALTER TABLE cobrancas ADD COLUMN pix_txid VARCHAR(35);
ALTER TABLE cobrancas ADD COLUMN pix_copia_cola VARCHAR(1024);
CREATE UNIQUE INDEX uq_cobrancas_pix_txid ON cobrancas (pix_txid);
