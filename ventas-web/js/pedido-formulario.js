import { apiFetch } from "./api.js";
import { estimarImporteLinea } from "./estimacion-pedido.js";

const formulario = document.querySelector("#pedido");
const contenedor = document.querySelector("#lineas");
const plantilla = document.querySelector("#plantilla-linea");
const mensaje = document.querySelector("#mensaje");
const totales = document.querySelector("#totales");
const guardar = document.querySelector("#guardar");
const campos = ["productoId", "cantidad", "descuento"];
const id = new URLSearchParams(window.location.search).get("id");
const euros = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });

// Referencia del ejemplo de Sprint 1. El backend vuelve a calcular con el catálogo.
const productoDePrueba = { productoId: 2, precioUnitario: 100, iva: 21 };

function campo(fila, nombre) {
    return fila.querySelector(`[data-campo="${nombre}"]`);
}

function agregarLinea(valores = { productoId: 2, cantidad: 1, descuento: 0 }, productoGuardado = null) {
    const fila = plantilla.content.firstElementChild.cloneNode(true);
    for (const nombre of campos) campo(fila, nombre).value = valores[nombre];
    fila.addEventListener("input", recalcular);
    fila.querySelector(".quitar").addEventListener("click", () => {
        fila.remove();
        recalcular();
    });
    contenedor.append(fila);
    if (productoGuardado) {
        productosGuardados.set(fila, productoGuardado);
    }
    recalcular();
}

const productosGuardados = new WeakMap();

function valoresLinea(fila) {
    return Object.fromEntries(campos.map((nombre) => [nombre, campo(fila, nombre).valueAsNumber]));
}

function importeLinea(fila) {
    const { productoId, cantidad, descuento } = valoresLinea(fila);
    const guardado = productosGuardados.get(fila);
    const producto = guardado?.productoId === productoId ? guardado
        : productoDePrueba.productoId === productoId ? productoDePrueba : null;
    if (!producto || campos.some((nombre) => !campo(fila, nombre).validity.valid)) return null;

    return estimarImporteLinea(producto.precioUnitario, cantidad, descuento, producto.iva);
}

function recalcular() {
    let base = 0n;
    let iva = 0n;
    let completo = true;
    for (const fila of contenedor.children) {
        const importes = importeLinea(fila);
        const etiqueta = fila.querySelector(".importe-linea");
        if (importes) {
            base += importes.base;
            iva += importes.iva;
            etiqueta.textContent = euros.format(Number(importes.base + importes.iva) / 100);
        } else {
            completo = false;
            etiqueta.textContent = "Sin estimación";
        }
    }
    totales.textContent = completo
        ? `Estimación · Base ${euros.format(Number(base) / 100)} · IVA ${euros.format(Number(iva) / 100)} · Total ${euros.format(Number(base + iva) / 100)}`
        : "El servidor calculará el total al guardar.";
}

function bloquearFormulario(bloqueado) {
    document.querySelector("#datos").disabled = bloqueado;
    document.querySelector("#productos").disabled = bloqueado;
    guardar.disabled = bloqueado;
}

function mostrarMensaje(texto, esError = false) {
    mensaje.className = esError ? "error" : "";
    mensaje.textContent = texto;
}

async function cargarBorrador() {
    bloquearFormulario(true);
    if (!/^[1-9]\d*$/.test(id)) {
        mostrarMensaje("El identificador del pedido no es válido.", true);
        return;
    }
    try {
        const pedido = await apiFetch(`/pedidos/${id}`);
        document.querySelector("#titulo").textContent = `Editar ${pedido.numero}`;
        for (const nombre of ["clienteId", "comercialId", "observaciones"]) {
            formulario.elements.namedItem(nombre).value = pedido[nombre];
        }
        for (const linea of pedido.lineas) agregarLinea(linea, linea);
        recalcular();
        if (pedido.estado === "BORRADOR") bloquearFormulario(false);
        else mostrarMensaje("Este pedido solo se puede editar en estado BORRADOR.", true);
    } catch (error) {
        mostrarMensaje(error.message || "No se pudo cargar el pedido.", true);
    }
}

document.querySelector("#agregar").addEventListener("click", () => agregarLinea());
formulario.addEventListener("submit", async (evento) => {
    evento.preventDefault();
    if (guardar.disabled) return;
    const datos = new FormData(formulario);
    const body = {
        clienteId: Number(datos.get("clienteId")),
        comercialId: Number(datos.get("comercialId")),
        observaciones: datos.get("observaciones"),
        lineas: Array.from(contenedor.children, valoresLinea),
    };
    bloquearFormulario(true);
    mostrarMensaje("Guardando pedido…");
    try {
        const pedido = await apiFetch(id === null ? "/pedidos" : `/pedidos/${id}`, {
            method: id === null ? "POST" : "PUT", body,
        });
        window.location.assign(`./pedidos.html?guardado=${encodeURIComponent(pedido.numero)}`);
    } catch (error) {
        mostrarMensaje(error.message || "No se pudo guardar el pedido.", true);
        bloquearFormulario(false);
    }
});

if (id === null) recalcular();
else cargarBorrador();
