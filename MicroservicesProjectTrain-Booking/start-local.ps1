<#
.SYNOPSIS
    Starts the IRCTC microservices project for local development.

.DESCRIPTION
    1. Brings up MySQL + Redis + Kafka via Docker (docker-compose.infra.yml)
    2. Waits until infrastructure is healthy
    3. Builds the entire project with Maven (skipping tests)
    4. Launches each Spring Boot service in a separate PowerShell window

.NOTES
    Prerequisites: Java 25+, Maven 3.x, Docker Desktop (running)
    Run from the project root:
        .\start-local.ps1
#>

param(
    [switch]$SkipBuild,         # Pass -SkipBuild to skip Maven build step
    [switch]$InfraOnly,         # Pass -InfraOnly to start only MySQL + Redis
    [switch]$StopInfra          # Pass -StopInfra to tear down infra containers
)

$Root = $PSScriptRoot
$ErrorActionPreference = "Stop"

# ── Colour helpers ────────────────────────────────────────────────────────────
function Write-Step  { param($msg) Write-Host "`n==> $msg" -ForegroundColor Cyan }
function Write-OK    { param($msg) Write-Host "    [OK] $msg" -ForegroundColor Green }
function Write-Warn  { param($msg) Write-Host "    [!!] $msg" -ForegroundColor Yellow }
function Write-Fail  { param($msg) Write-Host "    [XX] $msg" -ForegroundColor Red; exit 1 }

# ── Stop infra ────────────────────────────────────────────────────────────────
if ($StopInfra) {
    Write-Step "Stopping infrastructure containers..."
    docker compose -f "$Root\docker-compose.infra.yml" down
    Write-OK "Infrastructure stopped."
    exit 0
}

# ── Pre-flight checks ─────────────────────────────────────────────────────────
Write-Step "Pre-flight checks"

if (-not (Get-Command java -ErrorAction SilentlyContinue)) { Write-Fail "java not found in PATH" }
$javaVersion = cmd /c "java -version 2>&1" | Select-Object -First 1
Write-OK "Java: $javaVersion"

if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) { Write-Fail "mvn not found in PATH" }
$mavenVersion = cmd /c "mvn -version 2>&1" | Select-Object -First 1
Write-OK "Maven: $mavenVersion"

if (-not (Get-Command docker -ErrorAction SilentlyContinue)) { Write-Fail "docker not found in PATH" }
Write-OK "Docker: $(docker --version)"

# ── Start infra ───────────────────────────────────────────────────────────────
# Load simple KEY=VALUE settings from the root .env file. Variables already set
# in this PowerShell process take precedence. Values are inherited by Java child windows.
$dotenvPath = Join-Path $Root ".env"
if (Test-Path -LiteralPath $dotenvPath) {
    foreach ($line in Get-Content -LiteralPath $dotenvPath) {
        $setting = $line.Trim()
        if (-not $setting -or $setting.StartsWith("#")) { continue }
        $parts = $setting -split "=", 2
        if ($parts.Count -ne 2) { continue }

        $name = $parts[0].Trim()
        $value = $parts[1].Trim()
        if ($name -notmatch '^[A-Za-z_][A-Za-z0-9_]*$') { continue }
        if ($value.Length -ge 2 -and (($value.StartsWith('"') -and $value.EndsWith('"')) -or ($value.StartsWith("'") -and $value.EndsWith("'")))) {
            $value = $value.Substring(1, $value.Length - 2)
        }
        $currentValue = [Environment]::GetEnvironmentVariable($name, "Process")
        if ([string]::IsNullOrWhiteSpace($currentValue)) {
            Set-Item -Path "Env:$name" -Value $value
        }
    }
}

# Local Java processes connect to Mailpit through the host-published port.
if ([string]::IsNullOrWhiteSpace($env:MAIL_HOST) -or $env:MAIL_HOST -eq "mailpit") {
    $env:MAIL_HOST = "localhost"
}
if ([string]::IsNullOrWhiteSpace($env:MAIL_PORT)) { $env:MAIL_PORT = "1025" }
if ([string]::IsNullOrWhiteSpace($env:MAIL_FROM)) { $env:MAIL_FROM = "noreply@trackline.local" }
if ([string]::IsNullOrWhiteSpace($env:MAIL_SMTP_AUTH)) { $env:MAIL_SMTP_AUTH = "false" }
if ([string]::IsNullOrWhiteSpace($env:MAIL_SMTP_STARTTLS)) { $env:MAIL_SMTP_STARTTLS = "false" }

if (-not $env:MYSQL_ROOT_PASSWORD) { $env:MYSQL_ROOT_PASSWORD = "Boss@8055" }
if (-not $env:RAG_DB_PASSWORD) { $env:RAG_DB_PASSWORD = "postgres" }

function Test-LocalPort {
    param([int]$Port)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $iar = $client.BeginConnect("127.0.0.1", $Port, $null, $null)
        if ($iar.AsyncWaitHandle.WaitOne(500, $false)) {
            $client.EndConnect($iar)
            return $true
        }
        return $false
    } catch {
        return $false
    } finally {
        $client.Dispose()
    }
}

