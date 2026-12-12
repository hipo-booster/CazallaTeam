# Contrato de recomendaciones

`POST /api/recommendations` · `Content-Type: application/json`

Consulta desde el detalle de producto:

```json
{
  "context": "PRODUCT_DETAIL",
  "productId": 1,
  "cartItems": [],
  "purchaseHistory": []
}
```

Consulta desde el carrito (sin `productId`):

```json
{
  "context": "CART",
  "cartItems": [{"productId": 2, "quantity": 1}],
  "purchaseHistory": [{"items": [{"productId": 3, "quantity": 2}]}]
}
```

Las listas son obligatorias y pueden estar vacías, salvo `items` dentro de una compra. Los IDs y las cantidades son enteros positivos. Una petición inválida recibe `400`. No se envían datos personales ni de pago.

La respuesta es `200 OK` con hasta cinco IDs distintos del catálogo, en orden de relevancia. Por ejemplo: `{"productIds":[4,5]}`. La tienda resuelve los IDs con el catálogo, ignora los que no existen y no muestra más de cinco. Un fallo del servicio no bloquea la compra.

Una respuesta válida sin candidatos devuelve `200` con `{"productIds":[]}`.

## Errores del recomendador incluido

La implementación de `recommendation-service` devuelve JSON con `code` y `message`:

| HTTP | `code` | Situación |
|---|---|---|
| `400` | `INVALID_REQUEST` | JSON o campos inválidos, también en listas anidadas |
| `502` | `CATALOG_ERROR` | Fallo HTTP, de conexión o de interpretación del catálogo |
| `502` | `PROVIDER_ERROR` | Fallo HTTP o de conexión con OpenAI |
| `502` | `INVALID_MODEL_RESPONSE` | Respuesta del modelo mal formada, truncada o con IDs no enteros |

Por ejemplo: `{"code":"PROVIDER_ERROR","message":"Upstream returned HTTP 429"}`.
Los errores no contienen el cuerpo de respuesta del proveedor ni credenciales.
Los campos adicionales de entrada se ignoran; no se envían al modelo.
