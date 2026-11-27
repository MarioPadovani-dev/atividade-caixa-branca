# Atividade de Caixa Branca — Cenário 2: Estoque por arquivo CSV

**Aluno:** _(Mario Hildebrando Padovani Neto)_ · **Disciplina:** _(UX/UI)_ · **Professor:** _(Daniel Ohata)_

## 1. Introdução e identificação do cenário

Cenário atribuído: **(2) estoque por arquivo CSV**, classe `EstoqueArquivo`.

| Item | Descrição |
|---|---|
| Arquivo de entrada | `estoque.csv`, uma linha por produto no formato `codigo;quantidade` |
| Arquivo de saída | `movimentacoes.txt`, registro (append) das saídas no formato `codigo;quantidade` |
| Métodos principais (com grafo) | `consultarQuantidade(String)` e `registrarSaida(String, int)` |
| Método sem grafo | `getUltimaMovimentacao()` (apenas `get`) |
| Linguagem / ferramentas | Java (testado com JDK 21; compatível com JDK 11+), sem bibliotecas externas; diagramas em **draw.io** |

**Interação:** `registrarSaida` chama `consultarQuantidade` na l.29 e decide com o retorno (ver 6.3).

---

## 2. Instruções de execução

**Requisitos:** JDK 11 ou superior (`javac` e `java` no `PATH`). Não há dependências externas.

```bash
# Linux / macOS
./testes/executar.sh              # ou: ./testes/executar.sh original | revisado

# Windows (cmd ou PowerShell)
testes\executar.bat
```

O script compila cada versão em `out/`, executa os testes dentro de um diretório de trabalho vazio (o legado usa os caminhos relativos fixos `estoque.csv` e `movimentacoes.txt`) e grava a saída em `evidencias/saida-testes-original.txt` e `evidencias/saida-testes-revisado.txt`. O código de saída do script é o da versão **revisada** (0 = todos passaram). **No original, falhas são esperadas**: elas demonstram os defeitos.

---

## 3. Análise estática (Etapa 1)

A tabela completa (localização, descrição com o trecho, categoria, severidade, **justificativa da severidade**, risco/consequência e recomendação) está na planilha **`PLANO_DE_TESTE.xlsx`, aba `CAIXA BRANCO (ESTÁTICO)`**. Resumo dos 20 achados (linhas referentes a `original/EstoqueArquivo.java`):

| ID | Localização | Categoria | Severidade |
|---|---|---|---|
| E01 | Classe (l.6) e métodos (l.10, l.28, l.43) | Documentação | **Baixa** |
| E02 | consultarQuantidade l.10-26; registrarSaida l.28-41; l.13 e l.32 | Organização / responsabilidades | **Média** |
| E03 | l.8, l.15-18, l.32-33 | Nomenclatura / legibilidade | **Baixa** |
| E04 | consultarQuantidade l.13 (leitor) | Recursos externos | **Alta** |
| E05 | registrarSaida l.32-35 (escrita) | Recursos externos / confiabilidade | **Crítica** |
| E06 | consultarQuantidade l.22-24 | Tratamento de exceções | **Alta** |
| E07 | registrarSaida l.36-38 | Tratamento de exceções | **Alta** |
| E08 | consultarQuantidade l.11 e l.25; registrarSaida l.40 | Retornos | **Média** |
| E09 | consultarQuantidade l.10 e l.17 | Validação de entrada | **Média** |
| E10 | consultarQuantidade l.16-18 | Validação de dados / condições de borda | **Média** |
| E11 | registrarSaida l.30 | Falha lógica / validação | **Alta** |
| E12 | registrarSaida l.29-30 e l.32-33 | Falha lógica | **Alta** |
| E14 | registrarSaida l.33 | Segurança | **Média** |
| E15 | l.13 e l.32 | Segurança / configuração | **Média** |
| E16 | l.13 e l.32 | Portabilidade | **Baixa** |
| E17 | registrarSaida l.33 | Boas práticas | **Baixa** |
| E18 | registrarSaida l.34-35; l.8 | Estado dos atributos | **Média** |
| E19 | consultarQuantidade l.15-21; registrarSaida l.29 | Desempenho / redundância | **Baixa** |
| E20 | consultarQuantidade l.16-19 | Boas práticas | **Baixa** |