$mysqlContainerStatus = docker inspect --format="{{.State.Status}}" irctc-mysql-local 2>$null
$useLocalMysql = ($mysqlContainerStatus -ne "running") -and (Test-LocalPort -Port 3306)

if ($useLocalMysql) {
    Write-Warn "Port 3306 is already in use by local MySQL; starting Redis, Kafka, and pgvector via Docker..."
    docker compose -f "$Root\docker-compose.infra.yml" up -d redis zookeeper kafka rag-db
    if ($LASTEXITCODE -ne 0) { Write-Fail "Failed to start Docker infra." }
    Write-OK "Using existing MySQL instance on localhost:3306."
} else {
    Write-Step "Starting infrastructure (MySQL + Redis + Kafka + pgvector via Docker)..."
    docker compose -f "$Root\docker-compose.infra.yml" up -d
    if ($LASTEXITCODE -ne 0) { Write-Fail "Failed to start Docker infra." }

    # ── Wait for MySQL ────────────────────────────────────────────────────────────
    Write-Step "Waiting for MySQL to become healthy..."
    $maxWait = 120   # seconds
    $elapsed = 0
    $ready   = $false

    while ($elapsed -lt $maxWait) {
        $status = docker inspect --format="{{.State.Health.Status}}" irctc-mysql-local 2>$null
        if ($status -eq "healthy") { $ready = $true; break }
        Write-Host "    MySQL status: $status (${elapsed}s elapsed)..." -ForegroundColor DarkGray
        Start-Sleep -Seconds 5
        $elapsed += 5
    }
    if (-not $ready) { Write-Fail "MySQL did not become healthy within ${maxWait}s." }
    Write-OK "MySQL is healthy."

    Write-Step "Ensuring MySQL databases exist..."
    $mysqlPasswordArgument = "-p$($env:MYSQL_ROOT_PASSWORD)"
    docker exec irctc-mysql-local mysql -uroot $mysqlPasswordArgument -e "CREATE DATABASE IF NOT EXISTS user_db; CREATE DATABASE IF NOT EXISTS train_db; CREATE DATABASE IF NOT EXISTS booking_db; CREATE DATABASE IF NOT EXISTS payment_db;"
    if ($LASTEXITCODE -ne 0) { Write-Fail "Failed to create required MySQL databases." }
    Write-OK "Databases ready: user_db, train_db, booking_db, payment_db."
}

# ── Wait for Redis ────────────────────────────────────────────────────────────
Write-Step "Waiting for Redis to become healthy..."
$elapsed = 0
$ready   = $false

while ($elapsed -lt 60) {
    $status = docker inspect --format="{{.State.Health.Status}}" irctc-redis-local 2>$null
    if ($status -eq "healthy") { $ready = $true; break }
    Write-Host "    Redis status: $status (${elapsed}s elapsed)..." -ForegroundColor DarkGray
    Start-Sleep -Seconds 3
    $elapsed += 3
}
if (-not $ready) { Write-Fail "Redis did not become healthy within 60s." }
Write-OK "Redis is healthy."

# Wait for Kafka
Write-Step "Waiting for Kafka to become healthy..."
$elapsed = 0
$ready   = $false

while ($elapsed -lt 120) {
    $status = docker inspect --format="{{.State.Health.Status}}" irctc-kafka-local 2>$null
    if ($status -eq "healthy") { $ready = $true; break }
    Write-Host "    Kafka status: $status (${elapsed}s elapsed)..." -ForegroundColor DarkGray
    Start-Sleep -Seconds 5
    $elapsed += 5
}
if (-not $ready) { Write-Fail "Kafka did not become healthy within 120s." }
Write-OK "Kafka is healthy."

# ── Wait for pgvector ─────────────────────────────────────────────────────────
Write-Step "Waiting for the RAG vector database to become healthy..."
$elapsed = 0
$ready   = $false

while ($elapsed -lt 60) {
    $status = docker inspect --format="{{.State.Health.Status}}" irctc-rag-db-local 2>$null
    if ($status -eq "healthy") { $ready = $true; break }
    Write-Host "    RAG database status: $status (${elapsed}s elapsed)..." -ForegroundColor DarkGray
    Start-Sleep -Seconds 3
    $elapsed += 3
}
if (-not $ready) { Write-Fail "RAG vector database did not become healthy within 60s." }
Write-OK "RAG vector database is healthy."

if ($InfraOnly) {
    Write-Host "`nInfra-only mode. Services not started." -ForegroundColor Yellow
    Write-Host "  MySQL  -> localhost:3306  (dbs: user_db, train_db, booking_db, payment_db, user: root, pass: Boss@8055)"
    Write-Host "  pgvector -> localhost:5432 (db: rag_db, user: postgres)"
    Write-Host "  Redis  -> localhost:6379"
    Write-Host "  Kafka  -> localhost:9092"
    exit 0
}

