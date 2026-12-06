package pe.suiteretail.empresa;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Consola del superadministrador del SaaS: las empresas cliente.
 *
 * <p>Vive bajo {@code /api/admin}, que {@code SecurityConfig} ya reserva al
 * rol de superadministrador. La anotación de clase repite esa regla a
 * propósito: si alguien cambia las rutas de la configuración, esta API no
 * queda abierta por accidente.
 */
@RestController
@RequestMapping("/api/admin/empresas")
@PreAuthorize("hasRole('SUPERADMIN')")
public class EmpresaController {

    private final EmpresaService servicio;

    public EmpresaController(EmpresaService servicio) {
        this.servicio = servicio;
    }

    /** Rubros y planes, para los desplegables del formulario. */
    @GetMapping("/catalogos")
    public EmpresaDtos.Catalogos catalogos() {
        return servicio.catalogos();
    }

    @GetMapping
    public List<EmpresaDtos.Resumen> listar(
            @RequestParam(required = false) String texto,
            @RequestParam(required = false) Boolean activas) {
        return servicio.listar(texto, activas);
    }

    @GetMapping("/{id}")
    public EmpresaDtos.Detalle obtener(@PathVariable Long id) {
        return servicio.obtener(id);
    }

    /** Alta de la empresa junto con su administrador inicial. */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmpresaDtos.Detalle crear(@Valid @RequestBody EmpresaDtos.Alta alta) {
        return servicio.crear(alta);
    }

    @PutMapping("/{id}")
    public EmpresaDtos.Detalle actualizar(@PathVariable Long id,
                                          @Valid @RequestBody EmpresaDtos.Guardar datos) {
        return servicio.actualizar(id, datos);
    }

    /** Activar o desactivar. Desactivar no borra nada: solo corta el acceso. */
    @PatchMapping("/{id}/estado")
    public EmpresaDtos.Detalle cambiarEstado(@PathVariable Long id,
                                             @Valid @RequestBody EmpresaDtos.Estado estado) {
        return servicio.cambiarEstado(id, estado.activo());
    }

    // ------------------------------------------------------------------
    //  Módulos
    // ------------------------------------------------------------------

    @GetMapping("/{id}/modulos")
    public List<EmpresaDtos.ModuloEmpresa> modulos(@PathVariable Long id) {
        return servicio.modulos(id);
    }

    @PutMapping("/{id}/modulos")
    public List<EmpresaDtos.ModuloEmpresa> grabarModulos(
            @PathVariable Long id, @Valid @RequestBody EmpresaDtos.Seleccion seleccion) {
        return servicio.grabarModulos(id, seleccion);
    }

    @PostMapping("/{id}/modulos/segun-rubro")
    public List<EmpresaDtos.ModuloEmpresa> segunRubro(@PathVariable Long id) {
        return servicio.segunRubro(id);
    }

    // ------------------------------------------------------------------
    //  Usuarios
    // ------------------------------------------------------------------

    @GetMapping("/{id}/usuarios")
    public List<EmpresaDtos.UsuarioEmpresa> usuarios(@PathVariable Long id) {
        return servicio.usuarios(id);
    }

    @PostMapping("/{id}/usuarios")
    @ResponseStatus(HttpStatus.CREATED)
    public EmpresaDtos.UsuarioEmpresa crearUsuario(
            @PathVariable Long id, @Valid @RequestBody EmpresaDtos.NuevoUsuario datos) {
        return servicio.crearUsuario(id, datos);
    }

    @PutMapping("/{id}/usuarios/{usuarioId}/clave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cambiarClave(@PathVariable Long id, @PathVariable Long usuarioId,
                             @Valid @RequestBody EmpresaDtos.NuevaClave datos) {
        servicio.cambiarClave(id, usuarioId, datos);
    }

    @PatchMapping("/{id}/usuarios/{usuarioId}/estado")
    public EmpresaDtos.UsuarioEmpresa cambiarEstadoUsuario(
            @PathVariable Long id, @PathVariable Long usuarioId,
            @Valid @RequestBody EmpresaDtos.Estado estado) {
        return servicio.cambiarEstadoUsuario(id, usuarioId, estado.activo());
    }
}
