package com.montech;

public class DiaCusto {

    private Integer dia;
    private Double valor;
    private Double acumulado;

    public DiaCusto(Integer dia, Double valor, Double acumulado) {
        this.dia = dia;
        this.valor = valor;
        this.acumulado = acumulado;
    }

    public Integer getDia() {
        return dia;
    }

    public Double getValor() {
        return valor;
    }

    public Double getAcumulado() {
        return acumulado;
    }

}
