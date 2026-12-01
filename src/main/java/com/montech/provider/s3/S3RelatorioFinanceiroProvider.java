package com.montech.provider.s3;

import com.fasterxml.jackson.databind.JsonNode;
import com.montech.RelatorioFinanceiro;
import software.amazon.awssdk.services.s3.S3Client;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class S3RelatorioFinanceiroProvider implements AutoCloseable {

    private final S3Client s3Client;
    private final S3Operacoes s3Operacoes;
    private final RelatorioFinanceiroMapper relatorioFinanceiroMapper;

    public S3RelatorioFinanceiroProvider() {
        this.s3Client = S3ClientFactory.criarCliente();
        this.s3Operacoes = new S3Operacoes(s3Client);
        this.relatorioFinanceiroMapper = new RelatorioFinanceiroMapper();
    }

    public RelatorioFinanceiro buscarRelatorioMaisRecente() {
        JsonNode raiz = s3Operacoes.buscarConteudoJsonMaisRecente(S3CaminhosConfig.obterCaminhoFinanceiro());
        return relatorioFinanceiroMapper.mapear(raiz);
    }

    public List<RelatorioMesFechado> buscarRelatoriosMesesFechados() {
        System.out.println("[S3] Buscando todos os JSONs financeiros...");
        List<S3Operacoes.ArquivoJsonS3> arquivos = s3Operacoes.listarArquivosJson(S3CaminhosConfig.obterCaminhoFinanceiro());
        System.out.println("[S3] Arquivos encontrados: " + arquivos.size());

        Map<String, RelatorioMesFechado> porMes = new LinkedHashMap<>();
        for (S3Operacoes.ArquivoJsonS3 arquivo : arquivos) {
            if (!mesFoiFechado(arquivo.conteudo())) {
                System.out.println("[S3] Ignorado (mes ainda aberto): " + arquivo.chave());
                continue;
            }

            RelatorioFinanceiro relatorio = relatorioFinanceiroMapper.mapear(arquivo.conteudo());
            String idMes = extrairIdMes(arquivo.conteudo(), arquivo.chave());
            String nomeArquivoPdf = extrairNomePdfDaChave(arquivo.chave());
            RelatorioMesFechado relatorioMesFechado = new RelatorioMesFechado(relatorio, arquivo.chave(), nomeArquivoPdf);
            porMes.put(idMes, relatorioMesFechado);
            System.out.println("[S3] Mes fechado identificado: " + idMes + " | origem: " + arquivo.chave());
        }

        List<RelatorioMesFechado> relatorios = new ArrayList<>(porMes.values());
        System.out.println("[S3] Total de meses fechados para gerar PDF: " + relatorios.size());
        return relatorios;
    }

    public String uploadRelatorioPdf(Path arquivoPdf) {
        System.out.println("[S3] Iniciando upload do arquivo: " + arquivoPdf.getFileName());
        return s3Operacoes.uploadArquivoPdf(arquivoPdf, S3CaminhosConfig.obterCaminhoRelatorios());
    }

    private boolean mesFoiFechado(JsonNode json) {
        JsonNode campo = json.path("mes_fechado");
        if (campo.isMissingNode() || campo.isNull()) {
            return false;
        }

        if (campo.isBoolean()) {
            return campo.asBoolean();
        }

        if (campo.isNumber()) {
            return campo.asInt() > 0;
        }

        String valor = campo.asText("").trim().toLowerCase(Locale.ROOT);
        if (valor.isBlank()) {
            return false;
        }

        return !("false".equals(valor)
                || "0".equals(valor)
                || "null".equals(valor)
                || "aberto".equals(valor));
    }

    private String extrairIdMes(JsonNode json, String chave) {
        String mesFechado = json.path("mes_fechado").asText("").trim();
        if (!mesFechado.isBlank() && !"true".equalsIgnoreCase(mesFechado)) {
            return mesFechado;
        }

        String dataReferencia = json.path("data_referencia").asText("").trim();
        if (dataReferencia.length() >= 7) {
            return dataReferencia.substring(0, 7);
        }

        return chave;
    }

    private String extrairNomePdfDaChave(String chave) {
        String nomeArquivo = chave;
        int ultimaBarra = chave.lastIndexOf('/');
        if (ultimaBarra >= 0 && ultimaBarra < chave.length() - 1) {
            nomeArquivo = chave.substring(ultimaBarra + 1);
        }

        if (nomeArquivo.toLowerCase(Locale.ROOT).endsWith(".json")) {
            return nomeArquivo.substring(0, nomeArquivo.length() - 5) + ".pdf";
        }

        return nomeArquivo + ".pdf";
    }

    @Override
    public void close() {
        s3Client.close();
    }

    public record RelatorioMesFechado(RelatorioFinanceiro relatorio, String chaveJsonOrigem, String nomeArquivoPdf) {
    }
}
