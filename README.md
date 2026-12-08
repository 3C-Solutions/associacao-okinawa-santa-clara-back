# API Associação Okinawa

## Imagens dos departamentos

Antes de iniciar a versão que armazena imagens no PostgreSQL, aplique
`database/migrations/20261120_imagem_conteudo.sql` no banco com a tabela
`imagem` existente. Combine a troca com a equipe, pois versões antigas da
API ainda gravam na pasta local `uploads`.

Para recuperar uma imagem existente, importe os bytes do arquivo identificado
por `imagem.nome_arquivo` em `imagem_conteudo`, usando o mesmo ID. Preserve
conteúdos já gravados no banco. Quando o arquivo original estiver indisponível,
reenvie a imagem pela edição do departamento. Os IDs e as URLs permanecem iguais.

## Notícias

O Hibernate prepara as tabelas no ambiente local com `ddl-auto: update`.
Cadastre `GERENCIAR_NOTICIAS` no catálogo de funcionalidades e atribua o código
às funções responsáveis pela gestão. O público de uma notícia é `TODOS` ou o
nome de uma função cadastrada, conforme `GET /noticias/publicos`.

```sql
INSERT INTO public.funcionalidade_sistema (codigo, nome, descricao)
SELECT 'GERENCIAR_NOTICIAS', 'Gerenciar notícias', 'Cadastrar, editar, publicar e excluir notícias'
WHERE NOT EXISTS (
    SELECT 1 FROM public.funcionalidade_sistema WHERE codigo = 'GERENCIAR_NOTICIAS'
);
```

- `POST /noticias` e `PUT /noticias/{id}` usam multipart com a parte JSON
  `dados` (`titulo`, `classificacao`, `conteudo`, `status` e `publico`) e
  a parte opcional `imagem` (JPEG, PNG ou WebP de até 1 MiB).
- Na edição, omitir `imagem` preserva a capa. Um novo arquivo a substitui.
  Envie `removerImagem: true` na parte `dados` para desvincular a capa.
- A lista aceita `pagina` (base zero), `tamanho`, `busca` e `status`.
  O detalhe e a rota `GET /noticias/{id}/imagem` exigem autenticação e
  aplicam a mesma regra de visibilidade da lista.
- `PATCH /noticias/{id}/status` recebe `RASCUNHO` ou `PUBLICADO` no
  campo JSON `status`. A gestão exige `GERENCIAR_NOTICIAS` e as alterações
  por ID respeitam o público da notícia.

## Seleção de famílias no financeiro

As consultas `GET /familias` e `GET /familias/{id}` seguem o contrato do
`origin/develop` (dd04b15), incluindo a permissão `TELA_FAMILIAS`.
Apenas a parte de consulta foi integrada nesta branch, preservando os módulos
financeiros e as alterações locais. Cadastro de família/endereço não faz parte
desta integração.

Os formulários financeiros exibem nome e código das famílias cadastradas.
Entradas e despesas mantêm a opção sem família; pagamentos de anuidade exigem
uma família. Não há concessão automática de permissões.

Execute também `database/migrations/20261104_despesa_vinculo_familia.sql` depois
da migração de família opcional: responsável e família da despesa são vínculos
independentes, ambos com validação por chave estrangeira.

## Entradas avulsas no financeiro

Execute, nesta ordem, as migrações em `database/migrations/`:
`20261104_despesa_familia_opcional.sql` e `20261104_entradas_financeiras.sql`.
A segunda cria `entradas_financeiras` sem alterar os pagamentos existentes.

`/api/financeiro/entradas` permite GET e POST; `/{id}` permite PUT e DELETE;
`/{id}/confirmar` permite PATCH. Todas as rotas exigem `TELA_FINANCEIRO`.
O corpo de criação/edição recebe `data`, `descricao`, `categoria`, `valor`,
`status` (`Pendente` ou `Recebido`) e `fkFamilia` opcional. O responsável é
extraído do token e preservado na edição. Somente `Recebido` soma aos saldos.

