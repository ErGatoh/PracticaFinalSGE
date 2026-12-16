# Adrián · Sprint 3 · Estados, stock y pruebas del escenario

En el escenario final del ERP me tocan tres pasos (PDF, págs. 35–36):

- **Paso 4.** Intentar servir 10 unidades más de las que hay: Ventas responde con un mensaje claro de stock insuficiente (409).
- **Paso 5.** Confirmar y servir el pedido correcto: Inventario muestra la SALIDA con referencia `PV-…` y el producto en alertas.
- **Paso 6.** Con Compras, comprobar la reposición: Inventario muestra la ENTRADA con referencia `PC-…` y el stock se recupera. Después, el pedido SERVIDO pasa a Manuel (paso 7).

## Qué cubre la colección

[postman-adrian.json](postman-adrian.json) tiene una carpeta por paso: **19 peticiones y 40 aserciones**.

- **Paso 4.** Lee el stock de MON-024 en Inventario y crea un pedido de prueba con 10 unidades más. Lo confirma e intenta servirlo. Comprueba el 409 con el formato común de error y que el mensaje indica disponible y solicitado. Después comprueba que el pedido sigue CONFIRMADO, que Inventario no ha registrado ninguna SALIDA y que el stock no ha cambiado. Al final cancela el pedido de prueba para que no cuente como pendiente.
- **Paso 5.** Toma el pedido de cinco MON-024 del paso 3 de Jorge, lo confirma y lo sirve. Comprueba en Inventario una SALIDA de VENTA con la referencia `PV` del pedido y que el stock baja en cinco unidades. Con el stock de los datos semilla (6, mínimo 5) quedan 1 unidad, así que el producto debe aparecer en `GET /api/productos/bajo-minimo`. También comprueba que un pedido servido ya no se puede cancelar.
- **Paso 6.** Se ejecuta cuando Compras ha aprobado y recibido la reposición en su web. Comprueba una ENTRADA de COMPRA con referencia `PC-…`, que el stock sube y que MON-024 sale de alertas. El pedido sigue SERVIDO para Manuel.

La colección se ha validado contra respuestas que siguen los contratos de Ventas e Inventario: pasa completa y falla, como debe, si Ventas sirve sin stock. La lógica de Ventas la prueban `SalidaPedidoServiceTest` y `PedidoServirRestTest`, con un servidor HTTP que hace de Inventario. **Falta ejecutarla con Inventario y Compras reales** en el Compose global.

## Cómo repetirlo

