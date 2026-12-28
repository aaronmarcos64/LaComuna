package controllers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import play.*;
import play.mvc.*;
import java.util.*;
import models.*;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

public class Application extends Controller {

    public static void index() {
        User usuarioConectado = null;
        if (session.contains("userId")) {
            Long id = Long.parseLong(session.get("userId"));
            usuarioConectado = User.findById(id);
        }

        List<Comida> comidas = Comida.findAll();
        List<Ingrediente> ingredientes = Ingrediente.findAll();
        List<Pedido> pedidos = Pedido.find("order by fecha desc").fetch();

        render(usuarioConectado, comidas, ingredientes, pedidos);
    }

    @Util
    public static void cargarDatosPrueba() {
        LineaPedido.deleteAll();
        LineaComida.deleteAll();
        Pedido.deleteAll();
        Comida.deleteAll();
        Ingrediente.deleteAll();
        User.deleteAll();

        User u1 = new User(1, "Aaron", hashPassword("1234"), "aaron@mail.com").save();
        User u2 = new User(1, "Yerald", hashPassword("1234"), "yerald@mail.com").save();

        // Cuenta de cocina para demostrar la aplicación en desarrollo.
        if (Play.mode == Play.Mode.DEV) {
            new User(2, "CocinaDemo", hashPassword("CocinaDemo123"), "cocina@ejemplo.test").save();
        }

        Ingrediente i1 = new Ingrediente(15, "hamburguesa ternera").save();
        Ingrediente i2 = new Ingrediente(15, "pan briox").save();
        Ingrediente i3 = new Ingrediente(20, "formatge cheddar").save();

        Comida c1 = new Comida("Hamburguesa clàssica", 6.5).save();
        Comida c2 = new Comida("Hamburguesa doble", 8.5).save();
        Comida c3 = new Comida("Cheeseburger", 7.5).save();

        new LineaComida(1, c1, i1).save();
        new LineaComida(1, c1, i2).save();

        new LineaComida(2, c2, i1).save();
        new LineaComida(1, c2, i2).save();

        new LineaComida(1, c3, i1).save();
        new LineaComida(1, c3, i2).save();
        new LineaComida(1, c3, i3).save();

        Pedido p1 = new Pedido(8.5, new Date(), 1, u1).save();
        new LineaPedido(8.5, 1, p1, c2).save();

        Pedido p2 = new Pedido(6.5 * 2, new Date(), 1, u2).save();
        new LineaPedido(6.5 * 2, 2, p2, c1).save();
    }

    public static void initbd() {
        cargarDatosPrueba();
        session.clear();
        flash.success("Base de dades reiniciada correctament.");
        index();
    }

    // --- LOGIN Y LOGOUT ---
    public static void loginForm() {
        render();
    }

    public static void login(String n, String pw) {
        User u = User.find("byNombre", n).first();
        if (u != null && verifyPassword(pw, u.password)) {
            session.put("userId", u.id);
            flash.success("Benvingut " + u.nombre + "! Inici de sessió correcte.");
            index();
        } else {
            flash.error("Credencials incorrectes.");
            loginForm();
        }
    }

    public static void logout() {
        session.clear();
        flash.success("Sessió tancada correctament.");
        index();
    }

    //registre d'usuaris
    public static void registreForm() {
        render();
    }

    public static void registre(String nombre, String mail, String password) {
        if (nombre == null || nombre.trim().isEmpty() || mail == null || password == null || password.length() < 4) {
            flash.error("Dades de registre invàlides.");
            registreForm();
        }
        User existente = User.find("byNombre", nombre).first();
        if (existente != null) {
            flash.error("Aquest nom d'usuari ja existeix.");
            registreForm();
        }
        User nuevo = new User(1, nombre, hashPassword(password), mail).save();
        session.put("userId", nuevo.id);
        flash.success("Usuari registrat correctament. Benvingut, " + nuevo.nombre + "!");
        index();
    }

    // --- ALTA I BAIXA DE COMIDES (CARTA) ---
    public static void altaComida(String nombre, Double precio, Long ingredienteId, int cantidadIngrediente) {
        if (nombre == null || nombre.trim().isEmpty() || precio == null || precio <= 0) {
            flash.error("Nom o preu del plat no vàlids.");
            index();
        }
        Comida nueva = new Comida(nombre, precio).save();
        if (ingredienteId != null && cantidadIngrediente > 0) {
            Ingrediente ing = Ingrediente.findById(ingredienteId);
            if (ing != null) {
                new LineaComida(cantidadIngrediente, nueva, ing).save();
            }
        }
        flash.success("Plat '" + nombre + "' afegit a la carta.");
        index();
    }

    public static void bajaComida(Long id) {
        Comida c = Comida.findById(id);
        if (c != null) {
            LineaPedido.delete("comida.id = ?1", c.id);
            LineaComida.delete("comida.id = ?1", c.id);
            c.delete();
            flash.success("Plat eliminat correctament.");
        }
        index();
    }

