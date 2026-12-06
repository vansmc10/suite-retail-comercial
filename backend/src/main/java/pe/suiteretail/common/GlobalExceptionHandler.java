package pe.suiteretail.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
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
        return construir(HttpStatus.UNPROCESSABLE_CONTENT, "Operación no permitida", e.getMessage(), req);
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

    /**
     * Un parámetro de la ruta o de la consulta con un tipo que no corresponde:
     * {@code /api/productos/abc}, {@code ?desde=ayer}, {@code ?categoriaId=xx}.
     * Es un error del cliente (400), no del servidor.
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail tipoInvalido(MethodArgumentTypeMismatchException e, HttpServletRequest req) {
        // Se describe el formato esperado en palabras: el nombre de la clase
        // Java (Long, LocalDate…) es un detalle interno que no debe salir.
        Class<?> tipo = e.getRequiredType();
        String esperado;
        if (tipo != null && Number.class.isAssignableFrom(tipo) || tipo == long.class || tipo == int.class) {
            esperado = "un número";
        } else if (tipo != null && java.time.temporal.Temporal.class.isAssignableFrom(tipo)) {
            esperado = "una fecha con formato AAAA-MM-DD";
        } else if (tipo == Boolean.class || tipo == boolean.class) {
            esperado = "true o false";
        } else {
            esperado = "otro formato";
        }
        return construir(HttpStatus.BAD_REQUEST, "Parámetro inválido",
                "El valor de '" + e.getName() + "' no es válido: se esperaba " + esperado + ".", req);
    }

    /**
     * El cuerpo no se pudo leer: JSON mal formado o un valor que no encaja en
     * el campo, como un tipo de ajuste que no existe. También es un 400.
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ProblemDetail cuerpoIlegible(HttpMessageNotReadableException e, HttpServletRequest req) {
        return construir(HttpStatus.BAD_REQUEST, "Datos inválidos",
                "El cuerpo de la petición no es un JSON válido o algún campo tiene un valor no permitido.", req);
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
