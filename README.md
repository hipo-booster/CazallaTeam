# amazoff · Workshop de integración con un LLM

amazoff es una tienda ficticia para practicar cómo integrar recomendaciones con un LLM. El taller proporciona el frontend y el servicio de comercio; cada participante crea su propio recomendador.

## Instalación

Necesitas Java **17**, Maven **3.6.3+**, Node.js **22.12+** dentro de la rama 22 y npm **11**. Comprueba con `mvn -version` que Maven también usa Java 17.

Desde la raíz:

```sh
cp .env.example .env
mvn -pl commerce-service verify
cd frontend
npm ci
```

## Arranque local

En una terminal, desde la raíz, arranca la API de comercio:

```sh
java -jar commerce-service/target/commerce-service-1.0.0-SNAPSHOT.jar
```

En otra terminal, desde la raíz, arranca el frontend:

```sh
cd frontend
npm start
```

Abre <http://localhost:4200>. La API de comercio escucha en <http://localhost:8080>. Puedes usar la tienda sin el recomendador; cuando tengas el tuyo, arráncalo por separado.

## Configurar la URL del recomendador

En el archivo `.env` de la raíz, indica la **URL completa** de tu endpoint, incluida la ruta:

```dotenv
RECOMMENDATIONS_URL=http://localhost:9090/taller/api/recommendations
```

Reinicia `npm start` para que el proxy de desarrollo lea el cambio. Las variables del shell tienen prioridad sobre `.env`. Si sirves el frontend como archivos estáticos, configura el reenvío de `/api/recommendations` en el servidor web; el proxy de desarrollo no se incluye en el build.

## Ejercicio: añadir recomendaciones con un LLM

1. Revisa el [contrato HTTP](docs/recommendations.md). Abre la ficha de un producto o la cesta y observa en la pestaña Red del navegador qué contexto recibe el endpoint. Completa una compra de prueba para ver cómo cambia el historial.
2. Crea un servicio con el lenguaje y el framework que prefieras. Implementa un endpoint `POST` que valide la petición y responda según el contrato. Arráncalo y configura su URL en el frontend.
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

