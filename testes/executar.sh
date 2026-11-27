#!/usr/bin/env bash
# Compila e executa os testes de caixa branca das duas versões.
# Uso (a partir da raiz do repositório):  ./testes/executar.sh [original|revisado|todos]
# Requisitos: JDK 11+ (javac e java no PATH). Não há dependências externas.
set -u
RAIZ="$(cd "$(dirname "$0")/.." && pwd)"
OUT="$RAIZ/out"
ALVO="${1:-todos}"
mkdir -p "$RAIZ/evidencias"
rm -rf "$OUT"
mkdir -p "$OUT/classes-original" "$OUT/classes-revisado" "$OUT/trabalho-original" "$OUT/trabalho-revisado"

status=0

if [ "$ALVO" = "original" ] || [ "$ALVO" = "todos" ]; then
  javac -d "$OUT/classes-original" "$RAIZ/original/EstoqueArquivo.java" "$RAIZ/testes/TestesOriginal.java" || exit 2
  # O legado usa caminhos relativos fixos: executa dentro de um diretório de trabalho vazio.
  # Falhas aqui são ESPERADAS: demonstram os defeitos do código original.
  (cd "$OUT/trabalho-original" && java -cp "$OUT/classes-original" TestesOriginal) \
    | tee "$RAIZ/evidencias/saida-testes-original.txt"
  echo
fi

if [ "$ALVO" = "revisado" ] || [ "$ALVO" = "todos" ]; then
  javac -Xlint:all -d "$OUT/classes-revisado" "$RAIZ"/revisado/*.java "$RAIZ/testes/TestesRevisado.java" || exit 2
  (cd "$OUT/trabalho-revisado" && java -cp "$OUT/classes-revisado" TestesRevisado) \
    | tee "$RAIZ/evidencias/saida-testes-revisado.txt"
  status=${PIPESTATUS[0]}
fi

exit "$status"
