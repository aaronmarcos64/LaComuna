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

// Consulta AJAX amb jQuery. La URL surt de l'atribut data-url de la llista.
function consultarVentasAjax() {
    var n = document.getElementById("minVentas").value;
    var lista = document.getElementById("resultadoAjax");
    lista.innerHTML = "<li>Carregant dades...</li>";

    $.getJSON(lista.getAttribute("data-url"), { n: n }, function(data) {
        lista.innerHTML = "";
        if (data.length === 0) {
            lista.innerHTML = "<li>Cap producte amb aquestes vendes mínimes.</li>";
            return;
        }
        for (var i = 0; i < data.length; i++) {
            var li = document.createElement("li");
            li.innerText = data[i].nombre + " — Total venuts: " + data[i].totalVentas + " unitats";
            lista.appendChild(li);
        }
    });
}
