import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/**
 * Controle de estoque baseado em arquivos.
 *
 * <ul>
 *   <li>{@code estoque.csv}: uma linha por produto no formato {@code codigo;quantidade}.</li>
 *   <li>{@code movimentacoes.txt}: registro (append) das saídas, {@code codigo;quantidade}.</li>
 * </ul>
 *
 * <p>O saldo de um produto é a quantidade do CSV menos o total de saídas já registradas
 * para ele em {@code movimentacoes.txt}. Os arquivos são lidos/gravados em UTF-8 e sempre
 * fechados (try-with-resources). Falhas de I/O e dados corrompidos são sinalizados por
 * {@link EstoqueException}; entradas inválidas por {@link IllegalArgumentException}.
 */
public class EstoqueArquivo {
    private static final String SEPARADOR = ";";
    /** Caracteres que corromperiam o formato de linha (injeção de registros). */
    private static final Pattern CARACTERES_PROIBIDOS = Pattern.compile("[;\\r\\n]");

    private final Path arquivoEstoque;
    private final Path arquivoMovimentacoes;
    private String ultimaMovimentacao = "";

    /** Usa {@code estoque.csv} e {@code movimentacoes.txt} no diretório de trabalho. */
    public EstoqueArquivo() {
        this(Paths.get("estoque.csv"), Paths.get("movimentacoes.txt"));
    }

    public EstoqueArquivo(Path arquivoEstoque, Path arquivoMovimentacoes) {
        this.arquivoEstoque = Objects.requireNonNull(arquivoEstoque, "arquivoEstoque");
        this.arquivoMovimentacoes = Objects.requireNonNull(arquivoMovimentacoes, "arquivoMovimentacoes");
    }

    /**
     * Consulta a quantidade cadastrada em {@code estoque.csv} (sem descontar saídas).
     *
     * @return a quantidade do produto; {@code 0} se o código não existir no arquivo
     * @throws IllegalArgumentException se o código for nulo, vazio ou contiver ';' / quebra de linha
     * @throws EstoqueException se o arquivo não puder ser lido ou a linha do produto for inválida
     */
    public int consultarQuantidade(String codigo) throws EstoqueException {
        validarCodigo(codigo);
        return lerQuantidadeEstoque(codigo).orElse(0);
    }

    /**
     * Registra a saída de {@code quantidade} unidades se houver saldo suficiente.
     *
     * @return {@code true} se a saída foi gravada; {@code false} se o produto não existe
     *         ou o saldo é insuficiente (único significado de {@code false})
     * @throws IllegalArgumentException se o código for inválido ou a quantidade for &lt;= 0
     * @throws EstoqueException se houver falha de I/O ou dados inconsistentes nos arquivos
     */
    public synchronized boolean registrarSaida(String codigo, int quantidade) throws EstoqueException {
        validarCodigo(codigo);
        if (quantidade <= 0) {
            throw new IllegalArgumentException("A quantidade deve ser maior que zero: " + quantidade);
        }
        OptionalInt emEstoque = lerQuantidadeEstoque(codigo);
        if (!emEstoque.isPresent()) {
            return false;
        }
        long saldo = (long) emEstoque.getAsInt() - somarSaidasRegistradas(codigo);
        if (quantidade > saldo) {
            return false;
        }
        gravarMovimentacao(codigo, quantidade);
        ultimaMovimentacao = codigo; // só após a gravação bem-sucedida
        return true;
    }

    /** @return o código da última saída gravada com sucesso por esta instância ("" se nenhuma). */
    public synchronized String getUltimaMovimentacao() {
        return ultimaMovimentacao;
    }

    // ---------------------------------------------------------------- auxiliares

    private static void validarCodigo(String codigo) {
        if (codigo == null || codigo.trim().isEmpty()) {
            throw new IllegalArgumentException("O código do produto é obrigatório.");
        }
        if (CARACTERES_PROIBIDOS.matcher(codigo).find()) {
            throw new IllegalArgumentException("O código não pode conter ';' nem quebra de linha.");
        }
    }

