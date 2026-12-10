# Manuel · Sprint 2 · Facturar con CRM

En el Sprint 1 las facturas copiaban el NIF y la razón social de una lista de ejemplo. En este sprint, con las consultas REST activadas, Ventas los pide a **CRM** al emitir la factura.

- La factura guarda los datos fiscales que CRM tiene al emitirla. Si CRM los cambia después, la factura no cambia.
- Si CRM no responde, Ventas avisa con un error 503 y **no deja nada a medias**: no hay factura, no se gasta número y el pedido sigue servido para facturarlo después.
- La ficha 360 de CRM puede pedir los pedidos y las facturas de un cliente y solo recibe los suyos.

Pasan las **94 pruebas** del módulo, 5 de ellas nuevas con un CRM simulado (`FacturaIntegracionRestTest`). También se probó la web en modo REST con CRM, RRHH e Inventario simulados: con CRM caído, la pantalla de facturas muestra el aviso, y al volver se emite la factura con los datos de CRM en la vista imprimible.

Con Docker se comprobó además sobre **MySQL 8.4** vacío: Ventas crea sus tablas y la colección de Postman pasa con Newman (carpeta del Sprint 2: 13 peticiones y 21 comprobaciones; caída de CRM: 503, sin factura, sin gastar número y el pedido sigue servido; carpeta «Facturas y cobros» del Sprint 1: 13 peticiones y 16 comprobaciones).

## Pendiente de probar con CRM

Los servicios de los otros grupos todavía no están disponibles. Queda por confirmar con CRM:

1. Que `GET /api/clientes/{id}` devuelve `nif` y `razonSocial` con esos nombres.
2. Que su ficha 360 lee bien `GET /api/facturas?clienteId=` y `GET /api/pedidos?clienteId=` (I6).

La carpeta **Sprint 2 · Facturar con CRM** de [Postman](../docs/postman.json) sirve para hacer esa prueba cuando CRM esté arrancado.
