package controllers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import models.*;
import play.mvc.*;
import java.util.*;

/** Pantalla d'administració. Només hi entren usuaris de tipus ADMIN (cuina). */
public class Admin extends Controller {

    // S'executa abans de CADA acció d'aquest controlador.
    @Before
    static void comprobarAcceso() {
        User u = Application.conectado();
        if (u == null) {
            flash.error("Has d'iniciar sessió.");
            Application.loginForm();
        }
        if (u.tipo != User.ADMIN) {
            flash.error("No tens permís per entrar a administració.");
            Application.irAInicio(u);
        }
        renderArgs.put("usuarioConectado", u);
    }

    public static void index() {
        List<Comida> comidas = Comida.find("order by nombre").fetch();
        List<Ingrediente> ingredientes = Ingrediente.find("order by nombre").fetch();
        List<Pedido> pedidos = Pedido.find("order by fecha desc").fetch();
        render(comidas, ingredientes, pedidos);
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
            // Si algú l'ha demanat no s'esborra: es perdria l'historial de comandes.
            if (LineaPedido.count("comida.id = ?1", c.id) > 0) {
                flash.error("No es pot eliminar '" + c.nombre + "': ja té comandes.");
                index();
            }
            LineaComida.delete("comida.id = ?1", c.id);
            c.delete();
            flash.success("Plat eliminat correctament.");
        }
        index();
    }

    // --- BAIXA DE COMANDES (PEDIDOS) ---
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

    // --- CONSULTES ---
    // Service para consultar las comidas pedidas por un cliente (por nombre)
    public static void platosDeCliente(String nombre) {
        if (nombre == null || nombre.trim().isEmpty()) {
            renderText("Has d'introduir el nom d'un client.");
        }

        // Buscamos el cliente ignorando mayúsculas/minúsculas
        User cliente = User.find("lower(nombre) = ?1", nombre.trim().toLowerCase()).first();

        if (cliente == null || cliente.tipo != User.CLIENTE) {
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

    // --- BASE DE DADES ---
    public static void initbd() {
        Application.cargarDatosPrueba();
        session.clear();
        flash.success("Base de dades reiniciada correctament.");
        Application.index();
    }
}
