package com.montech.provider.s3;

public final class S3CaminhosConfig {

    private static final String CAMINHO_PADRAO_FINANCEIRO = "s3://montech-datalake-4333/03-gold/1/1/financeiro/";
    private static final String CAMINHO_PADRAO_RELATORIOS = "s3://montech-datalake-4333/03-gold/1/1/relatorios/";

    private S3CaminhosConfig() {
    }

    public static String obterCaminhoFinanceiro() {
        return CAMINHO_PADRAO_FINANCEIRO;
    }

    public static String obterCaminhoRelatorios() {
        return CAMINHO_PADRAO_RELATORIOS;
    }
}
