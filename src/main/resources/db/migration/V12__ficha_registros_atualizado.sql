ALTER TABLE ficha_registros ADD COLUMN atualizado_em TIMESTAMP;
UPDATE ficha_registros SET atualizado_em = criado_em WHERE atualizado_em IS NULL;
ALTER TABLE ficha_registros ALTER COLUMN atualizado_em SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE ficha_registros ALTER COLUMN atualizado_em SET NOT NULL;
