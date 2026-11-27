/**
 * Falha ao ler ou gravar os arquivos de estoque (I/O) ou dados inconsistentes
 * dentro deles (linha malformada, quantidade inválida).
 *
 * <p>É uma exceção verificada: o chamador é obrigado a decidir o que fazer,
 * em vez de receber um valor "neutro" (0 ou false) que esconde o problema.
 */
public class EstoqueException extends Exception {
    private static final long serialVersionUID = 1L;

    public EstoqueException(String mensagem) {
        super(mensagem);
    }

    public EstoqueException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}
