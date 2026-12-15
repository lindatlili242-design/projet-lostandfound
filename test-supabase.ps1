$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

function Read-PrivateValue([string]$Label) {
    $secure = Read-Host $Label -AsSecureString
    return [System.Net.NetworkCredential]::new('', $secure).Password.Trim()
}

$base = 'https://bfznghzlngbodeqjhlwd.supabase.co'
$result = Join-Path $PSScriptRoot 'target/supabase-smoke-result.txt'
$port = [System.Net.Sockets.TcpListener]::new([System.Net.IPAddress]::Loopback, 0)
$port.Start()
$portNumber = $port.LocalEndpoint.Port
$port.Stop()
$serverBase = "http://127.0.0.1:$portNumber"
$process = $null
$stage = 'Saisie'
$success = $false

function Invoke-Ecocity([string]$Route, $Data, [string]$Token) {
    $params = @{ Uri = "$serverBase$Route"; TimeoutSec = 45 }
    if ($Token) { $params.Headers = @{ Authorization = "Bearer $Token" } }
    if ($null -ne $Data) {
        $params.Method = 'POST'
        $params.ContentType = 'application/json; charset=utf-8'
        $params.Body = $Data | ConvertTo-Json -Compress
    }
    Invoke-RestMethod @params
}

try {
    Write-Host 'Test ECOCITY Supabase. Les saisies ne sont ni affichees ni enregistrees.'
    $databasePassword = Read-PrivateValue '1. Mot de passe PostgreSQL choisi a la creation du projet'
    $publishableKey = Read-PrivateValue '2. Publishable key (ou cle legacy anon)'
    $secretKey = Read-PrivateValue '3. Secret key (ou cle legacy service_role)'

    $clePubliqueValide = $publishableKey.StartsWith('sb_publishable_') -or $publishableKey.StartsWith('eyJ')
    $clePriveeValide = $secretKey.StartsWith('sb_secret_') -or $secretKey.StartsWith('eyJ')
    if (!$databasePassword -or !$clePubliqueValide -or !$clePriveeValide) {
        throw 'Champs incomplets ou type de cle incorrect.'
    }

    $encodedPassword = [Uri]::EscapeDataString($databasePassword)
    $caPath = (Resolve-Path -LiteralPath 'supabase/prod-ca-2021.crt').Path.Replace('\', '/')
    $encodedCaPath = [Uri]::EscapeDataString($caPath)
    $env:ECOCITY_POSTGRES_JDBC_URL = "jdbc:postgresql://aws-1-eu-west-2.pooler.supabase.com:5432/postgres?user=postgres.bfznghzlngbodeqjhlwd&password=$encodedPassword&sslmode=verify-full&sslrootcert=$encodedCaPath"
    $env:ECOCITY_SUPABASE_URL = $base
    $env:ECOCITY_SUPABASE_PUBLISHABLE_KEY = $publishableKey
    $env:ECOCITY_SUPABASE_SECRET_KEY = $secretKey
    $env:PORT = $portNumber.ToString()
    $env:ECOCITY_SERVER_DIR = Join-Path $PSScriptRoot 'target/supabase-smoke-data'

    $stage = 'Compilation'
    Write-Host 'Compilation du serveur Java...'
    $mvn = Get-Command mvn.cmd -ErrorAction SilentlyContinue | Select-Object -ExpandProperty Source
    if (!$mvn) {
        $mvn = Get-ChildItem "$env:LOCALAPPDATA/Programs" -Directory -Filter 'IntelliJ IDEA*' |
            ForEach-Object { Join-Path $_.FullName 'plugins/maven-plugin/lib/maven3/bin/mvn.cmd' } |
            Where-Object { Test-Path -LiteralPath $_ } | Select-Object -First 1
    }
    if (!$mvn) { throw 'Maven introuvable.' }
    & $mvn -q compile dependency:copy-dependencies '-DincludeArtifactIds=gson,sqlite-jdbc,postgresql,checker-qual' '-DoutputDirectory=target/serveur-lib'
    if ($LASTEXITCODE -ne 0) { throw 'Echec de compilation.' }

    $stage = 'Java vers PostgreSQL'
    Write-Host 'Connexion Java vers PostgreSQL ...'
    $process = Start-Process java -ArgumentList '--enable-native-access=ALL-UNNAMED','-cp','target/classes;target/serveur-lib/*','service.ServeurEcocity' -PassThru -WindowStyle Hidden -RedirectStandardOutput 'target/supabase-smoke-server-out.txt' -RedirectStandardError 'target/supabase-smoke-server-err.txt'
    $running = $false
    for ($i = 0; $i -lt 45; $i++) {
        if ($process.HasExited) { break }
        try {
            if ((Invoke-Ecocity '/health').texte -eq 'OK') { $running = $true; break }
        } catch { Start-Sleep -Milliseconds 500 }
    }
    if (!$running) { throw 'Le serveur Java ne demarre pas. Voir target/supabase-smoke-server-err.txt.' }
    $catalogue = Invoke-Ecocity '/annonces'
    $categorie = $catalogue.categories[0].id
    Write-Host 'JDBC OK.'

    $stage = 'Supabase Auth (creation du compte technique)'
    Write-Host 'Verification du compte de test dans Supabase Auth ...'
    $suffix = [guid]::NewGuid().ToString('N').Substring(0, 10)
    $email = "ecocity-test-$suffix@example.com"
    $motDePasseTest = [guid]::NewGuid().ToString()
    $adminHeaders = @{ apikey = $secretKey }
    if ($secretKey.StartsWith('eyJ')) { $adminHeaders.Authorization = "Bearer $secretKey" }
    $null = Invoke-RestMethod -Uri "$base/auth/v1/admin/users" -Method Post -Headers $adminHeaders -UserAgent 'ECOCITY-Supabase-Smoke/1.0' -ContentType 'application/json' -TimeoutSec 30 -Body (@{
        email = $email; password = $motDePasseTest; email_confirm = $true
        user_metadata = @{ nom = 'Test'; prenom = 'ECOCITY'; telephone = '22100777' }
    } | ConvertTo-Json -Compress)
    $stage = 'Supabase Auth (connexion Java)'
    $session = Invoke-Ecocity '/connexion' @{ email = $email; motDePasse = $motDePasseTest; role = 'CITOYEN' }
    if ($session.role -ne 'Citoyen' -or !$session.jeton) { throw 'Role ou session Auth invalide.' }
    Write-Host 'Auth OK.'

    $stage = 'Supabase Storage'
    Write-Host 'Publication et lecture de la photo ...'
    $png = 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/3ZkAAAAASUVORK5CYII='
    $titre = "[TEST SUPABASE] Photo $suffix"
    $annonce = Invoke-Ecocity '/annonces' @{
        type = 'PERDU'; titre = $titre; description = 'Annonce technique de test'; categorieId = $categorie
        lieu = 'Tunis'; date = (Get-Date -Format 'yyyy-MM-dd'); photo = $png
    } $session.jeton
    $fiche = Invoke-Ecocity "/annonces/$($annonce.id)"
    if ($fiche.annonce.titre -ne $titre -or $fiche.photo -ne $png) { throw 'La fiche ou la photo ne correspond pas.' }
    $success = $true
    $message = "OK - JDBC PostgreSQL, connexion Supabase Auth citoyen, publication et lecture exacte de la photo via Storage. Annonce : $titre"
    Set-Content -LiteralPath $result -Value $message -Encoding utf8
    Write-Host $message -ForegroundColor Green
} catch {
    $details = $_.Exception.Message
    if ($_.ErrorDetails.Message) {
        try {
            $erreurApi = $_.ErrorDetails.Message | ConvertFrom-Json
            $codeApi = @($erreurApi.error_code, $erreurApi.code) | Where-Object { $_ -match '^[a-zA-Z0-9_-]{1,64}$' } | Select-Object -First 1
            if ($codeApi) { $details = "$details Code : $codeApi." }
        } catch {}
    }
    $message = "ECHEC : $stage. $details"
    if (Test-Path -LiteralPath 'target') { Set-Content -LiteralPath $result -Value $message -Encoding utf8 }
    Write-Host $message -ForegroundColor Red
} finally {
    if ($process -and !$process.HasExited) { Stop-Process -Id $process.Id }
    foreach ($name in 'ECOCITY_POSTGRES_JDBC_URL','ECOCITY_SUPABASE_URL','ECOCITY_SUPABASE_PUBLISHABLE_KEY','ECOCITY_SUPABASE_SECRET_KEY') {
        Remove-Item "Env:$name" -ErrorAction SilentlyContinue
    }
    $null = Read-Host 'Appuie sur Entree pour fermer'
}
if (!$success) { exit 1 }