1. Arranca Ventas con `VENTAS_CATALOGO_REST=true` y las URL de los proveedores, como indica [la guía de Ventas](../ventas-service/README.md#sprint-2--servir-con-inventario).
2. Importa [postman-adrian.json](postman-adrian.json) y ajusta las variables:
   - `pedidoId`: el pedido del paso 3 de Jorge;
   - `clienteId` y `comercialId`: los creados en los pasos 1–2;
   - `baseUrl` e `inventarioUrl`: las direcciones de Ventas e Inventario.
3. Ejecuta **Paso 4** y **Paso 5**. En la web, el mismo recorrido es **Pedidos → Ver detalle → Confirmar pedido → Servir pedido**. El detalle muestra el mensaje de stock y el estado.
4. Compras carga la propuesta de reposición, la aprueba y la recibe en su web. Después ejecuta **Paso 6**.
5. Pasa a Manuel el `pedidoId` del paso 5 para su paso 7.

## Entrega a Manuel (paso 7)

El pedido del paso 3, ya SERVIDO, es el que Manuel factura. En su colección es la variable `pedidoId`, y su primera petición comprueba que esté SERVIDO.

## Registro de incidencias del ensayo

Se rellena durante el ensayo integrado. Si un paso falla, se corrige y se repite solo ese tramo.

| Paso | Qué falló | Mensaje | Estado del pedido | Módulo | Corregido y repetido |
|---|---|---|---|---|---|
| | | | | | |

## Colección común del escenario

La colección del escenario final va en `erp-integracion/pruebas-e2e/`, que mantiene el comité. Propongo copiar ahí las carpetas de los pasos 3 y 10 (Jorge), 4 a 6 (esta) y 7 y 8 (Manuel), con las mismas variables. `docs/postman.json` se queda con las pruebas propias de Ventas.

## Qué necesita todavía los servicios reales

- **Pasos 4 y 5:** Inventario real, con el contrato I2 acordado en su [PR #24](https://github.com/maanu-7/erp-inventario/pull/24).
- **Paso 6:** Compras e Inventario reales.
- **Capturas del manual** con Inventario y el portal: el Compose global del comité.

## Guía para la defensa

| Pregunta | Dónde está |
|---|---|
| Qué transiciones admite cada estado | [TransicionPedido.java](../ventas-service/src/main/java/es/erpmeseta/ventas/model/TransicionPedido.java), que sigue el [diagrama de estados](../docs/uml/estados.puml) |
| Confirmar, servir y cancelar | [TransicionPedidoService.java](../ventas-service/src/main/java/es/erpmeseta/ventas/service/TransicionPedidoService.java) y [PedidoTransicionController.java](../ventas-service/src/main/java/es/erpmeseta/ventas/controller/PedidoTransicionController.java) |
| Bloqueo del pedido mientras cambia de estado | [CambioEstadoPedido.java](../ventas-service/src/main/java/es/erpmeseta/ventas/service/CambioEstadoPedido.java) |
| Salidas por línea, fallo a mitad y reintento sin duplicar | [SalidaPedidoService.java](../ventas-service/src/main/java/es/erpmeseta/ventas/service/SalidaPedidoService.java) y la tabla `salidas_pedido` ([SalidaPedido.java](../ventas-service/src/main/java/es/erpmeseta/ventas/model/SalidaPedido.java)) |
| Llamadas a Inventario, 3 s, 409 y 503 | [SalidasInventarioRest.java](../ventas-service/src/main/java/es/erpmeseta/ventas/client/SalidasInventarioRest.java) |
| Paso del pedido a Facturación | [PedidoFacturacionService.java](../ventas-service/src/main/java/es/erpmeseta/ventas/service/PedidoFacturacionService.java) |
| Web: estado, acciones válidas y mensajes | [pedido-detalle.js](../ventas-web/js/pedido-detalle.js) |
| Pruebas | [TransicionPedidoTest](../ventas-service/src/test/java/es/erpmeseta/ventas/model/TransicionPedidoTest.java), [TransicionPedidoServiceTest](../ventas-service/src/test/java/es/erpmeseta/ventas/service/TransicionPedidoServiceTest.java), [SalidaPedidoServiceTest](../ventas-service/src/test/java/es/erpmeseta/ventas/service/SalidaPedidoServiceTest.java), [PedidoTransicionApiTest](../ventas-service/src/test/java/es/erpmeseta/ventas/controller/PedidoTransicionApiTest.java) y [PedidoServirRestTest](../ventas-service/src/test/java/es/erpmeseta/ventas/controller/PedidoServirRestTest.java) |

**Servir paso a paso:**

1. Bloquear el pedido y exigir que esté CONFIRMADO.
2. Consultar el stock de todas las líneas. Si falta, responder 409 sin enviar nada.
3. Enviar una SALIDA por línea con la referencia del pedido y de la línea, y apuntar cada salida aceptada.
4. Marcar el pedido SERVIDO cuando estén todas.

Si Inventario falla a mitad, el pedido sigue CONFIRMADO y las salidas aceptadas quedan apuntadas. Al volver a servir, solo se envían las que faltan. Si una quedó sin respuesta, antes se consulta el historial de Inventario. Ventas no puede deshacer una salida que Inventario ya aceptó, así que tampoco deja cancelar ese pedido.

Se utilizó Claude como apoyo para preparar la colección de los pasos 4 a 6, validarla con respuestas simuladas y redactar esta guía.
