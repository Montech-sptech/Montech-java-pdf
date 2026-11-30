package com.montech.provider.s3;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

public final class S3ClientFactory {

    private static final Region REGIAO_PADRAO = Region.US_EAST_1;

    private S3ClientFactory() {
    }

    public static S3Client criarCliente() {
        return S3Client.builder()
                .region(REGIAO_PADRAO)
                .build();
    }
}
