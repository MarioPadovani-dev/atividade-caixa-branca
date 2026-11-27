@echo off
REM Compila e executa os testes das duas versoes (Windows).
REM Uso (a partir da raiz do repositorio):  testes\executar.bat
REM Requisitos: JDK 11+ (javac e java no PATH).
setlocal
set RAIZ=%~dp0..
set OUT=%RAIZ%\out
if exist "%OUT%" rmdir /s /q "%OUT%"
mkdir "%OUT%\classes-original" "%OUT%\classes-revisado" "%OUT%\trabalho-original" "%OUT%\trabalho-revisado"
if not exist "%RAIZ%\evidencias" mkdir "%RAIZ%\evidencias"

javac -encoding UTF-8 -d "%OUT%\classes-original" "%RAIZ%\original\EstoqueArquivo.java" "%RAIZ%\testes\TestesOriginal.java" || exit /b 2
pushd "%OUT%\trabalho-original"
java -cp "%OUT%\classes-original" TestesOriginal > "%RAIZ%\evidencias\saida-testes-original.txt"
type "%RAIZ%\evidencias\saida-testes-original.txt"
popd
echo.

javac -encoding UTF-8 -Xlint:all -d "%OUT%\classes-revisado" "%RAIZ%\revisado\EstoqueArquivo.java" "%RAIZ%\revisado\EstoqueException.java" "%RAIZ%\testes\TestesRevisado.java" || exit /b 2
pushd "%OUT%\trabalho-revisado"
java -cp "%OUT%\classes-revisado" TestesRevisado > "%RAIZ%\evidencias\saida-testes-revisado.txt"
set RESULTADO=%ERRORLEVEL%
type "%RAIZ%\evidencias\saida-testes-revisado.txt"
popd
exit /b %RESULTADO%
