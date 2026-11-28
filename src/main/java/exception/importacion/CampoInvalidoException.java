package exception.importacion;

public class CampoInvalidoException extends RuntimeException {

    private final String campo;

    private final String valor;

    public CampoInvalidoException(String campo, String valor, String clave) {
        super(clave);
        this.campo = campo;
        this.valor = valor;
    }

    public String getCampo() {
        return campo;
    }

    public String getValor() {
        return valor;
    }
}
