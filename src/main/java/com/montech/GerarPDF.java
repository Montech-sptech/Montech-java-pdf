package com.montech;

import com.montech.provider.s3.S3RelatorioFinanceiroProvider;
import com.montech.provider.s3.S3RelatorioFinanceiroProvider.RelatorioMesFechado;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class GerarPDF {

    public static void main(String[] args) {
        // Criados uma única vez e reaproveitados em todas as execuções
        GeradorHtml geradorHtml = new GeradorHtml();
        ConversorPdf conversorPdf = new ConversorPdf();
        S3RelatorioFinanceiroProvider s3Provider = new S3RelatorioFinanceiroProvider();

        ScheduledExecutorService agendador = Executors.newSingleThreadScheduledExecutor();

        Runnable tarefa = () -> {
            // Se uma exceção escapar daqui, o agendador cancela as próximas execuções.
            // Por isso o try/catch envolve toda a tarefa.
            try {
                System.out.println("[PROCESSO] Iniciando execução agendada para gerar PDFs de meses fechados...");
                List<RelatorioMesFechado> relatorios = s3Provider.buscarRelatoriosMesesFechados();

                if (relatorios.isEmpty()) {
                    System.out.println("[PROCESSO] Nenhum mês fechado encontrado. Nada para gerar nesta execução.");
                    return;
                }

                System.out.println("[PROCESSO] Total de relatórios a gerar: " + relatorios.size());
                for (RelatorioMesFechado item : relatorios) {
                    RelatorioFinanceiro relatorio = item.relatorio();
                    String nomeArquivo = item.nomeArquivoPdf();
                    System.out.println("[PROCESSO] Gerando PDF para JSON: " + item.chaveJsonOrigem() + " -> " + nomeArquivo);

                    // 1º passo: Thymeleaf preenche o template e devolve o HTML
                    String html = geradorHtml.gerarHtmlRelatorioFinanceiro(relatorio);

                    // 2º passo: OpenHTMLtoPDF converte o HTML em PDF
                    Path pdfGerado = conversorPdf.converterHtmlParaPdf(html, nomeArquivo);

                    // 3º passo: sobe o PDF para o data lake em /relatorios/
                    String caminhoS3 = s3Provider.uploadRelatorioPdf(pdfGerado);
                    System.out.println("[PROCESSO] Upload finalizado em: " + caminhoS3);
                }

                System.out.println("[PROCESSO] Execução finalizada com sucesso.");
            } catch (Exception e) {
                System.out.println("Erro na execução agendada: " + e.getMessage());
            }
        };

        // Primeira execução imediata (delay inicial 0); depois, 1 minuto
        // de espera após o término de cada execução
        System.out.println("Aguardando próximo relatório");
        // Trocar o delay por 24h e o timeUnit para horas no ambiente de produção
        agendador.scheduleWithFixedDelay(tarefa, 0, 1, TimeUnit.MINUTES);

        // Encerra o agendador de forma limpa ao parar o programa (Ctrl+C)
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            agendador.shutdown();
            s3Provider.close();
        }));
    }
}
