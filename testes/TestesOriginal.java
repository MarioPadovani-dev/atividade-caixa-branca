import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

/**
 * Testes de caixa branca executados contra o código ORIGINAL (original/EstoqueArquivo.java).
 *
 * Cada teste afirma o comportamento CORRETO esperado. Onde o legado tem defeito,
 * o teste FALHA de propósito: essa falha é a evidência do defeito (ver README).
 * Execute com o diretório de trabalho vazio (o script testes/executar.sh já faz isso),
 * pois o legado usa os caminhos fixos "estoque.csv" e "movimentacoes.txt".
 */
public class TestesOriginal {
    private static final Path ESTOQUE = Paths.get("estoque.csv");
    private static final Path MOV = Paths.get("movimentacoes.txt");
    private static int passou, falhou, naoExecutavel;

    interface Teste { void executar() throws Exception; }

    /** Sinaliza teste que não pode ser executado nesta versão/plataforma. */
    static class Pulado extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Pulado(String motivo) { super(motivo); }
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.out.println("=== Testes de caixa branca — VERSÃO ORIGINAL ===");
        System.out.println("Diretório de trabalho: " + Paths.get("").toAbsolutePath());
        System.out.println();

        // ---------------- consultarQuantidade ----------------
        caso("CT-C01", "P1: estoque.csv vazio, código A1 -> 0", () -> {
            Files.write(ESTOQUE, new byte[0]);
            igual(0, new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C02", "P2: A1 é a 1ª linha (break) -> 10", () -> {
            estoque("A1;10", "B2;5");
            igual(10, new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C03", "P2+iteração do laço: B2 é a 2ª linha -> 5", () -> {
            estoque("A1;10", "B2;5");
            igual(5, new EstoqueArquivo().consultarQuantidade("B2"));
        });
        caso("CT-C04", "P3: código inexistente (laço esgota o arquivo) -> 0", () -> {
            estoque("A1;10", "B2;5");
            igual(0, new EstoqueArquivo().consultarQuantidade("Z9"));
        });
        caso("CT-C05", "P4: estoque.csv ausente -> deve sinalizar erro (EstoqueException)", () -> {
            esperarExcecao("EstoqueException", () -> new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C06", "P5: IOException em readLine()", () -> {
            throw new Pulado("legado não permite injetar falha de leitura (arquivo e FileReader fixos no código)");
        });
        caso("CT-C07", "Limite: A1;0 -> 0", () -> {
            estoque("A1;0");
            igual(0, new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C08", "Entrada inválida: código null -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao("IllegalArgumentException", () -> new EstoqueArquivo().consultarQuantidade(null));
        });
        caso("CT-C09", "Dados inválidos: linha sem ';' -> EstoqueException", () -> {
            estoque("A1");
            esperarExcecao("EstoqueException", () -> new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C10", "Dados inválidos: quantidade não numérica -> EstoqueException", () -> {
            estoque("A1;abc");
            esperarExcecao("EstoqueException", () -> new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C11", "Espaços ao redor dos campos ' A1 ; 10' -> 10", () -> {
            estoque(" A1 ; 10");
            igual(10, new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C12", "Linha em branco antes do produto -> 10", () -> {
            estoque("", "A1;10");
            igual(10, new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C13", "Recurso: estoque.csv deve estar fechado após o retorno", () -> {
            estoque("A1;10");
            new EstoqueArquivo().consultarQuantidade("A1");
            exigirFechado(ESTOQUE);
        });

        // ---------------- registrarSaida ----------------
        caso("CT-R01", "P1: quantidade 11 > estoque 10 -> false e nada gravado", () -> {
            estoque("A1;10");
            EstoqueArquivo e = new EstoqueArquivo();
            igual(false, e.registrarSaida("A1", 11));
            igual(false, Files.exists(MOV));
            igual("", e.getUltimaMovimentacao());
        });
        caso("CT-R02", "P2: saída de 4 -> true, arquivo contém 'A1;4' e última = A1", () -> {
            estoque("A1;10");
            EstoqueArquivo e = new EstoqueArquivo();
            igual(true, e.registrarSaida("A1", 4));
            igual("A1", e.getUltimaMovimentacao());
            String conteudo = conteudoMov();
            if (!conteudo.replace("\r\n", "\n").equals("A1;4\n")) {
                throw new AssertionError("retornou true, mas movimentacoes.txt tem " + tamanhoMov()
                        + " bytes, conteúdo='" + conteudo.replace("\n", "\\n") + "' (esperado 'A1;4\\n')");
            }
        });
        caso("CT-R03", "P3: movimentacoes.txt é um diretório -> deve sinalizar erro", () -> {
            estoque("A1;10");
            Files.createDirectory(MOV);
            EstoqueArquivo e = new EstoqueArquivo();
            esperarExcecao("EstoqueException", () -> e.registrarSaida("A1", 4));
        });
        caso("CT-R04", "P4: IOException em write()", () -> {
            throw new Pulado("legado não permite injetar falha de escrita (FileWriter fixo e nunca descarregado)");
        });
        caso("CT-R05", "Limite: saída 10 == estoque 10 -> true", () -> {
            estoque("A1;10");
            EstoqueArquivo e = new EstoqueArquivo();
            igual(true, e.registrarSaida("A1", 10));
            igual("A1", e.getUltimaMovimentacao());
        });
        caso("CT-R06", "Limite inválido: quantidade 0 -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao("IllegalArgumentException", () -> new EstoqueArquivo().registrarSaida("A1", 0));
        });
        caso("CT-R07", "Entrada inválida: quantidade -5 -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao("IllegalArgumentException", () -> new EstoqueArquivo().registrarSaida("A1", -5));
        });
        caso("CT-R08", "Produto inexistente, quantidade 1 -> false", () -> {
            estoque("A1;10");
            igual(false, new EstoqueArquivo().registrarSaida("Z9", 1));
        });
        caso("CT-R09", "Código com ';' (injeção de registro) -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao("IllegalArgumentException", () -> new EstoqueArquivo().registrarSaida("A1;999", 1));
        });
        caso("CT-R10", "Saídas acumuladas: 8 + 8 com estoque 10 -> 2ª deve ser false", () -> {
            estoque("A1;10");
            EstoqueArquivo e = new EstoqueArquivo();
            igual(true, e.registrarSaida("A1", 8));
            boolean segunda = e.registrarSaida("A1", 8);
            if (segunda) {
                throw new AssertionError("2ª saída de 8 aceita (total 16 > estoque 10): saldo não é descontado");
            }
        });
        caso("CT-R11", "estoque.csv ausente em registrarSaida -> deve sinalizar erro", () -> {
            esperarExcecao("EstoqueException", () -> new EstoqueArquivo().registrarSaida("A1", 1));
        });
        caso("CT-R12", "movimentacoes.txt malformado", () -> {
            throw new Pulado("legado não lê movimentacoes.txt (não há o que validar)");
        });
        caso("CT-R13", "Recurso: movimentacoes.txt deve estar fechado após o retorno", () -> {
            estoque("A1;10");
            new EstoqueArquivo().registrarSaida("A1", 4);
            exigirFechado(MOV);
        });

        System.out.println();
        System.out.println("RESUMO (ORIGINAL): " + passou + " passaram, " + falhou + " falharam, "
                + naoExecutavel + " não executáveis");
        System.exit(falhou > 0 ? 1 : 0);
    }

    // ---------------------------------------------------------------- infraestrutura

    static void caso(String id, String descricao, Teste teste) {
        limpar();
        String situacao;
        String detalhe = "";
        try {
            teste.executar();
            situacao = "PASSOU";
            passou++;
        } catch (Pulado p) {
            situacao = "NAO-EXEC";
            detalhe = p.getMessage();
            naoExecutavel++;
        } catch (AssertionError e) {
            situacao = "FALHOU";
            detalhe = e.getMessage();
            falhou++;
        } catch (Throwable t) {
            situacao = "FALHOU";
            detalhe = "exceção inesperada: " + t;
            falhou++;
        }
        System.out.println("[" + situacao + "] " + id + " - " + descricao);
        if (!detalhe.isEmpty()) {
            System.out.println("            -> " + detalhe);
        }
    }

    static void limpar() {
        try {
            Files.deleteIfExists(MOV);
            Files.deleteIfExists(ESTOQUE);
        } catch (IOException e) {
            throw new IllegalStateException("não foi possível limpar o diretório de trabalho", e);
        }
    }

    static void estoque(String... linhas) throws IOException {
        Files.write(ESTOQUE, (String.join("\n", linhas) + "\n").getBytes(StandardCharsets.UTF_8));
    }

    static String conteudoMov() throws IOException {
        return Files.isRegularFile(MOV) ? new String(Files.readAllBytes(MOV), StandardCharsets.UTF_8) : "";
    }

    static long tamanhoMov() throws IOException {
        return Files.isRegularFile(MOV) ? Files.size(MOV) : -1;
    }

    static void igual(Object esperado, Object obtido) {
        if (!esperado.equals(obtido)) {
            throw new AssertionError("esperado <" + esperado + "> mas foi <" + obtido + ">");
        }
    }

    static void esperarExcecao(String nomeEsperado, Callable<Object> chamada) {
        Object retorno;
        try {
            retorno = chamada.call();
        } catch (Throwable t) {
            if (t.getClass().getSimpleName().equals(nomeEsperado)) {
                return;
            }
            throw new AssertionError("esperava " + nomeEsperado + " mas foi lançada "
                    + t.getClass().getSimpleName() + " (" + t.getMessage() + ")");
        }
        throw new AssertionError("esperava " + nomeEsperado + " mas o método retornou normalmente: " + retorno);
    }

    /** Verifica (Linux: /proc/self/fd) se o arquivo ainda está aberto neste processo. */
    static void exigirFechado(Path arquivo) throws IOException {
        Path fds = Paths.get("/proc/self/fd");
        if (!Files.isDirectory(fds)) {
            throw new Pulado("verificação de descritores disponível apenas no Linux (/proc/self/fd)");
        }
        Path alvo = arquivo.toRealPath();
        try (DirectoryStream<Path> lista = Files.newDirectoryStream(fds)) {
            for (Path fd : lista) {
                try {
                    if (Files.readSymbolicLink(fd).equals(alvo)) {
                        throw new AssertionError("o descritor de " + arquivo.getFileName()
                                + " continua aberto após o retorno do método (recurso não fechado)");
                    }
                } catch (IOException descritorJaFechado) {
                    // o descritor da própria listagem pode desaparecer durante a iteração: ignorar
                }
            }
        }
    }
}
