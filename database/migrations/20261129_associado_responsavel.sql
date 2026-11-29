INSERT INTO public.funcionalidade_sistema (codigo, nome, descricao)
SELECT 'TELA_ASSOCIADO_RESPONSAVEL',
       'Visão do associado responsável',
       'Consultar os dados da própria família e anuidades'
WHERE NOT EXISTS (
    SELECT 1
    FROM public.funcionalidade_sistema
    WHERE codigo = 'TELA_ASSOCIADO_RESPONSAVEL'
);