if (-not $env:APP_SECURITY_JWT_SECRET) {
    $jwtSecretBytes = New-Object byte[] 32
    $jwtRandom = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $jwtRandom.GetBytes($jwtSecretBytes) } finally { $jwtRandom.Dispose() }
    $env:APP_SECURITY_JWT_SECRET = [Convert]::ToBase64String($jwtSecretBytes)
    Write-Warn "Generated a temporary JWT signing key for these local service processes. Tokens expire when this launcher is run again."
}

# ── Maven build ───────────────────────────────────────────────────────────────
if (-not $SkipBuild) {
    Write-Step "Building common-utils (shared library)..."
    Push-Location "$Root\common-utils"
    mvn install -DskipTests -q
    if ($LASTEXITCODE -ne 0) { Write-Fail "common-utils build failed." }
    Pop-Location
    Write-OK "common-utils installed."

    Write-Step "Building all services..."
    Push-Location $Root
    mvn install -DskipTests -q
    if ($LASTEXITCODE -ne 0) { Write-Fail "Maven build failed." }
    Pop-Location
    Write-OK "All services built."
} else {
    Write-Warn "Skipping Maven build (-SkipBuild flag set)."
}

# ── Helper: launch a service in a new terminal window ────────────────────────
function Start-Service {
    param(
        [string]$Name,
        [string]$Dir,
        [string]$MainClass = ""
    )

    $jarPattern = "$Root\$Dir\target\*.jar"
    $jar = Get-ChildItem -Path $jarPattern -Exclude "*sources*","*javadoc*" |
           Where-Object { $_.Name -notmatch "original" } |
           Sort-Object LastWriteTime -Descending |
           Select-Object -First 1

    if (-not $jar) { Write-Fail "No JAR found for $Name in $Dir\target\" }

    $safeName = $Name.Replace("'", "''")
    $safeJarPath = $jar.FullName.Replace("'", "''")
    # Pin Eureka registration to loopback so local Wi-Fi/sleep IP changes cannot stale routes.
    # Quote -D properties so PowerShell does not split on the dot, and pass via -EncodedCommand
    # so spaces in the workspace path are preserved across Start-Process.
    $cmd = "Write-Host '--- $safeName ---' -ForegroundColor Cyan; java `"-Deureka.instance.ip-address=127.0.0.1`" `"-Deureka.instance.prefer-ip-address=true`" -jar '$safeJarPath'"
    $encodedCmd = [Convert]::ToBase64String([System.Text.Encoding]::Unicode.GetBytes($cmd))
    Write-OK "Launching $Name  ->  $($jar.Name)"

    Start-Process powershell -ArgumentList @(
        "-NoExit",
        "-ExecutionPolicy", "Bypass",
        "-EncodedCommand", $encodedCmd
    )
}

# ── Launch services in order ──────────────────────────────────────────────────
Write-Step "Launching services..."

Start-Service -Name "eureka-server"   -Dir "eureka-server"
Write-Host "    Waiting for Eureka to start on http://localhost:8761 ..." -ForegroundColor DarkGray
$elapsed = 0
$ready = $false
while ($elapsed -lt 180) {
    try {
        $response = Invoke-WebRequest -Uri "http://localhost:8761" -UseBasicParsing -TimeoutSec 5
        if ($response.StatusCode -ge 200 -and $response.StatusCode -lt 500) {
            $ready = $true
            break
        }
    } catch {
        Write-Host "    Eureka not ready yet (${elapsed}s elapsed)..." -ForegroundColor DarkGray
    }
    Start-Sleep -Seconds 5
    $elapsed += 5
}
if (-not $ready) { Write-Fail "Eureka did not start within 180s. Check the eureka-server PowerShell window for errors." }
Write-OK "Eureka is running."

Start-Service -Name "api-gateway"     -Dir "api-gateway"
Start-Sleep -Seconds 5

Start-Service -Name "user-service"    -Dir "user-service"
Start-Service -Name "train-service"   -Dir "train-service"
Start-Service -Name "booking-service" -Dir "booking-service"
Start-Service -Name "payment-service" -Dir "payment-service"
Start-Service -Name "notification-service" -Dir "notification-service"

# ── Done ──────────────────────────────────────────────────────────────────────
Write-Host ""
Write-Host "=========================================================" -ForegroundColor Green
Write-Host "  All services launched! Endpoints:" -ForegroundColor Green
Write-Host "  Eureka Dashboard  -> http://localhost:8761" -ForegroundColor Green
Write-Host "  API Gateway       -> http://localhost:8080" -ForegroundColor Green
Write-Host "  user-service      -> http://localhost:8081" -ForegroundColor Green
Write-Host "  train-service     -> http://localhost:8082" -ForegroundColor Green
Write-Host "  booking-service   -> http://localhost:8083" -ForegroundColor Green
Write-Host "  payment-service   -> http://localhost:8084" -ForegroundColor Green
Write-Host "  notification-service -> http://localhost:8085 (Kafka consumer, no REST API)" -ForegroundColor Green
Write-Host "=========================================================" -ForegroundColor Green
Write-Host ""
Write-Host "  To stop infrastructure containers later, run:" -ForegroundColor DarkGray
Write-Host "    .\start-local.ps1 -StopInfra" -ForegroundColor DarkGray
Write-Host ""
