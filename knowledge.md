# Conocimiento y estado del proyecto

## 1. Alcance de esta revisión

- Fecha: 12 de diciembre de 2026.
- Repositorio: `hipo-booster/llm-workshop-base`.
- Rama inspeccionada: `ai-recommendation-service`.
- Revisión analizada: `9ca515d` (`docs: simplify readme`).
- Método: inspección del código, configuración, SQL, documentación, pruebas y estado local de Git. No se han ejecutado compilaciones, pruebas ni servicios; el comportamiento descrito se deduce de la implementación, no de una validación en ejecución.
- El árbol de trabajo estaba limpio antes de crear este documento.

## 2. Objetivo y estado general

**amazoff** es una tienda ficticia para un taller de integración de recomendaciones con un LLM. Incluye una interfaz de compra y una API de comercio. El participante debe implementar por separado el servicio recomendador, con el lenguaje y proveedor que prefiera.

| Área | Estado observado |
| --- | --- |
| Catálogo y navegación | Implementados en el frontend y en la API |
| Cesta e historial del navegador | Implementados con persistencia local |
| Compra | Simulada; crea pedidos reales en la base de datos de demostración, sin cobros ni envíos |
| Persistencia de comercio | H2 en fichero; esquema y catálogo inicial incluidos |
| Integración del recomendador | Contrato HTTP, cliente, proxy y estados de interfaz implementados |
| Servicio recomendador / conexión a LLM | No incluidos en el árbol actual |
| Pruebas | Existen pruebas de API y frontend; resultado actual no verificado |
| Construcción Maven agregada | Configuración inconsistente: referencia un módulo inexistente |
| CI/CD y despliegue | No hay workflows, Dockerfile ni configuración de despliegue versionados |

La base del recorrido de compra está implementada, pero no debe considerarse una integración LLM terminada ni una aplicación certificada para producción.

## 3. Arquitectura y tecnologías

```text
Navegador (Angular, puerto 4200)
  |
  +-- /api/categories, /api/products, /api/orders
  |     -> proxy de desarrollo -> commerce-service (puerto 8080) -> H2
  |
  +-- POST /api/recommendations
        -> proxy de desarrollo -> endpoint externo del participante
                                   -> catálogo de comercio + proveedor LLM
                                      (parte pendiente de implementar)
```

| Componente | Tecnologías declaradas |
| --- | --- |
| Backend | Java 17, Spring Boot 3.1.12, Spring MVC, Jakarta Validation, Spring JDBC, H2 |
| Construcción backend | Maven; proyecto padre `workshop:llm-workshop:1.0.0-SNAPSHOT` |
| Frontend | Angular 21.2, TypeScript 5.9, RxJS 7.8; componentes standalone y signals |
| Pruebas backend | Spring Boot Test, JUnit 5 y MockMvc |
| Pruebas frontend | Angular TestBed, RouterTestingHarness, Vitest y HTTP simulado |
| Herramientas frontend | Angular CLI, npm y Prettier; TypeScript y plantillas en modo estricto |

El backend usa controladores con DTO definidos mediante records y SQL directo con `JdbcTemplate`. No hay capas separadas de servicios/repositorios ni ORM. El frontend centraliza catálogo, cesta, compras y llamadas HTTP en `Shop`.

### Mapa de archivos

- [README.md](./README.md): instalación, arranque y ejercicio del taller.
- [pom.xml](./pom.xml): agregador Maven y versión de Spring Boot/Java.
- [commerce-service/pom.xml](./commerce-service/pom.xml): dependencias y empaquetado de comercio.
- [CatalogController.java](./commerce-service/src/main/java/workshop/commerce/CatalogController.java): CRUD de categorías y productos.
- [OrderController.java](./commerce-service/src/main/java/workshop/commerce/OrderController.java): creación, consulta y estado de pedidos.
- [application.properties](./commerce-service/src/main/resources/application.properties): puerto, H2 e interpretación de JSON.
- [schema.sql](./commerce-service/src/main/resources/schema.sql) y [data.sql](./commerce-service/src/main/resources/data.sql): estructura y semillas de datos.
- [shop.ts](./frontend/src/app/shop.ts): estado compartido, almacenamiento local, compra y cliente del recomendador.
- [recommendations.ts](./frontend/src/app/recommendations.ts): carga, validación y presentación de recomendaciones.
- [app.routes.ts](./frontend/src/app/app.routes.ts): rutas de navegación.
- [proxy.conf.cjs](./frontend/proxy.conf.cjs): reenvío de peticiones HTTP durante desarrollo.
- [docs/recommendations.md](./docs/recommendations.md): contrato del servicio pendiente.

