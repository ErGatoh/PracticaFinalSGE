# Adrián · Sprint 2 · Confirmar y servir

En el Sprint 1 los pedidos se confirmaban y servían con un Inventario simulado. En este sprint Ventas consulta CRM al confirmar y registra las salidas de stock en Inventario al servir.

- Al **confirmar**, Ventas comprueba en **CRM** que el cliente siga activo. Si CRM no responde, avisa y el pedido sigue en borrador.
- Al **servir**, Ventas comprueba primero que haya stock de todas las líneas. Si falta, muestra cuánto hay y cuánto se pide, y no toca Inventario. Si hay stock, registra en **Inventario** una salida por línea con el número del pedido (PV-…) y solo entonces lo marca como servido.
- Si Inventario falla **a mitad**, Ventas recuerda qué salidas ya se hicieron. El pedido sigue confirmado y, al volver a servirlo, solo se envían las que faltan, sin duplicar ninguna. Mientras tenga salidas hechas, no se puede cancelar.

Las pruebas `SalidaPedidoServiceTest` y `PedidoServirRestTest` simulan CRM e Inventario, incluidas las caídas y los fallos a mitad. La [guía de Ventas](../ventas-service/README.md#sprint-2--servir-con-inventario) explica cómo activar las consultas reales y repetir las pruebas.

## Pendiente de acordar con Inventario

Los servicios de los otros grupos todavía no están disponibles. Se ha programado según el PDF (págs. 7 y 29) y queda por confirmar con ellos:

1. **Cuerpo de `POST /api/movimientos`.** Ventas envía `{"productoId", "tipo": "SALIDA", "cantidad", "referenciaExterna": "PV-…"}`.
2. **Mensaje del 409.** Ventas extrae «disponible» y «solicitado» de su `message`, como en el ejemplo del PDF. Si no vienen, muestra un mensaje general.
3. **Historial.** Ventas consulta `GET /api/movimientos?productoId=&tipo=SALIDA` y necesita que cada movimiento traiga `referenciaExterna`, `tipo` y `cantidad` para no repetir una salida sin respuesta.
4. **Fallo a mitad.** Proponemos esta recuperación (reintentar solo lo que falta). Si Inventario ofrece una operación por lote que registre todas las líneas o ninguna, sería más sencillo y se cambiaría.
5. **Cómo provocar un fallo a mitad en la demo integrada** (caso `falloParcial` de Postman).

Mientras no se confirmen, las pruebas reales con Inventario quedan pendientes. Todo lo demás se ha probado contra simulaciones que siguen el PDF.