## Autenticação e JWT

`POST /auth/login` autentica e-mail e senha com BCrypt e retorna um JWT HS256.
O token contém o ID do usuário (`sub`), o emissor (`iss`), a data de emissão (`iat`)
e a expiração (`exp`). A validade configurada é de 15 minutos (900 segundos).

Nas rotas protegidas, envie `Authorization: Bearer <token>`. A API valida a assinatura,
o emissor e a validade; em seguida consulta o usuário e suas permissões no banco.
Usuários removidos, desativados ou sem função não podem usar o token. A API não usa
sessão e não possui refresh token: ao expirar, faça login novamente.

Os endpoints `/usuarios` exigem a funcionalidade `TELA_USUARIOS` na função do usuário.
O cadastro em `/funcoes-sistema` exige `TELA_FUNCOES_SISTEMA`.
O Swagger e o login são públicos; os demais endpoints exigem autenticação.

## Preparar o ambiente local

Requisitos: JDK 21, PostgreSQL acessível e um banco já preparado. O Hibernate usa
`ddl-auto: validate`: a aplicação valida o schema e não cria nem altera tabelas.
Se houver divergência, revise a modelagem e aplique uma migração aprovada antes de iniciar.

Se ainda não existir `.env`, copie `.env.example` para `.env`. Preencha sem aspas:

```dotenv
DB_URL=jdbc:postgresql://localhost:5432/associacao_okinawa
DB_USERNAME=seu_usuario
DB_PASSWORD=sua_senha_do_banco
JWT_SECRET=cole_a_chave_base64_gerada_abaixo
SPRING_PROFILES_ACTIVE=dev
APP_BOOTSTRAP_ENABLED=true
APP_BOOTSTRAP_EMAIL=swagger@example.com
APP_BOOTSTRAP_PASSWORD=defina_uma_senha_local_com_pelo_menos_8_caracteres
```

Gere uma chave aleatória de 32 bytes em Base64 no PowerShell e copie o resultado
para `JWT_SECRET` do `.env`:

```powershell
$chaveJwt = New-Object byte[] 32
[System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($chaveJwt)
[Convert]::ToBase64String($chaveJwt)
```

A aplicação não importa `.env` automaticamente. Configure as variáveis na IDE ou
importe o arquivo no terminal PowerShell que executará o Maven:

```powershell
Get-Content .env | ForEach-Object {
    $linha = $_.Trim()
    if ($linha -and -not $linha.StartsWith('#')) {
        $partes = $linha -split '=', 2
        if ($partes.Count -eq 2) {
            [Environment]::SetEnvironmentVariable($partes[0].Trim(), $partes[1].Trim(), 'Process')
        }
    }
}
.\mvnw.cmd spring-boot:run
```

`java -version` deve indicar o JDK 21; configure `JAVA_HOME` e o `PATH` se necessário.
O `.env` está ignorado pelo Git.

## Google Calendar da associação

A API já usa OAuth 2.0 no backend e mantém o PostgreSQL como fonte principal. Para
conceder o acesso à conta institucional:

1. No Google Cloud Console, selecione ou crie um projeto e habilite **Google Calendar API**.
2. Configure a tela de consentimento OAuth. Como `aoscprojeto@gmail.com` é uma conta
   Gmail, use público **External** e adicione essa conta como test user enquanto o app
   estiver em Testing.
3. Crie um OAuth Client ID do tipo **Web application**. Adicione
   `https://developers.google.com/oauthplayground` como URI de redirecionamento autorizada.
