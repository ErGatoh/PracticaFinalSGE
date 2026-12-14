const menu = document.querySelector("[data-menu-comun]");

if (menu) {
    const paginaActual = window.location.pathname.split("/").pop() || "index.html";

    const enlaces = [
        { href: "./index.html", texto: "Inicio", paginas: ["index.html"] },
        { href: "./pedidos.html", texto: "Pedidos", paginas: ["pedidos.html", "pedido-detalle.html"] },
        { href: "./pedido-formulario.html", texto: "Crear pedido", paginas: ["pedido-formulario.html"] },
        { href: "./facturas.html", texto: "Facturas", paginas: ["facturas.html", "factura-detalle.html"] },
        { href: "./estadisticas.html", texto: "Estadísticas", paginas: ["estadisticas.html"] },
        { href: "http://localhost:8080", texto: "Volver al portal" },
    ];

    const fragmento = document.createDocumentFragment();
    for (const item of enlaces) {
        const enlace = document.createElement("a");
        enlace.href = item.href;
        enlace.textContent = item.texto;

        if (item.paginas?.includes(paginaActual)) {
            enlace.setAttribute("aria-current", "page");
        }

        fragmento.append(enlace);
    }

    menu.classList.add("menu-principal");
    menu.replaceChildren(fragmento);
}
