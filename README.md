# Recompra de medicamentos – Drogarias RedeNova

Sistema com tela web, API em Java (Spring Boot 3, Java 21), banco PostgreSQL e **envio automático de lembretes por WhatsApp**. Tudo roda em Docker.

## Como subir

```bash
cp .env.example .env      # edite e troque DB_PASSWORD
docker compose up -d --build
```

Abra http://localhost:8080. Os dados ficam no volume `pgdata` (sobrevivem a reinícios).

Comandos úteis:

```bash
docker compose logs -f app      # acompanhar o sistema e os envios
docker compose down             # parar (dados continuam)
docker compose exec db pg_dump -U recompra recompra > backup.sql   # backup
```

## Perfis de execucao

- `dev` e o padrao para uso local: PostgreSQL `recompra`, WhatsApp em modo `log` e retorno local.
- `test` usa o banco separado `recompra_test`, desativa lembretes agendados e nao chama integracoes externas. Crie esse banco antes de iniciar o perfil. Fora do Docker, configure `DB_URL_TEST`, `DB_USER_TEST` e `DB_PASSWORD_TEST`; no Docker Compose, use `DB_URL_TEST_DOCKER` se precisar mudar a URL interna. No Docker Compose, crie o banco com `docker compose exec db createdb -U recompra recompra_test`.
- `prod` exige `DB_URL`, `DB_USER` e `DB_PASSWORD`. `APP_BASE_URL` usa `https://recompra-rcpw.onrender.com` por padrao; configure outra URL publica HTTPS se o dominio mudar.
- O cadastro exige confirmacao do e-mail e a tela de login permite solicitar redefinicao de senha. Os links duram 24 horas e 1 hora, respectivamente. O envio usa a API HTTPS do Brevo; configure `BREVO_API_KEY`, `MAIL_FROM` e, opcionalmente, `MAIL_FROM_NAME` em cada ambiente. `MAIL_FROM` precisa ser um remetente verificado no Brevo. A chave API e diferente da chave SMTP. O `.env` local e as variaveis do Render nao devem ser versionados.
- Os ambientes `dev` e `test` usam `BILLING_PROVIDER=mock` por padrao: os planos podem ser criados/editados localmente e a assinatura abre um checkout simulado, sem chamar o Mercado Pago. A simulacao permite aprovar ou recusar e altera somente o banco daquele ambiente. `prod` usa `BILLING_PROVIDER=mercadopago` por padrao e continua exigindo uma URL publica em `APP_BASE_URL`.
  `DB_URL` usa o formato JDBC `jdbc:postgresql://HOST:5432/DB`; se o Render fornecer `postgresql://usuario:senha@host/db`, passe host e banco para `DB_URL` e configure usuario/senha em `DB_USER`/`DB_PASSWORD`. Nao coloque a senha dentro de `DB_URL`.
- No Render, configure `SPRING_PROFILES_ACTIVE=prod`. O perfil legado `render` tambem ativa `prod`.
- No Docker Compose, selecione `dev`, `test` ou `prod` pela variavel `SPRING_PROFILES_ACTIVE` no `.env`. Fora do Docker, defina a variavel no ambiente antes de iniciar a aplicacao.

## Envio automático de WhatsApp

Todo dia, no horário de `REMINDER_CRON` (padrão: 9h, fuso de São Paulo), o sistema procura os medicamentos que entraram no prazo de alerta e avisa o cliente vinculado. **Cada ciclo de estoque gera um único aviso**; ao registrar a recompra, o ciclo reinicia.

### 1. Modo teste (padrão)
`WHATSAPP_PROVIDER=log` não envia nada: só escreve no log a mensagem que seria enviada. Para disparar a rotina na hora:

```bash
curl -X POST http://localhost:8080/api/reminders/run
```

