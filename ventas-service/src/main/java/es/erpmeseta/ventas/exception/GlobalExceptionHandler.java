package es.erpmeseta.ventas.exception;

import java.time.Clock;
import java.time.OffsetDateTime;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class GlobalExceptionHandler {
    private final Clock reloj;

    public GlobalExceptionHandler(Clock reloj) {
        this.reloj = reloj;
    }

    @ExceptionHandler(ErrorVentas.class)
    ResponseEntity<RespuestaError> regla(ErrorVentas ex, HttpServletRequest request) {
        HttpStatus estado = switch (ex.getTipo()) {
            case DATOS_INVALIDOS -> HttpStatus.BAD_REQUEST;
            case NO_ENCONTRADO -> HttpStatus.NOT_FOUND;
            case CONFLICTO -> HttpStatus.CONFLICT;
            case DEPENDENCIA_NO_DISPONIBLE -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return respuesta(estado, ex.getMessage(), request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<RespuestaError> cuerpoInvalido(MethodArgumentNotValidException ex,
                                                  HttpServletRequest request) {
        var campo = ex.getBindingResult().getFieldError();
        String mensaje = campo == null ? "Datos del pedido no válidos."
                : "Revisa '" + campo.getField() + "': " + campo.getDefaultMessage() + ".";
        return respuesta(HttpStatus.BAD_REQUEST, mensaje, request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<RespuestaError> jsonInvalido(HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, "El JSON no coincide con el contrato.", request);
    }

    @ExceptionHandler({MethodArgumentTypeMismatchException.class, HandlerMethodValidationException.class,
            ConstraintViolationException.class, MissingServletRequestParameterException.class})
    ResponseEntity<RespuestaError> parametrosInvalidos(HttpServletRequest request) {
        return respuesta(HttpStatus.BAD_REQUEST, "Revisa los identificadores y los filtros.", request);
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<RespuestaError> conflictoConcurrente(HttpServletRequest request) {
        return respuesta(HttpStatus.CONFLICT, "El pedido cambió. Vuelve a cargarlo.", request);
    }

    private ResponseEntity<RespuestaError> respuesta(HttpStatus estado, String mensaje,
                                                    HttpServletRequest request) {
        return ResponseEntity.status(estado)
                .contentType(MediaType.APPLICATION_JSON)
                .body(new RespuestaError(OffsetDateTime.now(reloj), estado.value(), estado.getReasonPhrase(),
                        mensaje, request.getRequestURI()));
    }

    public record RespuestaError(OffsetDateTime timestamp, int status, String error,
                                 String message, String path) {}
}