Distribuição: **1 crítica, 5 altas, 8 médias, 6 baixas**.

Os pontos mais graves: o `FileWriter` (l.32) nunca é fechado nem descarregado, então o arquivo fica vazio enquanto o método devolve `true` (E05); os dois `catch` vazios (l.22-24 e l.36-38) escondem falhas e tornam `0`/`false` ambíguos (E06–E08); a condição `quantidade <= disponivel` (l.30) aceita 0 e negativos e não desconta saídas anteriores (E11, E12); `codigo` e as colunas do CSV não são validados (l.17-18, E09–E10) e o código é concatenado sem sanitização ao log (l.33, E14). Os demais achados tratam de documentação, nomes, responsabilidades misturadas, caminhos fixos, charset e concorrência. Cada achado tem trecho, severidade justificada, risco e recomendação na planilha.

---

## 4. Grafos de fluxo de controle e convenções

Os grafos foram construídos sobre o **código original** (antes das correções), em draw.io. Fontes editáveis: [`cfg_consultarQuantidade.drawio`](diagramas/cfg_consultarQuantidade.drawio) e [`cfg_registrarSaida.drawio`](diagramas/cfg_registrarSaida.drawio) (imagens também em SVG: [consultarQuantidade](diagramas/cfg_consultarQuantidade.svg) e [registrarSaida](diagramas/cfg_registrarSaida.svg)).

### Convenções adotadas

- **Nós:** comandos sequenciais relevantes e decisões, numerados; a legenda de cada diagrama traz o trecho e a linha do código. Entrada = primeiro comando; saída = bloco do `return`. Em `registrarSaida` há dois `return`, então o nó **9 (Fim)** é a saída única, mantendo válida a fórmula `E − N + 2P`.
- **Decisões:** `if` e `while` geram duas arestas (V/F); o término do laço (EOF) é a aresta F do `while`. `break` e `return` entram na topologia. O código não tem `switch` (um `switch` com *n* ramos somaria *n − 1* a V(G)).
- **Exceções modeladas:** só `IOException` (a única capturada), com **aresta excepcional tracejada** de cada instrução que pode lançá-la para o `catch`: em `consultarQuantidade`, `new FileReader` (e3) e `readLine` (e6); em `registrarSaida`, `new FileWriter` (e5) e `write` (e7). Depois do `catch` vazio o fluxo segue para o `return` seguinte.
- **Não modeladas:** `NumberFormatException` e `ArrayIndexOutOfBoundsException` (l.18), que não passam pelo `catch` e saem do método (testes CT-C09 e CT-C10).
- A chamada a `consultarQuantidade` no nó 1 de `registrarSaida` conta como comando sequencial.

### 4.1 `consultarQuantidade(String codigo)`

![CFG de consultarQuantidade](diagramas/cfg_consultarQuantidade.png)

| Aresta | De → Para | Condição / significado |
|---|---|---|
| e1 | 1 → 2 | sequência |
| e2 | 2 → 3 | `FileReader` abriu normalmente |
| e3 | 2 → 7 | **IOException** ao abrir (`FileNotFoundException`) |
| e4 | 3 → 4 | `linha != null` (V) |
| e5 | 3 → 8 | `linha == null`, fim do arquivo (F) |
| e6 | 3 → 7 | **IOException** em `readLine()` |
| e7 | 4 → 5 | sequência |
| e8 | 5 → 6 | `colunas[0].equals(codigo)` (V) |
| e9 | 5 → 3 | código diferente (F), próxima iteração |
| e10 | 6 → 8 | `break` |
| e11 | 7 → 8 | fim do `catch` vazio → `return` |

### 4.2 `registrarSaida(String codigo, int quantidade)`

![CFG de registrarSaida](diagramas/cfg_registrarSaida.png)

