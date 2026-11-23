package pe.suiteretail.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pe.suiteretail.security.CredencialesInvalidasException;

import java.net.URI;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Traduce excepciones a respuestas JSON uniformes (RFC 7807).
 *
 * <p>Angular recibe siempre la misma forma, así que el interceptor de errores
 * del frontend se escribe una sola vez.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(CredencialesInvalidasException.class)
    public ProblemDetail credenciales(CredencialesInvalidasException e, HttpServletRequest req) {
        return construir(HttpStatus.UNAUTHORIZED, "Credenciales inválidas", e.getMessage(), req);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail accesoDenegado(AccessDeniedException e, HttpServletRequest req) {
        return construir(HttpStatus.FORBIDDEN, "Acceso denegado",
                "Tu rol no tiene permiso para esta operación.", req);
    }

    @ExceptionHandler(RecursoNoEncontradoException.class)
    public ProblemDetail noEncontrado(RecursoNoEncontradoException e, HttpServletRequest req) {
        return construir(HttpStatus.NOT_FOUND, "No encontrado", e.getMessage(), req);
    }

    @ExceptionHandler(ReglaNegocioException.class)
    public ProblemDetail reglaNegocio(ReglaNegocioException e, HttpServletRequest req) {
        return construir(HttpStatus.UNPROCESSABLE_ENTITY, "Operación no permitida", e.getMessage(), req);
    }

    /** Errores de validación: devuelve el detalle campo por campo. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validacion(MethodArgumentNotValidException e, HttpServletRequest req) {
        Map<String, String> errores = new LinkedHashMap<>();
        e.getBindingResult().getFieldErrors()
                .forEach(f -> errores.putIfAbsent(f.getField(), f.getDefaultMessage()));

        ProblemDetail problema = construir(HttpStatus.BAD_REQUEST, "Datos inválidos",
                "Revisa los campos marcados.", req);
        problema.setProperty("errores", errores);
        return problema;
    }

    /** Red de seguridad: nunca se filtra el detalle interno al cliente. */
    @ExceptionHandler(Exception.class)
    public ProblemDetail inesperado(Exception e, HttpServletRequest req) {
        String referencia = Long.toHexString(System.nanoTime());
        log.error("Error inesperado [{}] en {}", referencia, req.getRequestURI(), e);

        ProblemDetail problema = construir(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno",
                "Ocurrió un error inesperado. Referencia: " + referencia, req);
        problema.setProperty("referencia", referencia);
        return problema;
    }

    private ProblemDetail construir(HttpStatus estado, String titulo, String detalle,
                                    HttpServletRequest req) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(estado, detalle);
        problema.setTitle(titulo);
        problema.setType(URI.create("https://suiteretail.pe/errores/" + estado.value()));
        problema.setProperty("momento", OffsetDateTime.now().toString());
        problema.setInstance(URI.create(req.getRequestURI()));
        return problema;
    }
}
