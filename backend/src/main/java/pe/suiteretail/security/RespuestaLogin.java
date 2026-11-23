package pe.suiteretail.security;

import java.math.BigDecimal;

/** Lo que recibe Angular tras un login correcto. */
public record RespuestaLogin(
        String token,
        long expiraEnSegundos,
        Perfil usuario) {

    public record Perfil(
            Long id,
            String nombre,
            String email,
            String cargo,
            String rol,
            boolean superadmin,
            EmpresaResumen empresa) { }

    public record EmpresaResumen(
            Long id,
            String razonSocial,
            String nombreComercial,
            String moneda,
            String simboloMoneda,
            String colorMarca,
            BigDecimal igv) { }
}