    // --- ALTA I BAIXA DE COMANDES (PEDIDOS) ---
    public static void crearPedido(Long comidaId, int cantidad) {
        if (!session.contains("userId")) {
            flash.error("Has d'iniciar sessió per fer una comanda.");
            loginForm();
        }

        User usuario = User.findById(Long.parseLong(session.get("userId")));
        Comida comida = Comida.findById(comidaId);

        if (comida == null || cantidad <= 0) {
            flash.error("Producte o quantitat no vàlids.");
            index();
        }

        for (LineaComida lc : comida.lineascomida) {
            int necesario = lc.cantidad * cantidad;
            if (lc.ingrediente.stock < necesario) {
                flash.error("No hi ha prou estoc de " + lc.ingrediente.nombre + " (disponible: " + lc.ingrediente.stock + ").");
                index();
            }
        }

        for (LineaComida lc : comida.lineascomida) {
            lc.ingrediente.stock -= (lc.cantidad * cantidad);
            lc.ingrediente.save();
        }

        double total = comida.precio * cantidad;
        Pedido pedido = new Pedido(total, new Date(), 1, usuario).save();
        new LineaPedido(comida.precio, cantidad, pedido, comida).save();

        flash.success("Comanda realitzada: " + cantidad + "x " + comida.nombre + " (" + total + " €).");
        index();
    }

    public static void bajaPedido(Long id) {
        Pedido p = Pedido.findById(id);
        if (p != null) {
            LineaPedido.delete("pedido.id = ?1", p.id);
            p.delete();
            flash.success("Comanda #" + id + " eliminada.");
        }
        index();
    }

    public static void deleteUltimoPedido() {
        Pedido p = Pedido.find("order by id desc").first();
        if (p != null) {
            LineaPedido.delete("pedido.id = ?1", p.id);
            p.delete();
            flash.success("Última comanda eliminada.");
        }
        index();
    }

    // Service para consultar las comidas pedidas por un cliente (por nombre)
    public static void platosDeCliente(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            renderText("Has d'introduir el nom d'un client.");
        }

        // Buscamos el cliente ignorando mayúsculas/minúsculas
        User cliente = User.find("lower(nombre) = ?1", nombre.trim().toLowerCase()).first();

        if (cliente == null || cliente.tipo != 1) {
            renderText("Cliente no encontrado: " + nombre);
        }

        // Buscamos las líneas de pedido de ese cliente
        List<LineaPedido> lineas = LineaPedido.find("pedido.usuario = ?1", cliente).fetch();

        if (lineas.isEmpty()) {
            renderText("El cliente " + cliente.nombre + " no tiene pedidos.");
        }

        String resultado = "Comidas pedidas por " + cliente.nombre + ":\n";
        for (LineaPedido lp : lineas) {
            resultado += "- " + lp.comida.nombre + " (Cantidad: " + lp.cantidad + ")\n";
        }

        renderText(resultado);
    }

    // salvar contra modo hash
    static String hashPassword(String password) {
        try {
            byte[] salt = new byte[16];
            new SecureRandom().nextBytes(salt);

            int iteraciones = 600000;

            PBEKeySpec spec = new PBEKeySpec(
                    password.toCharArray(), salt, iteraciones, 256
            );

            byte[] hash = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();

            spec.clearPassword();

            return iteraciones + ":" +
                    Base64.getEncoder().encodeToString(salt) + ":" +
                    Base64.getEncoder().encodeToString(hash);

        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    // Mcomprobar la contraseña
    static boolean verifyPassword(String password, String storedHash) {
        try {
            String[] partes = storedHash.split(":");
            if (partes.length != 3) return false;

            int iteraciones = Integer.parseInt(partes[0]);
            byte[] salt = Base64.getDecoder().decode(partes[1]);
            byte[] hashOriginal = Base64.getDecoder().decode(partes[2]);

            PBEKeySpec spec = new PBEKeySpec(
                    password.toCharArray(), salt, iteraciones, hashOriginal.length * 8
            );
            byte[] hashPrueba = SecretKeyFactory
                    .getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            spec.clearPassword();

            return MessageDigest.isEqual(hashOriginal, hashPrueba);
        } catch (Exception e) {
            return false;
        }
    }

    // --- CONSULTA / SERVEI JSON PER AJAX ---
    public static void productosPorVentas(int n) {
        List<Comida> comidas = Comida.findAll();
        JsonArray arrayJson = new JsonArray();
        for (Comida c : comidas) {
            int cont = 0;
            List<LineaPedido> lineapedidos = LineaPedido.find("byComida.id", c.id).fetch();
            for (LineaPedido l : lineapedidos) {
                cont += l.cantidad;
            }
            if (cont >= n) {
                JsonObject item = new JsonObject();
                item.addProperty("nombre", c.nombre);
                item.addProperty("totalVentas", cont);
                arrayJson.add(item);
            }
        }
        renderJSON(arrayJson);
    }
}