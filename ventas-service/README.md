# Ventas · Base Java y gestión de pedidos

Jorge Fernández · Grupo 3 · Sprint 1, paquete A.

## Qué incluye

- Alta, listado con filtros, consulta y edición de pedidos en borrador. La API calcula los importes y guarda una copia del precio, descripción e IVA de cada línea.
- Modelo, repositorio y respuesta de pedido compartidos, según el reparto del paquete A.
- `NumeracionVenta.siguientePedido(anio)` reserva el número anual `PV` dentro de la misma transacción que guarda el pedido.
- Listado y formulario en [ventas-web](../ventas-web/). Se conectan mediante la función `apiFetch` acordada en el [reparto del Sprint 1](../Sprint1/Reparto_Sprint_1_Ventas.txt).

El [contrato del módulo](../docs/openapi.yaml) describe el conjunto de Ventas. La documentación que genera Spring en `/swagger-ui.html` muestra las operaciones disponibles en el servicio que se está ejecutando.

El backend usa capas: el controlador recibe la petición, el servicio valida y calcula, y el repositorio guarda o consulta el pedido. Los DTO definen el JSON de la API.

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

Importa [la colección Postman](../docs/postman.json) y ejecútala en orden contra una base de desarrollo para probar Pedidos.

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
