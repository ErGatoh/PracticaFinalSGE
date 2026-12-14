import { apiFetch } from "./api.js";

const id = new URLSearchParams(window.location.search).get("id");
const mensaje = document.querySelector("#mensaje");
const vista = document.querySelector("#pedido");
const botones = document.querySelectorAll("[data-accion]");
const editar = document.querySelector("#editar");
const ayudaEstado = document.querySelector("#ayuda-estado");
const euros = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });
const porcentaje = new Intl.NumberFormat("es-ES", { maximumFractionDigits: 2 });

// Acciones que permite cada estado, igual que el diagrama de estados (docs/uml/estados.puml).
const ACCIONES_POR_ESTADO = {
    BORRADOR: ["confirmar", "cancelar"],
    CONFIRMADO: ["servir", "cancelar"],
    SERVIDO: [],
    FACTURADO: [],
    CANCELADO: [],
};

const AYUDA_POR_ESTADO = {
    BORRADOR: "Para confirmarlo necesita al menos una línea y un cliente ACTIVO.",
    CONFIRMADO: "Al servirlo se registra en Inventario una salida por línea. Si se corta a mitad, vuelve a servirlo: no se repiten las salidas ya registradas.",
    SERVIDO: "Pendiente de facturar desde Facturas.",
    FACTURADO: "Pedido facturado. No admite más cambios.",
    CANCELADO: "Pedido cancelado. No admite más cambios.",
};

const TEXTOS = {
    confirmar: { enCurso: "Confirmando pedido…", hecho: "confirmado" },
    servir: { enCurso: "Sirviendo pedido…", hecho: "servido" },
    cancelar: { enCurso: "Cancelando pedido…", hecho: "cancelado" },
};

let pedidoActual = null;

function mostrarMensaje(texto, esError = false) {
    mensaje.className = esError ? "error" : "";
    mensaje.textContent = texto;
}

function pintarPedido(pedido) {
    pedidoActual = pedido;
    document.title = `${pedido.numero} · Ventas Meseta`;
    document.querySelector("#titulo").textContent = `Pedido ${pedido.numero}`;

    const estado = document.querySelector("#estado");
    estado.textContent = pedido.estado;
    estado.className = `estado estado-${pedido.estado.toLowerCase()}`;
    document.querySelector("#fecha").textContent = pedido.fecha;
    document.querySelector("#cliente").textContent = pedido.clienteId;
    document.querySelector("#comercial").textContent = pedido.comercialId;
    document.querySelector("#observaciones").textContent = pedido.observaciones || "Sin observaciones";

    const filas = pedido.lineas.map(filaLinea);
    if (filas.length === 0) {
        const vacia = document.createElement("tr");
        const celda = vacia.insertCell();
        celda.colSpan = 9;
        celda.textContent = "El pedido no tiene líneas.";
        filas.push(vacia);
    }
    document.querySelector("#lineas").replaceChildren(...filas);
    document.querySelector("#base").textContent = euros.format(pedido.baseImponible);
    document.querySelector("#iva").textContent = euros.format(pedido.totalIva);
    document.querySelector("#total").textContent = euros.format(pedido.total);

    pintarAcciones(pedido.estado);
    vista.hidden = false;
}

function filaLinea(linea) {
    const fila = document.createElement("tr");
    const celdas = [
        [linea.productoId], [linea.descripcion], [linea.cantidad, true],
        [euros.format(linea.precioUnitario), true], [`${porcentaje.format(linea.descuento)} %`, true],
        [`${linea.iva} %`, true], [euros.format(linea.baseImponible), true],
        [euros.format(linea.cuotaIva), true], [euros.format(linea.total), true],
    ];
    for (const [valor, esNumero] of celdas) {
        const celda = fila.insertCell();
        celda.textContent = valor;
        if (esNumero) celda.className = "numero";
    }
    return fila;
}

function pintarAcciones(estado) {
    const permitidas = ACCIONES_POR_ESTADO[estado] ?? [];
    for (const boton of botones) {
        boton.hidden = !permitidas.includes(boton.dataset.accion);
        boton.disabled = false;
    }
    editar.hidden = estado !== "BORRADOR";
    editar.href = `./pedido-formulario.html?id=${encodeURIComponent(id)}`;
    ayudaEstado.textContent = AYUDA_POR_ESTADO[estado] ?? "";
    if (estado === "SERVIDO") {
        const enlace = document.createElement("a");
        enlace.href = "./facturas.html";
        enlace.textContent = "Ir a facturas";
        ayudaEstado.append(" ", enlace);
    }
}

function bloquearAcciones(bloqueadas) {
    for (const boton of botones) boton.disabled = bloqueadas;
}

async function cargarPedido() {
    const pedido = await apiFetch(`/pedidos/${id}`);
    pintarPedido(pedido);
}

async function ejecutar(accion) {
    if (accion === "cancelar"
        && !window.confirm(`¿Cancelar el pedido ${pedidoActual.numero}? Esta acción no se puede deshacer.`)) {
        return;
    }
    bloquearAcciones(true);
    mostrarMensaje(TEXTOS[accion].enCurso);
    try {
        const pedido = await apiFetch(`/pedidos/${id}/${accion}`, { method: "POST" });
        pintarPedido(pedido);
        mostrarMensaje(`Pedido ${pedido.numero} ${TEXTOS[accion].hecho}.`);
    } catch (error) {
        // Con 409 (stock insuficiente) o 503 (CRM o Inventario sin respuesta) el pedido no cambia de estado:
        // se muestra el mensaje de Ventas y se recarga el pedido para enseñar su estado real.
        const motivo = error.message || `No se pudo ${accion} el pedido.`;
        mostrarMensaje(error.status === 503 ? `${motivo} El pedido no ha cambiado de estado.` : motivo, true);
        try {
            await cargarPedido();
        } catch {
            bloquearAcciones(false);
        }
    }
}

for (const boton of botones) {
    boton.addEventListener("click", () => ejecutar(boton.dataset.accion));
}

if (!/^[1-9]\d*$/.test(id ?? "")) {
    mostrarMensaje("El identificador del pedido no es válido.", true);
} else {
    try {
        await cargarPedido();
        mostrarMensaje("");
    } catch (error) {
        mostrarMensaje(error.message || "No se pudo cargar el pedido.", true);
    }
}
