package com.montech.provider.s3;

import com.fasterxml.jackson.databind.JsonNode;
import com.montech.DiaCusto;
import com.montech.RelatorioFinanceiro;
import com.montech.ServicoCusto;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RelatorioFinanceiroMapper {

    private static final Pattern DIA_PATTERN = Pattern.compile("(\\d{1,2})(?!.*\\d)");
    private static final DateTimeFormatter FORMATO_MES_REFERENCIA = DateTimeFormatter.ofPattern("MMMM 'de' yyyy", new Locale("pt", "BR"));

    public RelatorioFinanceiro mapear(JsonNode raiz) {
        RelatorioFinanceiro r = new RelatorioFinanceiro();

        r.setEmpresa(construirEmpresa(raiz));
        r.setMesReferencia(construirMesReferencia(raiz));
        r.setMesAnterior(construirMesAnterior(raiz));
        r.setPeriodo(texto(raiz, "periodo", "Período não informado"));

        r.setOrcamento(numero(raiz, "orcamento_mensal_brl", 0.0));
        r.setTotal(numero(raiz, "gasto_mes_brl", 0.0));
        r.setOrcamentoConsumidoPct(numero(raiz, "orcamento_consumido_pct", 0.0));
        r.setFolga(numero(raiz, "folga_projetada_brl", 0.0));
        r.setStatusNivel(definirStatusNivel(numeroNulo(raiz, "projecao_consumo_pct"), r.getOrcamentoConsumidoPct()));

        r.setTotalMesAnterior(numero(raiz, "gasto_mes_anterior_brl", 0.0));
        r.setVariacaoTotalPct(numero(raiz, "variacao_vs_mes_anterior_pct", 0.0));
        r.setVariacaoTotalUsd(numero(raiz, "variacao_vs_mes_anterior_brl", 0.0));
        r.setVariacaoTotalNivel(definirNivelVariacao(r.getVariacaoTotalPct(), true));

        r.setMediaDiaria(numero(raiz, "gasto_medio_diario_brl", 0.0));
        r.setVariacaoMediaPct(numero(raiz, "variacao_media_diaria_pct", 0.0));
        r.setMediaDiariaAnterior(calcularValorAnterior(r.getMediaDiaria(), r.getVariacaoMediaPct()));
        r.setVariacaoMediaNivel(definirNivelVariacao(r.getVariacaoMediaPct(), true));

        r.setVoos(numeroInteiro(raiz, "voos_mes", 0));
        r.setVoosAnterior(numeroInteiro(raiz, "voos_mes_anterior_mesmo_periodo", 0));
        r.setVariacaoVoosPct(numero(raiz, "variacao_voos_pct", 0.0));

        r.setCustoPorVoo(numero(raiz, "custo_por_voo_brl", 0.0));
        Double custoPorVooAnterior = calcularCustoPorVooAnterior(raiz, r);
        r.setCustoPorVooAnterior(custoPorVooAnterior);
        r.setVariacaoCustoPorVooPct(calcularVariacaoPercentual(custoPorVooAnterior, r.getCustoPorVoo()));
        r.setVariacaoCustoPorVooNivel(definirNivelVariacao(r.getVariacaoCustoPorVooPct(), true));

        JsonNode diaMaisCaro = raiz.path("dia_mais_caro");
        JsonNode diaMaisBarato = raiz.path("dia_mais_barato");
        r.setDiaMaisCaro(parseDia(diaMaisCaro.path("dia")));
        r.setValorDiaMaisCaro(numero(diaMaisCaro, "valor_brl", 0.0));
        r.setDiaMaisBarato(parseDia(diaMaisBarato.path("dia")));
        r.setValorDiaMaisBarato(numero(diaMaisBarato, "valor_brl", 0.0));

        r.setServicos(mapearServicos(raiz.path("composicao")));
        r.setDias(mapearDias(raiz.path("serie_diaria")));

        return r;
    }

    private List<ServicoCusto> mapearServicos(JsonNode composicao) {
        if (!composicao.isArray()) {
            return List.of();
        }

        List<ServicoCusto> servicos = new ArrayList<>();
        for (JsonNode item : composicao) {
            String categoria = texto(item, "categoria", "Não informado");
            servicos.add(new ServicoCusto(
                    categoria,
                    categoria,
                    numero(item, "valor_brl", 0.0),
                    numero(item, "pct", 0.0)
            ));
        }
        return servicos;
    }

    private List<DiaCusto> mapearDias(JsonNode serieDiaria) {
        if (!serieDiaria.isArray()) {
            return List.of();
        }

        List<DiaCusto> dias = new ArrayList<>();
        for (JsonNode item : serieDiaria) {
            dias.add(new DiaCusto(
                    parseDia(item.path("dia")),
                    numero(item, "gasto_brl", 0.0),
                    numero(item, "acumulado_brl", 0.0),
                    numeroInteiro(item, "voos", 0)
            ));
        }
        return dias;
    }

    private Double calcularCustoPorVooAnterior(JsonNode raiz, RelatorioFinanceiro r) {
        if (r.getVoosAnterior() != null && r.getVoosAnterior() > 0) {
            return r.getTotalMesAnterior() / r.getVoosAnterior();
        }
        return calcularValorAnterior(r.getCustoPorVoo(), numero(raiz, "variacao_vs_mes_anterior_pct", 0.0));
    }

    private Double calcularValorAnterior(Double atual, Double variacaoPercentual) {
        if (atual == null || variacaoPercentual == null) {
            return 0.0;
        }
        double fator = 1.0 + (variacaoPercentual / 100.0);
        if (Math.abs(fator) < 0.000001) {
            return 0.0;
        }
        return atual / fator;
    }

    private Double calcularVariacaoPercentual(Double anterior, Double atual) {
        if (anterior == null || atual == null || Math.abs(anterior) < 0.000001) {
            return 0.0;
        }
        return ((atual - anterior) / anterior) * 100.0;
    }

    private String construirEmpresa(JsonNode raiz) {
        String clientId = texto(raiz, "client_id", null);
        if (clientId != null && !clientId.isBlank()) {
            return clientId;
        }

        Integer idEmpresa = numeroInteiroNulo(raiz, "idEmpresa");
        if (idEmpresa != null) {
            return "Empresa " + idEmpresa;
        }

        return "Empresa não identificada";
    }

    private String construirMesReferencia(JsonNode raiz) {
        String mesFechado = texto(raiz, "mes_fechado", null);
        if (mesFechado != null && !mesFechado.isBlank() && !valorIndicadorFechamento(mesFechado)) {
            return mesFechado;
        }

        LocalDate dataReferencia = parseData(texto(raiz, "data_referencia", null));
        if (dataReferencia != null) {
            return capitalizarMes(dataReferencia.format(FORMATO_MES_REFERENCIA));
        }

        return "Mês não informado";
    }

    private boolean valorIndicadorFechamento(String valor) {
        String normalizado = valor.trim().toLowerCase(Locale.ROOT);
        return "true".equals(normalizado)
                || "false".equals(normalizado)
                || "1".equals(normalizado)
                || "0".equals(normalizado)
                || "aberto".equals(normalizado)
                || "fechado".equals(normalizado);
    }

    private String construirMesAnterior(JsonNode raiz) {
        LocalDate dataReferencia = parseData(texto(raiz, "data_referencia", null));
        if (dataReferencia != null) {
            return capitalizarMes(dataReferencia.minusMonths(1).format(FORMATO_MES_REFERENCIA));
        }
        return "Mês anterior";
    }

    private LocalDate parseData(String textoData) {
        if (textoData == null || textoData.isBlank()) {
            return null;
        }

        try {
            if (textoData.length() >= 10 && textoData.charAt(4) == '-' && textoData.charAt(7) == '-') {
                return LocalDate.parse(textoData.substring(0, 10), DateTimeFormatter.ISO_LOCAL_DATE);
            }
        } catch (DateTimeParseException | IndexOutOfBoundsException ignored) {
        }

        try {
            return LocalDate.parse(textoData, DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        } catch (DateTimeParseException | IndexOutOfBoundsException ignored) {
            return null;
        }
    }

    private int parseDia(JsonNode nodeDia) {
        if (nodeDia == null || nodeDia.isMissingNode() || nodeDia.isNull()) {
            return 0;
        }

        if (nodeDia.isInt() || nodeDia.isLong()) {
            return nodeDia.asInt();
        }

        String valor = nodeDia.asText("");
        Matcher matcher = DIA_PATTERN.matcher(valor);
        if (matcher.find()) {
            return Integer.parseInt(matcher.group(1));
        }

        return 0;
    }

    private String definirStatusNivel(Double projecaoConsumoPct, Double orcamentoConsumidoPct) {
        double referencia = projecaoConsumoPct != null ? projecaoConsumoPct : (orcamentoConsumidoPct != null ? orcamentoConsumidoPct : 0.0);
        if (referencia >= 100) {
            return "bad";
        }
        if (referencia >= 90) {
            return "warn";
        }
        return "good";
    }

    private String definirNivelVariacao(Double valor, boolean aumentoEhRuim) {
        if (valor == null || Math.abs(valor) < 0.000001) {
            return "neutral";
        }
        if (valor > 0) {
            return aumentoEhRuim ? "bad" : "good";
        }
        return aumentoEhRuim ? "good" : "bad";
    }

    private String texto(JsonNode node, String campo, String padrao) {
        JsonNode valor = node.path(campo);
        if (valor.isMissingNode() || valor.isNull()) {
            return padrao;
        }
        String texto = valor.asText();
        if (texto == null || texto.isBlank() || "null".equalsIgnoreCase(texto)) {
            return padrao;
        }
        return texto;
    }

    private Double numero(JsonNode node, String campo, Double padrao) {
        Double valor = numeroNulo(node, campo);
        return valor == null ? padrao : valor;
    }

    private Double numeroNulo(JsonNode node, String campo) {
        JsonNode valor = node.path(campo);
        if (valor.isMissingNode() || valor.isNull()) {
            return null;
        }
        if (valor.isNumber()) {
            return valor.asDouble();
        }
        String texto = valor.asText();
        if (texto == null || texto.isBlank() || "null".equalsIgnoreCase(texto)) {
            return null;
        }
        try {
            return Double.parseDouble(texto.replace(",", "."));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer numeroInteiro(JsonNode node, String campo, Integer padrao) {
        Integer valor = numeroInteiroNulo(node, campo);
        return valor == null ? padrao : valor;
    }

    private Integer numeroInteiroNulo(JsonNode node, String campo) {
        JsonNode valor = node.path(campo);
        if (valor.isMissingNode() || valor.isNull()) {
            return null;
        }
        if (valor.isInt() || valor.isLong()) {
            return valor.asInt();
        }
        String texto = valor.asText();
        if (texto == null || texto.isBlank() || "null".equalsIgnoreCase(texto)) {
            return null;
        }
        try {
            return Integer.parseInt(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String capitalizarMes(String texto) {
        if (texto == null || texto.isBlank()) {
            return texto;
        }
        return Character.toUpperCase(texto.charAt(0)) + texto.substring(1);
    }
}
