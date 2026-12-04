package com.montech.provider.s3;

public final class S3CaminhosConfig {

    private static final String CAMINHO_PADRAO_FINANCEIRO = "s3://montech-datalake-4333/03-gold/financeiro/1/1/";
    private static final String CAMINHO_PADRAO_RELATORIOS = "s3://montech-datalake-4333/03-gold/relatorios/1/1/";

    private S3CaminhosConfig() {
    }

    public static String obterCaminhoFinanceiro() {
        return CAMINHO_PADRAO_FINANCEIRO;
    }

    public static String obterCaminhoRelatorios() {
        return CAMINHO_PADRAO_RELATORIOS;
    }
}
