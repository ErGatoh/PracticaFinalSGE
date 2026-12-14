# Manuel · Sprint 2 · Facturar con CRM

En el Sprint 1 las facturas copiaban el NIF y la razón social de una lista de ejemplo. En este sprint, con las consultas REST activadas, Ventas los pide a **CRM** al emitir la factura.

- La factura guarda los datos fiscales que CRM tiene al emitirla. Si CRM los cambia después, la factura no cambia.
- Si CRM no responde, Ventas avisa con un error 503 y **no deja nada a medias**: no hay factura, no se gasta número y el pedido sigue servido para facturarlo después.
- La ficha 360 de CRM puede pedir los pedidos y las facturas de un cliente y solo recibe los suyos.

Pasan las **94 pruebas** del módulo, 5 de ellas nuevas con un CRM simulado (`FacturaIntegracionRestTest`). También se probó la web en modo REST con CRM, RRHH e Inventario simulados: con CRM caído, la pantalla de facturas muestra el aviso, y al volver se emite la factura con los datos de CRM en la vista imprimible.

Con Docker se comprobó además sobre **MySQL 8.4** vacío: Ventas crea sus tablas y la colección de Postman pasa con Newman (carpeta del Sprint 2: 13 peticiones y 21 comprobaciones; caída de CRM: 503, sin factura, sin gastar número y el pedido sigue servido; carpeta «Facturas y cobros» del Sprint 1: 13 peticiones y 16 comprobaciones).

## Verificación con CRM

El ensayo anterior se hizo con simulaciones. En la integración posterior se comprobó con CRM del Grupo 1 que Ventas lee `nif` y `razonSocial` y que la ficha 360 muestra el pedido y la factura del cliente. El pedido de esa prueba se sirvió con Inventario simulado. Los resultados están en la [guía de Ventas](../ventas-service/README.md#sprint-2--facturar-con-crm).
