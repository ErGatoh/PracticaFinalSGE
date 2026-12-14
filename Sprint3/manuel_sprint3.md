# Manuel · Sprint 3 · Facturación y ficha 360

En el escenario final del ERP me tocan tres pasos (PDF, pág. 36):

- **Paso 7.** Facturar y cobrar el pedido servido.
- **Paso 8.** Comprobar que la ficha 360 de CRM muestra el pedido y la factura (I6).
- **Paso 9.** Dar a Marian los datos de la factura para la comisión de RRHH (I9).

## Qué he comprobado

Ensayé los pasos con Ventas en modo REST (`VENTAS_CATALOGO_REST=true`), H2 y CRM, RRHH e Inventario simulados por HTTP. Usé los datos del ensayo de Jorge: 5 monitores MON-024 a 149,90 € más el 21 % de IVA.

- **Factura.** Con el pedido SERVIDO, la web emitió la **F-2026-0001** por **906,90 €** con el NIF y la razón social de CRM. El pedido pasó a FACTURADO.
- **Vista imprimible.** Muestra los datos fiscales guardados, las líneas, los totales y los cobros, sin menú ni botones ([PDF](capturas-manuel/03-factura-imprimible.pdf)).
- **Cobro.** Registré 500 € y después 406,90 €. La factura pasó a **COBRADA** con pendiente 0. Si se intenta cobrar más de lo pendiente, el navegador no deja enviar el formulario y la API respondería 409 con su `message`.
- **Numeración.** Las facturas siguientes fueron F-2026-0002 y F-2026-0003, sin huecos.
- **Ficha 360 (I6).** `GET /api/facturas?clienteId=` y `GET /api/pedidos?clienteId=` devuelven solo los documentos de ese cliente: la factura COBRADA y el pedido FACTURADO.
- **Postman.** [postman-manuel.json](postman-manuel.json) pasa con Newman: **12 peticiones y 29 aserciones**.
- **Pruebas del módulo.** Pasan las **97 pruebas** de `ventas-service` sobre la versión integrada del Sprint 2.
- **Con el Docker de Marian (14 de diciembre).** Con el `docker-compose.yml` del módulo (MySQL, API y web) en modo REST y proveedores simulados, la colección pasa completa, carpeta I9 incluida: **14 peticiones y 32 aserciones**. `ventas-por-comercial` devuelve `[{"comercialId":2,"totalFacturado":906.90}]` y las pantallas de factura funcionan desde la web servida por nginx. Pasan las **102 pruebas** con las estadísticas de Marian.

Capturas para el manual de usuario de Adrián:

1. [Listado de facturas](capturas-manuel/01-listado-facturas.png)
2. [Factura cobrada](capturas-manuel/02-factura-cobrada.png)
3. [Vista imprimible en PDF](capturas-manuel/03-factura-imprimible.pdf)

## Cómo repetirlo