| Aresta | De → Para | Condição / significado |
|---|---|---|
| e1 | 1 → 2 | sequência (após `consultarQuantidade`) |
| e2 | 2 → 3 | `quantidade <= disponivel` (V) |
| e3 | 2 → 8 | `quantidade > disponivel` (F) |
| e4 | 3 → 4 | `FileWriter` abriu normalmente |
| e5 | 3 → 7 | **IOException** ao abrir o `FileWriter` |
| e6 | 4 → 5 | `write` concluído |
| e7 | 4 → 7 | **IOException** em `write` |
| e8 | 5 → 6 | sequência |
| e9 | 6 → 9 | `return true` → saída |
| e10 | 7 → 8 | fim do `catch` vazio → l.40 |
| e11 | 8 → 9 | `return false` → saída |

---

## 5. Cálculo de V(G) por método

Fórmula: **V(G) = E − N + 2P**, com **P = 1** (cada grafo tem um único componente conexo).

| Método | N | E | P | V(G) = E − N + 2P | Decisões + 1 | Regiões |
|---|---|---|---|---|---|---|
| `consultarQuantidade` | 8 | 11 | 1 | 11 − 8 + 2 = **5** | 4 + 1 = 5 | 5 |
| `registrarSaida` | 9 | 11 | 1 | 11 − 9 + 2 = **4** | 3 + 1 = 4 | 4 |

### Verificação por decisões

Convenção: cada nó com *d* arestas de saída contribui com *d − 1* decisões; instruções que podem lançar `IOException` têm duas saídas (normal/exceção).

- `consultarQuantidade`: nó 2 (abrir: ok/exceção) = 1; nó 3 (`while` V/F + exceção de `readLine`, três saídas) = 2; nó 5 (`if`) = 1 → **4 decisões → V(G) = 5**.
- `registrarSaida`: nó 2 (`if`) = 1; nó 3 (abrir `FileWriter`) = 1; nó 4 (`write`) = 1 → **3 decisões → V(G) = 4**.

### Verificação por regiões

- `consultarQuantidade` (5): laço 3→4→5→3; 3→4→5→6→8 com e5; 2→3→7; 3→7→8; região externa.
- `registrarSaida` (4): 2→3→7→8 com e3; 3→4→7; 4→5→6→9←8←7; região externa.

Os três métodos de cálculo coincidem nos dois grafos.

---

## 6. Caminhos básicos independentes

Cada caminho introduz pelo menos uma aresta ainda não percorrida pelos anteriores, o que garante a independência linear. São **V(G) caminhos por método**, não todos os caminhos possíveis (em `consultarQuantidade`, o laço admite infinitos).

### 6.1 `consultarQuantidade` (V(G) = 5)

| Caminho | Nós percorridos | Arestas | Aresta nova | Condição de execução |
|---|---|---|---|---|
| **C-P1** | 1-2-3-8 | e1, e2, e5 | (base) | arquivo abre e está vazio (`readLine` devolve `null` de imediato) |
| **C-P2** | 1-2-3-4-5-6-8 | e1, e2, e4, e7, e8, e10 | e4, e7, e8, e10 | a 1ª linha tem o código buscado (`break`) |
| **C-P3** | 1-2-3-4-5-3-8 | e1, e2, e4, e7, e9, e5 | e9 | 1ª linha com outro código (itera o laço) e depois fim do arquivo (código ausente) |
| **C-P4** | 1-2-7-8 | e1, e3, e11 | e3, e11 | `estoque.csv` não existe/não pode ser aberto (`IOException`) |
| **C-P5** | 1-2-3-7-8 | e1, e2, e6, e11 | e6 | arquivo abre, mas `readLine()` lança `IOException` |

Caminhos com mais de uma iteração (ex.: o código está na 2ª linha: 1-2-3-4-5-3-4-5-6-8) são **combinações lineares** dos básicos (C-P2 + C-P3 − C-P1) e não aumentam V(G).

### 6.2 `registrarSaida` (V(G) = 4)

