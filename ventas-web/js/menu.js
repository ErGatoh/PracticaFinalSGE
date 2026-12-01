// Menú común de ventas-web.
// Cada pantalla debe incluir: <nav data-menu-comun aria-label="Menú principal"></nav>
// y cargar este módulo: <script type="module" src="./js/menu.js"></script>

// Asegura que las pantallas de pedidos/facturas también reciban los estilos comunes.
if (!document.querySelector('link[data-estilos-comunes]')) {
    const estilos = document.createElement("link");
    estilos.rel = "stylesheet";
    estilos.href = new URL("../css/comun.css", import.meta.url).href;
    estilos.dataset.estilosComunes = "true";
    document.head.append(estilos);
}

const menu = document.querySelector("[data-menu-comun]");

if (menu) {
    const paginaActual = window.location.pathname.split("/").pop() || "index.html";
    const enlaces = [
        { href: "./index.html", texto: "Inicio", paginas: ["", "index.html"] },
        { href: "./pedidos.html", texto: "Pedidos", paginas: ["pedidos.html"] },
        { href: "./pedido-formulario.html", texto: "Crear pedido", paginas: ["pedido-formulario.html"] },
        { href: "./pedido-detalle.html", texto: "Detalle del pedido", paginas: ["pedido-detalle.html"] },
        { href: "./facturas.html", texto: "Facturas", paginas: ["facturas.html"] },
        { href: "./factura-detalle.html", texto: "Detalle de factura", paginas: ["factura-detalle.html"] },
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