## 4. Funcionalidad del frontend

| Ruta | Función |
| --- | --- |
| `/` | Portada, categorías destacadas y catálogo |
| `/categorias` | Catálogo y búsqueda mediante el parámetro `q` |
| `/categorias/:categoryId` | Filtro por categoría, conservando la búsqueda |
| `/productos/:id` | Detalle, incorporación a la cesta y recomendaciones |
| `/carrito` | Cantidades, eliminación, subtotal y recomendaciones |
| `/pago` | Revisión y confirmación del pedido simulado |
| `/compras` | Historial local de compras |

- El catálogo completo se obtiene una vez por instancia de `Shop`, mediante dos peticiones paralelas. La búsqueda por nombre/descripción y el filtrado de categorías son locales.
- Los precios se presentan en euros con formato español. Las ilustraciones son SVG generados según el icono del producto.
- La cesta admite hasta 999 unidades por producto. Para comprar debe tener entre 1 y 100 líneas y todos los productos deben existir en el catálogo cargado.
- El total visual suma importes en céntimos; el backend vuelve a calcular el importe autoritativo.
- El pago introduce una espera artificial de `750 + 150 × número de líneas` milisegundos antes de enviar el pedido.
- Tras confirmar, se descuentan de la cesta las unidades compradas y se guardan las últimas 20 compras. Un fallo del pedido conserva la cesta.
- Las claves de `localStorage` son `orbit:cart` y `orbit:history`. Se validan los datos leídos y se muestra una advertencia si no pueden leerse o guardarse.
- El historial local solo conserva IDs y cantidades; no incluye identificador del pedido, fecha, importe ni precios históricos. Resuelve nombres con el catálogo actual y muestra el ID si el producto desapareció.
- El historial mostrado no se reconstruye desde `GET /api/orders`: pertenece a ese navegador, no a una cuenta de usuario.
- No existe una interfaz de administración del catálogo o de los estados de pedidos, aunque la API permite esas operaciones.

## 5. API de comercio y reglas de negocio

| Recurso | Operaciones |
| --- | --- |
| Categorías | `GET/POST /api/categories`; `GET/PUT/DELETE /api/categories/{id}` |
| Productos | `GET/POST /api/products`; `GET/PUT/DELETE /api/products/{id}` |
| Pedidos | `GET/POST /api/orders`; `PATCH /api/orders/{id}/status` |

`GET /api/products` acepta `categoryId`. No hay paginación ni búsqueda textual en el servidor. Los listados de catálogo se ordenan por ID ascendente; los pedidos, por ID descendente.

### Validaciones principales

- Categoría: nombre obligatorio de hasta 100 caracteres y descripción obligatoria de hasta 500.
- Producto: categoría existente, nombre/descripción con los mismos límites, precio positivo de hasta ocho dígitos enteros y dos decimales, icono con patrón `[a-z][a-z-]{0,31}` y color hexadecimal `#RRGGBB`.
- Pedido: entre 1 y 100 líneas; IDs positivos, cantidades enteras de 1 a 999 y ningún producto repetido.
- Los recursos inexistentes producen `404`; la categoría inexistente al escribir un producto produce `400`; eliminar una categoría con productos produce `409`.
- La creación de pedidos es transaccional y calcula el total con `BigDecimal`, tomando nombres y precios del catálogo, no del cliente.
- Las líneas conservan una instantánea del nombre y precio unitario, incluso si posteriormente se borra el producto.
- El estado inicial es `CONFIRMED`; se admiten también `SHIPPED` y `CANCELLED`. No se aplica una máquina de transiciones entre estados.
- Jackson rechaza la conversión de decimales a enteros y de números a valores de enum.

