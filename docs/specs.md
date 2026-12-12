# Especificacion para implementar el recomendador

## 1. Objetivo y fuentes

Implementar el servicio de recomendaciones del ejercicio sin ampliar su alcance
ni sustituir los componentes de tienda ya proporcionados.

Fuentes funcionales:

- [Ejercicio y configuracion](../README.md).
- [Requisitos](requirements.md).
- [Casos de uso e historias de usuario](use-cases.md).
- [Contrato HTTP](recommendations.md), referencia para las peticiones y respuestas.

Esta especificacion concreta el flujo y las comprobaciones derivados de esas
fuentes. Las decisiones que no constan en ellas se indican como pendientes; no
se presentan como requisitos nuevos.

## 2. Base existente y alcance del codigo

El repositorio contiene [recommendation-service](../recommendation-service/), con
un [proyecto Maven](../recommendation-service/pom.xml) que declara Java 17 y
Spring Boot 4.2.0. La implementacion conserva esa base e incorpora Spring MVC y
validacion. No es una tecnologia exigida por el ejercicio. Se ha verificado con
el wrapper Maven la compilacion con `release 17`, las pruebas HTTP y el
empaquetado; el entorno disponible utiliza JDK 21, no un runtime Java 17.

El codigo necesario debe cubrir estas responsabilidades, sin exigir una clase o
capa independiente para cada una:

1. Recepcion HTTP y validacion del contrato.
2. Consulta del catalogo de comercio.
3. Invocacion del LLM con catalogo y contexto.
4. Lectura y comprobacion de los IDs propuestos.
5. Filtrado, deduplicacion, limite y respuesta HTTP.
6. Tratamiento explicito de errores, diferenciado de un resultado vacio valido.

Reutilizar las convenciones y el codigo existentes. No rehacer el frontend, el
servicio de comercio ni la gestion de pedidos para implementar el recomendador.

## 3. Contrato de entrada

Endpoint que utiliza el frontend: `POST /api/recommendations`.
Tipo de contenido: `application/json`.

La ruta real del servicio puede incluir un prefijo si la URL completa configurada
en `RECOMMENDATIONS_URL` lo incluye.

| Campo | Tipo y restricciones |
|---|---|
| `context` | `PRODUCT_DETAIL` o `CART` |
| `productId` | Entero positivo, requerido en `PRODUCT_DETAIL`; ausente en la peticion de `CART` |
| `cartItems` | Lista obligatoria, puede estar vacia |
| `cartItems[].productId` | Entero positivo |
| `cartItems[].quantity` | Entero positivo |
| `purchaseHistory` | Lista obligatoria, puede estar vacia |
| `purchaseHistory[].items` | Lista obligatoria y no vacia |
| `purchaseHistory[].items[].productId` | Entero positivo |
| `purchaseHistory[].items[].quantity` | Entero positivo |

Aplicar la validacion tambien a los elementos anidados. Una lista obligatoria
ausente o un valor que no cumpla el tipo requerido no constituye una lista vacia
valida. Una peticion invalida debe recibir `400`.

Las peticiones no incluyen datos personales ni de pago. El contrato no define
una politica general sobre campos adicionales; no introducir reglas nuevas de
rechazo de esos campos sin decidirlas expresamente.

Los ejemplos completos de ambos contextos estan en el
[contrato HTTP](recommendations.md).

## 4. Flujo de procesamiento

1. Recibir y validar la peticion.
2. Obtener el catalogo mediante `GET /api/products` de comercio. La API local de
   comercio esta disponible en `http://localhost:8080`.
3. Proporcionar al LLM el catalogo como lista de candidatos y el contexto
   disponible: producto actual cuando corresponda, cesta e historial.
4. Solicitar IDs ordenados por relevancia y leer la respuesta del proveedor.
5. Recorrer los IDs propuestos en su orden original:
   - Descartar los que no existan en el catalogo.
   - Conservar solo la primera aparicion de cada ID.
   - Conservar como maximo cinco IDs validos y distintos.
6. Devolver el resultado con el formato de salida definido a continuacion.

El limite se aplica al resultado valido y sin duplicados, no a los primeros cinco
elementos sin depurar. No se especifica excluir el producto actual, los productos
de la cesta o los ya comprados; no introducir esas exclusiones como requisitos.

La forma del catalogo debe obtenerse del servicio de comercio existente antes de
definir su representacion en codigo. Estas fuentes no fijan el formato de salida
del proveedor del LLM ni la libreria para invocarlo.

## 5. Respuestas y errores

| Situacion | Resultado requerido |
|---|---|
| Recomendaciones validas | `200 OK` con `{"productIds":[4,5]}`, usando IDs reales del catalogo |
| Resultado valido sin candidatos | `200 OK` con `{"productIds":[]}` |
| Peticion invalida | `400`; las fuentes no fijan el cuerpo del error |
| Fallo del proveedor | `502` con `code: "PROVIDER_ERROR"` y `message`, diferenciado del vacio valido |

Los IDs del ejemplo son ilustrativos, no productos cuya existencia se garantice.
La respuesta satisfactoria contiene una lista de hasta cinco IDs distintos del
catalogo, en orden de relevancia.

No ocultar fallos del proveedor devolviendo `200` con una lista vacia. La politica
concretada para esta implementacion devuelve `502` y un objeto con `code` y
`message`: `CATALOG_ERROR` para fallos de consulta o interpretacion del catalogo,
`PROVIDER_ERROR` para fallos HTTP o de conexion con OpenAI e
`INVALID_MODEL_RESPONSE` para respuestas del modelo no interpretables o truncadas.
La entrada invalida devuelve `400` con `code: "INVALID_REQUEST"` y `message`.