| Caminho | Nós percorridos | Arestas | Aresta nova | Condição de execução |
|---|---|---|---|---|
| **R-P1** | 1-2-8-9 | e1, e3, e11 | (base) | `quantidade > disponivel` (saldo insuficiente ou produto inexistente) |
| **R-P2** | 1-2-3-4-5-6-9 | e1, e2, e4, e6, e8, e9 | e2, e4, e6, e8, e9 | `quantidade <= disponivel` e gravação sem exceção (`return true`) |
| **R-P3** | 1-2-3-7-8-9 | e1, e2, e5, e10, e11 | e5, e10 | `new FileWriter(...)` lança `IOException` |
| **R-P4** | 1-2-3-4-7-8-9 | e1, e2, e4, e7, e10, e11 | e7 | o `FileWriter` abre, mas `write` lança `IOException` |

### 6.3 Interação entre os métodos

O nó 1 de `registrarSaida` executa algum caminho de `consultarQuantidade`. As combinações relevantes e os testes que as exercitam:

| Combinação | O que ocorre | Teste |
|---|---|---|
| R-P1 × C-P2 | produto existe, saldo menor que o pedido | CT-R01 |
| R-P1 × C-P3 | produto inexistente (`disponivel = 0`) | CT-R08 |
| R-P1 × C-P4 | arquivo ausente: o legado devolve 0 e responde `false` sem erro | CT-R11 |
| R-P2 × C-P2 | caso feliz; repetido duas vezes expõe o saldo não descontado | CT-R02, CT-R05, CT-R10 |
| R-P3 × C-P2 | consulta ok, falha ao abrir o log | CT-R03 |
| R-P4 × C-P2 | consulta ok, falha ao gravar | CT-R04 |
| R-P* × C-P5 | falha de leitura durante a consulta | CT-C06 (consulta) |

### 6.4 Caminhos que dependem de condições externas difíceis de induzir

| Caminho | Por que é difícil | Estratégia | Situação neste trabalho |
|---|---|---|---|
| C-P4 (arquivo ausente) | — fácil | basta não criar `estoque.csv` | executado no original e no revisado (CT-C05) |
| C-P5 (`IOException` em `readLine`) | exige erro de mídia/rede **durante** a leitura; com arquivo real raramente ocorre | test double: `Reader` que lança `IOException`, injetado pelo método `abrirLeitor`; alternativas: Mockito (`mock`/`spy`/`mockConstruction`), FUSE ou `LD_PRELOAD` de falha | executado só no revisado (CT-C06); **não executável no legado** (caminho e `FileReader` fixos) |
| R-P3 (falha ao abrir o `FileWriter`) | depende do sistema de arquivos | usar um **diretório** no lugar de `movimentacoes.txt`, caminho inexistente ou permissão somente leitura (não vale como root) | executado nas duas versões (CT-R03) |
| R-P4 (falha em `write`/`flush`) | exige disco cheio, cota ou erro de E/S | test double: `Writer` que lança `IOException`, injetado por `abrirEscritor`; em Linux, `movimentacoes.txt` como link para `/dev/full` simula `ENOSPC` (alternativa não executada neste trabalho) (alternativa não executada neste trabalho) | executado só no revisado (CT-R04). No legado é praticamente inalcançável: `write` só enche um buffer interno (~8 KB) e nada é descarregado (E05) |

---

## 7. Matriz de casos de teste e resultados

### Matriz de casos de teste

Cada teste afirma o comportamento **correto esperado**; no original, falha = defeito comprovado. Saídas completas (evidência reproduzível): [original](evidencias/saida-testes-original.txt), [revisado](evidencias/saida-testes-revisado.txt) e [ambiente](evidencias/ambiente.txt) (Linux, OpenJDK 21). Diretório de trabalho vazio em todos os testes.

