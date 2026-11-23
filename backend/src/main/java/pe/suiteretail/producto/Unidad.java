package pe.suiteretail.producto;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import pe.suiteretail.common.EntidadAuditable;

/**
 * Unidad de medida (unidad, kilogramo, litro...).
 *
 * <p>{@code codigoSunat} es el código del catálogo 03 de SUNAT —  NIU, KGM,
 * MTR, LTR— y es obligatorio: va literalmente en el XML de la factura
 * electrónica. Un producto con la unidad mal codificada hace que SUNAT
 * rechace el comprobante, así que no es un adorno del formulario.
 */
@Entity
@Table(name = "unidades")
public class Unidad extends EntidadAuditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "empresa_id", nullable = false, updatable = false)
    private Long empresaId;

    @Column(nullable = false, length = 60)
    private String nombre;

    @Column(nullable = false, length = 15)
    private String abreviatura;

    @Column(name = "codigo_sunat", nullable = false, length = 3)
    private String codigoSunat = "NIU";

    @Column(nullable = false)
    private boolean activo = true;

    protected Unidad() { }

    public Long getId()            { return id; }
    public Long getEmpresaId()     { return empresaId; }
    public String getNombre()      { return nombre; }
    public String getAbreviatura() { return abreviatura; }
    public String getCodigoSunat() { return codigoSunat; }
    public boolean isActivo()      { return activo; }
}
