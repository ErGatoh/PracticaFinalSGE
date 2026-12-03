import { apiFetch } from "./api.js";

const filtros = document.querySelector("#filtros");
const tabla = document.querySelector("#tabla");
const filas = document.querySelector("#facturas");
const mensaje = document.querySelector("#mensaje");
const emitir = document.querySelector("#emitir");
const datosEmitir = document.querySelector("#datos-emitir");
const mensajeEmitir = document.querySelector("#mensaje-emitir");
const exportar = document.querySelector("#exportar");
const mensajeExportar = document.querySelector("#mensaje-exportar");
const euros = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });

let ultimaPeticion = 0;

function mostrar(elemento, texto, esError = false) {
    elemento.className = esError ? "error" : "";
    elemento.textContent = texto;
}

async function cargarFacturas(aplicarFiltros = true) {
    const peticion = ++ultimaPeticion;
    const consulta = new URLSearchParams();
    if (aplicarFiltros) {
        for (const [nombre, valor] of new FormData(filtros)) {
            if (valor !== "") consulta.set(nombre, valor);
        }
    }
    tabla.hidden = true;
    mostrar(mensaje, "Cargando facturas…");
    try {
        const facturas = await apiFetch(consulta.size ? `/facturas?${consulta}` : "/facturas");
        if (peticion !== ultimaPeticion) return;
        filas.replaceChildren(...facturas.map(filaFactura));
        tabla.hidden = facturas.length === 0;
        mostrar(mensaje, facturas.length
            ? `Facturas encontradas: ${facturas.length}.` : "No hay facturas para estos filtros.");
    } catch (error) {
        if (peticion !== ultimaPeticion) return;
        mostrar(mensaje, error.message, true);
    }
}

function filaFactura(factura) {
    const fila = document.createElement("tr");
    for (const valor of [factura.numero, factura.fechaEmision, factura.fechaVencimiento,
        factura.razonSocialCliente]) {
        fila.insertCell().textContent = valor;
    }
    const estado = document.createElement("span");
    estado.className = `estado estado-${factura.estado.toLowerCase()}`;
    estado.textContent = factura.estado;
    fila.insertCell().append(estado);
    for (const importe of [factura.total, factura.pendiente]) {
        const celda = fila.insertCell();
        celda.className = "numero";
        celda.textContent = euros.format(importe);
    }
    const enlace = document.createElement("a");
    enlace.href = `./factura-detalle.html?id=${encodeURIComponent(factura.id)}`;
    enlace.textContent = "Ver detalle";
    fila.insertCell().append(enlace);
    return fila;
}

async function cargarPedidosServidos() {
    datosEmitir.disabled = true;
    try {
        const pedidos = await apiFetch("/pedidos?estado=SERVIDO");
        emitir.elements.pedidoId.replaceChildren(...pedidos.map((pedido) => new Option(
            `${pedido.numero} · cliente ${pedido.clienteId} · ${euros.format(pedido.total)}`, pedido.id)));
        datosEmitir.disabled = pedidos.length === 0;
        mostrar(mensajeEmitir, pedidos.length ? "" : "No hay pedidos servidos pendientes de facturar.");
    } catch (error) {
        mostrar(mensajeEmitir, error.message, true);
    }
}

emitir.addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const pedidoId = Number(emitir.elements.pedidoId.value);
    datosEmitir.disabled = true;
    mostrar(mensajeEmitir, "Emitiendo factura…");
    try {
        const factura = await apiFetch("/facturas", { method: "POST", body: { pedidoId } });
        window.location.assign(`./factura-detalle.html?id=${factura.id}`);
    } catch (error) {
        // Se recarga la lista por si otra persona ya facturó el pedido.
        await cargarPedidosServidos();
        mostrar(mensajeEmitir, error.message, true);
    }
});

filtros.addEventListener("submit", (evento) => {
    evento.preventDefault();
    cargarFacturas();
});
filtros.addEventListener("reset", () => cargarFacturas(false));

exportar.addEventListener("submit", async (evento) => {
    evento.preventDefault();
    const consulta = new URLSearchParams();
    for (const [nombre, valor] of new FormData(exportar)) {
        if (valor) consulta.set(nombre, valor);
    }
    const boton = exportar.querySelector("button");
    boton.disabled = true;
    mostrar(mensajeExportar, "Preparando el CSV…");
    try {
        const csv = await apiFetch(consulta.size ? `/facturas/export.csv?${consulta}` : "/facturas/export.csv");
        const url = URL.createObjectURL(new Blob([csv], { type: "text/csv;charset=utf-8" }));
        const enlace = document.createElement("a");
        enlace.href = url;
        enlace.download = "facturas.csv";
        enlace.click();
        setTimeout(() => URL.revokeObjectURL(url), 0);
        mostrar(mensajeExportar, "CSV preparado.");
    } catch (error) {
        mostrar(mensajeExportar, error.message, true);
    } finally {
        boton.disabled = false;
    }
});

cargarPedidosServidos();
cargarFacturas();
