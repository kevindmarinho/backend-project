# Guia: implementação do domínio Shop (Produto/Pedido) e JWT em ações destrutivas

Este documento descreve **o que foi implementado neste projeto**, **por que cada escolha foi feita** e **como replicar em outro projeto Spring Boot** (preferencialmente Kotlin + JPA), passo a passo.

---

## 1. Objetivo da implementação

- **Dois conceitos de domínio ligados** por relação **many-to-many com atributos** (quantidade, preço unitário opcional): **Produto** e **Pedido**, com entidade de junção **OrderLine**.
- **CRUD completo** de produto.
- **Pedidos**: criar, listar (com filtro/ordenação), detalhar, **associar/desassociar** produtos ao pedido.
- **Autenticação JWT** aplicada de forma **mínima e previsível**: apenas requisições **HTTP DELETE** exigem usuário autenticado (token Bearer válido).
- **Boas práticas de aula**: logs nos serviços principais, exceções HTTP (`NotFoundException`, `BadRequestException`, etc.).

---

## 2. Dependências (Gradle) — o que precisa no outro projeto

No [`build.gradle.kts`](../build.gradle.kts) já existiam, entre outras:

| Dependência | Por quê |
|-------------|--------|
| `spring-boot-starter-webmvc` | REST controllers |
| `spring-boot-starter-data-jpa` | Entidades + repositórios + **Specifications** |
| `spring-boot-starter-validation` | `@Valid`, `@NotBlank`, etc. nos DTOs |
| `spring-boot-starter-security` | `SecurityFilterChain`, filtro JWT |
| `io.jsonwebtoken` (jjwt api + jackson + impl) | Criar e validar JWT |
| `springdoc-openapi-starter-webmvc-ui` | Swagger; esquema Bearer opcional |
| Testes: `spring-boot-starter-webmvc-test`, `spring-boot-starter-security-test` | `MockMvc` + `springSecurity()` |

**Replicação:** em outro projeto, garanta **JPA + Security + Validation + JJWT** (ou outra lib JWT, ajustando o código de parse).

---

## 3. Configuração — `application.yaml`

Foi adicionado:

```yaml
spring:
  jpa:
    hibernate:
      ddl-auto: update
```

| Decisão | Motivo |
|---------|--------|
| `ddl-auto: update` | Em desenvolvimento com H2 em memória ou banco local, o Hibernate **cria/atualiza tabelas** para as novas entidades (`Product`, `PurchaseOrder`, `OrderLine`) sem você escrever SQL manual. Em produção, prefira **migrations** (Flyway/Liquibase) e `validate` ou `none`. |

O projeto já usa `server.servlet.context-path: /api`, então **todos os controllers** são expostos sob `/api/...` (ex.: `/api/products`).

---

## 4. Modelo de dados (JPA)

### 4.1 `Product` ([`Product.kt`](../src/main/kotlin/br/pucpr/authserver/shop/product/Product.kt))

- Campos: `id`, `name`, `description`, `price` (`BigDecimal` para dinheiro).
- Tabela `Product`.

**Por quê `BigDecimal` em preço:** evita erros de arredondamento de `Double` em valores monetários.

### 4.2 `PurchaseOrder` ([`PurchaseOrder.kt`](../src/main/kotlin/br/pucpr/authserver/shop/order/PurchaseOrder.kt))

- Nome da classe **não** é `Order` para **evitar confusão** com palavras reservadas SQL (`ORDER`) e com `kotlin.collections`/`jakarta.persistence.OrderBy`.
- Campos: `id`, `customerName`, `createdAt`, `lines` (`OneToMany`).
- `cascade = ALL` + `orphanRemoval = true` nas linhas: ao remover uma linha do conjunto persistido e salvar o pedido, o JPA pode **apagar** a linha órfã (dependendo de como você manipula a coleção; aqui também usamos delete direto no repositório da linha).

### 4.3 `OrderLine` ([`OrderLine.kt`](../src/main/kotlin/br/pucpr/authserver/shop/order/OrderLine.kt))

- **Junção many-to-many** entre pedido e produto **com atributos** (`quantity`, `unitPrice` opcional como snapshot do preço na hora da venda).
- **Restrição única** `(order_id, product_id)`: no máximo **uma linha por par** pedido+produto; o `PUT` atualiza quantidade em vez de duplicar.