| ID | Método / caminho | Entrada e pré-condição | Esperado | Original (observado) | Revisado |
|---|---|---|---|---|---|
| CT-C01 | consultar / C-P1 | `"A1"`; `estoque.csv` vazio | `0` | ✅ passou `0` | ✅ passou |
| CT-C02 | consultar / C-P2 | `"A1"`; `A1;10` / `B2;5` | `10` | ✅ passou `10` | ✅ passou |
| CT-C03 | consultar / C-P2 + C-P3 (laço, 2ª linha) | `"B2"`; idem | `5` | ✅ passou `5` | ✅ passou |
| CT-C04 | consultar / C-P3 | `"Z9"`; idem | `0` | ✅ passou `0` | ✅ passou |
| CT-C05 | consultar / C-P4 | `"A1"`; `estoque.csv` não existe | `EstoqueException` (erro explícito) | ❌ falhou retornou `0` sem erro (`IOException` engolida, E06) | ✅ passou |
| CT-C06 | consultar / C-P5 | `"A1"`; leitor simulado lança `IOException` em `readLine` | `EstoqueException` com a causa preservada e leitor fechado | ⚪ n/e **não executável**: caminho e `FileReader` fixos | ✅ passou |
| CT-C07 | consultar / C-P2 (limite) | `"A1"`; `A1;0` | `0` | ✅ passou `0` | ✅ passou |
| CT-C08 | consultar / entrada inválida | `null`; `A1;10` | `IllegalArgumentException` | ❌ falhou retornou `0` (sem validação, E09) | ✅ passou |
| CT-C09 | consultar / C-P2 (dado inválido) | `"A1"`; linha `A1` sem `;` | `EstoqueException` | ❌ falhou `ArrayIndexOutOfBoundsException: Index 1 out of bounds for length 1` (E10) | ✅ passou |
| CT-C10 | consultar / C-P2 (dado inválido) | `"A1"`; `A1;abc` | `EstoqueException` | ❌ falhou `NumberFormatException: For input string: "abc"` (E10) | ✅ passou |
| CT-C11 | consultar / C-P2 (borda) | `"A1"`; ` A1 ; 10` (com espaços) | `10` | ❌ falhou retornou `0` em vez de `10` (sem `trim`, E09) | ✅ passou |
| CT-C12 | consultar / C-P3 + C-P2 (borda) | `"A1"`; linha em branco e depois `A1;10` | `10` | ✅ passou `10` | ✅ passou |
| CT-C13 | consultar / C-P2 (recurso) | `"A1"`; `A1;10` | `estoque.csv` fechado após o retorno | ❌ falhou descritor de `estoque.csv` continua aberto (E04) | ✅ passou |
| CT-R01 | registrar / R-P1 × C-P2 | `("A1", 11)`; `A1;10` | `false`; `movimentacoes.txt` não criado; última = `""` | ✅ passou `false`; sem arquivo; última `""` | ✅ passou |
| CT-R02 | registrar / R-P2 × C-P2 | `("A1", 4)`; `A1;10` | `true`; arquivo contém `A1;4`; última = `A1` | ❌ falhou retornou `true`, mas `movimentacoes.txt` tem **0 bytes** (esperado `A1;4`): `FileWriter` nunca descarregado (E05) | ✅ passou |
| CT-R03 | registrar / R-P3 | `("A1", 4)`; `A1;10`; `movimentacoes.txt` é um diretório | `EstoqueException`; última = `""` | ❌ falhou retornou `false` silenciosamente (E07/E08) | ✅ passou |
| CT-R04 | registrar / R-P4 | `("A1", 4)`; `A1;10`; escritor simulado lança `IOException` | `EstoqueException`, escritor fechado, última = `""` | ⚪ n/e **não executável**: `FileWriter` fixo e nunca descarregado | ✅ passou |
| CT-R05 | registrar / R-P2 (limite) | `("A1", 10)`; `A1;10` | `true` (10 == saldo) | ✅ passou `true` | ✅ passou |
| CT-R06 | registrar / limite inválido | `("A1", 0)`; `A1;10` | `IllegalArgumentException` | ❌ falhou retornou `true` (aceita saída de 0, E11) | ✅ passou |
| CT-R07 | registrar / entrada inválida | `("A1", -5)`; `A1;10` | `IllegalArgumentException` | ❌ falhou retornou `true` (aceita saída de −5, E11) | ✅ passou |
| CT-R08 | registrar / R-P1 × C-P3 | `("Z9", 1)`; `A1;10` | `false` | ✅ passou `false` | ✅ passou |
| CT-R09 | registrar / entrada inválida (segurança) | `("A1;999", 1)`; `A1;10` | `IllegalArgumentException`; nada gravado | ❌ falhou retornou `false` sem validar o código (E14) | ✅ passou |
| CT-R10 | registrar / R-P2 ×2 / R-P1 | `("A1", 8)` duas vezes; `A1;10` | 1ª `true`, 2ª `false` (saldo 2) | ❌ falhou 2ª saída de 8 aceita: total 16 > estoque 10 (E12) | ✅ passou |
| CT-R11 | registrar / R-P1 × C-P4 | `("A1", 1)`; `estoque.csv` não existe | `EstoqueException` | ❌ falhou retornou `false` silenciosamente (E06/E07) | ✅ passou |
| CT-R12 | registrar / leitura do log | `("A1", 1)`; `A1;10`; `movimentacoes.txt` = `lixo` | `EstoqueException`; arquivo inalterado | ⚪ n/e **não executável**: o legado não lê o log | ✅ passou |
| CT-R13 | registrar / R-P2 (recurso) | `("A1", 4)`; `A1;10` | `movimentacoes.txt` fechado após o retorno | ❌ falhou descritor de `movimentacoes.txt` continua aberto (E05) | ✅ passou |