### 2. Envio real – API oficial do WhatsApp Business (Cloud API, Meta)
1. Crie um app em developers.facebook.com, adicione o produto **WhatsApp** e registre o número da loja.
2. Gere um **token permanente** (usuário do sistema) e anote o **Phone Number ID**.
3. Em *Gerenciador do WhatsApp > Modelos de mensagem*, crie um modelo da categoria **Utilidade**, idioma `pt_BR`, nome `lembrete_recompra`, com este corpo:

   `Olá, {{1}}! Aqui é da Drogarias RedeNova. Seu {{2}} deve acabar em {{3}}. Quer que a gente separe uma caixa para você?`

4. No `.env`: `WHATSAPP_PROVIDER=cloud`, `WHATSAPP_PHONE_NUMBER_ID=...`, `WHATSAPP_TOKEN=...`
5. `docker compose up -d --build` e teste com o `curl` acima.

Observações:
- Mensagens que a loja inicia **precisam** de modelo aprovado pela Meta, e a Meta cobra por conversa. Consulte a tabela de preços atual.
- Respeite a LGPD: só envie a quem concordou em receber lembretes.
- Se você preferir outro provedor (Z-API, Evolution API etc.), basta criar uma classe que implemente `WhatsAppSender` (veja `CloudApiWhatsAppSender`). Provedores não oficiais costumam funcionar sem modelos, mas há risco de bloqueio do número.

## Segurança
O sistema usa login por e-mail e senha, com senhas armazenadas em hash. O primeiro administrador global e criado na primeira inicializacao com `SYSTEM_ADMIN_EMAIL`, `SYSTEM_ADMIN_NAME` e `SYSTEM_ADMIN_PASSWORD` no `.env`; a senha precisa ter pelo menos 12 caracteres. A conta global pode cadastrar farmacias e usuarios em `/admin.html`. As contas da farmacia acessam apenas os registros vinculados aquela farmacia.

O sistema deve ser publicado atras de HTTPS para uso externo. Nao exponha a porta 8080 diretamente na internet sem um proxy HTTPS.

## Billing SaaS e Mercado Pago

O administrador global gerencia os planos em `/admin.html`. Cada estabelecimento autenticado encontra a contratação e o histórico em **Assinatura**. O checkout usa a API `/preapproval` do Mercado Pago, sem armazenar dados de cartão.

Configure `MP_ACCESS_TOKEN` e `MP_PUBLIC_KEY` no `.env` local. Para processar notificações, configure também `MP_WEBHOOK_SECRET` com a assinatura secreta da aplicação no painel do Mercado Pago e registre a URL pública `https://recompra-rcpw.onrender.com/api/webhooks/mercadopago` para eventos de assinatura e pagamentos. `APP_BASE_URL` deve apontar para a URL pública da aplicação para o retorno do checkout.

Durante a migração, `BILLING_ALLOW_UNSUBSCRIBED=true` mantém o acesso das farmácias existentes que ainda não têm assinatura; assinaturas já iniciadas passam pelas regras de status e pelo período de tolerância `BILLING_GRACE_DAYS`. Depois de atribuir plano ou trial a todos os tenants existentes, configure `BILLING_ALLOW_UNSUBSCRIBED=false` para exigir contratação.

## Logs da aplicação

O console mostra eventos de login, alterações de cadastro, rotina de lembretes, mudanças de assinatura, webhooks e erros de API. As mensagens normais usam IDs de usuário, estabelecimento e registro para facilitar a correlação e omitem senhas, tokens, telefones, nomes e dados de cartão. Logs informativos de Spring, Hibernate, Flyway e pool de conexões ficam reduzidos; falhas de inicialização e erros da aplicação continuam aparecendo.

## Estrutura
- `src/main/java/.../` API REST (`/api/clients`, `/api/medications`, `/api/medication-catalog`, `/api/reminders/run`) e agendador
- Cadastre medicamentos reutilizáveis no catálogo por `POST /api/medication-catalog`
- Ao cadastrar ou editar um cliente, selecione itens do catálogo; cada vínculo cria um acompanhamento de estoque independente para aquele cliente
- `POST /api/clients/{id}/medications` aceita `catalogId`, `perDay`, `stock` e `alertDays` para criar um acompanhamento
- `src/main/resources/db/migration/` criação do banco (Flyway)
- `src/main/resources/static/index.html` tela web
- `Dockerfile` e `docker-compose.yml`
