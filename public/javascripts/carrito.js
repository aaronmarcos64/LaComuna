// Carret de la compra. Es guarda a sessionStorage perquè no es perdi en recarregar la pàgina.
// La base de dades no es toca fins que s'envia la comanda.
var MAX_CANTIDAD = 10;
var carrito = {};   // { idPlat: quantitat }
var claveCarrito;   // una clau per usuari

function iniciarCarrito() {
    var caja = document.getElementById("carrito");
    claveCarrito = "carrito-" + caja.getAttribute("data-usuario");

    // Si la comanda s'acaba de fer bé, comencem amb el carret buit.
    if (caja.getAttribute("data-vaciar") !== "true") {
        try {
            carrito = JSON.parse(sessionStorage.getItem(claveCarrito)) || {};
        } catch (e) {
            carrito = {};
        }
    }
    // Traiem els plats que ja no són a la carta.
    for (var id in carrito) {
        if (!botonDe(id)) delete carrito[id];
    }
    pintarCarrito();
}

function botonDe(id) {
    return document.getElementById("plato-" + id);
}

function cambiarCantidad(id, cambio) {
    var cantidad = (carrito[id] || 0) + cambio;
    if (cantidad > MAX_CANTIDAD) return;
    if (cantidad <= 0) {
        delete carrito[id];
    } else {
        carrito[id] = cantidad;
    }
    pintarCarrito();
}

function pintarCarrito() {
    var lista = document.getElementById("lineasCarrito");
    var pares = [];
    var centimos = 0;
    lista.innerHTML = "";

    for (var id in carrito) {
        var boton = botonDe(id);
        var nombre = boton.getAttribute("data-nombre");
        centimos += Math.round(parseFloat(boton.getAttribute("data-precio")) * 100) * carrito[id];
        pares.push(id + ":" + carrito[id]);

        var li = document.createElement("li");
        var texto = document.createElement("span");
        texto.textContent = nombre;
        li.appendChild(texto);

        var controles = document.createElement("span");
        controles.className = "controles";
        controles.appendChild(crearBoton("−", "Treure un " + nombre, id, -1));
        var numero = document.createElement("strong");
        numero.textContent = carrito[id];
        controles.appendChild(numero);
        controles.appendChild(crearBoton("+", "Afegir un altre " + nombre, id, 1));
        li.appendChild(controles);
        lista.appendChild(li);
    }

    var vacio = pares.length === 0;
    document.getElementById("carritoVacio").style.display = vacio ? "block" : "none";
    document.getElementById("formCarrito").style.display = vacio ? "none" : "block";
    document.getElementById("totalCarrito").textContent = (centimos / 100).toFixed(2) + " €";
    // Mateix format que fa servir l'API d'Android: "id:quantitat,id:quantitat"
    document.getElementById("campoCarrito").value = pares.join(",");

    try {
        sessionStorage.setItem(claveCarrito, JSON.stringify(carrito));
    } catch (e) { /* sense sessionStorage el carret funciona igual, però no es recorda */ }
}

function crearBoton(texto, descripcion, id, cambio) {
    var boton = document.createElement("button");
    boton.type = "button";
    boton.className = "redondo secundario";
    boton.textContent = texto;
    boton.setAttribute("aria-label", descripcion);
    boton.onclick = function() { cambiarCantidad(id, cambio); };
    return boton;
}

iniciarCarrito();
