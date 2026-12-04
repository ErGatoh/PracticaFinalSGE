# Jorge · Sprint 2 · Pedidos

En el Sprint 1 ya se podían crear y editar pedidos con datos de ejemplo. En este sprint he preparado Ventas para consultar a CRM, RRHH e Inventario al usar ese mismo formulario.

- Ventas comprueba en **CRM** que el cliente esté activo y en **RRHH** que el empleado tenga el rol de comercial.
- **Inventario** proporciona la descripción, el precio y el IVA del producto. El formulario usa el precio actual para estimar el importe. Al guardar, Ventas calcula el total definitivo y guarda el precio en el pedido para que se conserve aunque cambie el catálogo.
- Si un dato es incorrecto o uno de los servicios deja de responder, el formulario muestra un mensaje con el motivo.

En Eclipse pasaron las **8 pruebas de integración** con respuestas simuladas de los otros módulos. En la [guía de Ventas](../ventas-service/README.md#sprint-2--pedidos-por-rest) está explicado cómo activar las consultas y repetir las pruebas.