1. Arranca Ventas con `VENTAS_CATALOGO_REST=true` y las URL de los proveedores, como indica [la guía de Ventas](../ventas-service/README.md#sprint-2--facturar-con-crm).
2. Importa [postman-manuel.json](postman-manuel.json). Cambia `pedidoId` por el pedido SERVIDO que entrega Adrián (paso 5), `clienteId` por el cliente creado en CRM (paso 2) y `crmUrl` por la dirección de CRM.
3. Ejecuta **Paso 7 · Facturar y cobrar** y después **Paso 8 · Ficha 360 en CRM (I6)**. En la web, el mismo recorrido es **Facturas → Emitir factura → Ver detalle → Registrar cobro → Imprimir**.
4. Abre la ficha 360 del cliente en la web de CRM y comprueba que aparecen el pedido y la factura.

## Para Marian (I9)

Según el contrato de trabajo, `GET /api/estadisticas/ventas-por-comercial?mes=&anio=` suma el `total` con IVA de las facturas no ANULADAS, por `comercialId` y mes de `fechaEmision`. Todo eso ya se guarda en la tabla `facturas`. El endpoint devolvía 404 durante el primer ensayo y está disponible al incorporar el paquete de Marian.

En el escenario, una sola factura de 906,90 € del comercial en diciembre de 2026 debe dar:

```json
[{ "comercialId": 2, "totalFacturado": 906.90 }]
```

RRHH aplicaría el 2 %: **18,14 €** de comisión. El contrato dice que la base con IVA está **pendiente de ratificar con RRHH**. Si acuerdan la base sin IVA, serían 749,50 € y 14,99 € de comisión.

La carpeta **Datos para I9** de la colección compara el resultado del endpoint con la suma de las facturas. Se activa con `i9Listo=true`.

## Para Jorge y CRM (I6)

- Los dos listados ya filtran por `clienteId`. Jorge es responsable del de pedidos y yo del de facturas.
- **CORS.** Si la ficha 360 llama a Ventas desde el navegador (`crm-web`, puerto 8091), habrá que añadir ese origen a `CORS_ALLOWED_ORIGINS`. Si la llamada la hace `crm-service`, no hace falta.
- **Campos.** La comprobación de integración con CRM real confirmó que `GET /api/clientes/{id}` devuelve `nif` y `razonSocial` con esos nombres.

## Qué necesita todavía los servicios reales

- **Datos fiscales y ficha 360:** comprobados con CRM real y un pedido servido con Inventario simulado. Falta repetir el recorrido con Inventario real.
- **Comisión (paso 9):** se comprobó la respuesta I9 de Ventas. Queda la nómina con RRHH real.
- **Prueba final:** el `docker-compose.yml` global del comité en `erp-integracion`, que aún no está publicado.

## Guía para la defensa

| Pregunta | Dónde está |
|---|---|
| Reglas de la factura: cobros, COBRADA, anular, VENCIDA calculada | [Factura.java](../ventas-service/src/main/java/es/erpmeseta/ventas/model/Factura.java) |
| Emisión en una sola transacción | `emitir` en [FacturaService.java](../ventas-service/src/main/java/es/erpmeseta/ventas/service/FacturaService.java) |
| Numeración sin huecos | [NumeracionVenta.java](../ventas-service/src/main/java/es/erpmeseta/ventas/service/NumeracionVenta.java) y la tabla `contadores_numeracion` con bloqueo |
| Datos fiscales de CRM (I1) | `buscar` en [CatalogoVentasRest.java](../ventas-service/src/main/java/es/erpmeseta/ventas/client/CatalogoVentasRest.java) |
| Errores 400, 404, 409 y 503 con `message` | [GlobalExceptionHandler.java](../ventas-service/src/main/java/es/erpmeseta/ventas/exception/GlobalExceptionHandler.java) |
| Web: listado, detalle, cobros e impresión | [facturas.js](../ventas-web/js/facturas.js), [factura-detalle.js](../ventas-web/js/factura-detalle.js) y `@media print` en [facturas.css](../ventas-web/css/facturas.css) |
| Pruebas | [FacturaTest](../ventas-service/src/test/java/es/erpmeseta/ventas/model/FacturaTest.java), [FacturaApiTest](../ventas-service/src/test/java/es/erpmeseta/ventas/controller/FacturaApiTest.java) y [FacturaIntegracionRestTest](../ventas-service/src/test/java/es/erpmeseta/ventas/controller/FacturaIntegracionRestTest.java) |

**Emitir paso a paso:**

1. Bloquear el pedido y exigir que esté SERVIDO.
2. Pedir los datos fiscales a CRM.
3. Reservar el número F.
4. Guardar la factura con el NIF y la razón social.
5. Marcar el pedido FACTURADO.

Si algo falla, la transacción se deshace entera: no queda factura, no se gasta número y el pedido sigue SERVIDO. Se consulta CRM antes de reservar el número para no dejar huecos si CRM no responde.

Se utilizó Claude (Claude Code) como apoyo para ensayar los pasos 7 y 8, preparar la colección y las capturas y redactar esta guía.