**Por quê entidade de junção em vez de `@ManyToMany` simples:** many-to-many “puro” em JPA **não** permite colunas extras (quantidade, preço) na tabela de associação de forma limpa; a entidade `OrderLine` é o padrão recomendado.

---

## 5. Repositórios

| Interface | Extensões | Função |
|-----------|-----------|--------|
| [`ProductRepository`](../src/main/kotlin/br/pucpr/authserver/shop/product/ProductRepository.kt) | `JpaRepository`, `JpaSpecificationExecutor` | CRUD + consultas dinâmicas (`Specification`) |
| [`PurchaseOrderRepository`](../src/main/kotlin/br/pucpr/authserver/shop/order/PurchaseOrderRepository.kt) | Idem | Listagem filtrada/ordenada |
| [`OrderLineRepository`](../src/main/kotlin/br/pucpr/authserver/shop/order/OrderLineRepository.kt) | `JpaRepository` | `findByOrder_IdAndProduct_Id` para upsert e remoção |

**Replicação:** qualquer repositório que precise de filtros opcionais combinados deve estender `JpaSpecificationExecutor`.

---

## 6. Specifications e ordenação

- [`ProductSpecifications.kt`](../src/main/kotlin/br/pucpr/authserver/shop/product/ProductSpecifications.kt): filtros opcionais `name` (contém, case insensitive), `minPrice`, `maxPrice`; ordenação por `id` / `name` / `price`.
- [`OrderSpecifications.kt`](../src/main/kotlin/br/pucpr/authserver/shop/order/OrderSpecifications.kt): filtro opcional `customerName`; ordenação por `id` / `createdAt` / `customerName` (aceita aliases como `created_at` na query string).

**Por quê Specification em vez de vários endpoints:** um único `GET` com **query parameters** cobre combinações de filtros sem explosão de métodos no repositório.

**Validação de `sort`/`dir`:** valores inválidos lançam `BadRequestException` (padrão já usado em [`SortDir`](../src/main/kotlin/br/pucpr/authserver/users/SortDir.kt) para `ASC`/`DESC`).

---

## 7. DTOs (requests/responses)

- Produto: `CreateProductRequest`, `UpdateProductRequest`, `ProductResponse` — validação Jakarta (`@NotBlank`, `@DecimalMin`, etc.).
- Pedido: `CreateOrderRequest`, `OrderResponse`, `OrderLineResponse` — o response **expõe** dados do produto na linha sem expor a entidade JPA inteira.

**Por quê DTOs:** desacopla API do modelo de persistência, evita lazy-load acidental em JSON e controla o contrato público.

---

## 8. Serviços — regras, logs e exceções

### 8.1 [`ProductService`](../src/main/kotlin/br/pucpr/authserver/shop/product/ProductService.kt)

- `findById` → `NotFoundException` se não existir.
- `list` → valida `minPrice <= maxPrice`; usa `Specification` + `Sort`.
- `update` → só persiste se houve mudança real; caso contrário `BadRequestException("No changes provided")`.
- Logs: `info` em criar/atualizar, `warn` em deletar.

### 8.2 [`OrderService`](../src/main/kotlin/br/pucpr/authserver/shop/order/OrderService.kt)

- Usa `ProductService.findById` para garantir produto existente.
- `addOrUpdateLine`: `quantity > 0` senão `BadRequestException`.
- `removeLine`: linha inexistente → `NotFoundException` com mensagem descritiva.
- `@Transactional` em métodos que carregam coleções lazy (`lines`) ou fazem várias escritas.

**Por quê exceções do pacote `exceptions`:** já mapeiam HTTP (`@ResponseStatus`) — comportamento uniforme com o restante da API.

---

## 9. Controllers e endpoints

Base real: **`/api`** + mapeamento do controller.

### Produto — [`ProductController`](../src/main/kotlin/br/pucpr/authserver/shop/product/ProductController.kt)

