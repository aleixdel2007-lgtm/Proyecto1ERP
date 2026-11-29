(function () {

    var form = document.querySelector('form[data-importacion]');

    if (!form) {
        return;
    }

    var acciones = form.querySelector('.dlg-acts');
    var url = form.getAttribute('data-progreso');

    if (!acciones || !url || !window.XMLHttpRequest) {
        return;
    }

    var proceso = 'imp-' + Date.now() + '-' + Math.floor(Math.random() * 1000000);

    var oculto = document.createElement('input');

    oculto.type = 'hidden';
    oculto.name = 'proceso';
    oculto.value = proceso;
    form.appendChild(oculto);

    var panel = document.createElement('div');

    panel.className = 'dlg-progreso';
    panel.hidden = true;
    panel.innerHTML = '<div class="dlg-progreso-linea">'
            + '<span class="dlg-progreso-fase"></span><span class="dlg-progreso-pct">0%</span>'
            + '</div><progress class="dlg-barra" max="100" value="0"></progress>';

    var fase = panel.querySelector('.dlg-progreso-fase');
    var pct = panel.querySelector('.dlg-progreso-pct');
    var barra = panel.querySelector('.dlg-barra');

    fase.textContent = form.getAttribute('data-txt-procesando') || '';

    form.insertBefore(panel, acciones);

    function pintar(avance) {

        if (!avance || typeof avance.porcentaje !== 'number') {
            return;
        }

        barra.value = avance.porcentaje;
        pct.textContent = avance.porcentaje + '%';

        if (avance.fase) {
            fase.textContent = avance.fase;
        }
    }

    function preguntar() {

        var xhr = new XMLHttpRequest();

        xhr.open('GET', url + '?proceso=' + encodeURIComponent(proceso));
        xhr.setRequestHeader('Accept', 'application/json');

        xhr.onload = function () {

            if (xhr.status !== 200) {
                return;
            }

            try {
                pintar(JSON.parse(xhr.responseText));
            } catch (err) {
                return;
            }
        };

        xhr.send();
    }

    form.addEventListener('submit', function () {

        panel.hidden = false;

        var botones = acciones.querySelectorAll('.btn');

        for (var i = 0; i < botones.length; i++) {
            botones[i].disabled = true;
        }

        preguntar();
        setInterval(preguntar, 400);
    });
})();
