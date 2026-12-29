package controllers;

import models.*;
import play.mvc.*;
import services.*;
import java.util.*;

/** Pantalla del client. Només hi entren usuaris de tipus CLIENTE. */
public class Client extends Controller {

    // S'executa abans de CADA acció d'aquest controlador.
    @Before
    static void comprobarAcceso() {
        User u = Application.conectado();
        if (u == null) {
            flash.error("Has d'iniciar sessió.");
            Application.loginForm();
        }
        if (u.tipo != User.CLIENTE) {
            flash.error("Aquesta pantalla és només per a clients.");
            Application.irAInicio(u);
        }
        renderArgs.put("usuarioConectado", u);
    }

    public static void index() {
        User u = Application.conectado();
        List<Comida> comidas = Comida.find("order by nombre").fetch();
        // Només les comandes d'aquest client, mai les dels altres.
        List<Pedido> pedidos = Pedido.find("usuario.id = ?1 order by fecha desc", u.id).fetch();
        render(comidas, pedidos);
    }

    // El carret arriba com "id:quantitat,id:quantitat" i es converteix en UNA sola comanda.
    public static void crearPedido(String carrito) {
        Map<Long, Integer> compra = PedidoService.leerCarrito(carrito);
        if (compra == null) {
            flash.error("El carret és buit o té quantitats no vàlides.");
            index();
        }
        try {
            Pedido pedido = PedidoService.crear(Application.conectado(), compra);
            flash.success("Comanda #" + pedido.id + " realitzada: " + String.format(Locale.US, "%.2f", pedido.total()) + " €.");
            flash.put("vaciarCarrito", "true");
        } catch (PedidoException e) {
            if (e.ingrediente != null) {
                flash.error("No hi ha prou estoc de " + e.ingrediente + ". Treu algun plat del carret.");
            } else {
                flash.error("Un dels plats ja no està disponible.");
            }
        }
        index();
    }

    // El client només pot cancel·lar les seves comandes, i només mentre estan pendents.
    public static void cancelarPedido(Long id) {
        User u = Application.conectado();
        Pedido p = PedidoService.bloquear(Pedido.class, id);
        if (p == null || p.usuario == null || !p.usuario.id.equals(u.id)) {
            flash.error("Aquesta comanda no existeix.");
            index();
        }
        if (p.estado != Pedido.PENDIENTE) {
            flash.error("La comanda #" + id + " ja està en marxa i no es pot cancel·lar.");
            index();
        }
        PedidoService.eliminar(p);
        flash.success("Comanda #" + id + " cancel·lada.");
        index();
    }
}
