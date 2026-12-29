package controllers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import models.*;
import play.mvc.Controller;
import services.*;
import java.util.*;

/** Servicios JSON para Android. Comparten la BD y la sesión de Play con la web. */
public class AndroidApi extends Controller {
    private static final int CLIENTE = 1;
    private static final int COCINERO = 2;

    /** Registra un cliente. No se permite escoger el rol desde el móvil. */
    public static void registro(String nombre, String mail, String password) {
        nombre = nombre == null ? "" : nombre.trim();
        mail = mail == null ? "" : mail.trim().toLowerCase(Locale.ROOT);
        if (nombre.isEmpty() || nombre.length() > 80 || mail.length() > 150
                || !mail.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
                || password == null || password.length() < 4 || password.length() > 128) {
            falloJson(400, "Revisa nombre, correo y contraseña (mínimo 4 caracteres).");
            return;
        }
        if (User.find("lower(nombre) = ?1 or lower(mail) = ?2",
                nombre.toLowerCase(Locale.ROOT), mail).first() != null) {
            falloJson(409, "El nombre o correo ya está registrado.");
            return;
        }
        User u = new User(CLIENTE, nombre, Application.hashPassword(password), mail).save();
        session.clear();
        session.put("userId", u.id);
        renderJSON(usuario(u));
    }

    /** Comprueba las credenciales existentes y devuelve el perfil sin la contraseña. */
    public static void login(String nombre, String password) {
        if (nombre == null || password == null || nombre.trim().isEmpty() || password.length() > 128) {
            falloJson(400, "Introduce el usuario y la contraseña.");
            return;
        }
        User u = User.find("byNombre", nombre.trim()).first();
        if (u == null || !Application.verifyPassword(password, u.password)
                || (u.tipo != CLIENTE && u.tipo != COCINERO)) {
            falloJson(401, "Usuario o contraseña incorrectos.");
            return;
        }
        session.clear();
        session.put("userId", u.id);
        renderJSON(usuario(u));
    }

    /** Invalida la sesión actual. */
    public static void logout() {
        session.clear();
        renderJSON(respuestaOk());
    }

    /** Devuelve el usuario de la cookie firmada de Play, si sigue conectado. */
    public static void sesion() {
        User u = conectado();
        if (u == null) { falloJson(401, "Inicia sesión."); return; }
        renderJSON(usuario(u));
    }

    /** Devuelve platos, ingredientes y cantidades disponibles, sin exponer modelos JPA. */
    public static void carta() {
        User u = conectado();
        if (u == null) { falloJson(401, "Inicia sesión."); return; }
        JsonArray platos = new JsonArray();
        List<Comida> comidas = Comida.find("order by nombre").fetch();
        for (Comida c : comidas) {
            if (c.precio == null || c.precio <= 0 || !Double.isFinite(c.precio)) continue;
            JsonObject plato = new JsonObject();
            plato.addProperty("id", c.id);
            plato.addProperty("nombre", c.nombre);
            plato.addProperty("centimos", Math.round(c.precio * 100));
            List<LineaComida> lineas = LineaComida.find("comida.id = ?1", c.id).fetch();
            Map<Long, Integer> cantidades = new LinkedHashMap<Long, Integer>();
            List<String> nombres = new ArrayList<String>();
            for (LineaComida lc : lineas) {
                if (lc.ingrediente == null || lc.cantidad <= 0) continue;
                Long id = lc.ingrediente.id;
                cantidades.put(id, cantidades.containsKey(id) ? cantidades.get(id) + lc.cantidad : lc.cantidad);
                nombres.add(lc.ingrediente.nombre);
            }
            int disponible = PedidoService.MAX_CANTIDAD;
            for (Map.Entry<Long, Integer> e : cantidades.entrySet()) {
                Ingrediente i = Ingrediente.findById(e.getKey());
                disponible = Math.min(disponible, i == null ? 0 : i.stock / e.getValue());
            }
            plato.addProperty("disponible", Math.max(0, disponible));
            plato.addProperty("ingredientes", String.join(", ", nombres));
            platos.add(plato);
        }
        JsonObject salida = respuestaOk();
        salida.add("platos", platos);
        renderJSON(salida);
    }

    /**
     * Crea una comanda con todas las líneas del carrito.
     * carrito: pares id:cantidad separados por coma. El precio y el stock se calculan en el servidor.
     */
    public static void pedido(String carrito) {
        User u = conectado();
        if (u == null) { falloJson(401, "Inicia sesión."); return; }
        if (u.tipo != CLIENTE) { falloJson(403, "Solo los clientes hacen pedidos."); return; }
        Map<Long, Integer> compra = PedidoService.leerCarrito(carrito);
        if (compra == null) { falloJson(400, "El carrito está vacío o contiene cantidades inválidas."); return; }

        Pedido pedido;
        try {
            pedido = PedidoService.crear(u, compra);
        } catch (PedidoException e) {
            falloJson(e.codigo, e.getMessage());
            return;
        }
        JsonObject salida = respuestaOk();
        salida.addProperty("id", pedido.id);
        salida.addProperty("centimos", Math.round(pedido.total() * 100));
        salida.addProperty("mensaje", "Pedido realizado correctamente.");
        renderJSON(salida);
    }

