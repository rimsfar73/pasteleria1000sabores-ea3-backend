# 🍰 Pastelería 1000 Sabores — Backend API REST

**Desarrollo Fullstack II (DSY1104) \| Duoc UC \| ETF 2026**

![Java](https://img.shields.io/badge/Java-21-orange) ![Spring Boot](https://img.shields.io/badge/Spring_Boot-3.5.16-6DB33F) ![PostgreSQL](https://img.shields.io/badge/PostgreSQL-17-4169E1) ![Tests](https://img.shields.io/badge/ETF_tests-207_passed-success) ![Coverage](https://img.shields.io/badge/ETF_coverage-%3E90%25-success)

API REST para los procesos comerciales y administrativos de Pastelería 1000 Sabores. Implementa un monolito modular con Java 21, Spring Boot, PostgreSQL, autenticación JWT RSA, control transaccional de inventario, cotización, pedidos y trazabilidad comercial.

## 1. Resultados ETF

Validación del **14/12/2026**, sobre los paquetes de código extraídos en un directorio independiente.

| Indicador                  | Backend | Frontend |
|----------------------------|--------:|---------:|
| Pruebas aprobadas          | 207/207 |  355/355 |
| Instrucciones / sentencias | 90,91 % |  94,38 % |
| Ramas                      | 90,24 % |  91,30 % |
| Métodos / funciones        | 91,36 % |  92,48 % |
| Líneas                     | 90,81 % |  94,51 % |
| Compilación                | Exitosa |  Exitosa |

**562 pruebas aprobadas en total.** Las cifras corresponden a los commits ETF identificados en la sección de versiones.

## 2. Tecnologías

| Tecnología                               | Responsabilidad                              |
|------------------------------------------|----------------------------------------------|
| Java 21 / Spring Boot 3.5.16             | Aplicación backend                           |
| Spring Web MVC / Bean Validation         | API REST y validación                        |
| Spring Security / OAuth2 Resource Server | JWT RSA y autorización                       |
| Spring Data JPA / Hibernate              | Persistencia                                 |
| PostgreSQL 17 / Flyway                   | Base relacional y migraciones                |
| H2                                       | Perfil alternativo no validado integralmente |
| Springdoc 2.10.0                         | Swagger / OpenAPI                            |
| Maven / Maven Wrapper                    | Dependencias y compilación                   |
| JUnit / Mockito / Spring Security Test   | Pruebas automatizadas                        |
| JaCoCo 0.8.14                            | Cobertura                                    |
| Postman / Newman                         | Pruebas REST                                 |
| Docker                                   | Empaquetado del backend                      |

## 3. Arquitectura modular

``` text
React / Vite (navegador)
        │ HTTP / JSON
        ▼
Spring Security → Controladores REST → Servicios de dominio
                                           │
                                           ▼
                                  Repositorios JPA
                                           │
                                           ▼
                                     PostgreSQL
```

``` text
src/main/java/cl/milsabores/api/
├── Application.java
├── auditoria/          # Trazabilidad de pedidos
├── auth/               # Registro, login, refresh, logout
├── catalogo/           # Productos, categorías y consultas
├── common/             # Excepciones y utilidades comunes
├── config/             # Configuración, OpenAPI y semillas
├── descuento/          # Cupones
├── dtos/               # Contratos y validación
├── security/           # JWT, CSRF y autorización
├── usuario/            # Usuarios, perfiles y sesiones
└── venta/              # Cotización, pedidos y cálculo comercial
```

Los módulos se despliegan juntos como una única aplicación Spring Boot. No son microservicios independientes.

## 4. Persistencia y modelo de datos

PostgreSQL 17.11 fue el motor utilizado en la validación final. Hibernate utiliza `ddl-auto: validate`; Flyway administra el esquema.

``` text
src/main/resources/db/migration/
├── V1__esquema.sql
└── V2__trazabilidad_comercial_ea3.sql
```

Ambas migraciones fueron validadas sobre PostgreSQL. El modelo contiene once tablas de dominio y la tabla de historial Flyway.

| Dominio   | Tablas                                                         |
|-----------|----------------------------------------------------------------|
| Identidad | `usuario`, `sesion_refresh`                                    |
| Catálogo  | `categoria`, `producto`, `producto_precio_hist`                |
| Comercial | `cupon`, `pedido`, `detalle_pedido`, `configuracion_comercial` |
| Atención  | `consulta`                                                     |
| Auditoría | `auditoria_pedido`                                             |

El pedido conserva el detalle histórico de productos, precios e importes. El esquema incluye una restricción de unicidad para usuario y clave de idempotencia. H2 es un perfil alternativo, no una réplica ni una base sincronizada con PostgreSQL.

## 5. Seguridad

- JWT firmado mediante RSA, validación de emisor y audiencia.
- Contraseñas protegidas con BCrypt.
- Access token de corta duración (10 minutos por defecto).
- Refresh token almacenado mediante hash en el servidor; rotación y revocación de sesión.
- Cookie refresh HttpOnly, SameSite Strict y Secure configurable.
- Protección CSRF y CORS con origen configurado.
- Autorización por rol, estado del usuario, versión de token y sesión vigente.
- Claves RSA persistidas en un directorio configurable, externo al repositorio en el entorno validado.

| Rol           | Permisos principales                                                        |
|---------------|-----------------------------------------------------------------------------|
| Cliente       | Perfil propio, cotización, confirmación y consulta de pedidos propios       |
| Vendedor      | Consulta de catálogo y pedidos autorizados                                  |
| Administrador | Gestión de usuarios, productos, categorías y consultas; consulta de pedidos |

El backend aplica los permisos independientemente de las rutas protegidas del frontend. La configuración de producción exige origen HTTPS, cookie Secure y semillas de usuarios demo desactivadas. Esto no equivale a una auditoría de seguridad ni a un despliegue productivo validado.

## 6. Integridad comercial

``` text
Cotización → Confirmación con Idempotency-Key
                    │
                    ▼
Validación de usuario, productos, cupones e importe
                    │
                    ▼
Pago simulado + transacción de inventario
                    │
                    ▼
Pedido confirmado + detalle histórico + auditoría
```

- Cálculo de precios, descuentos, neto e IVA en el servidor.
- Separación de cotización y confirmación; cotizar no descuenta stock.
- Bloqueos de filas y validación de disponibilidad durante la operación.
- Revalidación del total esperado y rollback ante errores.
- Idempotencia por usuario y clave: un reintento equivalente devuelve el pedido previo; una solicitud diferente con la misma clave genera conflicto.
- Historial de precios y auditoría de creación de pedidos.
- Comprobante construido a partir de los datos históricos persistidos.

La evidencia comercial K20 incluye pago rechazado, manipulación de importes, stock insuficiente, compra aprobada y reintentos secuenciales. La idempotencia bajo carga concurrente requiere pruebas adicionales. `PagoSimulado` no representa una pasarela real; los comprobantes no poseen validez tributaria.

## 7. Instalación y configuración

Requisitos: JDK 21, Git, PostgreSQL y Maven o Maven Wrapper incluido. Node.js es opcional para generar o ejecutar la colección Postman mediante Newman.

``` bash
git clone --branch refactor/backend-packages https://github.com/rimsfar73/pasteleria1000sabores-ea3-backend.git
cd pasteleria1000sabores-ea3-backend
java -version
```

Crear previamente una base PostgreSQL de desarrollo y un usuario de aplicación con permisos sobre ella. No usar una cuenta superusuario para la aplicación. El archivo `.env.example` es una referencia; Spring Boot no lo carga automáticamente.

Variables principales:

| Variable                 | Descripción                                                             |
|--------------------------|-------------------------------------------------------------------------|
| `DB_URL`                 | URL JDBC de PostgreSQL                                                  |
| `DB_USER`, `DB_PASSWORD` | Credenciales de aplicación                                              |
| `PORT`                   | Puerto HTTP (8080 por defecto)                                          |
| `FRONTEND_ORIGIN`        | Origen exacto del frontend                                              |
| `JWT_KEY_DIRECTORY`      | Directorio persistente de claves RSA                                    |
| `COOKIE_SECURE`          | `false` solo en desarrollo HTTP local                                   |
| `SEED_DEMO`              | Habilita usuarios demo en una base sin usuarios                         |
| `ADMIN_PASSWORD`         | Clave inicial, mínimo 12 caracteres cuando se crean usuarios demo/admin |
| `BOOTSTRAP_ADMIN`        | Creación controlada de administrador ausente                            |
| `ACCESS_MINUTES`         | Vigencia del access token (10 por defecto)                              |

### Ejecución local — Git Bash

Ejemplo para una base de demostración independiente previamente creada. Sustituir el usuario por el configurado en PostgreSQL. Los valores sensibles se solicitan sin mostrarlos en la consola.

``` bash
(
  set -e
  export DB_URL='jdbc:postgresql://localhost:5432/pasteleria_etf_demo'
  export DB_USER='pasteleria_app'
  export PORT=8080
  export FRONTEND_ORIGIN='http://localhost:5173'
  export JWT_KEY_DIRECTORY="$HOME/.pasteleria-etf/keys"
  export COOKIE_SECURE=false
  export SEED_DEMO=true
  export BOOTSTRAP_ADMIN=false
  read -rsp 'Clave PostgreSQL: ' DB_PASSWORD; echo
  export DB_PASSWORD
  read -rsp 'Clave inicial demo (mín. 12 caracteres): ' ADMIN_PASSWORD; echo
  export ADMIN_PASSWORD
  ./mvnw spring-boot:run
)
```

En PowerShell, usar `./mvnw.cmd` o `.\mvnw.cmd` y definir las variables mediante `$env:`. Las semillas demo crean cuentas únicamente si la tabla de usuarios está vacía; cambiar `ADMIN_PASSWORD` no restablece contraseñas existentes. El inicializador también agrega productos, categorías y cupones faltantes. No ejecutar el ejemplo sobre datos reales.

### Compilación y JAR

``` bash
./mvnw clean package -DskipTests
```

Con las variables de ejecución configuradas:

``` bash
java -jar target/pasteleria-api-1.0.0.jar
```

El empaquetado con `-DskipTests` no sustituye la validación completa de la sección de pruebas.

## 8. API REST y documentación

Rutas principales (consultar OpenAPI para contratos y permisos completos):

| Método     | Endpoint                  |
|------------|---------------------------|
| GET        | `/api/v1/health`          |
| GET        | `/api/v1/auth/csrf`       |
| POST       | `/api/v1/auth/register`   |
| POST       | `/api/v1/auth/login`      |
| POST       | `/api/v1/auth/refresh`    |
| POST       | `/api/v1/auth/logout`     |
| GET        | `/api/v1/auth/me`         |
| GET        | `/api/v1/productos`       |
| GET        | `/api/v1/categorias`      |
| GET        | `/api/v1/ubicaciones`     |
| GET / POST | `/api/v1/usuarios`        |
| PUT        | `/api/v1/perfil`          |
| POST       | `/api/v1/pedidos/cotizar` |
| POST       | `/api/v1/pedidos`         |
| GET        | `/api/v1/pedidos`         |
| GET        | `/api/v1/pedidos/{id}`    |

Swagger UI: http://localhost:8080/swagger-ui.html  
OpenAPI JSON: http://localhost:8080/v3/api-docs

El flujo de autenticación obtiene primero el token CSRF y conserva la cookie correspondiente; las escrituras envían `X-XSRF-TOKEN`. Las rutas protegidas utilizan `Authorization: Bearer <accessToken>`. La confirmación de pedidos requiere además `Idempotency-Key`.

La colección se encuentra en [`docs/postman/Pasteleria-ETF.postman_collection.json`](docs/postman/Pasteleria-ETF.postman_collection.json). Configurar sus variables de entorno y credenciales locales antes de ejecutar. Usar una base demo/QA: la colección incluye operaciones de escritura. La evidencia K09 registra 29 operaciones documentadas y una ejecución Newman de 27 solicitudes con 46 aserciones aprobadas.

## 9. Pruebas y cobertura

Las pruebas de integración requieren una base PostgreSQL de pruebas independiente. Crear previamente `pasteleria_test` con un usuario autorizado. No apuntar `TEST_DB_URL` a la base de la aplicación.

``` bash
(
  set -e
  export TEST_DB_URL='jdbc:postgresql://localhost:5432/pasteleria_test'
  export TEST_DB_USER='pasteleria_app'
  read -rsp 'Clave PostgreSQL de pruebas: ' TEST_DB_PASSWORD; echo
  export TEST_DB_PASSWORD
  ./mvnw clean verify
)
```

Validación final: **207 pruebas, 0 fallos, 0 errores, 0 omitidas**, 13 clases de pruebas y 47 clases analizadas por JaCoCo. La ejecución Maven final registrada terminó con `BUILD SUCCESS`.

| Métrica JaCoCo | Cubiertos / total | Cobertura |
|----------------|------------------:|----------:|
| Instrucciones  |         3429/3772 |   90,91 % |
| Ramas          |           296/328 |   90,24 % |
| Métodos        |           148/162 |   91,36 % |
| Líneas         |           603/664 |   90,81 % |

Informes: `target/site/jacoco/index.html`, `target/site/jacoco/jacoco.csv` y `target/surefire-reports/`.

La versión histórica documentaba 44 pruebas; el ETF registra 207. El objetivo interno de cobertura superior al 90 % se alcanzó en las cuatro métricas. El POM genera el reporte JaCoCo, pero no configura un quality gate automático del 90 %; esa automatización es una mejora futura.

## 10. Contenedores y producción

El Dockerfile utiliza Maven y Java 21 para compilar, una imagen JRE para ejecutar y un usuario no root. El puerto del contenedor es 8080.

``` bash
docker build -t pasteleria-backend:etf .
```

La ejecución requiere PostgreSQL accesible, variables de entorno y un volumen persistente de claves con permisos adecuados. El perfil `prod` requiere `SPRING_PROFILES_ACTIVE=prod`, `FRONTEND_ORIGIN` HTTPS y `JWT_KEY_DIRECTORY` definido. No publicar claves, credenciales, dumps ni datos de usuarios.

El Dockerfile y el perfil existen, pero no acreditan un despliegue productivo integral. El endpoint `/api/v1/health` es un indicador básico, no una comprobación completa de dependencias.

## 11. Versiones y evidencia

| Componente | Rama de entrega             | Commit funcional ETF                                                                                                         |
|------------|-----------------------------|------------------------------------------------------------------------------------------------------------------------------|
| Backend    | `refactor/backend-packages` | [`f8e76f3`](https://github.com/rimsfar73/pasteleria1000sabores-ea3-backend/commit/f8e76f30f37ebfbf631e29b8947b32842d25cbf1)  |
| Frontend   | `main`                      | [`58dd15a`](https://github.com/rimsfar73/pasteleria1000sabores-ea3-frontend/commit/58dd15ad6a52135604cf37c0f014ab94866d84dd) |

Los paquetes se generaron mediante `git archive` y se validaron mediante extracción independiente, SHA-256, pruebas, compilación y migraciones. Las evidencias originales se conservan en la entrega académica. Las actualizaciones documentales posteriores no sustituyen esos commits.

## 12. Límites y roadmap

- [ ] Docker Compose y CI/CD con quality gates.
- [ ] Pruebas de concurrencia, carga y recuperación de respaldos.
- [ ] Actuator, métricas, observabilidad y alertas.
- [ ] Paginación de catálogos y pedidos.
- [ ] Ciclo de vida de pedidos y movimientos de inventario.
- [ ] Fortalecimiento de seguridad (rate limiting, rotación de claves, MFA y auditoría).
- [ ] Despliegue HTTPS y pasarela de pago real.

La versión ETF no acredita pruebas de carga, pentesting ni operación en producción. El perfil H2 requiere validación integral adicional. La evolución mantendrá el monolito modular mientras no exista una necesidad demostrada de distribuir servicios.

## 13. Equipo y repositorios

**Duoc UC — Ingeniería Informática — Desarrollo Fullstack II (DSY1104)**

- Christian Quiroz Roa.
- Rimsky Farías Soto.

[Backend](https://github.com/rimsfar73/pasteleria1000sabores-ea3-backend) · [Frontend](https://github.com/rimsfar73/pasteleria1000sabores-ea3-frontend)

------------------------------------------------------------------------

Proyecto académico con fines de aprendizaje y demostración. No procesa pagos reales ni emite documentos tributarios.
