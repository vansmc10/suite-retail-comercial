package pe.suiteretail.inventario;

/** De dónde viene un movimiento de stock. */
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

    /** Cómo se nombra en pantalla. */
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