| Método | Caminho lógico | Observação |
|--------|----------------|------------|
| POST | `/products` | Cria |
| GET | `/products` | Query: `sort`, `dir`, `name`, `minPrice`, `maxPrice` |
| GET | `/products/{id}` | Detalhe |
| PATCH | `/products/{id}` | Atualização parcial |
| DELETE | `/products/{id}` | **Exige JWT** (regra global para DELETE) |

### Pedido — [`PurchaseOrderController`](../src/main/kotlin/br/pucpr/authserver/shop/order/PurchaseOrderController.kt)

| Método | Caminho lógico | Observação |
|--------|----------------|------------|
| POST | `/orders` | Corpo: `customerName` opcional |
| GET | `/orders` | `sort`, `dir`, `customerName` |
| GET | `/orders/{id}` | Com linhas |
| PUT | `/orders/{orderId}/products/{productId}?quantity=` | Inclui ou atualiza linha |
| DELETE | `/orders/{orderId}/products/{productId}` | Remove linha — **JWT** |

Anotações `@Operation(security = [SecurityRequirement(name = "bearerAuth")])` nos DELETE indicam no Swagger que o Bearer é esperado (nome alinhado ao bean OpenAPI).

---

## 10. JWT — emissão e leitura

### 10.1 Emissão (já existia)

[`UserService.login`](../src/main/kotlin/br/pucpr/authserver/users/UserService.kt) chama `jwt.createToken(user)`. O token inclui a claim `"user"` com o objeto [`UserToken`](../src/main/kotlin/br/pucpr/authserver/security/UserToken.kt) (id, name, roles).

### 10.2 Parse — [`Jwt.parseUserToken`](../src/main/kotlin/br/pucpr/authserver/security/Jwt.kt)

- Remove o prefixo `Bearer ` se existir.
- Valida assinatura e expiração com a **mesma** `SECRET` HMAC da emissão.
- Lê a claim `USER_FIELD` (`"user"`). O payload do JJWT pode vir como `Map`; por compatibilidade com **Spring Boot 4 / Jackson** o projeto **monta** `UserToken` manualmente a partir do mapa (evita dependência frágil de `jacksonObjectMapper().convertValue` com pacotes renomeados).

Erros → `UnauthorizedException`.

**Replicação:** em produção, **nunca** deixe `SECRET` fixa no código; use variável de ambiente ou cofre.

---

## 11. Filtro JWT — [`JwtAuthenticationFilter`](../src/main/kotlin/br/pucpr/authserver/security/JwtAuthenticationFilter.kt)

- Estende `OncePerRequestFilter` (executa uma vez por requisição).
- **Só processa método DELETE** e **só** se o header `Authorization` começar com `Bearer `.
- Se o parse falhar, responde **401** imediatamente com JSON curto (evita confundir com 403 em token inválido).
- Se for válido, define `SecurityContextHolder` com `UsernamePasswordAuthenticationToken` (principal = `UserToken`, authority `ROLE_USER`).

**Por quê só em DELETE:** o requisito era proteger **ações destrutivas**; assim, GET/POST/PATCH/PUT continuam públicos **nesta configuração**, e um cliente que envie Bearer inválido em um GET **não** é bloqueado pelo filtro.

**Limitação consciente:** DELETE **sem** header Bearer deixa o Spring Security decidir: usuário anônimo não passa em `.authenticated()`, e o `authenticationEntryPoint` devolve **401** (ver abaixo).

---

## 12. Spring Security — [`SecurityConfiguration`](../src/main/kotlin/br/pucpr/authserver/security/SecurityConfiguration.kt)

| Configuração | Motivo |
|--------------|--------|
| CSRF desligado | API stateless com JWT em header; CSRF é para sessão/cookies. |
| `SessionCreationPolicy.STATELESS` | Não criar sessão HTTP; cada DELETE autentica via token. |
| Filtro **antes** de `UsernamePasswordAuthenticationFilter` | Garante que o contexto de segurança já esteja preenchido quando as regras de autorização rodarem. |
| `GET` / `HEAD` / `OPTIONS` → `permitAll` | Leitura e preflight CORS sem login. |
| `DELETE` → `authenticated()` | **Qualquer** rota DELETE da aplicação (incluindo `DELETE /api/users/{id}`) passa a exigir autenticação. |
| `anyRequest().permitAll()` | Demais verbos (POST, PUT, PATCH) liberados neste desenho. |
| `authenticationEntryPoint` custom | Resposta **401 JSON** quando o recurso exige autenticação e o usuário é anônimo (em vez de fluxo HTML padrão). |

