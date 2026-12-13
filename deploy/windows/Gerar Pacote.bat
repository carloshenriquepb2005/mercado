@echo off
setlocal
chcp 65001 >nul
title Gerar pacote de instalacao da Precificacao API

rem Gera dist\PrecificacaoAPI (JAR + scripts + env.example). Nenhuma credencial entra no pacote.
set "RAIZ=%~dp0..\.."
pushd "%RAIZ%" || exit /b 1
set "RAIZ=%CD%"
popd
set "DESTINO=%RAIZ%\dist\PrecificacaoAPI"

echo Compilando o backend (sem executar os testes)...
pushd "%RAIZ%\backend" || exit /b 1
call "%RAIZ%\backend\mvnw.cmd" -q -DskipTests clean package
if errorlevel 1 (
  popd
  echo.
  echo ERRO: a compilacao falhou. Veja as mensagens acima.
  pause
  exit /b 1
)
popd

rem Limpa o destino. Se a pasta estiver aberta (Explorer, OneDrive, terminal), o Windows nao a
rem remove, mas ela fica vazia: por isso so cria quando nao existir, em vez de falhar.
if exist "%DESTINO%" rmdir /s /q "%DESTINO%" 2>nul
if not exist "%DESTINO%" mkdir "%DESTINO%"
if not exist "%DESTINO%" (
  echo ERRO: nao foi possivel criar %DESTINO%. Feche janelas que estejam usando essa pasta e tente novamente.
  pause
  exit /b 1
)

set "JAR="
for %%F in ("%RAIZ%\backend\target\app-precificacao-api-*.jar") do set "JAR=%%~fF"
if not defined JAR (
  echo ERRO: JAR nao encontrado em backend\target.
  pause
  exit /b 1
)

copy /y "%JAR%" "%DESTINO%\app-precificacao-api.jar" >nul || exit /b 1
copy /y "%RAIZ%\env.example" "%DESTINO%\env.example" >nul || exit /b 1
xcopy "%~dp0pacote\*" "%DESTINO%\" /y /q >nul || exit /b 1

rem Registra a versao do pacote (vem do nome do JAR, que segue a versao do backend\pom.xml).
for %%F in ("%JAR%") do set "NOMEJAR=%%~nF"
set "VERSAO=%NOMEJAR:app-precificacao-api-=%"
> "%DESTINO%\VERSAO.txt" echo %VERSAO%
echo Versao do pacote: %VERSAO%

echo.
echo Pacote gerado em:
echo   %DESTINO%
echo Copie essa pasta para C:\PrecificacaoAPI em cada computador e execute "1 - Instalar".
echo.
pause
