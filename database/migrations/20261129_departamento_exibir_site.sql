-- Publicação no site institucional é independente do estado ativo do departamento.
ALTER TABLE departamento
    ADD COLUMN IF NOT EXISTS exibir_site BOOLEAN NOT NULL DEFAULT FALSE;

-- Um departamento desativado nunca deve continuar publicado no site.
UPDATE departamento
SET exibir_site = FALSE
WHERE ativo = FALSE;
