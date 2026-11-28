(function () {

    var form = document.querySelector('form[data-importacion]');

    if (!form) {
        return;
    }

    var acciones = form.querySelector('.dlg-acts');

    if (!acciones) {
        return;
    }

    var panel = document.createElement('div');

    panel.className = 'dlg-progreso';
    panel.hidden = true;
    panel.innerHTML = '<span class="dlg-progreso-estado"></span>'
            + '<span class="dlg-indet"><span></span></span>';

    panel.querySelector('.dlg-progreso-estado').textContent =
            form.getAttribute('data-txt-procesando') || '';

    form.insertBefore(panel, acciones);

    form.addEventListener('submit', function () {

        panel.hidden = false;

        var botones = acciones.querySelectorAll('.btn');

        for (var i = 0; i < botones.length; i++) {
            botones[i].disabled = true;
        }
    });
})();
