package controllers;

import models.*;
import play.mvc.*;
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

    public static void crearPedido(Long comidaId, int cantidad) {
        User usuario = Application.conectado();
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
}
