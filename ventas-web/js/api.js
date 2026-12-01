import { API_BASE_URL } from "./config.js";

/**
 * Llama a ventas-service.
 *
 * @param {string} ruta Ruta relativa a /api, por ejemplo "/pedidos" o "/facturas/1".
 * @param {{method?: string, body?: unknown}} opciones
 * @returns {Promise<unknown>} JSON de respuesta o texto si el endpoint devuelve CSV.
 * @throws {Error & {status?: number}} Error HTTP con status y message del servidor.
 */
export async function apiFetch(ruta, { method = "GET", body } = {}) {
    if (typeof ruta !== "string" || !ruta.startsWith("/")) {
        throw new TypeError('La ruta debe comenzar por "/", por ejemplo "/pedidos".');
    }
    if (/^\/api(?:\/|$)/i.test(ruta)) {
        throw new TypeError('No repitas "/api" en la ruta: API_BASE_URL ya incluye ese prefijo.');
    }

    const base = API_BASE_URL.replace(/\/+$/, "");
    const url = `${base}${ruta}`;
    const verbo = String(method || "GET").toUpperCase();
    const headers = {
        Accept: "application/json, text/csv;q=0.9, */*;q=0.8",
    };
    const opcionesFetch = { method: verbo, headers };

    if (body !== undefined) {
        headers["Content-Type"] = "application/json";
        opcionesFetch.body = JSON.stringify(body);
    }

    let respuesta;
    try {
        respuesta = await fetch(url, opcionesFetch);
    } catch (causa) {
        const error = new Error(
            "No se pudo conectar con ventas-service. Comprueba que la API esté arrancada y que la URL sea correcta."
        );
        error.cause = causa;
        throw error;
    }

    const texto = respuesta.status === 204 ? "" : await respuesta.text();
    let datos = null;
    if (texto) {
        try {
            datos = JSON.parse(texto);
        } catch {
            datos = texto;
        }
    }

    if (!respuesta.ok) {
        const mensaje = datos && typeof datos === "object" && typeof datos.message === "string"
            ? datos.message
            : typeof datos === "string" && datos.trim()
                ? datos
                : `Error HTTP ${respuesta.status}`;
        const error = new Error(mensaje);
        error.status = respuesta.status;
        throw error;
    }

    return datos;
}
