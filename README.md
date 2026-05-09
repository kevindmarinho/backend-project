# Auth Server — API REST com JWT e Spring Boot

API REST desenvolvida em **Kotlin** com **Spring Boot 4**, oferecendo autenticação baseada em **JWT**, gestão de **usuários e roles**, e um módulo de **e-commerce simplificado** (produtos e pedidos com linhas). A documentação interativa da API está disponível via **Swagger UI** (Springdoc OpenAPI).

---

## Sumário

- [Visão geral](#visão-geral)
- [Stack tecnológica](#stack-tecnológica)
- [Pré-requisitos](#pré-requisitos)
- [Como executar](#como-executar)
- [Configuração](#configuração)
- [Segurança e JWT](#segurança-e-jwt)
- [Documentação Swagger / OpenAPI](#documentação-swagger--openapi)
- [Dados iniciais (seed)](#dados-iniciais-seed)
- [Endpoints da API](#endpoints-da-api)
- [Estrutura do projeto](#estrutura-do-projeto)
- [Testes](#testes)
- [Observações para produção](#observações-para-produção)

---

## Visão geral

| Área | Descrição |
|------|-----------|
| **Autenticação** | Login por e-mail e senha; resposta inclui **token JWT** e dados do usuário. |
| **Autorização** | Spring Security em modo **stateless**. Requisições **HTTP DELETE** exigem header `Authorization: Bearer <token>`. Demais métodos configurados como públicos na cadeia de segurança atual. |
| **Usuários** | CRUD parcial (criação, listagem, busca, atualização de nome, exclusão, concessão de role). |
| **Roles** | Cadastro e listagem de papéis. |
| **Shop — Produtos** | CRUD com validação, listagem filtrada e ordenação. |
| **Shop — Pedidos** | Criação de pedido, listagem filtrada, inclusão/atualização de itens (`PUT`), remoção de linha (`DELETE` protegido). |
| **Persistência** | **H2** em memória, **JPA/Hibernate** com `ddl-auto: update`. |
| **Documentação** | **Springdoc OpenAPI 3** com UI Swagger no contexto `/api`. |

---

## Stack tecnológica

- **Linguagem:** Kotlin 2.2  
- **Runtime:** Java 21 (toolchain Gradle)  
- **Framework:** Spring Boot 4.0.5  
- **Módulos Spring:** Web MVC, Validation, Data JPA, Security, H2 Console  
- **Banco:** H2 (em memória)  
- **JWT:** JJWT 0.13.x  
- **API docs:** Springdoc OpenAPI WebMVC UI 3.0.2  
- **JSON:** Jackson com módulo Kotlin  
- **Build:** Gradle com Kotlin DSL (`build.gradle.kts`)

---

## Pré-requisitos

- **JDK 21** (ou compatível com o toolchain definido no Gradle)  
- Opcional: IDE com suporte a Kotlin e Spring Boot  

---

## Como executar

Na raiz do projeto:

```bash
# Windows
.\gradlew.bat bootRun

# Linux / macOS
./gradlew bootRun
```

Por padrão o servidor sobe na porta **8080**. A API responde sob o prefixo **`/api`** (veja [Configuração](#configuração)).

- **Health rápido:** `GET http://localhost:8080/api/users/ping` → `{"status":"ok"}`

---

## Configuração

Arquivo principal: `src/main/resources/application.yaml`.

| Propriedade | Valor (padrão) | Significado |
|-------------|----------------|-------------|
| `server.servlet.context-path` | `/api` | Todos os controllers e o Swagger ficam sob `/api`. |
| `spring.datasource.url` | `jdbc:h2:mem:db` | Banco H2 em memória. |
| `spring.jpa.hibernate.ddl-auto` | `update` | Schema evolui com as entidades. |
| `spring.h2.console.enabled` | `true` | Console H2 disponível em desenvolvimento. |
| `springdoc.swagger-ui.use-root-path` | `true` | Swagger UI exposto de forma amigável na raiz do contexto Springdoc. |
| `spring.web.error.*` | — | Respostas de erro JSON com mensagem; stack trace não é enviada ao cliente. |

**Console H2 (desenvolvimento):** em geral `http://localhost:8080/api/h2-console` (JDBC URL: `jdbc:h2:mem:db`, usuário/senha conforme o YAML).

**Logs:** arquivo em `./logs` (nível TRACE em arquivo, INFO no console), conforme o mesmo YAML.

---

## Segurança e JWT

### Modelo atual

- **Sessão:** `STATELESS` — sem sessão HTTP no servidor.  
- **CSRF:** desabilitado (adequado a API REST consumida por cliente com Bearer token).  
- **Regras (`SecurityConfiguration`):**  
  - `GET`, `HEAD`, `OPTIONS` em `/**` → **permitAll**  
  - `DELETE` em `/**` → **authenticated**  
  - Demais requisições → **permitAll**  

### Filtro JWT

O `JwtAuthenticationFilter` processa o header **`Authorization`** nas requisições **DELETE**: espera prefixo `Bearer `, valida o token e preenche o contexto de segurança. Token inválido ou ausente em operações DELETE protegidas → **401** (JSON com mensagem quando o filtro trata a exceção).

### Conteúdo do token

- Assinatura **HMAC** (segredo definido na classe `Jwt` — **apenas para desenvolvimento**).  
- Claims relevantes: `user` (id, nome, roles), `sub`, `iss`, `iat`, `exp`.  
- **Expiração:** administradores (`ADMIN` no token) com tempo menor; demais usuários com janela maior (constantes em `Jwt`).

> **Importante:** senhas são armazenadas em **texto plano** neste projeto de exemplo — não reproduzir isso em produção.

---

## Documentação Swagger / OpenAPI

Com a aplicação em execução (porta 8080):

| Recurso | URL típica |
|---------|------------|
| **Swagger UI** | `http://localhost:8080/api/swagger-ui.html` ou `http://localhost:8080/api/` (dependendo da versão do Springdoc e de `use-root-path`) |
| **OpenAPI JSON** | `http://localhost:8080/api/v3/api-docs` |

No Swagger:

1. Use **`POST /users/login`** e copie o campo `token` da resposta.  
2. Clique em **Authorize**, esquema **bearerAuth**, e cole **somente o JWT** (sem prefixo `Bearer ` manual).  
3. Execute operações **DELETE** (ex.: excluir produto ou linha de pedido) já autenticadas.

Operações que exigem Bearer no contrato OpenAPI estão anotadas com `@Operation(security = …)` nos controllers de produto e pedido.

---

## Dados iniciais (seed)

Na primeira subida do contexto, o componente `Bootstrapper`:

1. Garante as roles **`ADMIN`** e **`PREMIUM`**.  
2. Se não existir nenhum usuário com role **ADMIN**, cria um administrador:  
   - E-mail: `admin@authserver.com`  
   - Senha: `admin`  
3. Se não houver produtos, cadastra dois itens de exemplo (ex.: “House Burger”, “Margherita Pizza”).

---

## Endpoints da API

Base: **`http://localhost:8080/api`**

### Usuários — `/users`

| Método | Caminho | Descrição |
|--------|---------|-----------|
| `GET` | `/users/ping` | Verificação simples. |
| `POST` | `/users` | Cria usuário (`CreateUserRequest`: nome, e-mail, senha com regra de complexidade). |
| `GET` | `/users` | Lista usuários; query opcional `sortDir` (`ASC`/`DESC`), `role`. |
| `POST` | `/users/login` | Login (`LoginResponse`: `token` + `user`). |
| `GET` | `/users/{id}` | Busca por id. |
| `DELETE` | `/users/{id}` | Remove usuário (**JWT obrigatório**). Regra: não remove o último admin. |
| `PATCH` | `/users/{id}` | Atualiza nome (`UpdateUserRequest`). |
| `PUT` | `/users/{id}/roles/{roleName}` | Concede role ao usuário. |

### Roles — `/roles`

| Método | Caminho | Descrição |
|--------|---------|-----------|
| `POST` | `/roles` | Cria role. |
| `GET` | `/roles` | Lista todas as roles. |

### Produtos — `/products`

| Método | Caminho | Descrição |
|--------|---------|-----------|
| `POST` | `/products` | Cria produto (`CreateProductRequest`). |
| `GET` | `/products` | Lista com filtros opcionais: `name` (contém, case insensitive), `minPrice`, `maxPrice`; ordenação `sort` = `id` \| `name` \| `price`, `dir` = `ASC` \| `DESC`. |
| `GET` | `/products/{id}` | Detalhe. |
| `PATCH` | `/products/{id}` | Atualização parcial (`UpdateProductRequest`). |
| `DELETE` | `/products/{id}` | Remove produto (**JWT obrigatório**). |

### Pedidos — `/orders`

| Método | Caminho | Descrição |
|--------|---------|-----------|
| `POST` | `/orders` | Cria pedido (`CreateOrderRequest`: `customerName` opcional, até 200 caracteres). |
| `GET` | `/orders` | Lista pedidos; `sort` = `id` \| `createdAt` \| `customerName` (aceita também `created_at`, `customer_name`); `dir` = `ASC` \| `DESC`; filtro `customerName` (contém). |
| `GET` | `/orders/{id}` | Pedido com linhas. |
| `PUT` | `/orders/{orderId}/products/{productId}?quantity={n}` | Adiciona ou atualiza linha; `quantity` > 0. |
| `DELETE` | `/orders/{orderId}/products/{productId}` | Remove linha do pedido (**JWT obrigatório**). |

### Códigos de erro comuns

- Exceções anotadas com `@ResponseStatus`: **400** (`BadRequestException`), **401** (`UnauthorizedException`), **404** (`NotFoundException`), **403** (`ForbiddenException`).  
- Falha de autenticação genérica Spring Security: **401** com corpo `{"message":"Unauthorized"}`.

---

## Estrutura do projeto

```
src/main/kotlin/br/pucpr/authserver/
├── AuthserverApplication.kt      # Entrada Spring Boot
├── Bootstrapper.kt               # Seed de roles, admin e produtos
├── config/
│   └── OpenApiConfiguration.kt   # Esquema Bearer JWT no OpenAPI
├── exceptions/                   # Exceções com @ResponseStatus
├── roles/                        # Entidade Role, repository, service, controller
├── security/
│   ├── Jwt.kt                    # Criação e parse do JWT
│   ├── JwtAuthenticationFilter.kt
│   ├── SecurityConfiguration.kt
│   └── UserToken.kt              # Payload do usuário dentro do token
├── users/                        # Usuários, DTOs, controller, service
└── shop/
    ├── product/                  # Produto, specifications, service, controller
    └── order/                    # Pedido, linhas, service, controller
```

---

## Testes

```bash
.\gradlew.bat test
# ou
./gradlew test
```

Inclui, entre outros, testes de segurança para **DELETE** de produto (com e sem token), usando **MockMvc** e Spring Security Test.

---

## Observações para produção

- Substituir o **segredo JWT** hardcoded por variável de ambiente ou cofre de secrets.  
- **Nunca** armazenar senhas em texto plano; usar hash (ex.: BCrypt) e política de senha alinhada ao risco.  
- Reavaliar a política **`permitAll`** para métodos que não sejam GET/HEAD/OPTIONS (hoje POST/PUT/PATCH estão abertos na configuração mostrada).  
- Trocar H2 por banco persistente e revisar `ddl-auto`.  
- Desabilitar ou proteger **H2 Console** e **Swagger** em ambientes expostos.

---

## Licença e autoria

Projeto acadêmico / exemplo (`group`: `br.pucpr`, versão `0.0.1-SNAPSHOT`). Ajuste licença e metadados conforme a política da sua instituição ou organização.
