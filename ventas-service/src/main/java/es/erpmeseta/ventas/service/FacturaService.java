package es.erpmeseta.ventas.service;

import es.erpmeseta.ventas.client.DatosFiscales;
import es.erpmeseta.ventas.dto.CobroEntrada;
import es.erpmeseta.ventas.dto.CobroRespuesta;
import es.erpmeseta.ventas.dto.FacturaRespuesta;
import es.erpmeseta.ventas.exception.ErrorVentas;
import es.erpmeseta.ventas.exception.ErrorVentas.Tipo;
import es.erpmeseta.ventas.model.Cobro;
import es.erpmeseta.ventas.model.EstadoFactura;
import es.erpmeseta.ventas.model.Factura;
import es.erpmeseta.ventas.model.PedidoVenta;
import es.erpmeseta.ventas.repository.FacturaRepository;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FacturaService {
    private static final String CABECERA_CSV = "numero;fechaEmision;fechaVencimiento;clienteId;nifCliente;"
            + "razonSocialCliente;estado;baseImponible;totalIva;total;totalCobrado;pendiente";
    private final FacturaRepository facturas;
    private final PedidoFacturacionService pedidos;
    private final DatosFiscales datosFiscales;
    private final NumeracionVenta numeracion;
    private final Clock reloj;

    public FacturaService(FacturaRepository facturas, PedidoFacturacionService pedidos,
                          DatosFiscales datosFiscales, NumeracionVenta numeracion, Clock reloj) {
        this.facturas = facturas;
        this.pedidos = pedidos;
        this.datosFiscales = datosFiscales;
        this.numeracion = numeracion;
        this.reloj = reloj;
    }

    /** Una sola transacción: si algo falla, no se gasta número ni cambia el pedido. */
    @Transactional
    public FacturaRespuesta emitir(Long pedidoId) {
        PedidoVenta pedido = pedidos.obtenerPedidoServido(pedidoId);
        var cliente = datosFiscales.buscar(pedido.getClienteId()).orElseThrow(
                () -> new ErrorVentas(Tipo.NO_ENCONTRADO,
                        "Cliente " + pedido.getClienteId() + " no encontrado."));
        LocalDate hoy = LocalDate.now(reloj);
        String numero = numeracion.siguienteFactura(hoy.getYear());
        Factura factura = facturas.save(
                new Factura(numero, hoy, pedido, cliente.nif(), cliente.razonSocial()));
        pedidos.marcarFacturado(pedidoId);
        facturas.flush();
        return FacturaRespuesta.desde(factura, hoy);
    }

    @Transactional(readOnly = true)
    public List<FacturaRespuesta> listar(Long clienteId, EstadoFactura estado) {
        LocalDate hoy = LocalDate.now(reloj);
        List<Factura> encontradas = clienteId == null ? facturas.findAllByOrderByIdDesc()
                : facturas.findByClienteIdOrderByIdDesc(clienteId);
        // El estado se filtra aquí porque VENCIDA no se guarda: se calcula con la fecha de hoy.
        return encontradas.stream()
                .filter(factura -> estado == null || factura.estadoEn(hoy) == estado)
                .map(factura -> FacturaRespuesta.desde(factura, hoy))
                .toList();
    }

    @Transactional(readOnly = true)
    public String exportarCsv(LocalDate desde, LocalDate hasta) {
        if (desde != null && hasta != null && desde.isAfter(hasta)) {
            throw new ErrorVentas(Tipo.DATOS_INVALIDOS, "'desde' debe ser anterior o igual a 'hasta'.");
        }
        LocalDate hoy = LocalDate.now(reloj);
        StringBuilder csv = new StringBuilder(CABECERA_CSV).append('\n');
        for (Factura factura : facturas.buscarParaExportar(EstadoFactura.ANULADA, desde, hasta)) {
            csv.append(String.join(";", factura.getNumero(), factura.getFechaEmision().toString(),
                    factura.getFechaVencimiento().toString(), factura.getClienteId().toString(),
                    campoCsv(factura.getNifCliente()), campoCsv(factura.getRazonSocialCliente()),
                    factura.estadoEn(hoy).name(), factura.getBaseImponible().toPlainString(),
                    factura.getTotalIva().toPlainString(), factura.getTotal().toPlainString(),
                    factura.getTotalCobrado().toPlainString(), factura.getPendiente().toPlainString()))
                    .append('\n');
        }
        return csv.toString();
    }

    private static String campoCsv(String valor) {
        String texto = valor.stripLeading();
        if (valor.startsWith("\t") || valor.startsWith("\r") || valor.startsWith("\n")
                || (!texto.isEmpty() && "=+-@".indexOf(texto.charAt(0)) >= 0)) {
            valor = "'" + valor;
        }
        return "\"" + valor.replace("\"", "\"\"") + "\"";
    }

    @Transactional
    public CobroRespuesta registrarCobro(Long facturaId, CobroEntrada entrada) {
        Factura factura = buscarParaActualizar(facturaId);
        // CobroEntrada ya limita a dos decimales: aquí no se redondea nada.
        Cobro cobro = new Cobro(entrada.fecha(),
                entrada.importe().setScale(2, RoundingMode.UNNECESSARY), entrada.metodo());
        factura.registrarCobro(cobro, LocalDate.now(reloj));
        facturas.flush();
        return CobroRespuesta.desde(cobro);
    }

    @Transactional
    public FacturaRespuesta anular(Long facturaId) {
        Factura factura = buscarParaActualizar(facturaId);
        factura.anular();
        return FacturaRespuesta.desde(factura, LocalDate.now(reloj));
    }

    private Factura buscarParaActualizar(Long id) {
        return facturas.buscarParaActualizar(id).orElseThrow(
                () -> new ErrorVentas(Tipo.NO_ENCONTRADO, "Factura " + id + " no encontrada."));
    }
}
