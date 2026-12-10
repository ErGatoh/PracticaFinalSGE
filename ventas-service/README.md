# Ventas · Base Java y gestión de pedidos

Jorge Fernández · Grupo 3 · Sprint 1, paquete A.

## Qué incluye

- Alta, listado con filtros, consulta y edición de pedidos en borrador. La API calcula los importes y guarda una copia del precio, descripción e IVA de cada línea.
- Modelo, repositorio y respuesta de pedido compartidos, según el reparto del paquete A.
- `NumeracionVenta.siguientePedido(anio)` reserva el número anual `PV` dentro de la misma transacción que guarda el pedido.
- Listado y formulario en [ventas-web](../ventas-web/). Se conectan mediante la función `apiFetch` acordada en el [reparto del Sprint 1](../Sprint1/Reparto_Sprint_1_Ventas.txt).

El [contrato del módulo](../docs/openapi.yaml) describe el conjunto de Ventas. La documentación que genera Spring en `/swagger-ui.html` muestra las operaciones disponibles en el servicio que se está ejecutando.

El backend usa capas: el controlador recibe la petición, el servicio valida y calcula, y el repositorio guarda o consulta el pedido. Los DTO definen el JSON de la API.

## Sprint 2 · Pedidos por REST

El alta y la edición comprueban que el cliente esté activo en CRM (I1) y que el empleado tenga rol `COMERCIAL` en RRHH (I3). Ventas lee el producto en Inventario (I2) y guarda su descripción, precio e IVA en cada línea. Si Inventario omite la descripción, Ventas guarda el nombre. Si el catálogo cambia, el pedido conserva los datos guardados. Al editar un borrador, Ventas vuelve a consultar el catálogo para las líneas que se guardan.

Para usar las consultas HTTP, define estas variables antes de arrancar la API. El catálogo incluido sigue disponible para la demo aislada del Sprint 1.

| Variable | Valor por defecto | Uso |
|---|---|---|
| `VENTAS_CATALOGO_REST` | `false` | Con `true`, usa las consultas REST. |
| `CRM_SERVICE_URL` | `http://localhost:8081` | Base de CRM. |
| `RRHH_SERVICE_URL` | `http://localhost:8085` | Base de RRHH. |
| `INVENTARIO_SERVICE_URL` | `http://localhost:8082` | Base de Inventario. |

El formulario consulta a Ventas para estimar el importe con el precio actual. El servidor calcula el total definitivo al guardar. Una referencia inexistente devuelve 404, un cliente que no esté activo o un empleado sin el rol exigido devuelve 409 y un proveedor caído o que tarde más de 3 segundos devuelve 503. La web muestra el mensaje de la API.

