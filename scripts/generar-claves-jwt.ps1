# Genera la clave privada RSA con la que la API firma los JWT de sesión (CU 01).
# Uso: .\scripts\generar-claves-jwt.ps1 [ruta]   (por defecto api\keys\jwt-private.pem)
# La clave pública no se guarda: la API la deriva de la privada y la publica en
# GET /api/auth/jwks.json. La carpeta keys/ está en .gitignore: nunca subas la clave.

param(
    [string]$Destino = (Join-Path (Split-Path -Parent $PSScriptRoot) "api\keys\jwt-private.pem")
)

$ErrorActionPreference = "Stop"
Set-StrictMode -Version Latest

function Resolve-OpenSsl {
    $cmd = Get-Command openssl -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }

    $candidatos = @()
    if ($env:ProgramFiles) {
        $candidatos += (Join-Path $env:ProgramFiles "Git\ucrt64\bin\openssl.exe")
        $candidatos += (Join-Path $env:ProgramFiles "Git\mingw64\bin\openssl.exe")
        $candidatos += (Join-Path $env:ProgramFiles "Git\usr\bin\openssl.exe")
        $candidatos += (Join-Path $env:ProgramFiles "OpenSSL-Win64\bin\openssl.exe")
        $candidatos += (Join-Path $env:ProgramFiles "OpenSSL-Win32\bin\openssl.exe")
    }
    if (${env:ProgramFiles(x86)}) {
        $candidatos += (Join-Path ${env:ProgramFiles(x86)} "Git\ucrt64\bin\openssl.exe")
        $candidatos += (Join-Path ${env:ProgramFiles(x86)} "Git\mingw64\bin\openssl.exe")
        $candidatos += (Join-Path ${env:ProgramFiles(x86)} "Git\usr\bin\openssl.exe")
    }
    if ($env:LOCALAPPDATA) {
        $candidatos += (Join-Path $env:LOCALAPPDATA "Programs\Git\ucrt64\bin\openssl.exe")
        $candidatos += (Join-Path $env:LOCALAPPDATA "Programs\Git\mingw64\bin\openssl.exe")
        $candidatos += (Join-Path $env:LOCALAPPDATA "Programs\Git\usr\bin\openssl.exe")
    }

    foreach ($ruta in $candidatos) {
        if (Test-Path -LiteralPath $ruta) {
            return $ruta
        }
    }

    return $null
}

$Destino = $ExecutionContext.SessionState.Path.GetUnresolvedProviderPathFromPSPath($Destino)

if (Test-Path -LiteralPath $Destino) {
    [Console]::Error.WriteLine("Ya existe $Destino. Borralo primero si querés reemplazarlo (invalida las sesiones abiertas).")
    exit 1
}

$openssl = Resolve-OpenSsl
if (-not $openssl) {
    [Console]::Error.WriteLine("No se encontró 'openssl'. Instalá Git for Windows u OpenSSL y agregalo al PATH.")
    exit 1
}

$directorio = Split-Path -Parent $Destino
if ($directorio -and -not (Test-Path -LiteralPath $directorio)) {
    New-Item -ItemType Directory -Path $directorio -Force | Out-Null
}

& $openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out $Destino
if ($LASTEXITCODE -ne 0) {
    [Console]::Error.WriteLine("Error al generar la clave con OpenSSL (código de salida: $LASTEXITCODE).")
    exit $LASTEXITCODE
}

# Equivalente a umask 077: restringe los permisos del archivo solo al usuario actual.
$sid = [System.Security.Principal.WindowsIdentity]::GetCurrent().User.Value
& icacls $Destino /inheritance:r /grant:r "*${sid}:(F)" | Out-Null
if ($LASTEXITCODE -ne 0) {
    Write-Warning "No se pudieron restringir los permisos de $Destino con icacls."
}

Write-Output "Clave generada en $Destino"