**Totais:** original **9 passaram, 14 falharam (defeitos comprovados), 3 não executáveis**; revisado **26 passaram, 0 falharam**.

**Cobertura dos caminhos básicos:** C-P1 (CT-C01), C-P2 (CT-C02), C-P3 (CT-C04), C-P4 (CT-C05), C-P5 (CT-C06, só revisado); R-P1 (CT-R01), R-P2 (CT-R02), R-P3 (CT-R03), R-P4 (CT-R04, só revisado). No legado, C-P5 e R-P4 não foram executados (seção 6.4).

### Prints da execução

Geradas a partir das saídas reais em `evidencias/` (cada falha do original traz a explicação técnica).

**Original** (14 falhas = defeitos comprovados):

![Execução dos testes no original](evidencias/print-testes-original.png)

**Revisado** (26/26):

![Execução dos testes no revisado](evidencias/print-testes-revisado.png)

---

## 8. Correções implementadas e comparação antes/depois

A versão revisada está em [`revisado/`](revisado/). O código original foi mantido intacto em [`original/`](original/).

### 8.1 Correções e testes que as comprovam

| Achado | Correção na versão revisada | Prova |
|---|---|---|
| E05 (crítica) | Gravação com `BufferedWriter` em try-with-resources (`close()` faz flush e propaga erro); `true` só após a gravação | CT-R02, CT-R13 |
| E04 | Leitura com try-with-resources (`Files.newBufferedReader`) | CT-C13, CT-C06 |
| E06, E07, E08 | `catch` vazios eliminados: `IOException` vira `EstoqueException` (verificada) com a causa; `false` passa a significar só "produto inexistente/saldo insuficiente" | CT-C05, CT-R03, CT-R04, CT-R11 |
| E11 | `quantidade <= 0` lança `IllegalArgumentException` | CT-R06, CT-R07 |
| E12 | saldo = quantidade do CSV − soma das saídas registradas | CT-R10 |
| E09, E10 | validação do código; `trim`; checagem de colunas; conversão com tratamento; mensagem com arquivo e linha | CT-C08–CT-C11, CT-R12 |
| E14 | código não pode conter `;`, `\r` ou `\n` | CT-R09 |
| E18 | `ultimaMovimentacao` só é atualizada após gravar com sucesso | CT-R03, CT-R04 |
| E02, E01 | métodos pequenos, Javadoc e *seams* `abrirLeitor`/`abrirEscritor` para testes | CT-C06, CT-R04 |