**Replicação:** se quiser proteger também POST/PUT, adicione matchers específicos ou use `hasRole("ADMIN")` com roles extraídas do `UserToken`.

---

## 13. OpenAPI — [`OpenApiConfiguration`](../src/main/kotlin/br/pucpr/authserver/config/OpenApiConfiguration.kt)

Registra o esquema de segurança `bearerAuth` (HTTP Bearer JWT) para o Swagger UI exibir o botão “Authorize”.

---

## 14. Dados iniciais — [`Bootstrapper`](../src/main/kotlin/br/pucpr/authserver/Bootstrapper.kt)

Se `productRepository.count() == 0`, insere dois produtos de exemplo.

**Motivo:** facilita testar pedidos e listagens sem script manual.

---

## 15. Testes — [`ProductDeleteSecurityTest`](../src/test/kotlin/br/pucpr/authserver/shop/ProductDeleteSecurityTest.kt)

- `@SpringBootTest` + `MockMvc` montado com `webAppContextSetup` + **`springSecurity()`** (obrigatório para o filtro e a cadeia de segurança participarem do teste).
- Com `context-path: /api`, as requisições usam **URI completa** `/api/...` e **`.contextPath("/api")`** no builder — padrão do MockMvc quando o servlet não está na raiz.

Cenários:

1. DELETE produto **sem** token → 401.  
2. DELETE produto **com** Bearer do login admin → 204.

---

## 16. Checklist para replicar em outro projeto

1. Adicionar dependências: JPA, Security, Validation, JJWT (ou equivalente).  
2. Configurar `ddl-auto` (dev) ou migrations (prod).  
3. Definir entidades + relacionamento **pedido ↔ produto** via **entidade de junção** com unique `(order_id, product_id)`.  
4. Repositórios com `JpaSpecificationExecutor` onde houver filtros combinados.  
5. Implementar `Specification` + enums de ordenação com validação (`BadRequestException`).  
6. Camada service: transações onde há lazy loading ou múltiplas operações; logs; exceções de domínio.  
7. Controllers finos: delegam ao service; DTOs com `@Valid`.  
8. Estender geração de JWT com **parse** validando assinatura e expiração.  
9. `OncePerRequestFilter` + popular `SecurityContext` para os verbos/recursos que você quiser proteger.  
10. `SecurityFilterChain`: CSRF off, stateless, regras por método/path; `AuthenticationEntryPoint` JSON se desejar 401 uniforme.  
11. Testes de integração com `springSecurity()` e paths corretos do `context-path`.  
12. (Opcional) OpenAPI Bearer + seed no `ApplicationRunner`/`Bootstrapper`.

---

## 17. Diagrama resumido do fluxo (DELETE autenticado)

```mermaid
sequenceDiagram
    participant Client
    participant Filter as JwtAuthenticationFilter
    participant Sec as SecurityFilterChain
    participant Ctrl as Controller

    Client->>Filter: DELETE + Authorization Bearer
    Filter->>Filter: parseUserToken
    alt token inválido
        Filter->>Client: 401 JSON
    else token válido
        Filter->>Sec: SecurityContext autenticado
        Sec->>Ctrl: permitido authenticated
        Ctrl->>Client: 204 após delete
    end
```

---

## 18. Referência rápida de arquivos

| Área | Caminho principal |
|------|-------------------|
| Entidades shop | `src/main/kotlin/br/pucpr/authserver/shop/` |
| JWT + filtro + security | `src/main/kotlin/br/pucpr/authserver/security/` |
| OpenAPI | `src/main/kotlin/br/pucpr/authserver/config/OpenApiConfiguration.kt` |
| Config JPA | `src/main/resources/application.yaml` |
| Teste segurança DELETE | `src/test/kotlin/br/pucpr/authserver/shop/ProductDeleteSecurityTest.kt` |

Com isso você consegue **reproduzir a arquitetura** em outro projeto ajustando pacotes, nomes de domínio e políticas de segurança (por exemplo, exigir JWT também em POST sensíveis).
