// Menú común del módulo ventas-web.
// Las pantallas incluyen <nav data-menu-comun aria-label="Menú principal"></nav>
// y cargan este archivo como módulo ES: <script type="module" src="./js/menu.js"></script>.

const rutaComun = new URL("../css/comun.css", import.meta.url).href;
const estilosYaCargados = [...document.querySelectorAll('link[rel="stylesheet"]')]
    .some((link) => {
        try {
            return new URL(link.href, document.baseURI).href === rutaComun;
        } catch {
            return false;
        }
    });

// Respaldo para que las pantallas nuevas también reciban los estilos comunes.
if (!estilosYaCargados) {
    const estilos = document.createElement("link");
    estilos.rel = "stylesheet";
    estilos.href = rutaComun;
    estilos.dataset.estilosComunes = "true";
    document.head.append(estilos);
}

const menu = document.querySelector("[data-menu-comun]");

if (menu) {
    const paginaActual = window.location.pathname.split("/").pop() || "index.html";

    const enlaces = [
        { href: "./index.html", texto: "Inicio", paginas: ["", "index.html"] },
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
