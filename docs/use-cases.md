# Casos de uso, historias de usuario y criterios de aceptacion

## Alcance y fuentes

Este documento reorganiza exclusivamente lo descrito en el
[ejercicio del README](../README.md#ejercicio-añadir-recomendaciones-con-un-llm),
los [requisitos](requirements.md) y el
[contrato HTTP](recommendations.md). Las historias expresan esos comportamientos
desde la perspectiva del comprador o del participante del taller; no incorporan
funcionalidades adicionales.

## CU-01. Consultar recomendaciones desde el detalle de un producto

**Actor:** comprador.

**Historia de usuario:** Como comprador, quiero recibir recomendaciones basadas
en el producto que estoy consultando, mi cesta y el historial disponible.

**Caso de uso:** El comprador abre la ficha de un producto. El frontend envia una
peticion de recomendaciones con el contexto del detalle y resuelve los IDs de la
respuesta con el catalogo.

**Criterios de aceptacion:**

- La peticion utiliza `POST /api/recommendations` con
  `Content-Type: application/json` y `context: "PRODUCT_DETAIL"`.
- Incluye `productId`, `cartItems` y `purchaseHistory`.
- `cartItems` y `purchaseHistory` pueden estar vacios.
- Una respuesta satisfactoria utiliza `200 OK` y la propiedad `productIds`.
- La tienda ignora los IDs inexistentes y no muestra mas de cinco recomendaciones.

**Fuentes:** [Contrato HTTP](recommendations.md) y [ejercicio](../README.md).

## CU-02. Consultar recomendaciones desde la cesta

**Actor:** comprador.

**Historia de usuario:** Como comprador, quiero recibir recomendaciones a partir
de mi cesta y del historial disponible.

**Caso de uso:** El comprador abre la cesta. El frontend solicita recomendaciones
con los productos de la cesta y el historial disponible.

**Criterios de aceptacion:**

- La peticion utiliza `POST /api/recommendations` con
  `Content-Type: application/json` y `context: "CART"`.
- Incluye `cartItems` y `purchaseHistory`, pero no `productId` en el nivel raiz.
- Cada elemento de la cesta contiene `productId` y `quantity`.
- Cada compra del historial contiene `items`, con `productId` y `quantity`
  en sus elementos.
- Tras completar una compra de prueba, se observa el cambio del historial enviado
  en las peticiones de recomendaciones.

**Fuentes:** [Contrato HTTP](recommendations.md) y [ejercicio](../README.md).

## CU-03. Validar las peticiones de recomendaciones

**Actor:** participante del taller, como implementador del servicio.

**Historia de usuario:** Como participante, quiero validar las peticiones para
que el servicio cumpla el contrato HTTP.

**Caso de uso:** El servicio recibe una peticion y comprueba los datos requeridos
por el contrato.

**Criterios de aceptacion:**

- Las listas `cartItems` y `purchaseHistory` son obligatorias y admiten estar vacias.
- La lista `items` de cada compra del historial es obligatoria y no admite estar vacia.
- Los IDs y las cantidades son enteros positivos.
- Las peticiones invalidas reciben `400`.
- Las peticiones no incluyen datos personales ni de pago.

**Fuente:** [Contrato HTTP](recommendations.md).

## CU-04. Generar y depurar recomendaciones con un LLM

**Actor:** participante del taller, como implementador del servicio.

**Historia de usuario:** Como participante, quiero usar el catalogo y el contexto
disponible para obtener del LLM IDs ordenados por relevancia.

**Caso de uso:** El servicio consulta el catalogo, solicita recomendaciones al
modelo y comprueba los IDs antes de responder.

**Criterios de aceptacion:**

- El catalogo de candidatos procede de `GET /api/products` del servicio de comercio.
- La solicitud al modelo utiliza el producto actual, la cesta y el historial
  disponibles segun el contexto.
- El servicio comprueba que los IDs propuestos existen en el catalogo.
- Elimina duplicados y limita el resultado a cinco IDs, conservando el orden.
- La respuesta satisfactoria es `200 OK` con `{"productIds":[...]}`.
- El proveedor y sus credenciales se configuran solo en el backend.

**Fuente:** [Ejercicio](../README.md).

## CU-05. Continuar la compra sin candidatos

**Actor:** comprador.

**Historia de usuario:** Como comprador, quiero poder completar la compra aunque
no haya recomendaciones disponibles.

**Caso de uso:** La consulta no obtiene candidatos y la tienda permite continuar
con la compra.

**Criterios de aceptacion:**

- Una respuesta valida sin candidatos devuelve `200 OK` con `{"productIds":[]}`.
- Se comprueba en la tienda que este resultado no bloquea la compra.

**Fuentes:** [Contrato HTTP](recommendations.md) y [ejercicio](../README.md).

## CU-06. Continuar la compra ante un fallo del recomendador

**Actor:** comprador.

**Historia de usuario:** Como comprador, quiero poder completar la compra aunque
falle el servicio de recomendaciones.

**Caso de uso:** El recomendador o su proveedor falla y la tienda permite continuar
con la compra.

**Criterios de aceptacion:**

- Se distingue un error del proveedor de una respuesta valida sin candidatos.
- Se comprueba en la tienda que el fallo no bloquea la compra.
- La tienda puede utilizarse sin el recomendador.

**Fuentes:** [Ejercicio y arranque local](../README.md) y
[contrato HTTP](recommendations.md).

## CU-07. Conectar el recomendador al frontend

**Actor:** participante del taller.

**Historia de usuario:** Como participante, quiero configurar la URL de mi servicio
para que el frontend le envie las peticiones de recomendaciones.

**Caso de uso:** El participante arranca su servicio por separado y configura el
reenvio de las peticiones del frontend.

**Criterios de aceptacion:**

- `RECOMMENDATIONS_URL` contiene la URL completa del endpoint, incluida su ruta.
- En desarrollo, se configura en `.env` de la raiz y se reinicia `npm start`
  para aplicar el cambio; las variables del shell tienen prioridad sobre `.env`.
- Se inspeccionan en la pestana Red las peticiones desde la ficha y la cesta.
- Si el frontend se sirve como archivos estaticos, el servidor web configura el
  reenvio de `/api/recommendations`; el build no incluye el proxy de desarrollo.

**Fuente:** [Configuracion y ejercicio](../README.md).

## Aspectos no especificados por las fuentes

No se establecen un proveedor o modelo concreto, un algoritmo o umbral medible de
relevancia, tiempos de respuesta, reintentos ni un codigo HTTP o cuerpo de error
concreto para los fallos del proveedor. No se fijan criterios adicionales para
estos aspectos.
