# Adrián · Sprint 2 · Confirmar y servir

En el Sprint 1 los pedidos se confirmaban y servían con un Inventario simulado. En este sprint Ventas consulta CRM al confirmar y registra las salidas de stock en Inventario al servir.

- Al **confirmar**, Ventas comprueba en **CRM** que el cliente siga activo. Si CRM no responde, avisa y el pedido sigue en borrador.
- Al **servir**, Ventas comprueba primero que haya stock de todas las líneas. Si falta, muestra cuánto hay y cuánto se pide, y no toca Inventario. Si hay stock, registra en **Inventario** una salida por línea con el número del pedido (PV-…) y solo entonces lo marca como servido.
- Si Inventario falla **a mitad**, Ventas recuerda qué salidas ya se hicieron. El pedido sigue confirmado y, al volver a servirlo, solo se envían las que faltan, sin duplicar ninguna. Mientras tenga salidas hechas, no se puede cancelar.

Las pruebas `SalidaPedidoServiceTest` y `PedidoServirRestTest` simulan CRM e Inventario, incluidas las caídas y los fallos a mitad. La [guía de Ventas](../ventas-service/README.md#sprint-2--servir-con-inventario) explica cómo activar las consultas reales y repetir las pruebas.

## Acuerdo con Inventario

El [PR #24 de Inventario](https://github.com/maanu-7/erp-inventario/pull/24) recoge lo acordado por los grupos 2 y 3. Ventas envía una salida con origen `VENTA`, un motivo, el número del pedido y una referencia fija por línea. Si el primer intento se queda sin respuesta, Ventas consulta el historial por las dos referencias. Inventario devuelve 201 si el reintento registra la salida y 200 si ya estaba registrada, incluso si se agotó el stock.

Con los proveedores simulados, las pruebas comprueban que un producto inactivo muestra su propio mensaje y que una salida recuperada se descuenta una sola vez.
