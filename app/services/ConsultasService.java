package services;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import models.User;
import play.db.jpa.JPA;
import java.util.List;

/** Les quatre consultes d'administració. Les fan servir la web (Admin) i l'API d'Android. */
public class ConsultasService {

    /** 1. Plats més venuts, amb un mínim de n unitats. Taules: Comida i LineaPedido. */
    public static JsonArray platosMasVendidos(int n) {
        // left join: així també surten els plats que no ha demanat ningú (si n és 0).
        List<Object[]> filas = JPA.em().createQuery(
                "select c.nombre, coalesce(sum(lp.cantidad), 0) "
                + "from Comida c left join c.lineaspedido lp "
                + "group by c.id, c.nombre "
                + "having coalesce(sum(lp.cantidad), 0) >= :n "
                + "order by coalesce(sum(lp.cantidad), 0) desc, c.nombre", Object[].class)
                .setParameter("n", (long) n)
                .getResultList();
        return aJson(filas, "nombre", "totalVentas");
    }

    /** 2. Plats que ha demanat un client. Taules: Pedido, LineaPedido i Comida. */
    public static JsonArray platosDeCliente(User cliente) {
        List<Object[]> filas = JPA.em().createQuery(
                "select c.nombre, sum(lp.cantidad) "
                + "from LineaPedido lp join lp.pedido p join lp.comida c "
                + "where p.usuario.id = :id "
                + "group by c.id, c.nombre "
                + "order by sum(lp.cantidad) desc, c.nombre", Object[].class)
                .setParameter("id", cliente.id)
                .getResultList();
        return aJson(filas, "nombre", "cantidad");
    }

    /** 3. Comandes i despesa total de cada client. Taules: User, Pedido i LineaPedido. */
    public static JsonArray gastoPorCliente() {
        // count(distinct): una comanda amb tres línies s'ha de comptar una sola vegada.
        List<Object[]> filas = JPA.em().createQuery(
                "select u.nombre, count(distinct p.id), coalesce(sum(lp.cantidad * lp.precio_unitario), 0.0) "
                + "from User u left join u.pedidos p left join p.lineaspedido lp "
                + "where u.tipo = :tipo "
                + "group by u.id, u.nombre "
                + "order by coalesce(sum(lp.cantidad * lp.precio_unitario), 0.0) desc, u.nombre", Object[].class)
                .setParameter("tipo", User.CLIENTE)
                .getResultList();
        for (Object[] fila : filas) {
            fila[2] = Math.round(((Number) fila[2]).doubleValue() * 100);   // d'euros a cèntims
        }
        return aJson(filas, "nombre", "pedidos", "centimos");
    }

    /**
     * 4. Ingredients més gastats. Taules: LineaPedido, Comida, LineaComida i Ingrediente.
     * Per cada línia: unitats demanades del plat x quantitat d'ingredient que porta cada plat.
     */
    public static JsonArray ingredientesMasGastados() {
        List<Object[]> filas = JPA.em().createQuery(
                "select i.nombre, sum(lp.cantidad * lc.cantidad), i.stock "
                + "from LineaPedido lp join lp.comida c join c.lineascomida lc join lc.ingrediente i "
                + "group by i.id, i.nombre, i.stock "
                + "order by sum(lp.cantidad * lc.cantidad) desc, i.nombre", Object[].class)
                .getResultList();
        return aJson(filas, "nombre", "gastado", "stock");
    }

    /** Busca un client pel nom, sense distingir majúscules. Null si no existeix. */
    public static User buscarCliente(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) return null;
        return User.find("lower(nombre) = ?1 and tipo = ?2",
                nombre.trim().toLowerCase(), User.CLIENTE).first();
    }

    /** Converteix les files en JSON: la primera columna és text i la resta, números. */
    private static JsonArray aJson(List<Object[]> filas, String... columnas) {
        JsonArray lista = new JsonArray();
        for (Object[] fila : filas) {
            JsonObject item = new JsonObject();
            item.addProperty(columnas[0], (String) fila[0]);
            for (int i = 1; i < columnas.length; i++) {
                item.addProperty(columnas[i], (Number) fila[i]);
            }
            lista.add(item);
        }
        return lista;
    }
}
