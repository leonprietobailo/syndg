# Validation Healing Platform

MVP local para validar un dataset relacional y probar un flujo de reparacion asistido por un agente. El proyecto esta organizado como un monorepo Maven con varios modulos Java/Spring Boot y una carpeta de documentacion del TFM.

La idea principal es:

- mantener un modelo de datos de ejemplo con reglas de validacion;
- exponer servicios para consultar, validar y reparar esos datos;
- ejecutar una orquestacion de healing que delega propuestas de reparacion a un agente;
- ofrecer una demo readonly con bases H2 ya preparadas para comparar estados previos y posteriores.

## Estructura del proyecto

```text
.
|-- pom.xml                    # POM padre Maven
|-- validation-core/           # Tipos y motor base de validacion
|-- dataset-model/             # Entidades JPA, repositorios y reglas del dataset
|-- dataset-service/           # API principal del dataset, validacion, reparacion y MCP
|-- healing-orchestrator/      # Orquestador del proceso de healing
|-- dataset-demo/              # Aplicacion demo readonly con bases H2 precargadas
|-- dataset-demo/databases/    # Catalogo y ficheros H2 usados por la demo
|-- data/                      # Datos locales usados por dataset-service
`-- docs/                      # Documentacion LaTeX del TFM
```

## Requisitos

- Java 21
- Maven 3.9+
- Node.js/npm solo si se va a trabajar con la documentacion de `docs/`
- `latexmk` si se quiere compilar el PDF de la memoria
- Codex CLI en el `PATH` si se quiere ejecutar el orquestador con el agente real

## Build y tests

Desde la raiz:

```bash
mvn clean verify
```

Para compilar o probar un modulo concreto junto con sus dependencias:

```bash
mvn -pl dataset-service -am test
mvn -pl healing-orchestrator -am test
mvn -pl dataset-demo -am test
```

## Ejecutar las aplicaciones

### 1. Dataset service

Servicio principal del dataset. Expone APIs REST para consultar datos, lanzar validaciones, obtener planes de reparacion y aplicar operaciones. Tambien expone el servidor MCP en `/mcp`.

```bash
mvn -pl dataset-service -am spring-boot:run
```

URL por defecto:

- API: `http://localhost:8080`
- Health: `http://localhost:8080/actuator/health`
- H2 console: `http://localhost:8080/h2-console`

La base H2 se guarda por defecto en `./data/dataset`. Se puede cambiar con:

```bash
DATASET_DB_PATH=/ruta/a/dataset mvn -pl dataset-service -am spring-boot:run
```

Endpoints principales:

- `GET /api/dataset/metadata`
- `GET /api/dataset/{entityType}`
- `POST /api/dataset/initializations/random`
- `POST /api/validation/run`
- `GET /api/validation/summary`
- `GET /api/validation/report`
- `GET /api/validation/repair-plan`
- `POST /api/repairs/operations/preview`
- `POST /api/repairs/operations/apply`
- `POST /api/repairs/operations/apply-scoped`

### 2. Healing orchestrator

Orquesta ejecuciones de healing contra `dataset-service`. Por defecto espera que el dataset service este en `http://localhost:8080` y escucha en el puerto 8081.

Primero arranca `dataset-service`, y despues:

```bash
mvn -pl healing-orchestrator -am spring-boot:run
```

URL por defecto:

- UI/dashboard: `http://localhost:8081`
- API: `http://localhost:8081/api/healing`
- Health: `http://localhost:8081/actuator/health`

Configuracion relevante en `healing-orchestrator/src/main/resources/application.yml`:

- `healing.dataset-base-url`: URL del dataset service
- `healing.agent`: cliente de agente usado por el orquestador
- `healing.codex-command`: comando del Codex CLI
- `healing.max-iterations`: limite de iteraciones por ejecucion

Endpoints principales:

- `POST /api/healing/run`
- `POST /api/healing/runs`
- `GET /api/healing/runs/current`
- `GET /api/healing/runs/{runId}`
- `GET /api/dashboard/validation/summary`
- `GET /api/dashboard/validation/report`

### 3. Dataset demo

Aplicacion readonly para navegar datasets H2 precargados. No modifica los datos y usa el catalogo de `dataset-demo/databases/README.md`.

```bash
mvn -pl dataset-demo -am spring-boot:run
```

URL por defecto:

- UI demo: `http://localhost:8082`
- API demo: `http://localhost:8082/api/demo`
- Health: `http://localhost:8082/actuator/health`

Si las bases de demo estan en otra carpeta:

```bash
DEMO_DATABASES_DIR=/ruta/a/databases mvn -pl dataset-demo -am spring-boot:run
```

Endpoints principales:

- `GET /api/demo/databases`
- `GET /api/demo/dataset/metadata`
- `GET /api/demo/dataset/{entityType}`
- `GET /api/demo/validation/summary`
- `GET /api/demo/validation/report`
- `GET /api/demo/repairs/latest/log`

## Flujo local recomendado

Para trabajar con el sistema completo:

1. Arrancar `dataset-service` en el puerto 8080.
2. Arrancar `healing-orchestrator` en el puerto 8081.
3. Abrir `http://localhost:8081` para usar el dashboard.
4. Usar `dataset-demo` en el puerto 8082 cuando solo se quiera revisar datasets precargados sin ejecutar reparaciones.

## Documentacion

La memoria y recursos LaTeX estan en `docs/`.

```bash
cd docs
npm install
npm run build
```

Comandos utiles:

```bash
npm run clean
npm run spell
npm run spell:en
```

El build de la documentacion requiere `latexmk`; los diagramas Mermaid dependen de las herramientas npm declaradas en `docs/package.json`.
