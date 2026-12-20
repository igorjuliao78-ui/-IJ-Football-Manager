# IJ Football Manager

MVP de um jogo de gestão de futebol com aplicativo Android nativo (Kotlin), API Node.js/Express, Socket.IO e PostgreSQL.

## Estado atual
- Cadastro e login com JWT.
- Criação de clube e elenco inicial persistido.
- Consulta de perfil e elenco.
- Salvamento de formação e estilo tático.
- Criação e listagem de ligas públicas e privadas.
- Base inicial de eventos de partida via Socket.IO.

Esta é uma versão de desenvolvimento. Temporadas, calendário, mercado de transferências persistido, classificação, balanceamento do simulador e multiplayer completo ainda precisam ser finalizados e testados. Não há APK de produção compilado.

## Estrutura
- `app/`: cliente Android Kotlin.
- `server/`: API Node.js e Socket.IO.
- `server/migrations/`: esquema PostgreSQL.
- `docs/`: visão e regras do jogo.
- `render.yaml`: Blueprint de hospedagem no Render.

## Backend
Requer Node.js 20+ e PostgreSQL.

Variáveis:
- `DATABASE_URL`: conexão PostgreSQL.
- `JWT_SECRET`: segredo forte, obrigatório em produção.
- `CORS_ORIGIN`: origens permitidas.
- `PORT`: definido automaticamente pelo Render.

Executar localmente:
```bash
cd server
npm install
DATABASE_URL='postgresql://...' JWT_SECRET='segredo-local-forte' npm start
```

Health check: `GET /health`.

## Banco de dados
Execute `server/migrations/001_init.sql` na base PostgreSQL antes de testar cadastro, login e criação de clube.

## Android
Abra o projeto no Android Studio com SDK Android 35 e sincronize o Gradle. Antes de compilar para uso real, atualize `API_BASE_URL` em `app/build.gradle.kts` para a URL HTTPS real do backend publicado.

## Segurança
Nunca versionar senhas, tokens, chaves privadas ou URLs de banco com credenciais. O Render deve gerar o `JWT_SECRET` e receber `DATABASE_URL` por variável de ambiente.

## Próximas etapas
1. Concluir deploy do backend e provisionamento do banco.
2. Executar a migração e validar endpoints de ponta a ponta.
3. Completar calendário, temporadas, tabela, mercado e progressão.
4. Integrar Socket.IO no cliente Android e validar partidas online.
5. Compilar e testar APK em aparelho físico.
