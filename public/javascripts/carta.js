// Filtre de la carta per nom i preu màxim (el fan servir les tres pantalles)
function filtrarCarta() {
    var texto = document.getElementById("filtroNombre").value.toLowerCase();
    var precioMax = parseFloat(document.getElementById("filtroPrecioMax").value);
    var items = document.getElementsByClassName("item-comida");

    for (var i = 0; i < items.length; i++) {
        var nombre = items[i].getAttribute("data-nombre");
        var precio = parseFloat(items[i].getAttribute("data-precio"));

        var cumpleNombre = nombre.indexOf(texto) !== -1;
        var cumplePrecio = isNaN(precioMax) || precio <= precioMax;

        items[i].style.display = (cumpleNombre && cumplePrecio) ? "" : "none";
    }
}

function resetFiltros() {
    document.getElementById("filtroNombre").value = "";
    document.getElementById("filtroPrecioMax").value = "";
    filtrarCarta();
}
