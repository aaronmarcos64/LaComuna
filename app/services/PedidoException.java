package services;

/** Error al fer una comanda: plat que ja no existeix o falta d'estoc. */
public class PedidoException extends Exception {
    public final int codigo;          // codi HTTP que retorna l'API d'Android
    public final String ingrediente;  // ingredient sense estoc, o null si l'error és un altre

    public PedidoException(int codigo, String mensaje, String ingrediente) {
        super(mensaje);
        this.codigo = codigo;
        this.ingrediente = ingrediente;
    }
}