## 6. Persistencia y catálogo inicial

La URL predeterminada es `jdbc:h2:file:./data/commerce`: los datos se guardan respecto al directorio desde el que se arranca el proceso, no necesariamente respecto al módulo Java. Los directorios `data` están excluidos de Git.

El esquema contiene `categories`, `products`, `orders`, `order_items` y `catalog_seed`. Las secuencias de categorías y productos comienzan en 100 para separarse de los IDs sembrados; la de pedidos comienza en 1. Las líneas de pedido tienen referencia al pedido, pero no una clave foránea al producto, lo que permite conservarlas tras borrar el producto.

Sobre una base vacía, las dos versiones de semilla proporcionan **8 categorías y 29 productos**:

| Categoría | Productos iniciales |
| --- | ---: |
| Escritorio | 3 |
| Pausa | 3 |
| En movimiento | 3 |
| Lectura | 4 |
| Cocina | 4 |
| Aire libre | 4 |
| Papelería creativa | 4 |
| Rincones de casa | 4 |

Spring ejecuta la inicialización SQL en cada arranque, pero `catalog_seed` evita reaplicar cada versión. No es una restauración del catálogo en cada inicio: las modificaciones posteriores permanecen. La segunda semilla omite productos cuya categoría ya no exista. No hay una herramienta de migraciones como Flyway o Liquibase configurada.

## 7. Integración pendiente con el LLM

El frontend envía `POST /api/recommendations` con listas obligatorias `cartItems` y `purchaseHistory`:

- Contexto `PRODUCT_DETAIL`: añade el `productId` del detalle actual.
- Contexto `CART`: no incluye `productId`, incluso cuando la cesta está vacía.
- Cada línea contiene `productId` y `quantity`; cada compra del historial contiene una lista `items` no vacía. No se envían datos personales ni de pago.

La respuesta debe ser `200` con `{"productIds":[4,5]}`: hasta cinco IDs distintos del catálogo, ordenados por relevancia. Un resultado sin candidatos debe ser `{"productIds":[]}`; una petición inválida debe recibir `400`.

El cliente usa un timeout de 8 segundos. El componente comprueba que los IDs sean enteros seguros positivos, elimina duplicados, descarta los desconocidos y limita a cinco manteniendo el orden. Actualiza la consulta cuando cambia el contexto y usa `switchMap` para sustituir peticiones anteriores. Distingue carga, error y resultado vacío; un fallo del recomendador no bloquea la compra.

**Por implementar:** endpoint y validación de entrada, acceso al catálogo desde el recomendador, selección de proveedor/modelo, prompt, tratamiento de fallos del proveedor y validación de los IDs devueltos por el modelo. Las credenciales deben permanecer en ese backend. No hay SDK, modelo, prompt ni claves LLM definidos en este repositorio.

## 8. Configuración y ejecución prevista

Los requisitos documentados son Java **17**, Maven **3.6.3+**, Node.js **22.12+ dentro de la rama 22** y npm **11**.

La configuración de ejemplo define:

```dotenv
COMMERCE_URL=http://localhost:8080
RECOMMENDATIONS_URL=http://localhost:8081/api/recommendations
```

El proxy carga primero el entorno del shell, después el archivo local `.env` si existe y finalmente `.env.example` como valores por defecto. `COMMERCE_URL` debe ser un origen sin ruta ni consulta; `RECOMMENDATIONS_URL` debe incluir la ruta completa y puede incluir consulta. Ambas deben ser HTTP(S), sin credenciales ni fragmentos. Cambiarlas exige reiniciar el servidor de desarrollo.

Flujo previsto, desde PowerShell en la raíz y **una vez resuelta la referencia Maven al módulo ausente**:

```powershell
Copy-Item .env.example .env
mvn -pl commerce-service verify
java -jar commerce-service\target\commerce-service-1.0.0-SNAPSHOT.jar
```

En otra terminal:

```powershell
Set-Location frontend
npm ci
npm start
```