Não corrigidos: E19 (desempenho, aceitável no escopo) e parte de E20 (o parsing continua simples, agora documentado).

### 8.2 Comparação

**Segurança:** o revisado valida código e quantidade (CT-R06/07/09). **Confiabilidade:** grava de fato, fecha recursos e desconta saídas anteriores (CT-R02, CT-R10, CT-C13, CT-R13). **Tratamento de erros:** `EstoqueException` com causa e linha no lugar de `catch` vazio e retornos ambíguos. **Legibilidade/testabilidade:** métodos curtos com Javadoc e pontos de injeção para simular falhas (CT-C06, CT-R04).

### 8.3 Mudança de complexidade ciclomática

O V(G) do original foi calculado no grafo (com arestas excepcionais). Para comparar com a versão nova, que tem muitos métodos, usou-se também a contagem por predicados (`if`, `while`, `&&`, `||`, `catch`) + 1, contada manualmente a partir do código.

| Método | Original (grafo) | Original (predicados + 1) | Revisado (predicados + 1) |
|---|---|---|---|
| `consultarQuantidade` | 5 | 4 | 1 (delega) |
| `registrarSaida` | 4 | 3 | 4 |
| 8 métodos auxiliares novos | — | — | 1 a 6 cada |
| **Soma / máximo por método** | — | 7 / 4 | 30 / 6 |

A complexidade total **aumentou** porque a versão nova faz mais: valida entradas, trata dados inválidos e lê o log de saídas para calcular o saldo. Em compensação, nenhum método passa de V(G) = 6 e cada unidade é pequena e testável isoladamente. Isso confirma que é possível melhorar o código sem reduzir V(G).

---

## 9. Limitações

- Programa de testes próprio (sem JUnit), executado em Linux com OpenJDK 21. Os testes de descritor aberto no original (CT-C13, CT-R13) usam `/proc/self/fd`; fora do Linux ficam não executáveis, mas o revisado também é verificado por *test double*. O `executar.bat` não foi validado em Windows.
- Concorrência (E13) não testada: `synchronized` cobre só threads da mesma JVM; entre processos seria preciso `FileLock`.
- Decisão de projeto: `estoque.csv` não é atualizado; o saldo é estoque − saídas registradas. `consultarQuantidade` ainda devolve 0 para produto inexistente (compatível com o legado).
- Parsing de CSV simples (sem aspas/cabeçalho); linha malformada antes do produto causa `EstoqueException` (falha rápida).
- V(G) do revisado contado manualmente. Diagramas gerados a partir de um modelo único de nós/arestas e editáveis no draw.io.
- O modelo oficial da planilha não estava disponível; as colunas seguem o enunciado.

---

## 10. Conclusão e referências

A análise estática do `EstoqueArquivo` encontrou 20 ocorrências; as de maior risco são a **perda silenciosa de dados** (`FileWriter` nunca descarregado, com retorno `true`), os **`catch` vazios**, o **vazamento de recursos**, a **aceitação de quantidades ≤ 0** e o **saldo que não desconta saídas anteriores**. A modelagem em grafos (V(G) = 5 e 4) levou a 9 caminhos básicos e a uma matriz de 26 casos de teste. No original, 14 casos falharam e demonstraram os defeitos, e 3 caminhos não puderam ser exercitados por falta de pontos de injeção. A versão revisada corrige os defeitos de maior risco, passa nos 26 casos e permite simular as falhas de I/O com *test doubles*.

**Referências**

- McCabe, T. J. *A Complexity Measure*. IEEE Transactions on Software Engineering, SE-2(4), 1976.
- Pressman, R. S.; Maxim, B. R. *Engenharia de Software: uma abordagem profissional*. Capítulo sobre testes de caixa branca, teste de caminho básico e complexidade ciclomática.
- Oracle. *The try-with-resources Statement* e documentação de `java.nio.file.Files`, `BufferedWriter` e `FileWriter` (Java SE).
- OWASP. *CSV Injection*.
