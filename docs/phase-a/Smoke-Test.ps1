# PowerShell 7. Crée un citoyen et quatre signalements sur une plateforme de test.
param(
    [ValidateRange(1,65535)][int]$Port = 8080,
    [switch]$IsolatedTest
)
$ErrorActionPreference = "Stop"
if (!$IsolatedTest) { throw "Utiliser -IsolatedTest uniquement avec des bases et un broker de test." }
$api = "http://127.0.0.1:$Port/api"

function Assert-Check($condition, $label) {
    if (!$condition) { throw "Échec du contrôle $label" }
}

function Invoke-UrbanApi($path, $method = "GET", $body = $null, $expected = 200, $headers = @{}) {
    $options = @{ Uri="$api/$path"; Method=$method; Headers=$headers; TimeoutSec=15
        SkipHttpErrorCheck=$true; MaximumRedirection=0 }
    if ($body) {
        $options.Body = $body | ConvertTo-Json -Compress
        $options.ContentType = "application/json; charset=utf-8"
    }
    $response = Invoke-WebRequest @options
    Assert-Check ($response.StatusCode -eq $expected) "$method $path ($($response.StatusCode) au lieu de $expected)"
    if ($response.Content -and $expected -lt 400) { $response.Content | ConvertFrom-Json }
}

function New-TestCitizen {
    $cities = @(Invoke-UrbanApi 'v1/cities/active')
    Assert-Check ($cities.Count -gt 0) "ville active requise"
    $login = @{ email="$([guid]::NewGuid())@example.org"; password=[guid]::NewGuid().ToString("N") }
    $registration = $login + @{firstName="Test"; lastName="Urban"; cityId=$cities[0].id}
    $null = Invoke-UrbanApi 'v1/auth/register' POST $registration 201
    $session = Invoke-UrbanApi 'v1/auth/login' POST $login
    Assert-Check ($session.accessToken -and $session.refreshToken) "authentification"
    return $session
}

function New-TestReport($description) {
    $body = @{title="Validation Phase A"; description=$description; latitude=33.5; longitude=-7.6}
    $report = Invoke-UrbanApi incidents POST $body 201 $jwt
    Assert-Check ($report.status -eq "REPORTED" -and $report.analysisStatus -eq "PENDING") "création"
    $history = @(Invoke-UrbanApi "incidents/$($report.id)/history" GET $null 200 $jwt)
    Assert-Check ($history.Count -eq 1) "historique de création"
    return $report.id
}

function Wait-Analysis($id, $category, $severity, $service, $status = "DONE") {
    $deadline = [datetime]::UtcNow.AddSeconds(60)
    do {
        $page = Invoke-UrbanApi incidents GET $null 200 $jwt
        $entry = $page.content | Where-Object id -eq $id
        if ($entry -and $entry.analysisStatus -ne "PENDING") {
            Assert-Check ($entry.status -eq "REPORTED" -and !$entry.municipalServiceId) "statut métier $id"
            Assert-Check ($entry.category -eq $category -and $entry.analysisStatus -eq $status) "résultat $id"
            Assert-Check ($entry.severity -eq $severity -and $entry.recommendedMunicipalService -eq $service) "classification $id"
            Assert-Check ($entry.analysisId -eq "incident.created:$id" -and $entry.analysisSummary -and
                $entry.analyzedAt -and $entry.analyzerType -eq "MOCK") "métadonnées $id"
            Write-Host "OK HTTP 201 -> incidentId=$id $status $category statut=REPORTED"
            return
        }
        Start-Sleep -Milliseconds 400
    } while ([datetime]::UtcNow -lt $deadline)
    throw "Délai dépassé pour $id"
}

Invoke-UrbanApi incidents GET $null 401
$session = New-TestCitizen
$jwt = @{Authorization="Bearer $($session.accessToken)"}
$catalog = @(Invoke-UrbanApi municipal-services GET $null 200 $jwt)
Assert-Check ($catalog.Count -ge 5) "catalogue"
Wait-Analysis (New-TestReport "Grand nid-de-poule sur la route") ROAD_DAMAGE 4 "Voirie"
Wait-Analysis (New-TestReport "Lampadaire en panne") PUBLIC_LIGHTING 2 "Éclairage public"
Wait-Analysis (New-TestReport "Accumulation de déchets") WASTE 2 "Propreté"
Wait-Analysis (New-TestReport "Phénomène indéterminé") UNKNOWN $null $null NEEDS_REVIEW
$renewed = Invoke-UrbanApi 'v1/auth/refresh' POST @{refreshToken=$session.refreshToken}
Assert-Check ($renewed.accessToken -and $renewed.refreshToken) "renouvellement"
Invoke-UrbanApi 'v1/auth/logout' POST @{refreshToken=$renewed.refreshToken} 204
Write-Host "OK authentification, catalogue, historique et déconnexion"
