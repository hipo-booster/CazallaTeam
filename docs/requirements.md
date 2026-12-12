# Requisitos del ejercicio: recomendaciones con un LLM

## Objetivo y alcance

Crear un servicio de recomendaciones integrado con la tienda amazoff. El frontend y
el servicio de comercio ya se proporcionan; el lenguaje, el framework y el proveedor
del LLM son de libre eleccion.

## Entorno de trabajo

- Java 17 y Maven 3.6.3 o superior, con Maven configurado para usar Java 17.
- Node.js 22.12 o superior dentro de la rama 22 y npm 11.
- API de comercio disponible localmente en `http://localhost:8080`.
- Frontend disponible localmente en `http://localhost:4200`.
- Servicio recomendador arrancado por separado.

La instalacion y el arranque de los componentes proporcionados se describen en el
[README](../README.md).

## Requisitos funcionales

1. Implementar un endpoint HTTP `POST` que reciba y valide JSON segun el
   [contrato de recomendaciones](recommendations.md).
2. Admitir los contextos `PRODUCT_DETAIL` y `CART`:
   - En el detalle, recibir el `productId` del producto actual.
   - En el carrito, recibir la peticion sin `productId`.
   - En ambos casos, recibir `cartItems` y `purchaseHistory`, aunque esten vacios.
3. Validar que los IDs y las cantidades sean enteros positivos y que cada compra
   del historial contenga una lista `items` no vacia. Responder con `400` ante una
   peticion invalida.
4. Consultar `GET /api/products` del servicio de comercio para obtener el catalogo
   de candidatos.
5. Usar un LLM para seleccionar IDs ordenados por relevancia a partir del producto
   actual, la cesta y el historial disponibles.
6. Comprobar los IDs propuestos contra el catalogo, eliminar duplicados y limitar
   el resultado a cinco IDs, conservando el orden de relevancia.
7. Responder con `200 OK` y un objeto JSON con la propiedad `productIds`, por
   ejemplo:

   ```json
   {"productIds": [4, 5]}
   ```

8. Si no hay candidatos, responder con `200 OK` y `{"productIds":[]}`.
9. Distinguir un resultado vacio valido de un error del proveedor: no presentar
   este ultimo como una respuesta satisfactoria sin recomendaciones. El contrato
   no fija un codigo HTTP concreto para los errores del proveedor.

## Integracion y seguridad

- Configurar el proveedor y sus credenciales exclusivamente en el backend.
- No enviar datos personales ni de pago en las peticiones de recomendaciones.
- Configurar `RECOMMENDATIONS_URL` en el archivo `.env` de la raiz con la URL
  completa del endpoint, incluida su ruta. Por ejemplo:

  ```dotenv
  RECOMMENDATIONS_URL=http://localhost:9090/taller/api/recommendations
  ```

- Reiniciar `npm start` tras cambiar la URL. Las variables del shell tienen
  prioridad sobre `.env`.
- El frontend utiliza `/api/recommendations`; el proxy de desarrollo reenvia la
  peticion a la URL configurada. Si se sirve el frontend como archivos estaticos,
  configurar ese reenvio en el servidor web.
- Ni la ausencia de recomendaciones ni un fallo del recomendador deben bloquear
  la compra.

## Criterios de aceptacion

- Inspeccionar en la pestana Red del navegador las peticiones enviadas desde una
  ficha de producto y desde la cesta, y comprobar que respetan el contrato.
- Completar una compra de prueba y observar como cambia el historial enviado.
- Verificar una peticion valida de cada contexto y el rechazo con `400` de
  peticiones invalidas, incluidas listas obligatorias ausentes, IDs o cantidades
  no positivos y compras con `items` vacio.
- Comprobar que la respuesta contiene como maximo cinco IDs existentes y sin
  duplicados, manteniendo el orden de relevancia.
- Comprobar por separado un resultado vacio valido y un fallo del proveedor,
  verificando en ambos casos que la tienda permite completar la compra.
