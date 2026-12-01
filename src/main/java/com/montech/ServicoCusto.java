package com.montech;

public class ServicoCusto {

    private String nome;
    private Double valor;
    private Double pct;

    public ServicoCusto(String nome, Double valor, Double pct) {
        this.nome = nome;
        this.valor = valor;
        this.pct = pct;
    }

    public String getNome() {
        return nome;
    }

    public Double getValor() {
        return valor;
    }

    public Double getPct() {
        return pct;
    }
}
