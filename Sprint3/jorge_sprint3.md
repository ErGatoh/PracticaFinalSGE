# Jorge · Sprint 3 · Pedidos

Mi parte cubre dos pasos del escenario del ERP. El **paso 3** crea un pedido de cinco monitores MON-024 y comprueba el precio y el IVA de Inventario. El **paso 10** comprueba que Ventas muestra un error si RRHH deja de responder y que ese intento no se guarda.

## Qué he comprobado

- **Alta.** El formulario estimó **906,90 €** para cinco monitores a 149,90 € más el 21 % de IVA. Ventas devolvió `201` y el pedido quedó guardado como borrador.
- **Caída de RRHH.** Al detener el simulador, Ventas devolvió `503`, la web mostró el mensaje y el pedido rechazado no apareció en el listado. Ventas, CRM e Inventario siguieron respondiendo en el entorno de pruebas.

La comprobación se hizo en Chrome y con Newman, el ejecutor de Postman. Pasaron **5 peticiones y 5 aserciones** con Ventas arrancado, H2 y respuestas HTTP simuladas de CRM, Inventario y RRHH.

## Cómo repetirlo

1. En Eclipse, ejecuta `PedidoIntegracionRestTest` con **Run As → JUnit Test** para comprobar la lógica de Pedidos con proveedores simulados.
2. Para repetir los dos pasos por HTTP, arranca Ventas con `VENTAS_CATALOGO_REST=true` y las URL de los proveedores en [la guía de Ventas](../ventas-service/README.md#sprint-2--pedidos-por-rest). Importa [la colección Postman](postman-jorge.json) y ajusta la URL de Ventas y los identificadores al entorno de pruebas.
3. Ejecuta la carpeta **Paso 3**. Después detén solo RRHH de pruebas, ejecuta **Paso 10** y vuelve a arrancar RRHH. En la web, puedes recorrer los mismos casos desde **Pedidos → Crear pedido**.
