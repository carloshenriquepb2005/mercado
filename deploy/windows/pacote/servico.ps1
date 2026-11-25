<#
  Gerencia o backend "App Precificacao API" como tarefa agendada do Windows.
  Uso (normalmente chamado pelos arquivos .bat da mesma pasta):
    servico.ps1 -Acao instalar|iniciar|parar|reiniciar|status|desinstalar

  - Nenhuma credencial fica neste script: o banco é configurado no arquivo .env.
  - O diretório de trabalho do backend é a pasta deste script (onde ficam o JAR, o .env e logs\).
#>
param(
    [Parameter(Mandatory = $true)]
    [ValidateSet('instalar', 'iniciar', 'parar', 'reiniciar', 'status', 'desinstalar')]
    [string]$Acao
)

$ErrorActionPreference = 'Stop'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
[Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
$ProgressPreference = 'SilentlyContinue'

$Pasta             = $PSScriptRoot
$NomeTarefa        = 'PrecificacaoAPI'
$NomeRegraFirewall = 'App Precificacao API (servico Windows)'
$Jar               = Join-Path $Pasta 'app-precificacao-api.jar'
$ArquivoEnv        = Join-Path $Pasta '.env'
$ArquivoEnvExemplo = Join-Path $Pasta 'env.example'
$JavaMinimo        = 17
$PortaPadrao       = 8080
$EsperaPadrao      = 90

# ---------------------------------------------------------------- mensagens

function Write-Passo([string]$Texto) { Write-Host ''; Write-Host ">> $Texto" -ForegroundColor Cyan }
function Write-Ok([string]$Texto)    { Write-Host "[OK]   $Texto" -ForegroundColor Green }
function Write-Aviso([string]$Texto) { Write-Host "[AVISO] $Texto" -ForegroundColor Yellow }
function Write-Erro([string]$Texto)  { Write-Host "[ERRO] $Texto" -ForegroundColor Red }

# ---------------------------------------------------------------- utilitários

function Test-Administrador {
    $id = [Security.Principal.WindowsIdentity]::GetCurrent()
    return ([Security.Principal.WindowsPrincipal]$id).IsInRole([Security.Principal.WindowsBuiltInRole]::Administrator)
}

function Get-ConfigEnv {
    $config = @{}
    if (Test-Path $ArquivoEnv) {
        foreach ($linha in (Get-Content -Path $ArquivoEnv -Encoding UTF8)) {
            if ($linha -match '^\s*#') { continue }
            if ($linha -match '^\s*([A-Za-z_][A-Za-z0-9_]*)\s*=\s*(.*?)\s*$') {
                $config[$Matches[1]] = $Matches[2]
            }
        }
    }
    return $config
}

function Get-PortaApi {
    $config = Get-ConfigEnv
    $porta = 0
    if ($config.ContainsKey('SERVER_PORT') -and [int]::TryParse($config['SERVER_PORT'], [ref]$porta) -and $porta -gt 0) {
        return $porta
    }
    return $PortaPadrao
}

function Get-Tarefa {
    return Get-ScheduledTask -TaskName $NomeTarefa -ErrorAction SilentlyContinue
}

function Get-ProcessosApi {
    $filtro = "Name = 'java.exe' OR Name = 'javaw.exe'"
    return @(Get-CimInstance -ClassName Win32_Process -Filter $filtro |
        Where-Object { $_.CommandLine -and $_.CommandLine.IndexOf($Jar, [StringComparison]::OrdinalIgnoreCase) -ge 0 })
}

# Retorna 'UP', 'DOWN' (API respondeu, mas sem banco/dependência) ou $null (sem resposta).
function Get-EstadoApi([int]$Porta) {
    try {
        $r = Invoke-WebRequest -Uri "http://127.0.0.1:$Porta/actuator/health" -UseBasicParsing -TimeoutSec 3
        # O actuator usa um content-type JSON próprio e o PowerShell 5.1 devolve o corpo como bytes.
        $corpo = if ($r.Content -is [byte[]]) { [Text.Encoding]::UTF8.GetString($r.Content) } else { [string]$r.Content }
        if ($corpo -match '"status"\s*:\s*"UP"') { return 'UP' }
        return 'DOWN'
    }
    catch {
        # Com o banco fora do ar o actuator responde 503 com {"status":"DOWN"}.
        $resposta = $_.Exception.Response
        if ($resposta) {
            try { $corpo = (New-Object IO.StreamReader($resposta.GetResponseStream())).ReadToEnd() } catch { $corpo = '' }
            if ($corpo -match '"status"\s*:\s*"DOWN"') { return 'DOWN' }
        }
        return $null
    }
}

function Wait-Api([int]$Porta, [int]$Segundos = $EsperaPadrao) {
    $limite = (Get-Date).AddSeconds($Segundos)
    Write-Host -NoNewline 'Aguardando a API iniciar'
    do {
        $estado = Get-EstadoApi $Porta
        if ($estado) { break }
        Write-Host -NoNewline '.'
        Start-Sleep -Seconds 3
    } while ((Get-Date) -lt $limite)
    Write-Host ''
    return $estado
}

function Show-ResultadoInicio([int]$Porta) {
    $estado = Wait-Api $Porta
    switch ($estado) {
        'UP' {
            Write-Ok 'API funcionando.'
            Show-Enderecos $Porta
        }
        'DOWN' {
            Write-Aviso 'A API iniciou, mas não consegue falar com o banco de dados.'
            Write-Host '        Confira DB_HOST, DB_USERNAME e DB_PASSWORD no arquivo .env e se o servidor MySQL está ligado.'
            Write-Host "        Depois use '4 - Reiniciar'. Detalhes em: $(Join-Path $Pasta 'logs\app-precificacao.log')"
        }
        default {
            Write-Erro "A API não respondeu em $EsperaPadrao segundos."
            Write-Host "        Veja o arquivo: $(Join-Path $Pasta 'logs\app-precificacao.log')"
        }
    }
}

function Show-Enderecos([int]$Porta) {
    $ips = @(Get-NetIPAddress -AddressFamily IPv4 -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike '127.*' -and $_.IPAddress -notlike '169.254.*' } |
        Select-Object -ExpandProperty IPAddress -Unique)
    if ($ips.Count -gt 0) {
        Write-Host '        No aplicativo do celular informe o IP deste computador:'
        foreach ($ip in $ips) { Write-Host "          $ip  (porta $Porta)" -ForegroundColor White }
    }
}

