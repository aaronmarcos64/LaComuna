package controllers;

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

    // Pàgina pública: carta, iniciar sessió i registrar-se.
    // Qui ja té la sessió iniciada va directe a la seva pantalla.
    public static void index() {
        User u = conectado();
        if (u != null) {
            flash.keep();
            irAInicio(u);
        }
        List<Comida> comidas = Comida.find("order by nombre").fetch();
        render(comidas);
    }

    // --- SESSIÓ I ROLS (ho fan servir també Client i Admin) ---

    // Retorna l'usuari de la sessió, o null si no n'hi ha o ja no existeix.
    static User conectado() {
        if (!session.contains("userId")) return null;
        User u = User.findById(Long.parseLong(session.get("userId")));
        if (u == null || (u.tipo != User.CLIENTE && u.tipo != User.ADMIN)) {
            session.clear();
            return null;
        }
        return u;
    }

    // Envia cada usuari a la pantalla que li toca segons el seu tipus.
    static void irAInicio(User u) {
        if (u.tipo == User.ADMIN) {
            Admin.index();
        } else {
            Client.index();
        }
    }

    @Util
    public static void cargarDatosPrueba() {
        LineaPedido.deleteAll();
        LineaComida.deleteAll();
        Pedido.deleteAll();
        Comida.deleteAll();
        Ingrediente.deleteAll();
        User.deleteAll();

        User u1 = new User(User.CLIENTE, "Aaron", hashPassword("1234"), "aaron@mail.com").save();
        User u2 = new User(User.CLIENTE, "Yerald", hashPassword("1234"), "yerald@mail.com").save();

        // Cuenta de cocina para demostrar la aplicación en desarrollo.
        if (Play.mode == Play.Mode.DEV) {
            new User(User.ADMIN, "CocinaDemo", hashPassword("CocinaDemo123"), "cocina@ejemplo.test").save();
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

        Pedido p1 = new Pedido(new Date(), Pedido.PENDIENTE, u1).save();
        new LineaPedido(8.5, 1, p1, c2).save();

        Pedido p2 = new Pedido(new Date(), Pedido.PENDIENTE, u2).save();
        new LineaPedido(6.5, 2, p2, c1).save();
    }

    // --- LOGIN Y LOGOUT ---
    public static void loginForm() {
        render();
    }

    public static void login(String n, String pw) {
        User u = User.find("byNombre", n).first();
        if (u != null && verifyPassword(pw, u.password)) {
            session.clear();
            session.put("userId", u.id);
            flash.success("Benvingut " + u.nombre + "! Inici de sessió correcte.");
            irAInicio(u);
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
        User nuevo = new User(User.CLIENTE, nombre, hashPassword(password), mail).save();
        session.clear();
        session.put("userId", nuevo.id);
        flash.success("Usuari registrat correctament. Benvingut, " + nuevo.nombre + "!");
        irAInicio(nuevo);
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
}
