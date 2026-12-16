# ERP Meseta · Ventas y facturación

El Grupo 3 desarrolla el módulo de Ventas de ERP Meseta. Desde la web se pueden gestionar pedidos, facturas y cobros, consultar el cuadro de mando y exportar el libro de facturas.

- [Manual de instalación](docs/manual-instalacion.pdf) para arrancar con Docker o Eclipse y configurar las conexiones con el ERP.
- [Manual de usuario](docs/manual-usuario.pdf) para recorrer el módulo con capturas.
- [Guía técnica](ventas-service/README.md) para consultar la configuración, las reglas de negocio y las pruebas. El código vive en [ventas-service](ventas-service/) y [ventas-web](ventas-web/).

## Sprint 0 · Diseño

El Grupo 3 ha diseñado cómo gestionar un pedido desde su creación hasta la factura y el cobro. Esta es la documentación del diseño para la entrega E1.

| Parte | Qué consultar |
|---|---|
| Manuel · Investigación | [Informe PDF](docs/analisis.pdf), [investigación y observaciones de Odoo](docs/investigacion-erp.md) y [Compose de la prueba de Odoo](docs/docker-compose-odoo.yml). |
| Adrián · Modelo y funciones | UML de clases ([fuente](docs/uml/clases.puml), [imagen](docs/uml/clases-ventas.png)) y casos de uso ([fuente](docs/uml/casos-uso.puml), [imagen](docs/uml/casos-uso-ventas.png)). |
| Marian · Flujo de la venta | Diagrama de secuencia ([fuente](docs/uml/secuencia.puml), [foto original](docs/uml/secuencia-original.jpeg)) y diagrama de estados ([fuente](docs/uml/estados.puml), [foto original](docs/uml/estados-original.jpeg)). |
| Jorge · Contrato de la API | [Operaciones, entradas y respuestas](docs/openapi.yaml), [decisiones de diseño](docs/revision-contrato.md) y [validador](docs/validar_openapi.py). |

El contrato se presenta como propuesta de diseño 0.1.0.

**Herramientas de apoyo.** Se usaron Claude para investigación y diagramas de clases y casos de uso, y ChatGPT para documentar y validar el contrato, preparar el PDF y organizar la entrega.

## Sprint 1 · Núcleo de Ventas

El [reparto del Sprint 1](Sprint1/Reparto_Sprint_1_Ventas.txt) recoge las tareas y convenciones compartidas. El [README de Ventas](ventas-service/README.md) explica cómo probar el recorrido desde el pedido hasta el cobro y la exportación CSV. La [colección Postman](docs/postman.json) permite repetir las pruebas de la API.

**Arranque en Eclipse.** Importa `ventas-service` como proyecto Maven con Java 21 y ejecuta [VentasApplication.java](ventas-service/src/main/java/es/erpmeseta/ventas/VentasApplication.java) con **Run As → Java Application**. Para abrir la web, sirve [index.html](ventas-web/index.html) con Live Server.

La web se abre en el puerto **5500** con Live Server o en el **8093** con el servidor web de Ventas. El navegador envía las peticiones a la API de Spring en el **8083**. El portal ERP usa el **8080**. Consulta [cómo añadir otros puertos](ventas-service/README.md#puertos-y-cors).

## Sprint 2 · Integración y cuadro de mando

Ventas consulta a CRM, Inventario y RRHH para tramitar pedidos y facturas. El módulo incluye un cuadro de mando, la exportación CSV y un despliegue local con MySQL, la API y la web.

- [Guía de Ventas](ventas-service/README.md#sprint-2--pedidos-por-rest) explica las integraciones y cómo repetir las pruebas.
- [Arranque con Docker](ventas-service/README.md#sprint-2--docker-del-módulo) explica cómo levantar el módulo con los tres servicios.
- [Colección Postman](docs/postman.json) reúne los casos de pedidos, stock, facturación y estadísticas.

## Sprint 3 · Manuales y ensayos de integración

Los manuales están enlazados al principio. Los ensayos de [Pedidos](Sprint3/jorge_sprint3.md), [Estados y stock](Sprint3/adrian_sprint3.md) y [Facturación](Sprint3/manuel_sprint3.md) recogen las pruebas de alta, stock insuficiente, salida y reposición en Inventario, caída de RRHH, cobro y ficha 360 del cliente.

Se utilizó Codex como apoyo para redactar y comprobar los manuales y preparar capturas de la demo.
