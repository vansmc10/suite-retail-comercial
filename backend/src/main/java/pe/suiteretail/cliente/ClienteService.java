package pe.suiteretail.cliente;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.tenant.TenantContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Reglas del módulo de Clientes. */
@Service
public class ClienteService {
    /** Longitud exacta de cada documento peruano que la tiene. */
    private static final Map<String, Integer> DIGITOS = Map.of(
            "DNI", 8,
            "RUC", 11);

    private final ClienteRepository clientes;

    public ClienteService(ClienteRepository clientes) {
        this.clientes = clientes;
    }

    @Transactional(readOnly = true)
    public Page<ClienteDtos.Resumen> buscar(String texto, Boolean soloActivos,
                                            Boolean soloCredito, Pageable pagina) {
        String limpio = (texto == null || texto.isBlank()) ? null : texto.trim();
        return clientes.buscar(limpio, soloActivos, soloCredito, pagina)
                .map(ClienteDtos.Resumen::de);
    }

    /** Clientes activos para el desplegable de Ventas. */
    @Transactional(readOnly = true)
    public List<ClienteDtos.Opcion> opciones() {
        return clientes.findByEliminadoEnIsNullAndActivoTrueOrderByNombreAsc().stream()
                .map(c -> new ClienteDtos.Opcion(c.getId(), c.getNombre(),
                                                 c.getNumeroDocumento(), c.getCreditoLimite()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ClienteDtos.Detalle obtener(Long id) {
        return ClienteDtos.Detalle.de(buscarVivo(id));
    }

    @Transactional
    public ClienteDtos.Detalle crear(ClienteDtos.Guardar datos) {
        String documento = comprobarDocumento(datos, null);

        Cliente cliente = Cliente.nuevo(TenantContext.empresaId(), datos.nombre().trim());
        aplicar(cliente, datos, documento);
        return ClienteDtos.Detalle.de(clientes.save(cliente));
    }

    @Transactional
    public ClienteDtos.Detalle actualizar(Long id, ClienteDtos.Guardar datos) {
        Cliente cliente = buscarVivo(id);
        String documento = comprobarDocumento(datos, id);

        aplicar(cliente, datos, documento);
        return ClienteDtos.Detalle.de(cliente);
    }

    /** Da de baja un cliente. */
    @Transactional
    public void eliminar(Long id) {
        buscarVivo(id).eliminar();
    }

    private Cliente buscarVivo(Long id) {
        return clientes.findByIdAndEliminadoEnIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Cliente", id));
    }

    private String comprobarDocumento(ClienteDtos.Guardar datos, Long idExcluido) {
        String documento = datos.numeroDocumento() == null
                ? null
                : datos.numeroDocumento().trim();

        if (documento == null || documento.isEmpty()) {
            return null;
        }

        String tipo = datos.tipoDocumento() == null ? "DNI" : datos.tipoDocumento();
        Integer digitos = DIGITOS.get(tipo);

        if (digitos != null && !documento.matches("\\d{" + digitos + "}")) {
            throw new ReglaNegocioException(
                    "Un " + tipo + " son " + digitos + " dígitos, sin letras ni guiones.");
        }

        if (clientes.existeDocumento(documento, idExcluido)) {
            String quien = clientes.quienUsaElDocumento(documento).orElse(null);
            throw new ReglaNegocioException(
                    "El documento " + documento + " ya está registrado"
                    + (quien == null ? "." : " a nombre de '" + quien + "'."));
        }
        return documento;
    }

    private static void aplicar(Cliente cliente, ClienteDtos.Guardar datos, String documento) {
        cliente.actualizar(
                datos.tipoDocumento() == null ? "DNI" : datos.tipoDocumento(),
                documento,
                datos.nombre().trim(),
                vacioComoNulo(datos.telefono()),
                vacioComoNulo(datos.email()),
                vacioComoNulo(datos.direccion()),
                datos.creditoLimite() == null ? BigDecimal.ZERO : datos.creditoLimite(),
                datos.activo() == null || datos.activo());
    }

    /** Un campo opcional vacío es ausencia de dato, no cadena vacía. */
    private static String vacioComoNulo(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
