import { apiFetch } from "./api.js";

const filtros = document.querySelector("#filtros");
const tabla = document.querySelector("#tabla");
const filas = document.querySelector("#pedidos");
const mensaje = document.querySelector("#mensaje");
const euros = new Intl.NumberFormat("es-ES", { style: "currency", currency: "EUR" });
const numeroGuardado = new URLSearchParams(window.location.search).get("guardado");

let ultimaPeticion = 0;

async function cargarPedidos(aplicarFiltros = true) {
    const peticion = ++ultimaPeticion;
    const consulta = new URLSearchParams();
    if (aplicarFiltros) {
        for (const [nombre, valor] of new FormData(filtros)) {
            if (valor !== "") consulta.set(nombre, valor);
        }
    }
    tabla.hidden = true;
    mensaje.className = "";
    mensaje.textContent = "Cargando pedidos…";
    try {
        const ruta = consulta.size ? `/pedidos?${consulta}` : "/pedidos";
        const pedidos = await apiFetch(ruta);
        if (peticion !== ultimaPeticion) return;
        filas.replaceChildren(...pedidos.map(filaPedido));
        tabla.hidden = pedidos.length === 0;
        if (peticion === 1 && numeroGuardado) {
            mensaje.textContent = `Pedido ${numeroGuardado} guardado.`;
            window.history.replaceState(null, "", window.location.pathname);
        } else {
            mensaje.textContent = pedidos.length
                ? `${pedidos.length} pedidos encontrados.` : "No hay pedidos para estos filtros.";
        }
    } catch (error) {
        if (peticion !== ultimaPeticion) return;
        mensaje.className = "error";
        mensaje.textContent = error.message || "No se pudieron consultar los pedidos.";
    }
}

function filaPedido(pedido) {
    const fila = document.createElement("tr");
    const valores = [
        pedido.numero, pedido.fecha, pedido.clienteId, pedido.comercialId,
        pedido.estado, euros.format(pedido.total),
    ];
    for (const valor of valores) fila.insertCell().textContent = valor;
    const acciones = fila.insertCell();
    acciones.append(enlace("./pedido-detalle.html", "Ver detalle", pedido.id));
    if (pedido.estado === "BORRADOR") {
        acciones.append(enlace("./pedido-formulario.html", "Editar", pedido.id));
    }
    return fila;
}

function enlace(pagina, texto, id) {
    const enlace = document.createElement("a");
    enlace.href = `${pagina}?id=${encodeURIComponent(id)}`;
    enlace.textContent = texto;
    return enlace;
}

filtros.addEventListener("submit", (evento) => {
    evento.preventDefault();
    cargarPedidos();
});
filtros.addEventListener("reset", () => cargarPedidos(false));
cargarPedidos();
