# Montech-java-pdf

Gerador de relatorios financeiros em PDF da MonTech, com leitura dos dados no S3 (camada gold) e upload dos PDFs finais no S3 (pasta de relatorios).

## Estrutura do projeto

- `GeradorPDF/`: modulo Java principal.
- `GeradorPDF/src/main/java/com/montech/`: orquestracao da geracao (HTML -> PDF -> upload).
- `GeradorPDF/src/main/java/com/montech/provider/s3/`: integracao com S3 e mapeamento de JSON para dominio.
- `GeradorPDF/src/main/resources/templates/relatorio-financeiro.html`: template Thymeleaf do relatorio.

## Arquitetura do codigo

O fluxo foi separado por responsabilidade:

1. **Entrada e agendamento**
   - Classe: `GeradorPDF/src/main/java/com/montech/GerarPDF.java`
   - Funcao: executa tarefa agendada (atualmente a cada 1 minuto), busca meses fechados, gera PDFs e envia para S3.

2. **Renderizacao HTML**
   - Classe: `GeradorPDF/src/main/java/com/montech/GeradorHtml.java`
   - Funcao: injeta o objeto `RelatorioFinanceiro` no template Thymeleaf e produz HTML final.

3. **Conversao para PDF**
   - Classe: `GeradorPDF/src/main/java/com/montech/ConversorPdf.java`
   - Funcao: converte o HTML para PDF usando OpenHTMLtoPDF.

4. **Camada S3 (provider)**
   - Classe orquestradora: `GeradorPDF/src/main/java/com/montech/provider/s3/S3RelatorioFinanceiroProvider.java`
   - Funcao: lista JSONs de financeiro, filtra apenas meses fechados, prepara nome do PDF com base no nome do JSON e faz upload do PDF final.

5. **Conexao e operacoes S3**
   - `GeradorPDF/src/main/java/com/montech/provider/s3/S3ClientFactory.java`: cria o `S3Client`.
   - `GeradorPDF/src/main/java/com/montech/provider/s3/S3Operacoes.java`: leitura/listagem de objetos JSON e upload de PDF.
   - `GeradorPDF/src/main/java/com/montech/provider/s3/S3CaminhosConfig.java`: caminhos S3 padrao.

6. **Mapeamento de dados**
   - Classe: `GeradorPDF/src/main/java/com/montech/provider/s3/RelatorioFinanceiroMapper.java`
   - Funcao: converte JSON da camada gold em `RelatorioFinanceiro` e listas auxiliares (`DiaCusto`, `ServicoCusto`).

## Integracoes

### 1) AWS S3 (dados de entrada e saida)

- Entrada (JSON financeiro):
  - `s3://montech-datalake-4333/03-gold/1/1/financeiro/`
- Saida (PDFs):
  - `s3://montech-datalake-4333/03-gold/1/1/relatorios/`
- O processo garante o prefixo de `relatorios/` antes de enviar os arquivos.
- O nome do PDF segue o mesmo nome do JSON de origem (troca `.json` por `.pdf`) para evitar sobrescrita indevida entre meses.

### 2) Template engine

- Biblioteca: **Thymeleaf**
- Uso: montar HTML com dados do relatorio em BRL a partir do template em `src/main/resources/templates`.

### 3) Conversao HTML para PDF

- Biblioteca: **OpenHTMLtoPDF (PDFBox)**
- Uso: converter HTML final para arquivo PDF local antes do upload no S3.

### 4) Parse de JSON

- Biblioteca: **Jackson Databind**
- Uso: leitura dos JSONs financeiros e mapeamento para o dominio Java.

## Dependencias principais

- `org.thymeleaf:thymeleaf`
- `io.github.openhtmltopdf:openhtmltopdf-pdfbox`
- `software.amazon.awssdk:s3`
- `com.fasterxml.jackson.core:jackson-databind`

## Como funciona a execucao

1. Lista todos os JSONs em `financeiro/`.
2. Filtra somente registros de meses fechados.
3. Para cada mes fechado:
   - monta HTML,
   - gera PDF,
   - faz upload em `relatorios/`.
4. Exibe logs (`System.out.println`) no terminal com cada etapa.

## Observacoes

- Atualmente o projeto usa caminhos S3 fixos no codigo (sem dependencia de `.env`).
- O agendamento esta configurado para 1 minuto; em producao, ajustar para janela diaria conforme necessidade operacional.
