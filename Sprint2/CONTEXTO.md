# Contexto del Sprint 2 · Pedidos

El 4 de diciembre de 2026, Jorge confirmó que [el OpenAPI actual de Ventas](../docs/openapi.yaml) es la referencia de trabajo hasta que indique un cambio. Esta decisión sirve para continuar el desarrollo local. La aprobación de cambios compartidos sigue el procedimiento de H1 descrito en el [reparto del sprint](Reparto_Sprint_2_Ventas.txt).

## Qué depende del contrato

- La ruta `GET /api/pedidos/productos/{productoId}/precio` sirve al [formulario de pedidos](../ventas-web/js/pedido-formulario.js). Si cambia la ruta, el JSON de precio e IVA o sus errores, revisar juntos el controlador, el DTO de respuesta, el formulario, las pruebas de integración y la [colección Postman](../docs/postman.json).
- El alta y la edición usan las respuestas de CRM, Inventario y RRHH a través del [cliente REST de Ventas](../ventas-service/src/main/java/es/erpmeseta/ventas/client/CatalogoVentasRest.java). El campo `rol` de RRHH es provisional. Cuando el equipo tenga los contratos definitivos, contrastar rutas, campos y errores con el cliente, sus pruebas y las respuestas simuladas.

Jorge confirmó que los servicios de los otros grupos todavía no están disponibles para esta verificación. La [guía de Ventas](../ventas-service/README.md#sprint-2--pedidos-por-rest) explica cómo activar el modo REST para probarlos cuando estén disponibles.
