package br.edu.scanner.model;

import java.io.Serializable;
import java.util.Objects;

/**
 * Representa um alerta nutricional associado a um produto
 * gerado a partir da classificação regulatória.
 */
public class Alerta implements Serializable {

    private final TipoAlerta tipo;
    private final String mensagem;

    public Alerta(TipoAlerta tipo, String mensagem) {
        this.tipo = Objects.requireNonNull(tipo, "tipo não pode ser nulo");
        this.mensagem = Objects.requireNonNull(mensagem, "mensagem não pode ser nula");
    }

    public TipoAlerta getTipo() {
        return tipo;
    }

    public String getMensagem() {
        return mensagem;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Alerta alerta = (Alerta) o;
        return tipo == alerta.tipo && Objects.equals(mensagem, alerta.mensagem);
    }

    @Override
    public int hashCode() {
        return Objects.hash(tipo, mensagem);
    }

    @Override
    public String toString() {
        return "Alerta{" +
                "tipo=" + tipo +
                ", mensagem='" + mensagem + '\'' +
                '}';
    }
}