# ---------------------------------------------------------------- Java

function Get-VersaoJava([string]$Javaw) {
    $info = (Get-Item -LiteralPath $Javaw).VersionInfo
    $maior = $info.ProductMajorPart
    if ($maior -eq 1) { $maior = $info.ProductMinorPart }   # formato antigo 1.8.x
    return $maior
}

function Find-Java {
    $candidatos = New-Object System.Collections.Generic.List[string]
    if ($env:JAVA_HOME) { $candidatos.Add((Join-Path $env:JAVA_HOME 'bin\javaw.exe')) }

    $comando = Get-Command 'javaw.exe' -ErrorAction SilentlyContinue
    if ($comando) { $candidatos.Add($comando.Source) }

    $bases = @($env:ProgramFiles, ${env:ProgramFiles(x86)}) | Where-Object { $_ }
    $fabricantes = 'Eclipse Adoptium', 'Java', 'Microsoft', 'Amazon Corretto', 'Zulu', 'BellSoft', 'Semeru'
    foreach ($base in $bases) {
        foreach ($fabricante in $fabricantes) {
            $dir = Join-Path $base $fabricante
            if (Test-Path $dir) {
                Get-ChildItem -Path $dir -Directory -ErrorAction SilentlyContinue |
                    ForEach-Object { $candidatos.Add((Join-Path $_.FullName 'bin\javaw.exe')) }
            }
        }
    }

    foreach ($javaw in $candidatos) {
        if ((Test-Path -LiteralPath $javaw) -and ((Get-VersaoJava $javaw) -ge $JavaMinimo)) { return $javaw }
    }
    return $null
}

