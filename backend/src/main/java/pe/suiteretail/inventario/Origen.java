package pe.suiteretail.inventario;

/**
 * De dónde viene un movimiento de stock.
 *
 * <p>Se guarda en {@code movimientos_kardex.origen} y es lo que permite
 * responder "¿por qué cambió este stock?" sin ambigüedad. Los valores
 * coinciden con los que documenta el esquema.
 */
public enum Origen {

    VENTA("venta", "Ventas"),
    COMPRA("compra", "Compras"),
    DEVOLUCION("devolucion", "Devoluciones"),
    ANULACION("anulacion", "Anulaciones"),
    AJUSTE("ajuste", "Ajustes de inventario"),
    TRASLADO_ENTRADA("traslado_entrada", "Traslados (entrada)"),
    TRASLADO_SALIDA("traslado_salida", "Traslados (salida)"),
    IMPORTACION("importacion", "Importación inicial");

    private final String valor;
    private final String etiqueta;

    Origen(String valor, String etiqueta) {
        this.valor = valor;
        this.etiqueta = etiqueta;
    }

    /** El texto que viaja a la base. */
    public String valor() {
        return valor;
    }

    /**
     * Cómo se nombra en pantalla.
     *
     * <p>Vive aquí y no en el frontend para que añadir un origen nuevo sea
     * tocar un solo sitio. El desplegable del kardex se arma con esta lista.
     */
    public String etiqueta() {
        return etiqueta;
    }

    /** El origen cuyo valor coincide, o vacío si no hay ninguno. */
    public static java.util.Optional<Origen> desde(String valor) {
        if (valor == null || valor.isBlank()) {
            return java.util.Optional.empty();
        }
        return java.util.Arrays.stream(values())
                .filter(o -> o.valor.equalsIgnoreCase(valor.trim()))
                .findFirst();
    }
}