    /** Primeira ocorrência do código em estoque.csv; vazio se o produto não existir. */
    private OptionalInt lerQuantidadeEstoque(String codigo) throws EstoqueException {
        try (BufferedReader leitor = abrirLeitor(arquivoEstoque)) {
            String linha;
            int numeroLinha = 0;
            while ((linha = leitor.readLine()) != null) {
                numeroLinha++;
                String[] colunas = dividirLinha(linha, numeroLinha, arquivoEstoque);
                if (colunas != null && colunas[0].trim().equals(codigo)) {
                    return OptionalInt.of(converterQuantidade(colunas[1], numeroLinha, arquivoEstoque));
                }
            }
            return OptionalInt.empty();
        } catch (IOException e) {
            throw new EstoqueException("Falha ao ler " + arquivoEstoque, e);
        }
    }

    /** Soma as saídas já registradas para o código (0 se ainda não existir o arquivo). */
    private long somarSaidasRegistradas(String codigo) throws EstoqueException {
        if (Files.notExists(arquivoMovimentacoes)) {
            return 0; // situação esperada: nenhuma saída registrada ainda
        }
        long total = 0;
        try (BufferedReader leitor = abrirLeitor(arquivoMovimentacoes)) {
            String linha;
            int numeroLinha = 0;
            while ((linha = leitor.readLine()) != null) {
                numeroLinha++;
                String[] colunas = dividirLinha(linha, numeroLinha, arquivoMovimentacoes);
                if (colunas != null && colunas[0].trim().equals(codigo)) {
                    total += converterQuantidade(colunas[1], numeroLinha, arquivoMovimentacoes);
                }
            }
        } catch (IOException e) {
            throw new EstoqueException("Falha ao ler " + arquivoMovimentacoes, e);
        }
        return total;
    }

    private void gravarMovimentacao(String codigo, int quantidade) throws EstoqueException {
        // try-with-resources: close() faz o flush e propaga erros de gravação (disco cheio etc.)
        try (BufferedWriter escritor = abrirEscritor(arquivoMovimentacoes)) {
            escritor.write(codigo + SEPARADOR + quantidade);
            escritor.newLine();
        } catch (IOException e) {
            throw new EstoqueException("Falha ao gravar em " + arquivoMovimentacoes, e);
        }
    }

    /** @return as colunas da linha, ou {@code null} se a linha estiver em branco (ignorada). */
    private static String[] dividirLinha(String linha, int numeroLinha, Path arquivo) throws EstoqueException {
        if (linha.trim().isEmpty()) {
            return null;
        }
        String[] colunas = linha.split(SEPARADOR, -1);
        if (colunas.length < 2) {
            throw new EstoqueException("Linha " + numeroLinha + " malformada em " + arquivo
                    + " (esperado codigo;quantidade): " + linha);
        }
        return colunas;
    }

    private static int converterQuantidade(String texto, int numeroLinha, Path arquivo) throws EstoqueException {
        int valor;
        try {
            valor = Integer.parseInt(texto.trim());
        } catch (NumberFormatException e) {
            throw new EstoqueException("Quantidade não numérica na linha " + numeroLinha + " de " + arquivo
                    + ": '" + texto + "'", e);
        }
        if (valor < 0) {
            throw new EstoqueException("Quantidade negativa na linha " + numeroLinha + " de " + arquivo);
        }
        return valor;
    }

    // Pontos de extensão (seams): permitem que os testes injetem leitores/escritores
    // que falham, simulando erros de I/O difíceis de provocar com arquivos reais.

    protected BufferedReader abrirLeitor(Path caminho) throws IOException {
        return Files.newBufferedReader(caminho, StandardCharsets.UTF_8);
    }

    protected BufferedWriter abrirEscritor(Path caminho) throws IOException {
        return Files.newBufferedWriter(caminho, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }
}