function Install-Java {
    Write-Aviso "Java $JavaMinimo ou superior não encontrado. Tentando baixar e instalar o Java 21 (Temurin)..."

    # (a) winget
    $winget = Get-Command 'winget.exe' -ErrorAction SilentlyContinue
    if ($winget) {
        Write-Host 'Tentativa 1: instalação pelo winget...'
        try {
            & $winget.Source install --id EclipseAdoptium.Temurin.21.JRE --exact --silent `
                --accept-package-agreements --accept-source-agreements
            if ($LASTEXITCODE -eq 0 -and (Find-Java)) { Write-Ok 'Java instalado pelo winget.'; return }
        }
        catch { Write-Host "winget falhou: $($_.Exception.Message)" }
    }
    else {
        Write-Host 'winget não está disponível neste Windows.'
    }

    # (b) download direto do instalador MSI na Adoptium
    Write-Host 'Tentativa 2: download direto do instalador (Adoptium)...'
    $msi = Join-Path $env:TEMP 'temurin-21-jre.msi'
    try {
        $url = 'https://api.adoptium.net/v3/installer/latest/21/ga/windows/x64/jre/hotspot/normal/eclipse'
        Invoke-WebRequest -Uri $url -OutFile $msi -UseBasicParsing
        $p = Start-Process -FilePath 'msiexec.exe' -ArgumentList "/i `"$msi`" /qn /norestart" -Wait -PassThru
        if (($p.ExitCode -eq 0 -or $p.ExitCode -eq 3010) -and (Find-Java)) { Write-Ok 'Java instalado.'; return }
        Write-Host "O instalador terminou com o código $($p.ExitCode)."
    }
    catch { Write-Host "Download/instalação falhou: $($_.Exception.Message)" }
    finally { Remove-Item -LiteralPath $msi -Force -ErrorAction SilentlyContinue }

    # (c) manual
    throw ("Não foi possível instalar o Java automaticamente (verifique a internet deste computador).`n" +
           "        Instale manualmente o Java 21 em https://adoptium.net e execute '1 - Instalar' novamente.")
}

# ---------------------------------------------------------------- ações

function Invoke-Instalar {
    if (-not (Test-Path -LiteralPath $Jar)) { throw "Arquivo 'app-precificacao-api.jar' não encontrado em $Pasta" }
    if ($Pasta -like "$env:USERPROFILE*") {
        Write-Aviso "Esta pasta está dentro do seu perfil de usuário. O recomendado é copiá-la para C:\PrecificacaoAPI."
    }

    Write-Passo '1/5 Verificando o Java'
    $javaw = Find-Java
    if (-not $javaw) { Install-Java; $javaw = Find-Java }
    if (-not $javaw) { throw 'Java não encontrado após a instalação.' }
    Write-Ok "Java encontrado: $javaw"

    Write-Passo '2/5 Configurando o banco de dados (.env)'
    if (-not (Test-Path -LiteralPath $ArquivoEnv)) {
        if (-not (Test-Path -LiteralPath $ArquivoEnvExemplo)) { throw "Arquivo 'env.example' não encontrado em $Pasta" }
        Copy-Item -LiteralPath $ArquivoEnvExemplo -Destination $ArquivoEnv
        Write-Host 'O Bloco de Notas vai abrir. Preencha DB_HOST, DB_DATABASE, DB_USERNAME e DB_PASSWORD,'
        Write-Host 'salve (Ctrl+S) e feche o Bloco de Notas.'
        Start-Process -FilePath 'notepad.exe' -ArgumentList "`"$ArquivoEnv`"" -Wait
    }
    while ($true) {
        $config = Get-ConfigEnv
        $senha = $config['DB_PASSWORD']
        if ($config['DB_USERNAME'] -and $senha -and $senha -ne 'troque-esta-senha') { break }
        Write-Aviso 'DB_USERNAME/DB_PASSWORD ainda não foram preenchidos no arquivo .env.'
        $resp = Read-Host "Salve o arquivo .env e pressione ENTER para continuar (ou digite S para cancelar)"
        if ($resp -match '^[sS]') { throw 'Instalação cancelada. Preencha o .env e execute a instalação novamente.' }
    }
    Write-Ok 'Arquivo .env preenchido.'
    $porta = Get-PortaApi

    Write-Passo "3/5 Liberando a porta $porta no Firewall (somente rede local)"
    Get-NetFirewallRule -DisplayName $NomeRegraFirewall -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    New-NetFirewallRule -DisplayName $NomeRegraFirewall `
        -Description 'Permite acesso à API de precificação somente pela rede local.' `
        -Direction Inbound -Action Allow -Protocol TCP -LocalPort $porta `
        -RemoteAddress LocalSubnet -Profile Public, Private | Out-Null
    Write-Ok 'Regra de Firewall criada.'

    Write-Passo '4/5 Registrando a inicialização automática com o Windows'
    if (Get-Tarefa) { Invoke-Parar }
    $acaoTarefa = New-ScheduledTaskAction -Execute $javaw `
        -Argument "-Dspring.profiles.active=prod -jar `"$Jar`"" -WorkingDirectory $Pasta
    $gatilho = New-ScheduledTaskTrigger -AtStartup
    $gatilho.Delay = 'PT30S'   # aguarda rede e serviços do Windows
    $principal = New-ScheduledTaskPrincipal -UserId 'SYSTEM' -LogonType ServiceAccount -RunLevel Highest
    $config = New-ScheduledTaskSettingsSet -AllowStartIfOnBatteries -DontStopIfGoingOnBatteries `
        -StartWhenAvailable -MultipleInstances IgnoreNew -ExecutionTimeLimit ([TimeSpan]::Zero) `
        -RestartCount 999 -RestartInterval (New-TimeSpan -Minutes 1)
    Register-ScheduledTask -TaskName $NomeTarefa -Action $acaoTarefa -Trigger $gatilho -Principal $principal `
        -Settings $config -Description 'Inicia a API de precificação do mercado junto com o Windows.' `
        -Force | Out-Null
    Write-Ok "Tarefa '$NomeTarefa' registrada."

    Write-Passo '5/5 Iniciando a API'
    Start-ScheduledTask -TaskName $NomeTarefa
    Show-ResultadoInicio $porta
    Write-Host ''
    Write-Host 'Instalação concluída. A API agora inicia sozinha toda vez que o Windows ligar.' -ForegroundColor Green
}

function Invoke-Iniciar {
    if (-not (Get-Tarefa)) { throw "A API ainda não foi instalada. Execute primeiro '1 - Instalar'." }
    $porta = Get-PortaApi
    if ((Get-Tarefa).State -eq 'Running') {
        Write-Ok 'A API já está em execução.'
    }
    else {
        Write-Host 'Iniciando a API...'
        Start-ScheduledTask -TaskName $NomeTarefa
    }
    Show-ResultadoInicio $porta
}

function Invoke-Parar {
    if (Get-Tarefa) { Stop-ScheduledTask -TaskName $NomeTarefa -ErrorAction SilentlyContinue }
    # Encerra processo órfão (ex.: iniciado manualmente) que use este mesmo JAR.
    $limite = (Get-Date).AddSeconds(20)
    do {
        $processos = @(Get-ProcessosApi)
        foreach ($p in $processos) { Stop-Process -Id $p.ProcessId -Force -ErrorAction SilentlyContinue }
        if ($processos.Count -eq 0) { break }
        Start-Sleep -Seconds 1
    } while ((Get-Date) -lt $limite)
    if (@(Get-ProcessosApi).Count -eq 0) { Write-Ok 'API parada.' }
    else { Write-Erro 'Não foi possível encerrar o processo da API. Reinicie o computador.' }
}

function Invoke-Reiniciar {
    Invoke-Parar
    Invoke-Iniciar
}

function Invoke-Status {
    $porta = Get-PortaApi
    $tarefa = Get-Tarefa
    $estado = Get-EstadoApi $porta
    Write-Host ''
    if ($estado -eq 'UP') {
        Write-Host '  PRECIFICAÇÃO API: FUNCIONANDO' -ForegroundColor Green
        Show-Enderecos $porta
    }
    elseif ($estado -eq 'DOWN') {
        Write-Host '  PRECIFICAÇÃO API: NO AR, MAS SEM ACESSO AO BANCO DE DADOS' -ForegroundColor Yellow
        Write-Host '  Confira o arquivo .env e se o servidor MySQL está ligado.'
    }
    else {
        Write-Host '  PRECIFICAÇÃO API: PARADA' -ForegroundColor Red
        if (-not $tarefa) { Write-Host "  (ainda não instalada - execute '1 - Instalar')" }
        else { Write-Host "  Use '2 - Iniciar'. Se não subir, veja: $(Join-Path $Pasta 'logs\app-precificacao.log')" }
    }
    Write-Host ''
    if ($tarefa) { Write-Host "  Inicia com o Windows: SIM (tarefa '$NomeTarefa': $($tarefa.State))" }
    else { Write-Host '  Inicia com o Windows: NÃO' }
}

function Invoke-Desinstalar {
    $resp = Read-Host 'Isto vai parar a API e remover a inicialização automática. Digite S para confirmar'
    if ($resp -notmatch '^[sS]') { Write-Host 'Nada foi alterado.'; return }
    Invoke-Parar
    if (Get-Tarefa) { Unregister-ScheduledTask -TaskName $NomeTarefa -Confirm:$false }
    Get-NetFirewallRule -DisplayName $NomeRegraFirewall -ErrorAction SilentlyContinue | Remove-NetFirewallRule
    Write-Ok 'Inicialização automática e regra de Firewall removidas.'
    Write-Host '        O arquivo .env e a pasta de logs foram mantidos.'
}

# ---------------------------------------------------------------- execução

try {
    if ($Acao -ne 'status' -and -not (Test-Administrador)) {
        throw 'Esta ação precisa de permissão de administrador. Feche e abra novamente pelo arquivo .bat.'
    }
    switch ($Acao) {
        'instalar'    { Invoke-Instalar }
        'iniciar'     { Invoke-Iniciar }
        'parar'       { Invoke-Parar }
        'reiniciar'   { Invoke-Reiniciar }
        'status'      { Invoke-Status }
        'desinstalar' { Invoke-Desinstalar }
    }
}
catch {
    Write-Host ''
    Write-Erro $_.Exception.Message
    exit 1
}
