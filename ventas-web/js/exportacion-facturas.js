import { apiFetch } from "./api.js";

export async function descargarFacturasCsv(formulario) {
    const { desde, hasta } = formulario.elements;
    if (desde.value && hasta.value && desde.value > hasta.value) {
        throw new Error("La fecha inicial debe ser anterior o igual a la fecha final.");
    }

    const filtros = new URLSearchParams();
    if (desde.value) filtros.set("desde", desde.value);
    if (hasta.value) filtros.set("hasta", hasta.value);
    const ruta = filtros.size ? `/facturas/export.csv?${filtros}` : "/facturas/export.csv";
    const csv = await apiFetch(ruta);
    if (typeof csv !== "string") {
        throw new Error("La API no devolvió un archivo CSV válido.");
    }

    // La marca UTF-8 ayuda a Excel a reconocer los acentos al abrir el archivo.
    const url = URL.createObjectURL(new Blob(["\uFEFF", csv], { type: "text/csv;charset=utf-8" }));
    const enlace = document.createElement("a");
    enlace.href = url;
    enlace.download = "facturas.csv";
    document.body.append(enlace);
    enlace.click();
    enlace.remove();
    window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
