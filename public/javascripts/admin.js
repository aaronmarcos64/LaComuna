// Validació del formulari d'alta de plat
function validarAltaPlato() {
    var nombre = document.getElementById("nuevoNombre").value.trim();
    var precio = parseFloat(document.getElementById("nuevoPrecio").value);
    var err = document.getElementById("jsErrorPlato");

    if (nombre.length < 3) {
        err.innerText = "El nom del plat ha de tenir almenys 3 caràcters.";
        err.style.display = "block";
        return false;
    }
    if (isNaN(precio) || precio <= 0) {
        err.innerText = "El preu ha de ser major que 0 €.";
        err.style.display = "block";
        return false;
    }
    err.style.display = "none";
    return true;
}

// Consultes AJAX amb jQuery. La URL surt de l'atribut data-url de cada llista i
// "texto" és la funció que converteix cada fila del JSON en el text que es mostra.
function consultar(idLista, parametros, texto) {
    var lista = $("#" + idLista);
    lista.html("<li>Carregant dades...</li>");

    $.getJSON(lista.attr("data-url"), parametros, function(datos) {
        lista.empty();
        if (datos.length === 0) {
            lista.html("<li>No hi ha resultats.</li>");
            return;
        }
        for (var i = 0; i < datos.length; i++) {
            lista.append($("<li></li>").text(texto(datos[i])));
        }
    }).error(function(respuesta) {
        lista.html(respuesta.status === 404
            ? "<li>No existeix cap client amb aquest nom.</li>"
            : "<li>No s'ha pogut fer la consulta. Torna a iniciar sessió.</li>");
    });
    return false;   // evita que el formulari recarregui la pàgina
}

function consultarVentas() {
    return consultar("resultadoVentas", { n: $("#minVentas").val() }, function(f) {
        return f.nombre + " — " + f.totalVentas + " venuts";
    });
}

function consultarCliente() {
    return consultar("resultadoCliente", { nombre: $("#nombreCliente").val() }, function(f) {
        return f.nombre + " — " + f.cantidad + " unitats";
    });
}

function consultarGastos() {
    return consultar("resultadoGastos", {}, function(f) {
        return f.nombre + " — " + (f.centimos / 100).toFixed(2) + " € (comandes: " + f.pedidos + ")";
    });
}

function consultarIngredientes() {
    return consultar("resultadoIngredientes", {}, function(f) {
        return f.nombre + " — " + f.gastado + " gastats (en queden " + f.stock + ")";
    });
}
