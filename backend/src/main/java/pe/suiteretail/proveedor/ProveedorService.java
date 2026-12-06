package pe.suiteretail.proveedor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.suiteretail.common.RecursoNoEncontradoException;
import pe.suiteretail.common.ReglaNegocioException;
import pe.suiteretail.tenant.TenantContext;

import java.util.List;
import java.util.Map;

/** Reglas del módulo de Proveedores. */
@Service
public class ProveedorService {
    /** Longitud exacta de cada documento peruano. */
    private static final Map<String, Integer> DIGITOS = Map.of(
            "RUC", 11,
            "DNI", 8);

    private final ProveedorRepository proveedores;

    public ProveedorService(ProveedorRepository proveedores) {
        this.proveedores = proveedores;
    }

    @Transactional(readOnly = true)
    public Page<ProveedorDtos.Resumen> buscar(String texto, Boolean soloActivos, Pageable pagina) {
        String limpio = (texto == null || texto.isBlank()) ? null : texto.trim();
        return proveedores.buscar(limpio, soloActivos, pagina).map(ProveedorDtos.Resumen::de);
    }

    /** Proveedores activos para el desplegable de Compras. */
    @Transactional(readOnly = true)
    public List<ProveedorDtos.Opcion> opciones() {
        return proveedores.findByEliminadoEnIsNullAndActivoTrueOrderByRazonSocialAsc()
                .stream()
                .map(p -> new ProveedorDtos.Opcion(
                        p.getId(), p.getRazonSocial(), p.getNumeroDocumento()))
                .toList();
    }

    @Transactional(readOnly = true)
    public ProveedorDtos.Detalle obtener(Long id) {
        return ProveedorDtos.Detalle.de(buscarVivo(id));
    }

    @Transactional
    public ProveedorDtos.Detalle crear(ProveedorDtos.Guardar datos) {
        String documento = comprobarDocumento(datos, null);

        Proveedor proveedor = Proveedor.nuevo(TenantContext.empresaId(),
                                              datos.razonSocial().trim());
        aplicar(proveedor, datos, documento);
        return ProveedorDtos.Detalle.de(proveedores.save(proveedor));
    }

    @Transactional
    public ProveedorDtos.Detalle actualizar(Long id, ProveedorDtos.Guardar datos) {
        Proveedor proveedor = buscarVivo(id);
        String documento = comprobarDocumento(datos, id);

        aplicar(proveedor, datos, documento);
        return ProveedorDtos.Detalle.de(proveedor);
    }

    /** Da de baja un proveedor. */
    @Transactional
    public void eliminar(Long id) {
        buscarVivo(id).eliminar();
    }

    private Proveedor buscarVivo(Long id) {
        return proveedores.findByIdAndEliminadoEnIsNull(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Proveedor", id));
    }

    /** Normaliza el documento y comprueba que sea válido y que esté libre. */
    private String comprobarDocumento(ProveedorDtos.Guardar datos, Long idExcluido) {
        String documento = datos.numeroDocumento() == null
                ? null
                : datos.numeroDocumento().trim();

        if (documento == null || documento.isEmpty()) {
            return null;
        }

        String tipo = datos.tipoDocumento() == null ? "RUC" : datos.tipoDocumento();
        Integer digitos = DIGITOS.get(tipo);

        if (digitos != null) {
            if (!documento.matches("\\d{" + digitos + "}")) {
                throw new ReglaNegocioException(
                        "Un " + tipo + " son " + digitos + " dígitos, sin letras ni guiones.");
            }
        }

        if (proveedores.existeDocumento(documento, idExcluido)) {
            String quien = proveedores.quienUsaElDocumento(documento).orElse(null);
            throw new ReglaNegocioException(
                    "El documento " + documento + " ya está registrado"
                    + (quien == null ? "." : " a nombre de '" + quien + "'."));
        }
        return documento;
    }

    private static void aplicar(Proveedor proveedor,
                                ProveedorDtos.Guardar datos,
                                String documento) {
        proveedor.actualizar(
                datos.tipoDocumento() == null ? "RUC" : datos.tipoDocumento(),
                documento,
                datos.razonSocial().trim(),
                vacioComoNulo(datos.contacto()),
                vacioComoNulo(datos.telefono()),
                vacioComoNulo(datos.email()),
                vacioComoNulo(datos.direccion()),
                datos.activo() == null || datos.activo());
    }

    /** Un campo opcional que llega vacío es ausencia de dato, no cadena vacía. */
    private static String vacioComoNulo(String valor) {
        if (valor == null) {
            return null;
        }
        String limpio = valor.trim();
        return limpio.isEmpty() ? null : limpio;
    }
}