4. No [OAuth 2.0 Playground](https://developers.google.com/oauthplayground), abra as
   configurações (ícone de engrenagem), habilite o uso de credenciais OAuth próprias e
   informe o Client ID e o Client Secret desse projeto. Solicite somente o escopo
   `https://www.googleapis.com/auth/calendar.events.owned`.
5. Autorize como `aoscprojeto@gmail.com`, conclua o fluxo offline e troque o código por
   tokens. Copie o **Refresh Token** para `GOOGLE_REFRESH_TOKEN`; não salve o Access Token.
6. No `.env` do backend, preencha `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`,
   `GOOGLE_REFRESH_TOKEN` e `GOOGLE_CALENDAR_ID`. Use `primary` somente se a conta OAuth
   for dona da agenda que receberá os eventos. Ative `GOOGLE_CALENDAR_ENABLED=true` após
   confirmar esses dados. O fuso usado pelo serviço é `America/Sao_Paulo`.

O Client Secret e o Refresh Token ficam somente no backend. A conta autorizada deve ser
a proprietária da agenda `primary` ou ter acesso adequado ao Calendar ID configurado.
Tokens emitidos enquanto um app External está em Testing expiram em sete dias; para uso
contínuo, conclua a publicação/verificação OAuth aplicável ou use uma configuração Google
Workspace interna quando a política do domínio permitir. Se o token for revogado ou
expirar, gere outro e atualize `GOOGLE_REFRESH_TOKEN`.

## Primeiro usuário de teste

A carga inicial só executa quando **o perfil `dev` e `APP_BOOTSTRAP_ENABLED=true`**
estão ativos. Ela cria um usuário ativo com o e-mail e a senha informados, armazena
a senha em BCrypt e associa uma função com `TELA_USUARIOS` e `TELA_FUNCOES_SISTEMA`.
Também preenche telefone e data de nascimento fictícios e cria uma família com endereço de teste para a conta,
evitando valores nulos nesses campos obrigatórios do banco.

Se o e-mail já estiver cadastrado, a carga inicial preserva a conta, a senha e as
permissões. Ela não recupera senhas nem reativa usuários. Depois da primeira criação,
defina `APP_BOOTSTRAP_ENABLED=false` no `.env` e importe as variáveis novamente antes
de reiniciar. A conta continua salva no banco.

## Testar pelo Swagger

1. Abra [Swagger UI](http://localhost:8080/swagger-ui/index.html).
2. Em `POST /auth/login`, clique em **Try it out** e informe o e-mail e a senha
   definidos para o usuário de teste:

   ```json
   {
     "email": "swagger@example.com",
     "senha": "a_senha_que_voce_definiu"
   }
   ```

3. Execute e copie o campo **`accesToken`** da resposta. Esse é o nome atual do campo
   no contrato da API.
4. Clique em **Authorize**, cole somente o JWT (sem `Bearer `) e confirme.
   O Swagger acrescenta o prefixo ao enviar as requisições.
5. Execute `GET /usuarios` ou os demais endpoints protegidos.

| Resposta | O que verificar |
| --- | --- |
| `200` no login | Token gerado com sucesso. |
| `400` no login | E-mail inválido ou campos obrigatórios vazios. |
| `401` no login | E-mail/senha incorretos ou usuário desativado. |
| `401` em rota protegida | Token ausente, inválido, expirado ou usuário sem acesso válido. |
| `403` em `/usuarios` | Usuário autenticado sem a permissão `TELA_USUARIOS`. |

O cadastro normal de usuários gera uma senha aleatória e atualmente não implementa
sua entrega nem recuperação. Para o primeiro acesso local, utilize a carga inicial.

## Executar os testes sem banco

Com o JDK 21, execute a suíte e gere o relatório JaCoCo:

```powershell
.\mvnw.cmd clean verify
```

A suíte roda sem PostgreSQL e sem flags de integração. O relatório fica em
`target/site/jacoco/index.html`. A fase `verify` exige pelo menos 70% de
cobertura global de ramificações.

## Cadastro de funções do sistema

`POST /funcoes-sistema` cria um perfil e o vincula às funcionalidades existentes:

```json
{
  "nome": "Diretoria",
  "descricao": "Responsável pela administração da associação",
  "idsFuncionalidades": [1, 2]
}
```

Envie um JWT de usuário com `TELA_FUNCOES_SISTEMA`. O nome é obrigatório, com até
100 caracteres; a descrição é opcional, com até 255. É necessário informar pelo
menos um ID de funcionalidade positivo e existente. IDs repetidos geram um único
vínculo. O cadastro não cria funcionalidades nem altera os usuários existentes.

O serviço remove espaços nas extremidades do nome e consulta se já existe uma
função com o mesmo nome, desconsiderando maiúsculas e minúsculas. Essa validação
ocorre no serviço e não garante exclusividade entre cadastros simultâneos.

Resposta `201 Created`:

```json
{
  "id": 3,
  "nome": "Diretoria",
  "descricao": "Responsável pela administração da associação"
}
```

Use o `id` retornado no campo `idFuncaoSistema` do cadastro/edição de usuários.

### Listar funções cadastradas

`GET /funcoes-sistema` lista todas as funções cadastradas, em ordem de ID.
Envie o JWT de um usuário com `TELA_FUNCOES_SISTEMA` ou `TELA_USUARIOS`. Essa consulta
permite selecionar uma função na edição de usuários; o cadastro de funções continua
restrito a `TELA_FUNCOES_SISTEMA`. Os IDs retornados podem ser
informados em `idFuncaoSistema` no cadastro ou edição de usuários.

Resposta `200 OK`:

```json
[
  {
    "id": 1,
    "nome": "Diretoria",
    "descricao": "Administração da associação"
  }
]
```

Quando não há funções cadastradas, retorna `200` com `[]`. A consulta
retorna `401` sem autenticação válida e `403` sem a permissão necessária.

### Respostas do cadastro

| Status | Situação |
| --- | --- |
| `201` | Função e vínculos cadastrados na mesma transação. |
| `400` | Campos inválidos, corpo ausente ou JSON malformado. |
| `401` | Token ausente ou inválido. |
| `403` | Usuário sem `TELA_FUNCOES_SISTEMA`. |
| `404` | Uma ou mais funcionalidades não existem; nada é cadastrado. |
| `409` | Nome já cadastrado identificado na consulta do serviço. |

Os erros `400`, `404` e `409` usam `status`, `mensagem` e `timestamp`.
Os erros `401`/`403` seguem o tratamento do Spring Security existente.

### Conceder a permissão a uma função existente

Para contas existentes, um administrador do banco deve cadastrar a funcionalidade
com código `TELA_FUNCOES_SISTEMA`, caso ainda não exista, e associá-la à função
administrativa desejada. Não há script de inicialização automática para essa carga.

A concessão vale para todos os usuários daquela função e autoriza a criação de
perfis com quaisquer funcionalidades existentes. Reserve-a aos responsáveis pela
administração dos acessos. As permissões são consultadas a cada requisição; a
concessão passa a valer com o JWT atual. O bootstrap não modifica contas já criadas.

## Catálogo de funcionalidades

`GET /funcionalidades-sistema` retorna todas as funcionalidades cadastradas no banco,
em ordem de ID, sem filtrar pelo prefixo do código. Exige `TELA_FUNCOES_SISTEMA`.
Cada item possui `id`, `nome`, `descricao` e `codigo`; catálogo vazio retorna `200` com `[]`.
Sem autenticação válida retorna `401`; sem essa permissão retorna `403`.

O formulário de criação de funções consulta esse catálogo e envia os IDs selecionados
em `idsFuncionalidades` para `POST /funcoes-sistema`. Criar uma função não altera
contas existentes: a atribuição ocorre pela edição de usuários.

## Edição dos acessos de funções existentes

`GET /funcoes-sistema/{id}` retorna `id`, `nome`, `descricao` e
`funcionalidades` (itens com `id`, `nome`, `descricao`, `codigo`, em ordem de ID).
`PUT /funcoes-sistema/{id}/funcionalidades` substitui os vínculos da função em uma
única transação. Ambos exigem `TELA_FUNCOES_SISTEMA`; a listagem resumida mantém seu contrato.

Exemplo de atualização:

```json
{"idsFuncionalidades":[1,3]}
```

Na atualização, `[]` remove todas as telas do perfil. Nome e descrição não são alterados.
O cadastro continua exigindo pelo menos uma funcionalidade. IDs inválidos ou lista
ausente geram `400`; função ou funcionalidades inexistentes geram `404`.
Os usuários continuam vinculados à mesma função e as permissões novas valem nas
próximas requisições, inclusive com o JWT atual. Uma função sem funcionalidades mantém
seus usuários autenticados, com a lista de permissões vazia.

`GET /usuarios` agora retorna `200` com `[]` quando não há usuários, em vez de `null`.
Os mapeamentos de objetos individuais permanecem com o comportamento anterior.

## Integração de famílias

Todos os endpoints de `/familias` exigem JWT e `TELA_FAMILIAS`:

| Método e caminho | Resposta |
| --- | --- |
| `GET /familias` | `200` com lista ordenada por nome e ID; vazia retorna `[]`. |
| `GET /familias/{id}` | `200` com família e endereço; `404` quando não existe. |
| `POST /familias/com-endereco` | `201` com família e endereço criados na mesma transação. |
| `POST /familias` | Mantém o cadastro com `{ nome, fkEndereco }` para endereço existente. |

Exemplo de cadastro conjunto:

```json
{
  "nome": "Takara",
  "endereco": {
    "rua": "Rua das Flores",
    "numero": "245",
    "complemento": null,
    "bairro": "Liberdade",
    "cidade": "São Paulo",
    "uf": "SP",
    "cep": "01504-001"
  }
}
```

O nome tem de 2 a 255 caracteres após remover espaços externos. O endereço é obrigatório,
com `rua` preenchida; os demais campos seguem as validações de `EnderecoRequest`.
Nome e endereço são normalizados, campos opcionais vazios ficam nulos e UF fica em
maiúsculas. Falhas na persistência de qualquer entidade desfazem a transação conjunta.
Esse fluxo exige apenas `TELA_FAMILIAS`; `POST /enderecos` mantém `TELA_ENDERECOS`.
Dados inválidos retornam `400`, token ausente/inválido retorna `401` e falta de permissão,
`403`. A resposta continua `{ id, nome, endereco }`, sem responsável ou composição familiar.

A funcionalidade de código exato `TELA_FAMILIAS` deve existir no catálogo e ser atribuída
às funções autorizadas. Esta entrega não insere nem concede permissões no banco.
Não há endpoints de edição ou exclusão de famílias nesta etapa.

`FamiliaServiceTests` cobre a consulta e a compatibilidade do cadastro anterior.
`FamiliaServiceTransacaoTests` verifica commit e rollback por proxy transacional
com persistência simulada.

```powershell
.\mvnw.cmd "-Dtest=FamiliaServiceTests,FamiliaServiceTransacaoTests" test
```

## Dashboard financeiro

As rotas `/api/financeiro/**` exigem JWT válido e a permissão `TELA_FINANCEIRO`.
`POST /api/financeiro/despesas` identifica o responsável pelo `sub` do token;
`fkUsuario` é opcional no payload legado e não altera o responsável. O `PUT` preserva
esse vínculo. Famílias informadas precisam existir e ter código positivo.
Valores de despesas devem ser positivos, com no máximo 12 dígitos inteiros e 2 decimais.
Somente despesas pendentes podem ser confirmadas pela rota `/confirmar`.

O resumo considera apenas status Pago/Confirmado, compara meses incluindo a virada
do ano e mantém lançamentos de outros períodos para permitir filtros no cliente.
Nenhum dado financeiro de demonstração é criado por esses endpoints.

Testes sem PostgreSQL ou envio de e-mail (JDK 21):

```powershell
.\mvnw.cmd '-Dtest=FinanceiroDashboardTest,DespesasServiceTests,DespesasCreateRequestTest,AuthServiceTests,UsuarioTesteInitializerTests' test
```

Os testes financeiros e de autenticação usam dependências simuladas.

## Solicitações de reembolso

Execute `database/migrations/20261127_reembolso_lancamento.sql` antes de usar este
fluxo em ambientes que não aplicam o `ddl-auto: update`. Cada pedido é salvo na
tabela existente `lancamento`, com `tipo_lancamento = 'REEMBOLSO'`; motivo,
valor, status, data e solicitante usam as colunas existentes. O solicitante é
obtido do JWT. `GET /reembolsos/meus` lista somente os pedidos da conta autenticada.

O Financeiro, com `TELA_FINANCEIRO`, consulta `GET /reembolsos`, aprova com
`PATCH /reembolsos/{id}/aprovar` ou recusa com `PATCH /reembolsos/{id}/recusar`.
A aprovação cria uma despesa vinculada ao ID do lançamento com status `Pendente`,
visível nos lançamentos financeiros. Ao confirmar essa despesa, o lançamento do
reembolso passa a `Pago`; a recusa não cria despesa. Uma solicitação só pode ser
analisada uma vez. O esquema atual não armazena comprovante nem motivo de recusa.

Se a tabela legada `solicitacao_reembolso` já existir e contiver registros, a
migração interrompe a execução para evitar perder esses pedidos; eles precisam
ser tratados antes da troca. A tabela legada não é removida.

Testes sem PostgreSQL:

```powershell
.\mvnw.cmd '-Dtest=SolicitacaoReembolsoServiceTests,DespesasServiceTests' test
```

## Configurações da própria conta

Os endpoints abaixo exigem apenas autenticação válida, sem permissão administrativa.
O ID utilizado em todas as operações vem exclusivamente do `sub` do JWT.

| Endpoint | Comportamento |
| --- | --- |
| `GET /minha-conta` | Retorna `id`, `nome`, `email`, `telefone`, `dataNascimento`, `funcaoSistema` e `familia` com endereço. |
| `PUT /minha-conta` | Atualiza somente nome, e-mail e telefone. |
| `PUT /minha-conta/senha` | Confere a senha atual, grava a nova com BCrypt e retorna `204`, sem corpo. |

Atualização dos dados pessoais:

```json
{"nome":"João Silva","email":"joao@example.com","telefone":"11999999999"}
```

Para alterar o e-mail, incluir `senhaAtual`. O nome deve ter de 3 a 255 caracteres,
o e-mail deve ser válido e ter até 255, e o telefone é opcional, com até 20 caracteres.
Nome, e-mail e telefone são normalizados; senha não recebe trim nem normalização.
E-mail de outra conta gera `409`; o índice único existente também protege a gravação.
Função, situação, nascimento e vínculos familiares não são editáveis nesses endpoints.

Troca de senha:

```json
{"senhaAtual":"SenhaAtual123!","novaSenha":"NovaSenha123!"}
```

A senha atual pode ser a provisória de seis caracteres. A nova precisa de pelo menos
oito caracteres, até 72 bytes em UTF-8, e deve ser diferente da atual. Senha atual
incorreta retorna `400` com `codigo: "SENHA_ATUAL_INCORRETA"`, preservando a sessão.
Os códigos `NOVA_SENHA_IGUAL` e `NOVA_SENHA_LONGA` também retornam `400`.
Validações de DTO seguem o formato de erro existente. Nenhum endpoint devolve senha ou hash.

Dados inválidos retornam `400`; sessão inválida, usuário removido, inativo ou sem função
retornam `401`. A resposta de perfil mantém família/endereço apenas para consulta.
Não há preferência de notificações ou atualização de endereço nesta entrega.

Após trocar a senha, o front encerra a sessão do navegador atual e solicita novo login.
Os JWTs já emitidos continuam válidos até expirar; não foi acrescentado controle de versão
nem revogação global. O `/auth/me` mantém seu contrato e é recarregado após editar o perfil.

`MinhaContaServiceTests` usa repositório e codificador simulados para testar a
consulta da conta, a atualização de dados, o conflito de e-mail e as regras de
troca de senha.
