# Ventas y facturación

Guía técnica de Ventas del Grupo 3. Recoge los pedidos de Jorge, las transiciones y salidas de stock de Adrián, la facturación de Manuel y el cuadro de mando y Docker de Marian.

Para arrancar el módulo, consulta el [manual de instalación](../docs/manual-instalacion.pdf) o el [arranque con Docker](#sprint-2--docker-del-módulo). El [manual de usuario](../docs/manual-usuario.pdf) explica el recorrido desde el navegador. La sección [Cómo probarlo](#cómo-probarlo) reúne los comandos y la colección Postman.

## Qué incluye

- Alta, listado con filtros, consulta y edición de pedidos en borrador. La API calcula los importes y guarda una copia del precio, descripción e IVA de cada línea.
- Modelo, repositorio y respuesta de pedido compartidos, según el reparto del paquete A.
- `NumeracionVenta.siguientePedido(anio)` reserva el número anual `PV` dentro de la misma transacción que guarda el pedido.
- Listado y formulario en [ventas-web](../ventas-web/). Se conectan mediante la función `apiFetch` acordada en el [reparto del Sprint 1](../Sprint1/Reparto_Sprint_1_Ventas.txt).

El [contrato del módulo](../docs/openapi.yaml) describe el conjunto de Ventas. La documentación que genera Spring en `/swagger-ui.html` muestra las operaciones disponibles en el servicio que se está ejecutando.

El backend usa capas: el controlador recibe la petición, el servicio valida y calcula, y el repositorio guarda o consulta el pedido. Los DTO definen el JSON de la API.

## Sprint 2 · Pedidos por REST

El alta y la edición comprueban que el cliente esté activo en CRM (I1) y que el empleado tenga rol `COMERCIAL` en RRHH (I3). Ventas lee el producto en Inventario (I2) y guarda su descripción, precio e IVA en cada línea. Si Inventario omite la descripción, Ventas guarda el nombre. Si el catálogo cambia, el pedido conserva los datos guardados. Al editar un borrador, Ventas vuelve a consultar el catálogo para las líneas que se guardan.

Define las variables antes de arrancar Ventas. Para la demo aislada, usa el valor por defecto de `VENTAS_CATALOGO_REST`.

| Variable | Valor por defecto | Uso |
|---|---|---|
| `VENTAS_CATALOGO_REST` | `false` | Con `false`, usa datos simulados. Con `true`, llama a los servicios configurados. |
| `CRM_SERVICE_URL` | `http://localhost:8081` | Base de CRM. |
| `RRHH_SERVICE_URL` | `http://localhost:8085` | Base de RRHH. |
| `INVENTARIO_SERVICE_URL` | `http://localhost:8082` | Base de Inventario. |

El formulario consulta a Ventas para estimar el importe con el precio actual. El servidor calcula el total definitivo al guardar. Una referencia inexistente devuelve 404, un cliente que no esté activo o un empleado sin el rol exigido devuelve 409 y un proveedor caído o que tarde más de 3 segundos devuelve 503. La web muestra el mensaje de la API.

La opción REST también aplica a la consulta de cliente al confirmar y a las salidas de stock al servir (ver [Servir con Inventario](#sprint-2--servir-con-inventario)) y a los datos fiscales de la factura (ver [Facturar con CRM](#sprint-2--facturar-con-crm)).

Los tests `PedidoIntegracionRestTest` comprueban el alta, la edición, el precio histórico y los errores con servidores HTTP simulados. La respuesta de RRHH usada en las pruebas incluye el campo `rol`.

Se utilizó Codex como apoyo para implementar y comprobar las consultas REST y la estimación del formulario de Pedidos.

## Sprint 2 · Servir con Inventario

Adrián · Grupo 3 · Sprint 2, paquete B.

Con `VENTAS_CATALOGO_REST=true`, confirmar consulta en CRM que el cliente siga `ACTIVO` (I1) y servir registra las salidas en Inventario (I2). Con `false`, las dos usan las simulaciones de la demo aislada. La variable y las URL son las de la tabla anterior.

| Paso | Qué hace Ventas |
|---|---|
| Confirmar | Exige al menos una línea y consulta el cliente en CRM. Cliente no activo: 409. CRM caído o sin respuesta en 3 s: 503. El pedido sigue en `BORRADOR`. |
| Servir | Comprueba el stock conjunto antes de enviar líneas nuevas. Envía una SALIDA por línea con `origen: VENTA`, motivo, el número `PV` y una `referenciaLinea` estable. Marca `SERVIDO` cuando todas están confirmadas. |
| Rechazo de Inventario | Si falta stock, el 409 muestra las cantidades disponible y solicitada. Si el producto está inactivo, el 409 muestra ese motivo. El pedido sigue `CONFIRMADO`. |
| Inventario caído | 503 con el mensaje de Ventas. El pedido sigue `CONFIRMADO`. |

**Fallo a mitad.** La transacción de Ventas no puede deshacer una salida que Inventario ya aceptó. Por eso cada salida se apunta en la tabla `salidas_pedido` (entidad `SalidaPedido`):

- Si una línea falla después de aceptarse otra, el pedido sigue `CONFIRMADO` y el mensaje lo dice: «Ya se registró la salida de 1 de 2 líneas; al volver a servir no se repetirán».
- Al volver a servir, solo se envían las líneas que faltan.
- Si una salida queda `INCIERTA`, Ventas consulta el historial por número de pedido y referencia de línea. Si aparece, la da por registrada. Si no aparece, reenvía con las mismas referencias. Inventario devuelve 201 si la crea o 200 si ya existía, incluso si se agotó el stock.
- Para una salida incierta anterior al acuerdo y guardada sin referencia de línea, Ventas devuelve 409 y pide comprobar el movimiento en Inventario antes de seguir.
- Si Ventas ha registrado o enviado una salida cuyo resultado sigue incierto, cancelar devuelve 409.

El cliente sigue el [contrato acordado con Inventario](https://github.com/maanu-7/erp-inventario/pull/24).

Los tests `SalidaPedidoServiceTest` y `PedidoServirRestTest` comprueban con proveedores simulados el servicio por línea, los dos tipos de 409, la caída y la recuperación de una salida incierta con stock a cero.

Se utilizó Claude como apoyo para implementar y probar las salidas de stock con Inventario, la recuperación de fallos parciales y las pruebas del paquete B.

Se utilizó Codex para adaptar las consultas y los reintentos al contrato de Inventario y comprobarlos con respuestas simuladas.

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

`FacturaIntegracionRestTest` comprueba con CRM simulado que se conservan los datos fiscales y que un fallo de CRM deja el pedido servido, sin factura ni hueco en la numeración. También cubre el cliente inexistente, los datos fiscales incompletos y el historial filtrado.

En la prueba local con el CRM del Grupo 1, Ventas copió los datos fiscales de un pedido de prueba preparado como `SERVIDO`, y la factura apareció en la ficha 360. Al intentar facturar otro pedido con CRM detenido, Ventas devolvió 503 y conservó el pedido en `SERVIDO` sin emitir otra factura.

Se utilizó Claude (Claude Code) como apoyo para conectar la facturación con CRM y preparar sus pruebas y casos de Postman.

## Cómo probarlo

Desde la raíz, con Java 21 y Maven:

```powershell
mvn -f ventas-service/pom.xml verify
```

### Demo aislada con MySQL

Para arrancar con MySQL 8.4, crea una base vacía llamada `ventas`. El usuario local debe poder crear y actualizar tablas en esa base. Configura la conexión desde la raíz del repositorio.

```powershell
$env:SPRING_DATASOURCE_URL = 'jdbc:mysql://localhost:3306/ventas'
$env:SPRING_DATASOURCE_USERNAME = 'erp'
$env:SPRING_DATASOURCE_PASSWORD = 'tu-contraseña-local'
$env:VENTAS_CATALOGO_REST = 'false'
mvn -f ventas-service/pom.xml spring-boot:run
```

La API escucha por defecto en el puerto 8083. Con las simulaciones activas, el cliente 3 y el comercial 2 pueden usar el producto 2, que cuesta 100 € más el 21 % de IVA. Prueba el alta en Swagger UI con `POST /api/pedidos`.

```json
{
  "clienteId": 3,
  "comercialId": 2,
  "lineas": [{"productoId": 2, "cantidad": 2, "descuento": 10}]
}
```

El pedido queda en `BORRADOR`, con base de 180 €, IVA de 37,80 € y total de 217,80 €. Las pruebas de Maven usan H2, una base de datos en memoria.

### Colección Postman

Importa [la colección Postman](../docs/postman.json) y ajusta `baseUrl` a la dirección de Ventas. Usa una base de desarrollo.

- **Demo aislada.** Arranca Ventas con `VENTAS_CATALOGO_REST=false` y deja `pedidosRest` desactivado en Postman. Ejecuta la colección en orden para probar el recorrido desde el pedido hasta el cobro y la descarga CSV. Reinicia Ventas antes de repetirla para reponer el stock simulado.
- **Servicios por HTTP.** Arranca Ventas con `VENTAS_CATALOGO_REST=true` y las URL de los proveedores. En Postman, pon `pedidosRest=true` y ejecuta por separado la carpeta del Sprint 2 correspondiente a Pedidos, Inventario o CRM. Define también `inventarioUrl` o `crmUrl` si la carpeta consulta directamente a ese proveedor.
- **Pruebas de caída.** Usa `rrhhCaido`, `inventarioCaido` o `crmCaido` para activar el caso indicado en la carpeta. Si el caso necesita un pedido en un estado concreto, prepáralo antes de detener el servicio de pruebas. Restablece el servicio al terminar.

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
- Si falta stock al servir, devuelve 409 y el pedido sigue `CONFIRMADO`. En la demo aislada, el producto 2 (MON-024) empieza con seis unidades. El stock simulado se repone al reiniciar Ventas.
- `PedidoFacturacionService` ofrece a Facturación `obtenerPedidoServido(pedidoId)` y `marcarFacturado(pedidoId)`. Dan 404 si el pedido no existe y 409 si no está `SERVIDO`. Exigen una transacción abierta, como `NumeracionVenta`, y bloquean el pedido para que no se facture dos veces a la vez.
- La pantalla es `pedido-detalle.html?id=`: datos, líneas, importes, estado y solo las acciones que permite ese estado. Si una acción falla, muestra el mensaje del servidor y recarga el pedido. En `SERVIDO` enlaza a facturas.

Para la demo, con el servicio recién arrancado:

1. Crea un pedido con cantidad 2 y ábrelo desde **Ver detalle**.
2. Pulsa **Confirmar pedido** y **Servir pedido**: queda `SERVIDO` y el stock del producto 2 baja de 6 a 4.
3. Emite la factura desde **Facturas**. El pedido pasa a `FACTURADO` al emitirla. Después puedes registrar el cobro.
4. Crea otro pedido con cantidad 7, confírmalo y pulsa **Servir pedido**: aparece «Stock insuficiente» y el pedido sigue `CONFIRMADO`.

Los tests `TransicionPedidoTest`, `TransicionPedidoServiceTest`, `PedidoFacturacionServiceTest` y `PedidoTransicionApiTest` prueban la tabla, cada regla con Mockito y el recorrido por HTTP hasta la factura. La carpeta «Estados del pedido» de [la colección Postman](../docs/postman.json) repite los casos y va antes de «Facturas y cobros», que la necesita.

## Puertos y CORS

| Puerto | Qué recibe |
|---|---|
| **5500** | Live Server sirve el HTML, CSS y JavaScript desde `localhost` o `127.0.0.1`. |
| **8093** | Puerto por defecto de [la web](../ventas-web/) con Docker Compose. Admite `localhost` y `127.0.0.1`. |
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

## Sprint 2 · Estadísticas y cuadro de mando

| Petición | Qué devuelve |
|---|---|
| `GET /api/estadisticas` | Formato común `{modulo, generadoEn, kpis, series}` para Ventas. |
| `GET /api/estadisticas/ventas-por-comercial?mes=11&anio=2026` | Array `{comercialId, totalFacturado}` para la integración I9 con RRHH. |
| `GET /api/facturas/export.csv?desde=2026-11-01&hasta=2026-11-30` | Libro CSV de facturas filtrado por fecha de emisión (ambos extremos incluidos). |

- `facturadoMes` suma el total de las facturas emitidas en el mes actual; `ticketMedio` divide ese importe por el número de facturas del mes. Ambos importes incluyen IVA y excluyen facturas `ANULADA`.
- `pedidosPendientes` cuenta los pedidos `BORRADOR` y `CONFIRMADO`.
- `ventasPorMes` contiene doce puntos, incluido el mes actual; los meses sin ventas se devuelven con valor cero.
- `topProductos` contiene hasta cinco productos ordenados por unidades facturadas del mes, con desempate por `productoId` ascendente.
- I9 agrupa por `comercialId` y fecha de emisión. La propuesta vigente suma `total` con IVA y excluye `ANULADA`. Ventas no calcula comisiones: RRHH aplica su regla. **RRHH debe confirmar expresamente si la base de comisión lleva IVA o no antes de tratar esta propuesta como contrato aprobado.**

La pantalla [estadisticas.html](../ventas-web/estadisticas.html) consume la API común y representa los KPIs, las ventas de doce meses y el top de productos con el Chart.js 4.4.7 incluido en la web. Los gráficos se cargan desde el propio módulo. Incluye exportación CSV opcionalmente filtrada por fechas. El CSV usa UTF-8, separador `;`, fechas ISO e importes decimales con punto. Devuelve la cabecera aunque no existan filas y excluye las facturas anuladas.

La carpeta **Sprint 2 · Estadísticas e I9** de [la colección Postman](../docs/postman.json) comprueba el cuadro de mando, la respuesta I9 y el rechazo de un mes fuera de rango. `EstadisticasApiTest` prueba resultados vacíos, KPIs, doce meses, top de productos, exclusión de anuladas e I9.

## Sprint 2 · Docker del módulo

El Compose de la raíz arranca MySQL 8.4, la API Spring Boot y la web de Ventas. La API se compila con Maven y Java 21 y se ejecuta en una imagen JRE. La web se sirve con `nginx:1.27-alpine`.

### Arranque local en Windows PowerShell

Desde la raíz del repositorio:

```powershell
if (-not (Test-Path .env)) { Copy-Item .env.example .env }
notepad .env
```

En la primera instalación, escribe tus claves locales en `MYSQL_PASSWORD` y `MYSQL_ROOT_PASSWORD`. Si ya tienes un volumen MySQL inicializado, conserva las credenciales que usaste al crearlo. Guarda `.env` solo en tu equipo.

```powershell
docker compose config --quiet
docker compose up --build -d --wait
docker compose ps
```

Comprueba la salud de la API y abre el frontal:

```powershell
Invoke-RestMethod http://localhost:8083/actuator/health
Start-Process http://localhost:8093
```

La respuesta de salud debe mostrar `status: UP`. Swagger UI está en `http://localhost:8083/swagger-ui.html`. La base MySQL queda publicada en el puerto local 3307 por defecto (dentro de Compose, API conecta con `mysql:3306`). El volumen `ventas-mysql-data` conserva los datos entre reinicios.

Para detener el módulo sin borrar la base de datos:

```powershell
docker compose down
```

No añadas `-v` salvo que quieras eliminar deliberadamente el volumen y todos los datos locales de MySQL. Para ver los registros: `docker compose logs -f api` o `docker compose logs -f mysql`.

La web del contenedor se abre en el navegador en `http://localhost:8093` y llama a la API publicada en `http://localhost:8083/api`. `CORS_ALLOWED_ORIGINS` incluye por defecto el puerto 8093, los orígenes locales 5500 y el portal 8080. Si modificas los puertos, actualiza los valores de `.env` y los orígenes permitidos; si cambias `API_PORT`, actualiza también `API_BASE_URL` en `ventas-web/js/config.js`.

La demo aislada usa `VENTAS_CATALOGO_REST=false`. Para usar CRM, RRHH o Inventario por HTTP desde el contenedor, activa esa variable y configura las URL `CRM_SERVICE_URL`, `RRHH_SERVICE_URL` e `INVENTARIO_SERVICE_URL`. El ejemplo usa `host.docker.internal` para proveedores que se ejecutan directamente en el ordenador; si están en otros contenedores, usa sus nombres de servicio y una red Docker compartida.

### Imágenes GitHub Container Registry

El Compose etiqueta las imágenes como `ghcr.io/ergatoh/ventas-service:v1.0` y `ghcr.io/ergatoh/ventas-web:v1.0` por defecto. La publicación requiere que el equipo tenga habilitado el permiso de escritura de Packages y que la cuenta que inicia sesión tenga acceso al repositorio. Con el acceso concedido:

```powershell
docker login ghcr.io -u TU_USUARIO_GITHUB
docker compose build
docker compose push
```

Usa el diálogo de Docker para introducir el token de GitHub con permiso de escritura de paquetes; nunca lo guardes en `.env`, en el Compose ni en Git. Para otra versión, cambia `IMAGE_TAG` en `.env` (por ejemplo, `v1.0.1`) antes de construir y publicar. La publicación real de GHCR debe coordinarse con el equipo y verificarse en Packages; construir las imágenes en local no significa que estén publicadas.

**Ayuda de IA.** Se utilizó ChatGPT (OpenAI) como apoyo para implementar los endpoints de estadísticas e I9, el cuadro de mando, los archivos Docker y los casos Postman. La revisión de los resultados, las decisiones de contrato y la ejecución de la demo corresponden al equipo.