    /** Un cliente ve solo sus pedidos. Cocina ve las comandas activas. */
    public static void pedidos() {
        User u = conectado();
        if (u == null) { falloJson(401, "Inicia sesión."); return; }
        List<Pedido> lista;
        if (u.tipo == COCINERO) {
            lista = Pedido.find("estado < ?1 order by fecha asc", 3).fetch();
        } else {
            lista = Pedido.find("usuario.id = ?1 order by fecha desc", u.id).fetch();
        }
        JsonArray datos = new JsonArray();
        for (Pedido p : lista) datos.add(detallePedido(p));
        JsonObject salida = respuestaOk();
        salida.add("pedidos", datos);
        renderJSON(salida);
    }

    /** Cocina puede avanzar los estados 1 → 2 → 3, nunca retrocederlos. */
    public static void estado(Long id, int estado) {
        User u = conectado();
        if (u == null) { falloJson(401, "Inicia sesión."); return; }
        if (u.tipo != COCINERO) { falloJson(403, "Solo cocina puede actualizar pedidos."); return; }
        if (id == null) { falloJson(400, "Falta el identificador."); return; }
        try {
            PedidoService.cambiarEstado(id, estado);
        } catch (PedidoException e) {
            falloJson(e.codigo, e.getMessage());
            return;
        }
        renderJSON(respuestaOk());
    }

    // --- CONSULTAS DE ADMINISTRACIÓN (solo cocina). Respuesta: {"ok":true,"datos":[...]} ---

    public static void consultaVentas(int n) {
        exigirCocina();
        responderDatos(ConsultasService.platosMasVendidos(n));
    }

    public static void consultaCliente(String nombre) {
        exigirCocina();
        User cliente = ConsultasService.buscarCliente(nombre);
        if (cliente == null) { falloJson(404, "El cliente no existe."); return; }
        responderDatos(ConsultasService.platosDeCliente(cliente));
    }

    public static void consultaGastos() {
        exigirCocina();
        responderDatos(ConsultasService.gastoPorCliente());
    }

    public static void consultaIngredientes() {
        exigirCocina();
        responderDatos(ConsultasService.ingredientesMasGastados());
    }

    /** Corta la petición si no hay sesión o no es de cocina (renderJSON detiene la ejecución). */
    private static void exigirCocina() {
        User u = conectado();
        if (u == null) falloJson(401, "Inicia sesión.");
        else if (u.tipo != COCINERO) falloJson(403, "Solo cocina puede ver las consultas.");
    }

    private static void responderDatos(JsonArray datos) {
        JsonObject salida = respuestaOk();
        salida.add("datos", datos);
        renderJSON(salida);
    }

    /** Valida la sesión y recupera el usuario sin confiar en un ID enviado por Android. */
    private static User conectado() {
        if (!session.contains("userId")) return null;
        try {
            User u = User.findById(Long.parseLong(session.get("userId")));
            if (u != null && (u.tipo == CLIENTE || u.tipo == COCINERO)) return u;
        } catch (NumberFormatException ignored) {
            // Si la sesión ya no es válida, se pedirá iniciar sesión de nuevo.
        }
        session.clear();
        return null;
    }

    /** Construye la respuesta de perfil sin campos privados. */
    private static JsonObject usuario(User u) {
        JsonObject j = respuestaOk();
        j.addProperty("id", u.id);
        j.addProperty("nombre", u.nombre);
        j.addProperty("tipo", u.tipo);
        return j;
    }

    /** Convierte un pedido y sus líneas en valores simples para evitar ciclos JSON. */
    private static JsonObject detallePedido(Pedido p) {
        JsonObject j = new JsonObject();
        j.addProperty("id", p.id);
        j.addProperty("fecha", p.fecha == null ? 0 : p.fecha.getTime());
        j.addProperty("estado", p.estado);
        j.addProperty("centimos", Math.round(p.total() * 100));
        j.addProperty("cliente", p.usuario == null ? "" : p.usuario.nombre);
        JsonArray lineas = new JsonArray();
        List<LineaPedido> lista = LineaPedido.find("pedido.id = ?1", p.id).fetch();
        for (LineaPedido l : lista) {
            JsonObject item = new JsonObject();
            item.addProperty("idPlato", l.comida == null ? -1 : l.comida.id);
            item.addProperty("nombre", l.comida == null ? "Plato eliminado" : l.comida.nombre);
            item.addProperty("cantidad", l.cantidad);
            lineas.add(item);
        }
        j.add("lineas", lineas);
        return j;
    }

    /** Respuesta estándar de éxito. */
    private static JsonObject respuestaOk() {
        JsonObject salida = new JsonObject();
        salida.addProperty("ok", true);
        return salida;
    }

    /** Devuelve fallo HTTP y mensaje legible, sin mostrar excepciones internas. */
    private static void falloJson(int codigo, String mensaje) {
        JsonObject salida = new JsonObject();
        salida.addProperty("ok", false);
        salida.addProperty("codigo", codigo);
        salida.addProperty("mensaje", mensaje);
        response.status = codigo;
        renderJSON(salida);
    }
}
