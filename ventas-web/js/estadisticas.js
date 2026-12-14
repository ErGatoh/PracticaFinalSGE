import { apiFetch } from "./api.js";
import { descargarFacturasCsv } from "./exportacion-facturas.js";

const estadoCarga = document.querySelector("#estado-carga");
const botonActualizar = document.querySelector("#actualizar");
const formularioExportacion = document.querySelector("#form-exportacion");
const estadoExportacion = document.querySelector("#estado-exportacion");
const botonDescargar = document.querySelector("#descargar-csv");
const numeroEs = new Intl.NumberFormat("es-ES", { maximumFractionDigits: 0 });
const monedaEs = new Intl.NumberFormat("es-ES", {
    style: "currency",
    currency: "EUR",
    minimumFractionDigits: 2,
    maximumFractionDigits: 2,
});

let graficoVentas;
let graficoProductos;

function mostrarEstado(elemento, mensaje, esError = false) {
    elemento.textContent = mensaje;
    elemento.classList.toggle("error", esError);
}

function leerKpi(kpis, clave) {
    return kpis.find((kpi) => kpi.clave === clave)?.valor ?? 0;
}

function destruirGraficos() {
    graficoVentas?.destroy();
    graficoProductos?.destroy();
}

function pintarKpis(kpis) {
    document.querySelector("#kpi-facturado").textContent = monedaEs.format(leerKpi(kpis, "facturadoMes"));
    document.querySelector("#kpi-pendientes").textContent = numeroEs.format(leerKpi(kpis, "pedidosPendientes"));
    document.querySelector("#kpi-ticket").textContent = monedaEs.format(leerKpi(kpis, "ticketMedio"));
}

function pintarGraficos(series) {
    const ventas = series.find((serie) => serie.nombre === "ventasPorMes")?.puntos ?? [];
    const productos = series.find((serie) => serie.nombre === "topProductos")?.puntos ?? [];
    const hayVentas = ventas.some((punto) => Number(punto.valor) !== 0);
    const hayProductos = productos.length > 0;

    document.querySelector("#grafico-ventas").hidden = !hayVentas;
    document.querySelector("#vacio-ventas").hidden = hayVentas;
    document.querySelector("#grafico-productos").hidden = !hayProductos;
    document.querySelector("#vacio-productos").hidden = hayProductos;

    // En un mes sin datos no hace falta instanciar Chart.js: se muestran los mensajes vacíos.
    if (!hayVentas && !hayProductos) return;
    if (typeof Chart === "undefined") {
        throw new Error("No se ha podido cargar Chart.js. Recarga la página y vuelve a intentarlo.");
    }

    if (hayVentas) graficoVentas = new Chart(document.querySelector("#grafico-ventas"), {
        type: "line",
        data: {
            labels: ventas.map((punto) => punto.etiqueta),
            datasets: [{
                label: "Ventas facturadas",
                data: ventas.map((punto) => Number(punto.valor)),
                borderColor: "#175478",
                backgroundColor: "rgba(23, 84, 120, .12)",
                borderWidth: 3,
                pointRadius: 3,
                pointHoverRadius: 5,
                fill: true,
                tension: .28,
            }],
        },
        options: {
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: {
                y: { beginAtZero: true, ticks: { callback: (valor) => monedaEs.format(valor) } },
                x: { grid: { display: false } },
            },
        },
    });

    if (hayProductos) graficoProductos = new Chart(document.querySelector("#grafico-productos"), {
        type: "bar",
        data: {
            labels: productos.map((punto) => punto.etiqueta),
            datasets: [{
                label: "Unidades",
                data: productos.map((punto) => Number(punto.valor)),
                backgroundColor: "#2b789d",
                borderRadius: 5,
            }],
        },
        options: {
            indexAxis: "y",
            responsive: true,
            maintainAspectRatio: false,
            plugins: { legend: { display: false } },
            scales: {
                x: { beginAtZero: true, ticks: { precision: 0 } },
                y: { grid: { display: false } },
            },
        },
    });
}

async function cargarEstadisticas() {
    botonActualizar.disabled = true;
    mostrarEstado(estadoCarga, "Cargando estadísticas…");
    try {
        const respuesta = await apiFetch("/estadisticas");
        if (!respuesta || !Array.isArray(respuesta.kpis) || !Array.isArray(respuesta.series)) {
            throw new Error("La API devolvió un formato de estadísticas no válido.");
        }
        pintarKpis(respuesta.kpis);
        destruirGraficos();
        pintarGraficos(respuesta.series);
        const fecha = new Date(respuesta.generadoEn);
        document.querySelector("#generado-en").textContent = Number.isNaN(fecha.getTime())
            ? ""
            : `Datos generados: ${new Intl.DateTimeFormat("es-ES", { dateStyle: "medium", timeStyle: "short" }).format(fecha)}`;
        mostrarEstado(estadoCarga, "Estadísticas actualizadas.");
    } catch (error) {
        destruirGraficos();
        mostrarEstado(estadoCarga, error.message || "No se han podido cargar las estadísticas.", true);
    } finally {
        botonActualizar.disabled = false;
    }
}

formularioExportacion.addEventListener("submit", async (evento) => {
    evento.preventDefault();
    botonDescargar.disabled = true;
    mostrarEstado(estadoExportacion, "Preparando el archivo CSV…");
    try {
        await descargarFacturasCsv(formularioExportacion);
        mostrarEstado(estadoExportacion, "Descarga preparada.");
    } catch (error) {
        mostrarEstado(estadoExportacion, error.message || "No se ha podido exportar el CSV.", true);
    } finally {
        botonDescargar.disabled = false;
    }
});

botonActualizar.addEventListener("click", cargarEstadisticas);
cargarEstadisticas();