No sobrescribir un `.env` existente con valores propios. La tienda se abriría en `http://localhost:4200`; el recomendador debe arrancarse por separado. Para servir el build estático hay que configurar el reenvío de `/api/`, incluida la ruta del recomendador, y el fallback de navegación de la SPA en el servidor de destino: el proxy de Angular solo funciona en desarrollo.

## 9. Pruebas disponibles y límites de la verificación

- [CommerceApiTest.java](./commerce-service/src/test/java/workshop/commerce/CommerceApiTest.java): **4 pruebas** con MockMvc y H2 en memoria. Cubren las ocho categorías iniciales con entre tres y cinco productos, CRUD del catálogo, protección al borrar categorías, total calculado en servidor, conservación de instantáneas, cambio de estado, cantidades no positivas y líneas duplicadas.
- [shop.spec.ts](./frontend/src/app/shop.spec.ts): **7 pruebas** con HTTP simulado. Cubren búsqueda y categorías, acceso flotante a la cesta, filtrado/orden/límite de recomendaciones, compra e historial local, productos eliminados, historial vacío y fallos de recomendaciones/pedido.
- Comandos previstos: `mvn -pl commerce-service verify`, `npm --prefix frontend test -- --watch=false` y `npm --prefix frontend run build`.
- No hay pruebas E2E con servicios reales ni pruebas de un recomendador implementado. Tampoco se observa un script de lint en el manifiesto frontend.

**No se han ejecutado estos comandos en esta revisión documental.** La existencia de pruebas no acredita que actualmente pasen ni que la aplicación arranque.

## 10. Incidencias y límites observados

### Bloqueo de configuración

El [pom.xml raíz](./pom.xml) declara los módulos `commerce-service` y `recommendation-service`, pero el segundo no existe en el árbol inspeccionado. Esto deja inconsistente el reactor y previsiblemente bloquea la construcción desde la raíz, incluso seleccionando comercio con `-pl`. Es una conclusión de la configuración, no un error reproducido aquí. Hay que decidir si se materializa ese módulo Java o si se elimina su declaración para conservar el recomendador como servicio externo independiente del lenguaje. Esta revisión no modifica esa decisión.

### Entorno local observado

- Java disponible: Temurin **21.0.4**, distinto del Java 17 indicado por el taller.
- Node.js disponible: **26.13.1**, fuera de la rama 22 indicada por el taller.
- npm disponible: **11.20.0**.
- `mvn` no se encontró en el `PATH`; no hay Maven Wrapper versionado.
- No se encontraron `frontend/node_modules` ni `commerce-service/target` en la inspección.

Estas observaciones no demuestran incompatibilidad del código con Java 21 o Node 26; indican que el entorno no reproduce el documentado. No se instalaron herramientas ni dependencias.

### Límites funcionales y operativos

- No hay autenticación, cuentas ni separación de pedidos por usuario: el listado de pedidos es global.
- No hay inventario, cobro, logística ni datos de entrega reales; es intencionalmente una demostración.
- El catálogo frontend no se refresca automáticamente tras cambios externos. Comercio conserva la autoridad sobre disponibilidad y precio al confirmar el pedido.
- La persistencia y el historial local del navegador son independientes: borrar el almacenamiento local elimina ese historial, pero no los pedidos en H2.
- Se versionan tanto `package-lock.json` como `pnpm-lock.yaml`, aunque Angular y el README indican npm. Conviene acordar una única fuente de bloqueo de dependencias.
- No hay validación automatizada en CI versionada. No se ha realizado una auditoría de dependencias ni una certificación de seguridad o producción.

## 11. Próximos pasos recomendados

1. Resolver la declaración del módulo ausente, alineando Maven con el modelo de recomendador externo descrito en el taller.
2. Preparar un entorno con las versiones documentadas y ejecutar pruebas backend, pruebas frontend y build de producción; registrar los resultados reales.
3. Implementar el recomendador conforme al contrato y configurar su URL completa.
4. Validar de extremo a extremo detalle, cesta y compra con recomendaciones válidas, vacías, erróneas y lentas; comprobar que un fallo no bloquea la compra.
5. Añadir automatización de verificación y unificar el gestor de paquetes. Si se amplía el alcance más allá del taller, definir antes autenticación, aislamiento de datos, persistencia y despliegue.
