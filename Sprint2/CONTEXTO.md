# Contexto del Sprint 2 · Pedidos

El 4 de diciembre de 2026, Jorge confirmó que [el OpenAPI actual de Ventas](../docs/openapi.yaml) es la referencia de trabajo hasta que indique un cambio. Esta decisión sirve para continuar el desarrollo local. La aprobación de cambios compartidos sigue el procedimiento de H1 descrito en el [reparto del sprint](Reparto_Sprint_2_Ventas.txt).

## Qué depende del contrato

- La ruta `GET /api/pedidos/productos/{productoId}/precio` sirve al [formulario de pedidos](../ventas-web/js/pedido-formulario.js). Si cambia la ruta, el JSON de precio e IVA o sus errores, revisar juntos el controlador, el DTO de respuesta, el formulario, las pruebas de integración y la [colección Postman](../docs/postman.json).
- El alta y la edición usan las respuestas de CRM, Inventario y RRHH a través del [cliente REST de Ventas](../ventas-service/src/main/java/es/erpmeseta/ventas/client/CatalogoVentasRest.java). El campo `rol` de RRHH es provisional. Cuando el equipo tenga los contratos definitivos, contrastar rutas, campos y errores con el cliente, sus pruebas y las respuestas simuladas.

El 10 de diciembre de 2026, Jorge confirmó que Ventas (G3) e Inventario (G2) dieron el visto bueno al [contrato I2 del PR #24](https://github.com/maanu-7/erp-inventario/pull/24). La lectura de producto conserva sus campos. Para servir, Ventas identifica cada salida por pedido y línea y usa esa misma pareja si tiene que repetir la petición. El [apartado de Inventario de la guía de Ventas](../ventas-service/README.md#sprint-2--servir-con-inventario) describe el flujo y las pruebas con simulaciones.
