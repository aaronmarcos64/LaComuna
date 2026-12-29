package services;

import models.*;
import play.db.jpa.JPA;
import javax.persistence.LockModeType;
import java.util.*;

/** Lògica de les comandes. La fan servir la web (Client, Admin) i l'API d'Android. */
public class PedidoService {
    public static final int MAX_CANTIDAD = 10;

    /** Converteix "id:quantitat,id:quantitat" en un mapa. Retorna null si no és vàlid. */
    public static Map<Long, Integer> leerCarrito(String carrito) {
        if (carrito == null || carrito.trim().isEmpty() || carrito.length() > 1500) return null;
        String[] pares = carrito.split(",", -1);
        if (pares.length > 50) return null;
        Map<Long, Integer> compra = new LinkedHashMap<Long, Integer>();
        try {
            for (String par : pares) {
                String[] partes = par.split(":", -1);
                if (partes.length != 2) return null;
                long id = Long.parseLong(partes[0]);
                int cantidad = Integer.parseInt(partes[1]);
                if (id <= 0 || cantidad < 1 || cantidad > MAX_CANTIDAD || compra.containsKey(id)) return null;
                compra.put(id, cantidad);
            }
        } catch (NumberFormatException e) { return null; }
        return compra;
    }

    /** Crea UNA comanda amb una línia per cada plat del carret i descompta l'estoc. */
    public static Pedido crear(User usuario, Map<Long, Integer> compra) throws PedidoException {
        List<Comida> platos = new ArrayList<Comida>();
        // Un ingrediente puede aparecer en varios platos: sumamos todas sus unidades necesarias.
        Map<Long, Integer> necesarios = new TreeMap<Long, Integer>();
        for (Map.Entry<Long, Integer> e : compra.entrySet()) {
            Comida c = Comida.findById(e.getKey());
            if (c == null || c.precio == null || c.precio <= 0 || !Double.isFinite(c.precio)
                    || c.precio > 10000) {
                throw new PedidoException(400, "Un plato ya no está disponible.", null);
            }
            platos.add(c);
            List<LineaComida> lineas = LineaComida.find("comida.id = ?1", c.id).fetch();
            for (LineaComida lc : lineas) {
                if (lc.ingrediente == null || lc.cantidad <= 0 || lc.cantidad > 10000) {
                    throw new PedidoException(400, "Hay un ingrediente inválido en la carta.", null);
                }
                sumar(necesarios, lc.ingrediente.id, lc.cantidad * e.getValue());
            }
        }

        // Bloqueamos las filas para que dos pedidos a la vez no gasten el mismo stock.
        Map<Long, Ingrediente> ingredientes = new LinkedHashMap<Long, Ingrediente>();
        for (Map.Entry<Long, Integer> e : necesarios.entrySet()) {
            Ingrediente i = bloquear(Ingrediente.class, e.getKey());
            if (i == null || i.stock < e.getValue()) {
                String nombre = i == null ? "un ingrediente" : i.nombre;
                throw new PedidoException(409, "No hay suficiente stock de " + nombre + ".", nombre);
            }
            ingredientes.put(e.getKey(), i);
        }

        // Solo modificamos la base de datos si se ha validado TODO.
        for (Map.Entry<Long, Integer> e : necesarios.entrySet()) {
            Ingrediente i = ingredientes.get(e.getKey());
            i.stock -= e.getValue();
            i.save();
        }
        Pedido pedido = new Pedido(new Date(), Pedido.PENDIENTE, usuario).save();
        for (Comida c : platos) {
            double precio = Math.round(c.precio * 100) / 100.0;
            LineaPedido linea = new LineaPedido(precio, compra.get(c.id), pedido, c).save();
            pedido.lineaspedido.add(linea);
        }
        return pedido;
    }

    /** Esborra una comanda. Si encara estava pendent, torna els ingredients a l'estoc. */
    public static void eliminar(Pedido pedido) {
        if (pedido.estado == Pedido.PENDIENTE) {
            Map<Long, Integer> devolver = new TreeMap<Long, Integer>();
            List<LineaPedido> lineas = LineaPedido.find("pedido.id = ?1", pedido.id).fetch();
            for (LineaPedido lp : lineas) {
                if (lp.comida == null) continue;
                List<LineaComida> receta = LineaComida.find("comida.id = ?1", lp.comida.id).fetch();
                for (LineaComida lc : receta) {
                    if (lc.ingrediente != null) sumar(devolver, lc.ingrediente.id, lc.cantidad * lp.cantidad);
                }
            }
            for (Map.Entry<Long, Integer> e : devolver.entrySet()) {
                Ingrediente i = bloquear(Ingrediente.class, e.getKey());
                i.stock += e.getValue();
                i.save();
            }
        }
        LineaPedido.delete("pedido.id = ?1", pedido.id);
        Pedido.delete("id = ?1", pedido.id);
    }

    /** Avança l'estat d'una comanda: 1 → 2 → 3. No es pot saltar cap pas ni tornar enrere. */
    public static void cambiarEstado(Long id, int nuevo) throws PedidoException {
        Pedido p = bloquear(Pedido.class, id);
        if (p == null) throw new PedidoException(404, "El pedido no existe.", null);
        if (nuevo > Pedido.LISTO || nuevo != p.estado + 1) {
            throw new PedidoException(409, "El estado ha cambiado. Actualiza la lista.", null);
        }
        p.estado = nuevo;
        p.save();
    }

    /** Llegeix una fila i la bloqueja fins al final de la petició. Null si no existeix. */
    public static <T> T bloquear(Class<T> clase, Long id) {
        if (id == null) return null;
        T fila = JPA.em().find(clase, id, LockModeType.PESSIMISTIC_WRITE);
        if (fila != null) JPA.em().refresh(fila, LockModeType.PESSIMISTIC_WRITE);
        return fila;
    }

    private static void sumar(Map<Long, Integer> mapa, Long id, int unidades) {
        mapa.put(id, unidades + (mapa.containsKey(id) ? mapa.get(id) : 0));
    }
}
