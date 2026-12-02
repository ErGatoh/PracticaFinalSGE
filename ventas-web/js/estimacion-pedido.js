function aCentimos(euros) {
    return BigInt(Math.round(euros * 100));
}

export function estimarImporteLinea(precioUnitario, cantidad, descuento, porcentajeIva) {
    // La vista estima en céntimos. El servidor confirma los importes al guardar.
    const factor = 10000n - aCentimos(descuento);
    const base = (aCentimos(precioUnitario) * BigInt(cantidad) * factor + 5000n) / 10000n;
    const iva = (base * BigInt(porcentajeIva) + 50n) / 100n;
    return { base, iva };
}
