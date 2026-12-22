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

## Estrutura
- `src/main/java/.../` API REST (`/api/clients`, `/api/medications`, `/api/medication-catalog`, `/api/reminders/run`) e agendador
- Cadastre medicamentos reutilizáveis no catálogo por `POST /api/medication-catalog`
- Ao cadastrar ou editar um cliente, selecione itens do catálogo; cada vínculo cria um acompanhamento de estoque independente para aquele cliente
- `POST /api/clients/{id}/medications` aceita `catalogId`, `perDay`, `stock` e `alertDays` para criar um acompanhamento
- `src/main/resources/db/migration/` criação do banco (Flyway)
- `src/main/resources/static/index.html` tela web
- `Dockerfile` e `docker-compose.yml`
