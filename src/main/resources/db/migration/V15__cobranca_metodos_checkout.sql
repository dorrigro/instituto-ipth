ALTER TABLE cobrancas DROP CONSTRAINT ck_cobrancas_metodo;
ALTER TABLE cobrancas ADD CONSTRAINT ck_cobrancas_metodo
    CHECK (metodo IN ('PIX', 'DINHEIRO', 'CARTAO', 'TRANSFERENCIA'));