La opción REST también aplica a la consulta de cliente al confirmar y a las salidas de stock al servir (ver [Servir con Inventario](#sprint-2--servir-con-inventario)) y a los datos fiscales de la factura (ver [Facturar con CRM](#sprint-2--facturar-con-crm)).

Los tests `PedidoIntegracionRestTest` comprueban el alta, la edición, el precio histórico y los errores con servidores HTTP simulados. Para probar con proveedores configurados, selecciona **Sprint 2 · Pedidos por REST** en [Postman](../docs/postman.json) y define `pedidosRest=true` en el entorno. Para el caso de caída, detén RRHH, habilita `rrhhCaido=true` y ejecuta solo esa petición. El esquema de RRHH sigue la respuesta provisional con el campo `rol`.

Se utilizó Codex como apoyo para implementar y comprobar las consultas REST y la estimación del formulario de Pedidos.

## Sprint 2 · Servir con Inventario

Adrián · Grupo 3 · Sprint 2, paquete B.

Con `VENTAS_CATALOGO_REST=true`, confirmar consulta en CRM que el cliente siga `ACTIVO` (I1) y servir registra las salidas en Inventario (I2). Con `false`, las dos usan las simulaciones de la demo aislada. La variable y las URL son las de la tabla anterior.

| Paso | Qué hace Ventas |
|---|---|
| Confirmar | Exige al menos una línea y consulta el cliente en CRM. Cliente no activo: 409. CRM caído o sin respuesta en 3 s: 503. El pedido sigue en `BORRADOR`. |
| Servir | Consulta el stock de todas las líneas (`GET /api/productos/{id}`). Si falta, responde 409 con disponible y solicitado sin enviar ninguna salida. Después envía una SALIDA por línea (`POST /api/movimientos`) con el número `PV` como `referenciaExterna` y solo marca `SERVIDO` cuando Inventario las ha aceptado todas. |
| Stock insuficiente al enviar | Si Inventario responde 409, Ventas traduce su mensaje («Stock insuficiente del producto 2: disponible 2, solicitado 5.») y el pedido sigue `CONFIRMADO`. |
| Inventario caído | 503 con el mensaje de Ventas. El pedido sigue `CONFIRMADO`. |

**Fallo a mitad.** La transacción de Ventas no puede deshacer una salida que Inventario ya aceptó. Por eso cada salida se apunta en la tabla `salidas_pedido` (entidad `SalidaPedido`):

- Si una línea falla después de aceptarse otra, el pedido sigue `CONFIRMADO` y el mensaje lo dice: «Ya se registró la salida de 1 de 2 líneas; al volver a servir no se repetirán».
- Al volver a servir, solo se envían las líneas que faltan.
- Si una salida se envió y no hubo respuesta (error 5xx o más de 3 s), queda como `INCIERTA`. Antes de repetirla, Ventas consulta `GET /api/movimientos?productoId=&tipo=SALIDA` y busca su referencia `PV`. Si ya está, no la reenvía.
- Un pedido con salidas ya registradas no se puede cancelar (409): habría que devolver antes el stock con un AJUSTE en Inventario.

Esta estrategia es una propuesta: el cuerpo de `POST /api/movimientos`, los campos del historial y la forma de recuperar un fallo están pendientes de confirmar con Inventario (ver [Sprint2/adrian_sprint2.md](../Sprint2/adrian_sprint2.md)). `SalidasInventarioRest` sigue lo que describe el PDF (págs. 7 y 29).

Los tests `SalidaPedidoServiceTest` (reglas con Inventario simulado) y `PedidoServirRestTest` (por HTTP, con un servidor que hace de CRM, RRHH e Inventario) cubren confirmar, servir con una salida por línea y referencia `PV`, stock insuficiente, caída, transición inválida, fallo tras aceptar una línea y salida sin respuesta que sí llegó. En [Postman](../docs/postman.json), la carpeta **Sprint 2 · Servir con Inventario** se ejecuta con `pedidosRest=true`. La caída se prueba aparte con `inventarioCaido=true` e Inventario detenido. El fallo a mitad se prueba con `falloParcial=true` cuando se acuerde con Inventario cómo provocarlo.

Se utilizó Claude como apoyo para implementar y probar las salidas de stock con Inventario, la recuperación de fallos parciales y las pruebas del paquete B.

## Sprint 2 · Facturar con CRM

Manuel · Grupo 3 · Sprint 2, paquete C.

Con `VENTAS_CATALOGO_REST=true`, emitir una factura lee el NIF y la razón social en CRM (I1, `GET /api/clientes/{id}`) con el mismo cliente REST que usan los pedidos (`CatalogoVentasRest`). Con `false`, los da `DatosFiscalesLocal`.

| Caso | Qué hace Ventas |
|---|---|
| CRM responde | La factura guarda el NIF y la razón social. Si CRM los cambia después, la factura conserva los de la emisión. |
| Cliente inexistente en CRM | 404. El pedido sigue `SERVIDO`. |
| CRM caído, sin respuesta en 3 s o sin NIF o razón social | 503. No se crea la factura, no se gasta número y el pedido sigue `SERVIDO`. |

Emitir sigue siendo una sola transacción local: `PedidoFacturacionService` (paquete B) exige el pedido `SERVIDO` y lo bloquea, se consulta CRM antes de reservar el número `F` y, al final, el pedido pasa a `FACTURADO`. Si algo falla, se deshace todo.

La ficha 360 de CRM (I6) usa `GET /api/facturas?clienteId=` y `GET /api/pedidos?clienteId=`, que devuelven solo los documentos de ese cliente.

`FacturaIntegracionRestTest` lo comprueba con un CRM simulado por HTTP: datos copiados y conservados, CRM con error 500 o más de 3 s sin emisión a medias ni hueco en la numeración, respuesta sin NIF, cliente inexistente e historial por cliente. En [Postman](../docs/postman.json), la carpeta **Sprint 2 · Facturar con CRM** se ejecuta con `pedidosRest=true` y `crmUrl` apuntando a CRM. La caída se prueba aparte con `crmCaido=true` y CRM detenido.

**Pendiente con CRM.** Sus servicios aún no están disponibles. Se ha programado con los campos del PDF (`nif`, `razonSocial`, `estado`) y queda por comprobar con su contrato y con su ficha 360 real.

Se utilizó Claude (Claude Code) como apoyo para conectar la facturación con CRM y preparar sus pruebas y casos de Postman.

## Cómo probarlo

Desde la raíz, con Java 21 y Maven:

```powershell
mvn -f ventas-service/pom.xml verify
```

Para arrancarlo con MySQL 8.4, crea antes una base vacía llamada `ventas`. El usuario local debe poder crear y actualizar tablas en esa base. Define la conexión en la terminal y ejecuta:

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://localhost:3306/ventas'
$env:SPRING_DATASOURCE_USERNAME = 'erp'
$env:SPRING_DATASOURCE_PASSWORD = 'tu-contraseña-local'
mvn -f ventas-service/pom.xml spring-boot:run
```

La API escucha en el puerto 8083. El perfil `local` simula CRM, RRHH e Inventario. Usa cliente 3, comercial 2 y producto 2 para generar un pedido de ejemplo. El catálogo local ofrece el monitor a 100 € más IVA del 21 %. En Swagger UI, prueba `POST /api/pedidos` con:

```json
{
  "clienteId": 3,
  "comercialId": 2,
  "lineas": [{"productoId": 2, "cantidad": 2, "descuento": 10}]
}
```

El pedido queda en `BORRADOR`, con base de 180 €, IVA de 37,80 € y total de 217,80 €. Los tests usan una base de datos H2 en memoria y se ejecutan sin instalar MySQL.

Importa [la colección Postman](../docs/postman.json) y ejecútala en orden contra una base de desarrollo para probar pedidos, transiciones, facturas, cobros y CSV.

Para la demo, arranca con el perfil `local` y la base MySQL de desarrollo. Crea un pedido con dos monitores, confírmalo, sírvelo y emite la factura desde **Facturas**. Registra el cobro y descarga el CSV desde esa pantalla. Un pedido de siete monitores devuelve un aviso de stock insuficiente y permanece confirmado. Reinicia Spring antes de repetir la colección completa para reponer el stock simulado.

## Facturas y cobros

Manuel · Grupo 3 · Sprint 1, paquete C.

| Petición | Qué hace |
|---|---|
| `GET /api/facturas?clienteId=&estado=` | Lista facturas completas, con líneas y cobros. |
| `POST /api/facturas` | Factura un pedido `SERVIDO` y lo marca `FACTURADO` en la misma transacción. |
| `POST /api/facturas/{id}/cobros` | Registra un cobro sin superar el pendiente. Al completarlo, pasa a `COBRADA`. |
| `POST /api/facturas/{id}/anular` | Anula una factura sin cobros. Conserva su número y el pedido sigue `FACTURADO`. |

- `NumeracionVenta.siguienteFactura(anio)` usa la misma tabla de contadores que los pedidos, con el tipo `F`.
- `VENCIDA` no se guarda: se calcula al consultar, desde el día siguiente al vencimiento (emisión + 30 días) y si queda importe pendiente.
- `DatosFiscalesLocal` simula el NIF y la razón social de CRM (I1) en la demo aislada.
- Las pantallas son `facturas.html` (listado y emisión) y `factura-detalle.html?id=` (impresión, cobro y anulación).

**Integrado con el paquete B.** `FacturaService` usa `PedidoFacturacionService`: obtiene el pedido `SERVIDO` y lo marca `FACTURADO` en la misma transacción que crea la factura. Para preparar un pedido `SERVIDO`, confírmalo y sírvelo con las peticiones de [Estados del pedido](#estados-del-pedido).

## Estados del pedido

Adrián · Grupo 3 · Sprint 1, paquete B.

| Petición | Qué hace |
|---|---|
| `POST /api/pedidos/{id}/confirmar` | `BORRADOR` → `CONFIRMADO`. Exige al menos una línea y cliente `ACTIVO` (I1). |
| `POST /api/pedidos/{id}/servir` | `CONFIRMADO` → `SERVIDO`. Registra una salida por línea en Inventario (I2) con el número `PV` como referencia. |
| `POST /api/pedidos/{id}/cancelar` | `BORRADOR` o `CONFIRMADO` → `CANCELADO`. No mueve stock. |

- Las tres peticiones van sin cuerpo y responden el `Pedido` actualizado. Cualquier transición que no esté en el [diagrama de estados](../docs/uml/estados.puml), o repetir una ya hecha, devuelve 409 con el formato común de error.
- `TransicionPedido` es la tabla del diagrama y `TransicionPedidoService` aplica las reglas. El alta y la edición siguen en `PedidoVentaService`.
- Si falta stock al servir, devuelve 409 y el pedido sigue `CONFIRMADO`. `SalidasInventarioLocal` simula Inventario con el producto 2 (MON-024) y stock inicial 6: comprueba todas las líneas antes de descontar, así que salen todas o ninguna. El stock vive en memoria y se reinicia al arrancar.
- `PedidoFacturacionService` ofrece a Facturación `obtenerPedidoServido(pedidoId)` y `marcarFacturado(pedidoId)`. Dan 404 si el pedido no existe y 409 si no está `SERVIDO`. Exigen una transacción abierta, como `NumeracionVenta`, y bloquean el pedido para que no se facture dos veces a la vez.
- La pantalla es `pedido-detalle.html?id=`: datos, líneas, importes, estado y solo las acciones que permite ese estado. Si una acción falla, muestra el mensaje del servidor y recarga el pedido. En `SERVIDO` enlaza a facturas.

Para la demo, con el servicio recién arrancado:

1. Crea un pedido con cantidad 2 y ábrelo desde **Ver detalle**.
2. Pulsa **Confirmar pedido** y **Servir pedido**: queda `SERVIDO` y el stock del producto 2 baja de 6 a 4.
3. Emítelo desde **Facturas** y cóbralo: el pedido pasa a `FACTURADO`.
4. Crea otro pedido con cantidad 7, confírmalo y pulsa **Servir pedido**: aparece «Stock insuficiente» y el pedido sigue `CONFIRMADO`.

Los tests `TransicionPedidoTest`, `TransicionPedidoServiceTest`, `PedidoFacturacionServiceTest` y `PedidoTransicionApiTest` prueban la tabla, cada regla con Mockito y el recorrido por HTTP hasta la factura. La carpeta «Estados del pedido» de [la colección Postman](../docs/postman.json) repite los casos y va antes de «Facturas y cobros», que la necesita.

## Puertos y CORS

| Puerto | Qué recibe |
|---|---|
| **5500** | Live Server sirve el HTML, CSS y JavaScript desde `localhost` o `127.0.0.1`. |
| **8093** | Puerto alternativo para servir [la web](../ventas-web/) en local. Admite `localhost` y `127.0.0.1`. |
| **8083** | Spring Boot recibe las peticiones de la web, por ejemplo `POST http://localhost:8083/api/pedidos`. |
| **8080** | Portal ERP, al que apunta el enlace «Volver al portal». |

CORS indica al navegador desde qué direcciones puede llamar a la API. Si cambias el **puerto de la web**, define `CORS_ALLOWED_ORIGINS` antes de arrancar Spring. En Eclipse, ve a **Run Configurations → Environment** y añade la variable. Su valor reemplaza toda la lista por defecto. Por ejemplo, para conservar los orígenes actuales y añadir el `5501`:

```text
http://localhost:8080,http://localhost:8093,http://127.0.0.1:8093,http://localhost:5500,http://127.0.0.1:5500,http://localhost:5501
```

Usa la dirección exacta que aparece en el navegador, con protocolo y puerto y sin ruta. Reinicia Spring para aplicar el cambio.

Si cambias el **puerto de la API**, define `SERVER_PORT` para Spring y actualiza `API_BASE_URL` en [js/config.js](../ventas-web/js/config.js). Conserva el sufijo `/api`.

Se utilizó ChatGPT como apoyo para implementar y comprobar la base Java, la API de pedidos y el frontal del paquete A.

También se utilizó ChatGPT para simplificar la portada común, configurar CORS y comprobar la colección Postman del Sprint 1.

Se utilizó Claude (Claude Code) para implementar y probar las facturas y los cobros del paquete C: backend, pantallas, tests y casos de Postman.

Se utilizó Claude como apoyo para implementar y probar las transiciones del pedido, la simulación de Inventario, el servicio para Facturación y la pantalla de detalle del paquete B.

Se utilizó ChatGPT para corregir y verificar la suma de stock, las facturas de importe cero y la exportación CSV.
