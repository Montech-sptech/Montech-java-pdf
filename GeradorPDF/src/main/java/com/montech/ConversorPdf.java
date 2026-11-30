package com.montech;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;

public class ConversorPdf {

    public Path converterHtmlParaPdf(String html, String nomeArquivo) {
        System.out.printf("Iniciando conversão do HTML para %s%n", nomeArquivo);

        Path caminhoArquivo = Path.of(nomeArquivo);
        try (OutputStream arquivo = new FileOutputStream(nomeArquivo)) {
            PdfRendererBuilder builder = new PdfRendererBuilder();
            builder.useFastMode();
            // O segundo parâmetro (baseUri) é usado para resolver caminhos relativos, como imagens
            builder.withHtmlContent(html, null);
            builder.toStream(arquivo);
            builder.run();

            System.out.println("Arquivo gerado com sucesso!");
            return caminhoArquivo;
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao gerar o PDF: " + e.getMessage(), e);
        }
    }
}
