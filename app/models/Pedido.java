
package models;
import play.db.jpa.Model;
import javax.persistence.Entity;
import javax.persistence.ManyToOne;
import javax.persistence.OneToMany;

import java.util.ArrayList;
import java.util.Date;

import java.util.List;

@Entity
public class Pedido extends Model {
    // Valors possibles de "estado"
    public static final int PENDIENTE = 1;
    public static final int EN_PREPARACION = 2;
    public static final int LISTO = 3;

    public Date fecha;
    public int estado;
    @ManyToOne
    public User usuario;
    @OneToMany(mappedBy = "pedido")
    public List<LineaPedido> lineaspedido = new ArrayList<LineaPedido>();

    public Pedido(Date fecha, int estado, User usuario) {
        this.fecha = fecha;
        this.estado = estado;
        this.usuario = usuario;
    }

    public Pedido() {}

    // El total no es guarda a la BD: es calcula sumant les línies.
    public double total() {
        double suma = 0;
        for (LineaPedido lp : lineaspedido) {
            suma += lp.cantidad * lp.precio_unitario;
        }
        return suma;
    }

    // Text de l'estat per mostrar-lo a la web.
    public String nombreEstado() {
        if (estado == PENDIENTE) return "Pendent";
        if (estado == EN_PREPARACION) return "En preparació";
        if (estado == LISTO) return "Llest";
        return "Desconegut";
    }
}
