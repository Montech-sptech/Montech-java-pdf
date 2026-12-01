package com.montech.provider.s3;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Object;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

public class S3Operacoes {

    private final S3Client s3Client;
    private final ObjectMapper objectMapper;

    public S3Operacoes(S3Client s3Client) {
        this.s3Client = s3Client;
        this.objectMapper = new ObjectMapper();
    }

    public JsonNode buscarConteudoJsonMaisRecente(String s3UriCompleta) {
        S3Uri s3Uri = parseS3Uri(s3UriCompleta);
        String chave = buscarUltimaChaveJson(s3Uri.bucket(), s3Uri.prefix());
        return lerJson(s3Uri.bucket(), chave);
    }

    public List<ArquivoJsonS3> listarArquivosJson(String s3UriCompleta) {
        S3Uri s3Uri = parseS3Uri(s3UriCompleta);
        List<S3Object> objetosJson = listarObjetosJson(s3Uri.bucket(), s3Uri.prefix());

        List<ArquivoJsonS3> arquivos = new ArrayList<>();
        for (S3Object objeto : objetosJson) {
            JsonNode conteudo = lerJson(s3Uri.bucket(), objeto.key());
            arquivos.add(new ArquivoJsonS3(objeto.key(), conteudo));
        }

        return arquivos;
    }

    public String uploadArquivoPdf(Path arquivoPdf, String s3UriCompleta) {
        S3Uri s3Uri = parseS3Uri(s3UriCompleta);
        garantirPrefixo(s3Uri.bucket(), s3Uri.prefix());

        String key = s3Uri.prefix() + arquivoPdf.getFileName();
        PutObjectRequest request = PutObjectRequest.builder()
                .bucket(s3Uri.bucket())
                .key(key)
                .contentType("application/pdf")
                .build();

        s3Client.putObject(request, RequestBody.fromFile(arquivoPdf));
        return "s3://" + s3Uri.bucket() + "/" + key;
    }

    private String buscarUltimaChaveJson(String bucket, String prefix) {
        List<S3Object> objetos = listarObjetosJson(bucket, prefix);
        return objetos.stream()
                .max(Comparator.comparing(S3Object::lastModified))
                .map(S3Object::key)
                .orElseThrow(() -> new IllegalStateException("Nenhum JSON encontrado em s3://" + bucket + "/" + prefix));
    }

    private List<S3Object> listarObjetosJson(String bucket, String prefix) {
        ListObjectsV2Request request = ListObjectsV2Request.builder()
                .bucket(bucket)
                .prefix(prefix)
                .build();

        List<S3Object> objetos = new ArrayList<>();
        s3Client.listObjectsV2Paginator(request).stream()
                .flatMap(response -> response.contents().stream())
                .filter(objeto -> objeto.key() != null)
                .filter(objeto -> !objeto.key().endsWith("/"))
                .filter(objeto -> objeto.key().toLowerCase(Locale.ROOT).endsWith(".json"))
                .forEach(objetos::add);

        if (objetos.isEmpty()) {
            throw new IllegalStateException("Nenhum JSON encontrado em s3://" + bucket + "/" + prefix);
        }

        objetos.sort(Comparator.comparing(S3Object::lastModified));
        return objetos;
    }

    private JsonNode lerJson(String bucket, String chave) {
        GetObjectRequest request = GetObjectRequest.builder()
                .bucket(bucket)
                .key(chave)
                .build();

        ResponseBytes<GetObjectResponse> bytes = s3Client.getObjectAsBytes(request);
        try {
            return objectMapper.readTree(bytes.asByteArray());
        } catch (IOException e) {
            throw new IllegalStateException("Falha ao parsear JSON do S3 em " + chave, e);
        }
    }

    private void garantirPrefixo(String bucket, String prefixo) {
        if (prefixo == null || prefixo.isBlank()) {
            return;
        }

        ListObjectsV2Request listagem = ListObjectsV2Request.builder()
                .bucket(bucket)
                .prefix(prefixo)
                .maxKeys(1)
                .build();

        boolean possuiObjetos = s3Client.listObjectsV2(listagem).hasContents();
        if (possuiObjetos) {
            return;
        }

        String marcadorDiretorio = prefixo.endsWith("/") ? prefixo : prefixo + "/";
        PutObjectRequest criarDiretorio = PutObjectRequest.builder()
                .bucket(bucket)
                .key(marcadorDiretorio)
                .build();

        s3Client.putObject(criarDiretorio, RequestBody.empty());
    }

    private S3Uri parseS3Uri(String s3UriCompleta) {
        URI uri = URI.create(s3UriCompleta);
        if (!"s3".equalsIgnoreCase(uri.getScheme())) {
            throw new IllegalArgumentException("URI inválida para S3: " + s3UriCompleta);
        }

        String bucket = uri.getHost();
        String prefix = uri.getPath() == null ? "" : uri.getPath().replaceFirst("^/", "");
        if (!prefix.isEmpty() && !prefix.endsWith("/")) {
            prefix = prefix + "/";
        }

        return new S3Uri(bucket, prefix);
    }

    private record S3Uri(String bucket, String prefix) {
    }

    public record ArquivoJsonS3(String chave, JsonNode conteudo) {
    }
}
