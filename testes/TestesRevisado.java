import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;

/**
 * Testes de caixa branca executados contra a versão REVISADA (revisado/EstoqueArquivo.java).
 *
 * Os IDs e as expectativas são os mesmos de TestesOriginal. Os caminhos P5 (consultarQuantidade)
 * e P4 (registrarSaida) usam test doubles injetados pelos pontos de extensão
 * abrirLeitor/abrirEscritor, pois dependem de falhas de I/O difíceis de provocar com arquivos reais.
 */
public class TestesRevisado {
    private static final Path ESTOQUE = Paths.get("estoque.csv");
    private static final Path MOV = Paths.get("movimentacoes.txt");
    private static final String LS = System.lineSeparator();
    private static int passou, falhou, naoExecutavel;

    interface Teste { void executar() throws Exception; }

    static class Pulado extends RuntimeException {
        private static final long serialVersionUID = 1L;
        Pulado(String motivo) { super(motivo); }
    }

    public static void main(String[] args) throws Exception {
        System.setOut(new java.io.PrintStream(System.out, true, StandardCharsets.UTF_8));
        System.out.println("=== Testes de caixa branca — VERSÃO REVISADA ===");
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
            esperarExcecao(EstoqueException.class, () -> new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C06", "P5: IOException em readLine() (test double) -> EstoqueException e leitor fechado", () -> {
            final boolean[] fechado = {false};
            EstoqueArquivo e = new EstoqueArquivo(ESTOQUE, MOV) {
                @Override
                protected BufferedReader abrirLeitor(Path caminho) {
                    return new BufferedReader(new Reader() {
                        @Override
                        public int read(char[] buf, int off, int len) throws IOException {
                            throw new IOException("falha simulada de leitura");
                        }
                        @Override
                        public void close() {
                            fechado[0] = true;
                        }
                    });
                }
            };
            EstoqueException ex = esperarExcecao(EstoqueException.class, () -> e.consultarQuantidade("A1"));
            if (!(ex.getCause() instanceof IOException)) {
                throw new AssertionError("a causa original (IOException) não foi preservada: " + ex.getCause());
            }
            igual(true, fechado[0]);
        });
        caso("CT-C07", "Limite: A1;0 -> 0", () -> {
            estoque("A1;0");
            igual(0, new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C08", "Entrada inválida: código null -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao(IllegalArgumentException.class, () -> new EstoqueArquivo().consultarQuantidade(null));
        });
        caso("CT-C09", "Dados inválidos: linha sem ';' -> EstoqueException", () -> {
            estoque("A1");
            esperarExcecao(EstoqueException.class, () -> new EstoqueArquivo().consultarQuantidade("A1"));
        });
        caso("CT-C10", "Dados inválidos: quantidade não numérica -> EstoqueException", () -> {
            estoque("A1;abc");
            esperarExcecao(EstoqueException.class, () -> new EstoqueArquivo().consultarQuantidade("A1"));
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
            final boolean[] fechado = {false};
            EstoqueArquivo duble = new EstoqueArquivo(ESTOQUE, MOV) {
                @Override
                protected BufferedReader abrirLeitor(Path caminho) throws IOException {
                    return new BufferedReader(super.abrirLeitor(caminho)) {
                        @Override
                        public void close() throws IOException {
                            fechado[0] = true;
                            super.close();
                        }
                    };
                }
            };
            igual(10, duble.consultarQuantidade("A1"));
            igual(true, fechado[0]);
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
            igual("A1;4" + LS, conteudoMov());
        });
        caso("CT-R03", "P3: movimentacoes.txt é um diretório -> deve sinalizar erro", () -> {
            estoque("A1;10");
            Files.createDirectory(MOV);
            EstoqueArquivo e = new EstoqueArquivo();
            esperarExcecao(EstoqueException.class, () -> e.registrarSaida("A1", 4));
            igual("", e.getUltimaMovimentacao());
        });
        caso("CT-R04", "P4: IOException em write()/flush (test double) -> EstoqueException, escritor fechado", () -> {
            estoque("A1;10");
            final boolean[] fechado = {false};
            EstoqueArquivo e = new EstoqueArquivo(ESTOQUE, MOV) {
                @Override
                protected BufferedWriter abrirEscritor(Path caminho) {
                    return new BufferedWriter(new Writer() {
                        @Override
                        public void write(char[] buf, int off, int len) throws IOException {
                            throw new IOException("disco cheio (simulado)");
                        }
                        @Override
                        public void flush() { }
                        @Override
                        public void close() {
                            fechado[0] = true;
                        }
                    });
                }
            };
            esperarExcecao(EstoqueException.class, () -> e.registrarSaida("A1", 4));
            igual("", e.getUltimaMovimentacao());
            igual(true, fechado[0]);
        });
        caso("CT-R05", "Limite: saída 10 == estoque 10 -> true", () -> {
            estoque("A1;10");
            EstoqueArquivo e = new EstoqueArquivo();
            igual(true, e.registrarSaida("A1", 10));
            igual("A1", e.getUltimaMovimentacao());
        });
        caso("CT-R06", "Limite inválido: quantidade 0 -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao(IllegalArgumentException.class, () -> new EstoqueArquivo().registrarSaida("A1", 0));
        });
        caso("CT-R07", "Entrada inválida: quantidade -5 -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao(IllegalArgumentException.class, () -> new EstoqueArquivo().registrarSaida("A1", -5));
        });
        caso("CT-R08", "Produto inexistente, quantidade 1 -> false", () -> {
            estoque("A1;10");
            igual(false, new EstoqueArquivo().registrarSaida("Z9", 1));
        });
        caso("CT-R09", "Código com ';' (injeção de registro) -> IllegalArgumentException", () -> {
            estoque("A1;10");
            esperarExcecao(IllegalArgumentException.class, () -> new EstoqueArquivo().registrarSaida("A1;999", 1));
            igual(false, Files.exists(MOV));
        });
        caso("CT-R10", "Saídas acumuladas: 8 + 8 com estoque 10 -> 2ª deve ser false", () -> {
            estoque("A1;10");
            EstoqueArquivo e = new EstoqueArquivo();
            igual(true, e.registrarSaida("A1", 8));
            igual(false, e.registrarSaida("A1", 8));
            igual(true, e.registrarSaida("A1", 2));
            igual("A1;8" + LS + "A1;2" + LS, conteudoMov());
        });
        caso("CT-R11", "estoque.csv ausente em registrarSaida -> deve sinalizar erro", () -> {
            esperarExcecao(EstoqueException.class, () -> new EstoqueArquivo().registrarSaida("A1", 1));
        });
        caso("CT-R12", "movimentacoes.txt malformado -> EstoqueException e nada gravado", () -> {
            estoque("A1;10");
            Files.write(MOV, ("lixo" + LS).getBytes(StandardCharsets.UTF_8));
            esperarExcecao(EstoqueException.class, () -> new EstoqueArquivo().registrarSaida("A1", 1));
            igual("lixo" + LS, conteudoMov());
        });
        caso("CT-R13", "Recurso: movimentacoes.txt deve estar fechado após o retorno", () -> {
            estoque("A1;10");
            final boolean[] fechado = {false};
            EstoqueArquivo duble = new EstoqueArquivo(ESTOQUE, MOV) {
                @Override
                protected BufferedWriter abrirEscritor(Path caminho) throws IOException {
                    return new BufferedWriter(super.abrirEscritor(caminho)) {
                        @Override
                        public void close() throws IOException {
                            fechado[0] = true;
                            super.close();
                        }
                    };
                }
            };
            igual(true, duble.registrarSaida("A1", 4));
            igual(true, fechado[0]);
            exigirFechado(MOV);
        });

        System.out.println();
        System.out.println("RESUMO (REVISADO): " + passou + " passaram, " + falhou + " falharam, "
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

    static void igual(Object esperado, Object obtido) {
        if (!esperado.equals(obtido)) {
            throw new AssertionError("esperado <" + esperado.toString().replace("\n", "\\n").replace("\r", "\\r")
                    + "> mas foi <" + String.valueOf(obtido).replace("\n", "\\n").replace("\r", "\\r") + ">");
        }
    }

    static <T extends Throwable> T esperarExcecao(Class<T> tipo, Callable<Object> chamada) {
        Object retorno;
        try {
            retorno = chamada.call();
        } catch (Throwable t) {
            if (tipo.isInstance(t)) {
                return tipo.cast(t);
            }
            throw new AssertionError("esperava " + tipo.getSimpleName() + " mas foi lançada "
                    + t.getClass().getSimpleName() + " (" + t.getMessage() + ")");
        }
        throw new AssertionError("esperava " + tipo.getSimpleName() + " mas o método retornou normalmente: " + retorno);
    }

    /** Verifica (Linux: /proc/self/fd) se o arquivo ainda está aberto neste processo. */
    static void exigirFechado(Path arquivo) throws IOException {
        Path fds = Paths.get("/proc/self/fd");
        if (!Files.isDirectory(fds)) {
            return; // fora do Linux, o fechamento é comprovado apenas pelo test double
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
