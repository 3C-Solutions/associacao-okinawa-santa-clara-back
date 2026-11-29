-- Cadastro de dependentes pelo associado responsável.
INSERT INTO public.funcionalidade_sistema (codigo, nome, descricao)
SELECT 'TELA_ASSOCIADO_DEPENDENTE',
       'Visão do associado dependente',
       'Consultar os dados da própria família sem cadastrar membros'
WHERE NOT EXISTS (
    SELECT 1
    FROM public.funcionalidade_sistema
    WHERE codigo = 'TELA_ASSOCIADO_DEPENDENTE'
);

INSERT INTO public.funcao_sistema (nome, descricao)
SELECT 'Dependente', 'Associado dependente vinculado à família do responsável'
WHERE NOT EXISTS (
    SELECT 1
    FROM public.funcao_sistema
    WHERE lower(trim(nome)) = 'dependente'
);

INSERT INTO public.funcionalidade_sistema_funcao_sistema
    (fk_funcao_sistema, fk_funcionalidade_sistema)
SELECT funcao.id, funcionalidade.id
FROM public.funcao_sistema funcao
CROSS JOIN public.funcionalidade_sistema funcionalidade
WHERE lower(trim(funcao.nome)) = 'dependente'
  AND funcionalidade.codigo = 'TELA_ASSOCIADO_DEPENDENTE'
  AND NOT EXISTS (
      SELECT 1
      FROM public.funcionalidade_sistema_funcao_sistema vinculo
      WHERE vinculo.fk_funcao_sistema = funcao.id
        AND vinculo.fk_funcionalidade_sistema = funcionalidade.id
  );

ALTER TABLE public.usuario ADD COLUMN IF NOT EXISTS vinculo varchar(30);