La tienda ya resuelve los IDs con su catalogo, ignora IDs inexistentes y limita la
visualizacion a cinco. Esa proteccion no sustituye la depuracion del backend.
Ni el resultado vacio ni un fallo del recomendador deben impedir la compra.

## 6. Configuracion e integracion

- Configurar proveedor, modelo y credenciales solo en el backend; no incorporar
  credenciales al codigo ni al frontend.
- Arrancar el recomendador por separado de comercio y del frontend.
- Configurar la URL completa del endpoint en `RECOMMENDATIONS_URL` del archivo
  `.env` de la raiz y reiniciar `npm start`.
- Las variables del shell tienen prioridad sobre `.env`.
- [.env.example](../.env.example) contiene como ejemplo
  `http://localhost:8081/api/recommendations`. Ese valor no impone el puerto del
  servicio; el puerto de escucha y la URL configurada deben coincidir.
- Si se sirve el frontend como archivos estaticos, configurar el reenvio de
  `/api/recommendations` en el servidor web, no en el build del frontend.

## 7. Verificacion y trazabilidad

Implementar pruebas focalizadas con las herramientas del servicio. Usar un
catalogo y una respuesta del modelo controlados para verificar el filtrado sin
depender de resultados variables del proveedor. Esto no sustituye la comprobacion
manual de la integracion real con el LLM y la tienda.

| ID | Comprobacion | Resultado esperado | Casos de uso |
|---|---|---|---|
| V-01 | Peticion valida de detalle, con cesta e historial vacios | Aceptada; respuesta satisfactoria segun contrato | CU-01, CU-03 |
| V-02 | Peticion valida de cesta sin `productId` raiz, con elementos e historial | Aceptada; contexto disponible para el recomendador | CU-02, CU-03 |
| V-03 | Cesta e historial vacios en contexto `CART` | No rechazada por tener listas vacias | CU-02, CU-03 |
| V-04 | Falta una lista obligatoria, incluida `items` de una compra | `400` | CU-03 |
| V-05 | IDs o cantidades cero, negativos o no enteros, tambien en listas anidadas | `400` | CU-03 |
| V-06 | Una compra contiene `items: []` | `400` | CU-03 |
| V-07 | Contexto no admitido o detalle sin `productId` | `400` | CU-01, CU-03 |
| V-08 | El modelo propone IDs inexistentes, duplicados y mas de cinco candidatos validos | Solo los primeros cinco IDs validos distintos, en su orden original | CU-04 |
| V-09 | Resultado valido sin IDs utilizables del catalogo | `200` con `{"productIds":[]}` | CU-04, CU-05 |
| V-10 | Fallo del proveedor | Error distinguible de V-09 | CU-06 |
| V-11 | Inspeccion de Red en ficha y cesta con el recomendador configurado | Peticiones con los campos y contextos documentados | CU-01, CU-02, CU-07 |
| V-12 | Completar compra de prueba y consultar recomendaciones de nuevo | Se observa el cambio del historial enviado | CU-02 |
| V-13 | Completar compra con resultado vacio, con fallo y sin recomendador | La compra no queda bloqueada | CU-05, CU-06 |

## 8. Decisiones concretadas para la implementacion

Las siguientes decisiones se concretaron al implementar, sin cambiar los
requisitos funcionales originales:

- OpenAI remoto, con autorizacion para enviar el catalogo y contexto del ejercicio
  sin datos personales ni de pago; autenticacion Bearer con `LLM_API_KEY`.
- Modelo solicitado por el usuario: `gpt-6-luna`, configurable con `LLM_MODEL`.
  Su disponibilidad en la API no esta verificada; no confundir nombres de modelos
  de Copilot con IDs disponibles en una cuenta de OpenAI.
- Chat Completions con `response_format: json_object`; el contenido solicitado es
  `{"productIds":[1,2]}`. Se comprueban el final completo de la respuesta, su JSON,
  la lista y el tipo entero de cada ID antes de depurarla.
- Variables de entorno backend `COMMERCE_BASE_URL` (por defecto
  `http://localhost:8080`), `LLM_BASE_URL` (por defecto
  `https://api.openai.com/v1`), `LLM_MODEL` y `LLM_API_KEY` obligatoria.
- Puerto predeterminado `8081`, configurable con `SERVER_PORT`, y ruta
  `/api/recommendations`.
- Errores `400`/`502` y cuerpos definidos en la seccion 5 y el contrato HTTP.

Los comandos reales de compilacion, configuracion y arranque estan en el
[README](../README.md#recomendador-incluido-openai). El backend no carga el `.env`
de la raiz; sus variables se configuran en el proceso backend.

No hay requisitos documentados sobre tiempos de respuesta, reintentos, cache,
persistencia del recomendador o umbrales medibles de relevancia.

## 9. Condicion de finalizacion de la implementacion

El ejercicio estara completado cuando el servicio invoque realmente un LLM,
cumpla el contrato, supere las comprobaciones anteriores y permita verificar los
dos contextos y la continuidad de compra en la tienda. La documentacion de
arranque debera recoger los comandos y la configuracion reales elegidos, sin
publicar credenciales.

La implementacion incluye pruebas HTTP con catalogo y proveedor controlados.
La verificacion automatizada no acredita una llamada real a OpenAI ni las
comprobaciones manuales V-11 a V-13; estas requieren credenciales y la tienda
en ejecucion.
