# amazoff · Workshop de integración con un LLM

amazoff es una parodia de Amazon sin afiliación, creada para practicar cómo añadir recomendaciones a una tienda ficticia sin modificar su frontend. El catálogo, la cesta y el pago simulado ya funcionan. El ejercicio de los alumnos consiste en conectar el servicio de recomendaciones con un LLM.

## Arranque local

Necesitas Java **17**, Maven **3.6.3+**, Node.js **22.12+** dentro de la rama 22 y npm **11**. Comprueba con `mvn -version` que Maven también usa Java 17.

Desde la raíz:

```sh
cp .env.example .env
mvn verify
```

Inicia cada servicio en una terminal, desde la raíz:

```sh
java -jar commerce-service/target/commerce-service-1.0.0-SNAPSHOT.jar
```

```sh
java -jar recommendation-service/target/recommendation-service-1.0.0-SNAPSHOT.jar
```

En una tercera terminal:

```sh
cd frontend
npm ci
npm start
```

Abre <http://localhost:4200>. Prueba a abrir un producto y añadirlo a la cesta: el icono flotante de la esquina inferior derecha actualiza el contador y muestra un «+1» animado si no tienes activado el movimiento reducido. Puedes abrir la cesta desde ese icono en cualquier página y confirmar un pedido. No se piden datos bancarios ni se realiza ningún cargo.

El buscador de la cabecera filtra el catálogo por nombre o descripción. El pago muestra la entrega simulada, el método de prueba y los artículos antes de confirmar el pedido; no solicita ni guarda una dirección.

El puerto de comercio es `8080`; el de recomendaciones, `8081`. El catálogo inicial y los pedidos se guardan en H2 (`./data/commerce.mv.db`, relativo al directorio desde el que arranques el servicio). El navegador guarda la cesta y las últimas 20 compras confirmadas en `localStorage`. Puedes consultarlas en **Mis compras** (`/compras`), de la más reciente a la más antigua. Se guardan los identificadores y las cantidades, no los nombres ni los precios; la página muestra los nombres del catálogo actual cuando están disponibles.

El catálogo de ejemplo incluye ocho categorías con entre tres y cuatro productos cada una. Si ya tenías una base local, las cinco categorías nuevas se añaden al arrancar el servicio de comercio actualizado, sin sobrescribir los datos existentes.

### Configurar la URL del recomendador

El proxy de desarrollo lee `.env` en la raíz y usa `.env.example` como valores por defecto. Configura `RECOMMENDATIONS_URL` con la **URL completa**, por ejemplo `http://localhost:9090/taller/api/recommendations`. Reinicia `npm start` tras cambiarla; no hace falta volver a compilar Angular. `COMMERCE_URL` indica el origen del servicio de comercio, sin ruta. Las variables del shell tienen prioridad. No guardes claves en estas URL.

Este proxy solo existe con `ng serve`. Si sirves el build estático, configura en el servidor web el fallback al `index.html` para las rutas de Angular y el reenvío de `/api/recommendations` y las demás rutas `/api/` a sus respectivos servicios. La versión Spring Boot 3.1 se conserva por requisito del taller; no uses esta base sin actualizar ni proteger en producción. Las API de ejemplo no incluyen autenticación.

## Ejercicio: añadir recomendaciones con un LLM

1. Revisa el [contrato HTTP](docs/recommendations.md). Abre la ficha de un producto o la cesta y observa en la pestaña Red del navegador qué contexto recibe el endpoint. Completa una compra de prueba para ver cómo cambia el historial.
2. Implementa `recommend` en [RecommendationService.java](recommendation-service/src/main/java/workshop/recommendation/RecommendationService.java). El controlador ya valida la petición. El método inicial devuelve una lista vacía: no hay recomendaciones fijas ni proveedor preseleccionado.
3. Consulta `GET /api/products` del servicio de comercio y usa el catálogo como lista de candidatos. Pide al modelo IDs ordenados por relevancia a partir del producto actual, la cesta y el historial disponible. Configura proveedor y credenciales solo en el backend.
4. Comprueba que los IDs devueltos existen en el catálogo, elimina duplicados y limita la respuesta a cinco, conservando el orden. Distingue un resultado vacío de un error del proveedor; comprueba en la tienda que ninguno de los dos bloquea la compra.

## API de comercio

| Operación | Método y ruta |
|---|---|
| Listar o crear categorías | `GET` / `POST /api/categories` |
| Consultar, editar o borrar una categoría | `GET` / `PUT` / `DELETE /api/categories/{id}` |
| Listar o crear productos | `GET` / `POST /api/products` (`GET` admite `?categoryId=1`) |
| Consultar, editar o borrar un producto | `GET` / `PUT` / `DELETE /api/products/{id}` |
| Listar o crear pedidos | `GET` / `POST /api/orders` |
| Cambiar el estado de un pedido | `PATCH /api/orders/{id}/status` |

Una categoría requiere `name` y `description`; un producto requiere además `categoryId`, `price`, `icon` y `color` (hexadecimal). No se puede borrar una categoría con productos. Para crear un pedido envía `{"items":[{"productId":1,"quantity":2}]}`: comercio calcula el total y conserva el nombre y precio de cada línea tal como estaban al comprar. Para cambiar el estado, envía `{"status":"SHIPPED"}`; también se admiten `CONFIRMED` y `CANCELLED`.

## Verificación

```sh
mvn verify
cd frontend
npm test -- --watch=false
npm run build
```
