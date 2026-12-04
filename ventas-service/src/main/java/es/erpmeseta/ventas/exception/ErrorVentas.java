package es.erpmeseta.ventas.exception;

public class ErrorVentas extends RuntimeException {
    public enum Tipo {
        DATOS_INVALIDOS, NO_ENCONTRADO, CONFLICTO, DEPENDENCIA_NO_DISPONIBLE
    }

    private final Tipo tipo;

    public ErrorVentas(Tipo tipo, String mensaje) {
        super(mensaje);
        this.tipo = tipo;
    }

    public Tipo getTipo() {
        return tipo;
    }
}
