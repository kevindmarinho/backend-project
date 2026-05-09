# Autenticação no pacote `br.pucpr.authserver`

Este documento descreve como os módulos do projeto se relacionam e **como a autenticação (JWT) aparece no código hoje**.

## Visão geral

O projeto é uma API Spring Boot com JPA (H2), usuários e papéis (roles). O **JWT é usado apenas para gerar um token na resposta do login**. Não há, neste repositório, filtro ou integração Spring Security que **valide** o header `Authorization: Bearer ...` nas demais requisições.

Ou seja: o fluxo implementado cobre **emissão** do token; **proteção de rotas com JWT** seria um passo adicional (não presente nos fontes analisados).

## Mapa dos pacotes e responsabilidades

| Área | Papel |
|------|--------|
| `AuthserverApplication` | Ponto de entrada da aplicação Spring Boot. |
| `Bootstrapper` | Ao subir o contexto, garante roles `ADMIN` e `PREMIUM` no banco e cria um usuário administrador padrão se não existir nenhum admin. |
| `users` | Entidade `User`, API REST (`UserController`), regras de negócio (`UserService`), persistência (`UserRepository`) e DTOs de request/response. |
| `roles` | Entidade `Role`, API de papéis (`RoleController`), serviço e repositório. |
| `security` | `Jwt` assina o token; `UserToken` define o payload serializado dentro do JWT (id, nome, roles). |
| `exceptions` | Exceções anotadas com `@ResponseStatus` (por exemplo `UnauthorizedException` → HTTP 401). |

### Modelo de dados relevante para auth

- **`User`**: email (único), senha, nome e conjunto `ManyToMany` de `Role`.
- **`Role`**: nome único (ex.: `ADMIN`, `PREMIUM`) e descrição.
- O método auxiliar `User.isAdmin()` verifica se o usuário possui a role `ADMIN` (usado em regras como não apagar o último administrador).

## Fluxo de login (onde o JWT entra)

1. O cliente chama **`POST /api/users/login`** (o prefixo `/api` vem de `server.servlet.context-path` em `application.yaml`).
2. O corpo segue `LoginRequest` (email e senha).
3. `UserController.login` delega a `UserService.login`.
4. `UserService.login`:
   - busca o usuário pelo email;
   - compara a senha **em texto plano** com a armazenada;
   - em caso de falha, lança `UnauthorizedException` (401);
   - em sucesso, monta `LoginResponse` com:
     - `token`: string JWT gerada por `Jwt.createToken(user)`;
     - `user`: `UserResponse` (id, nome, email — sem roles na resposta pública).

```mermaid
sequenceDiagram
    participant C as Cliente
    participant UC as UserController
    participant US as UserService
    participant R as UserRepository
    participant J as Jwt

    C->>UC: POST /api/users/login
    UC->>US: login(email, password)
    US->>R: findByEmail
    R-->>US: User ou null
    alt credenciais inválidas
        US-->>C: 401 UnauthorizedException
    else ok
        US->>J: createToken(user)
        J-->>US: JWT string
        US-->>C: LoginResponse(token, user)
    end
```

## O que o JWT contém (`security`)

- **`UserToken`**: derivado do `User` — `id`, `name`, e `roles` (nomes das roles). A propriedade `isAdmin` (não serializada no JSON por `@JsonIgnore`) indica se `"ADMIN"` está em `roles`; isso só influencia a **validade temporal** do token no `Jwt`.
- **`Jwt.createToken`** (JJWT):
  - assina com HMAC-SHA usando a constante `SECRET`;
  - `subject` = id do usuário;
  - `issuer` = `AuthServer`;
  - claim customizada `user` com o objeto `UserToken` serializado em JSON;
  - expiração: **1 hora** se admin, **48 horas** caso contrário.

**Importante:** o segredo está **fixo no código** (`Jwt.SECRET`). Em produção o correto é variável de ambiente ou cofre de segredos, e senhas devem ser armazenadas com hash (bcrypt, argon2, etc.) — hoje o projeto compara senha literal.

## Demais endpoints e “autenticação”

- Rotas como listar usuários, buscar por id, criar usuário, conceder role, CRUD de roles etc. **não leem o JWT** nos controllers ou services mostrados: não há extração de `Authorization` nem filtro que popule o usuário na requisição.
- O **`spring-boot-starter-security`** está no `build.gradle.kts`, porém **não há** `SecurityFilterChain` / `@EnableWebSecurity` customizado no diretório `src/main/kotlin`. O comportamento efetivo (por exemplo, se todas as URLs exigem usuário padrão do Spring Security) vem da **auto-configuração** da versão do Spring Boot em uso. Para uma API stateless só com JWT, costuma-se declarar explicitamente `SecurityFilterChain` com `permitAll` nas rotas públicas e um filtro JWT nas demais — isso ainda não está no código do pacote `authserver`.

## Dados iniciais úteis para testar login

O `Bootstrapper` cria (se necessário) um admin:

- Email: `admin@authserver.com`
- Senha: `admin` (conforme código do bootstrap)

## Resumo

- **Relação entre partes:** `Bootstrapper` prepara roles e admin → `User`/`Role` persistem identidade e papéis → `UserService.login` autentica (email/senha) e **`Jwt` emite o token** embutindo `UserToken`.
- **Uso atual do JWT:** retorno do login para o cliente; **não** há validação desse token no servidor para autorizar chamadas subsequentes neste código.
- **Próximo passo típico em um exercício completo:** filtro que parseia o Bearer token, valida assinatura e expiração, e injeta autorização (roles) no contexto Spring Security.
