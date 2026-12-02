import { apiFetch } from "./api.js";

const id = new URLSearchParams(window.location.search).get("id");
const articulo = document.querySelector("#factura");
const acciones = document.querySelector("#acciones");
const botonAnular = document.querySelector("#anular");
const formulario = document.querySelector("#cobro");
const datosCobro = document.querySelector("#datos-cobro");
const mensaje = document.querySelector("#mensaje");
const euros = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });

let factura = null;

function mostrarMensaje(texto, esError = false) {
    mensaje.className = esError ? "no-imprimir error" : "no-imprimir";
    mensaje.textContent = texto;
}

/** Fecha de hoy en formato ISO y en la zona horaria del negocio, igual que el backend. */
function hoy() {
    return new Intl.DateTimeFormat("sv-SE", { timeZone: "Europe/Madrid" }).format(new Date());
}

function fila(valores, desdeNumero) {
    const tr = document.createElement("tr");
    valores.forEach((valor, indice) => {
        const celda = tr.insertCell();
        celda.textContent = valor;
        if (indice >= desdeNumero) celda.className = "numero";
    });
    return tr;
}

function pintar() {
    document.title = `Factura ${factura.numero} · Ventas Meseta`;
    for (const elemento of articulo.querySelectorAll("[data-dato]")) {
        elemento.textContent = factura[elemento.dataset.dato];
    }
    for (const elemento of articulo.querySelectorAll("[data-importe]")) {
        elemento.textContent = euros.format(factura[elemento.dataset.importe]);
    }
    const estado = document.querySelector("#estado");
    estado.className = `estado estado-${factura.estado.toLowerCase()}`;
    estado.textContent = factura.estado;

    document.querySelector("#lineas").replaceChildren(...factura.lineas.map((linea) => fila([
        linea.descripcion, linea.cantidad, euros.format(linea.precioUnitario), `${linea.descuento} %`,
        euros.format(linea.baseImponible), `${euros.format(linea.cuotaIva)} (${linea.iva} %)`,
        euros.format(linea.total),
    ], 1)));
    document.querySelector("#cobros").replaceChildren(...factura.cobros.map((cobro) => fila([
        cobro.fecha, cobro.metodo, euros.format(cobro.importe),
    ], 2)));
    document.querySelector("#seccion-cobros").hidden = factura.cobros.length === 0;

    const abierta = factura.estado === "EMITIDA" || factura.estado === "VENCIDA";
    botonAnular.hidden = !abierta || factura.cobros.length > 0;
    formulario.hidden = !abierta || factura.pendiente <= 0;
    const { fecha, importe } = formulario.elements;
    fecha.min = factura.fechaEmision;
    fecha.max = hoy();
    fecha.value = hoy();
    importe.max = factura.pendiente;
    importe.value = factura.pendiente;

    articulo.hidden = false;
    acciones.hidden = false;
}

/** El contrato no tiene GET /facturas/{id}: el listado ya trae las facturas completas. */
async function cargar() {
    const facturas = await apiFetch("/facturas");
    factura = facturas.find((candidata) => String(candidata.id) === id);
    if (!factura) throw new Error("No existe la factura indicada.");
    pintar();
}

/** Ejecuta una acción sin permitir otra a la vez y recarga los datos del servidor. */
async function ejecutar(accion, textoCorrecto) {
    datosCobro.disabled = true;
    botonAnular.disabled = true;
    mostrarMensaje("Guardando…");
    try {
        await accion();
        mostrarMensaje(textoCorrecto);
    } catch (error) {
        mostrarMensaje(error.message, true);
    }
    try {
        await cargar();
    } catch {
        // Sin datos actualizados no se ofrece repetir: el cobro podría haberse guardado ya.
        formulario.hidden = true;
        botonAnular.hidden = true;
        mostrarMensaje(`${mensaje.textContent} No se pudo actualizar la factura: recarga la página `
            + "antes de repetir la operación.", true);
    }
    datosCobro.disabled = false;
    botonAnular.disabled = false;
}

formulario.addEventListener("submit", (evento) => {
    evento.preventDefault();
    const { fecha, importe, metodo } = formulario.elements;
    const body = { fecha: fecha.value, importe: importe.valueAsNumber, metodo: metodo.value };
    ejecutar(() => apiFetch(`/facturas/${factura.id}/cobros`, { method: "POST", body }),
        "Cobro registrado.");
});

botonAnular.addEventListener("click", () => {
    if (!window.confirm(`¿Anular la factura ${factura.numero}? No se puede deshacer y el pedido no se podrá volver a facturar.`)) return;
    ejecutar(() => apiFetch(`/facturas/${factura.id}/anular`, { method: "POST" }), "Factura anulada.");
});

document.querySelector("#imprimir").addEventListener("click", () => window.print());

mostrarMensaje("Cargando factura…");
cargar().then(() => mostrarMensaje(""), (error) => mostrarMensaje(error.message, true));
