# Contexto del Sprint 2 · Pedidos

El 4 de diciembre de 2026, Jorge confirmó que [el OpenAPI actual de Ventas](../docs/openapi.yaml) es la referencia de trabajo hasta que indique un cambio. Esta decisión sirve para continuar el desarrollo local. La aprobación de cambios compartidos sigue el procedimiento de H1 descrito en el [reparto del sprint](Reparto_Sprint_2_Ventas.txt).

## Qué depende del contrato

- La ruta `GET /api/pedidos/productos/{productoId}/precio` sirve al [formulario de pedidos](../ventas-web/js/pedido-formulario.js). Si cambia la ruta, el JSON de precio e IVA o sus errores, revisar juntos el controlador, el DTO de respuesta, el formulario, las pruebas de integración y la [colección Postman](../docs/postman.json).
- El alta y la edición usan las respuestas de CRM, Inventario y RRHH a través del [cliente REST de Ventas](../ventas-service/src/main/java/es/erpmeseta/ventas/client/CatalogoVentasRest.java). El campo `rol` de RRHH es provisional. Cuando el equipo tenga los contratos definitivos, contrastar rutas, campos y errores con el cliente, sus pruebas y las respuestas simuladas.

El 10 de diciembre de 2026, Jorge confirmó que Ventas (G3) e Inventario (G2) dieron el visto bueno al [contrato I2 del PR #24](https://github.com/maanu-7/erp-inventario/pull/24). La lectura de producto conserva sus campos. Para servir, Ventas identifica cada salida por pedido y línea y usa esa misma pareja si tiene que repetir la petición. El [apartado de Inventario de la guía de Ventas](../ventas-service/README.md#sprint-2--servir-con-inventario) describe el flujo y las pruebas con simulaciones.

El 13 de diciembre de 2026 se comprobó que `develop` de Inventario (`3db0842`) contiene el mismo OpenAPI que el PR #24 (`776c218`). Las rutas de productos y movimientos de ese contrato se probaron en Ventas con respuestas simuladas.

La integración local añade el cuadro de mando, I9 y Docker de Marian al trabajo de Pedidos, Inventario y Facturación. Con CRM del Grupo 1 se comprobaron I1 y la ficha 360 (I6) sobre MySQL, con RRHH e Inventario simulados. I9 devuelve el total facturado con IVA según el contrato de trabajo. La base de las comisiones sigue pendiente de ratificar con RRHH. El [ensayo de Manuel](../Sprint3/manuel_sprint3.md) enlaza los casos de facturación y sus capturas.

El 13 de diciembre de 2026, Jorge indicó que Ventas debe comprobarse con los contratos disponibles mientras los demás módulos sigan en desarrollo. Se validaron 39 respuestas HTTP de las 18 operaciones del OpenAPI de Ventas en una instancia sobre MySQL. Se corrigieron los errores por parámetros obligatorios ausentes en I9 y por filtros de fecha inválidos al exportar CSV. El OpenAPI de trabajo se conservó como referencia.
