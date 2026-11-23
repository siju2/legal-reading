param([string]$RuntimePath=(Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Codex/local-legal-ai'),[string]$Model='legal-qwen3-8b-candidate:latest',[string]$KeyFile=$env:LEGAL_CRYPTO_KEY_FILE)
$ErrorActionPreference='Stop'
try {$health=Invoke-RestMethod 'http://127.0.0.1:11435/health' -TimeoutSec 2} catch {$health=$null}
if($health.ready) {
    if($health.model -eq $Model){'Local legal AI is already running.';return}
    throw "Another model is already serving on port 11435: $($health.model). Stop it before switching to $Model."
}
if(Get-NetTCPConnection -State Listen -LocalPort 11435 -ErrorAction SilentlyContinue){throw 'The local AI bridge is running but its model is not ready. Check Ollama before restarting it.'}
$available=(Invoke-RestMethod 'http://127.0.0.1:11434/api/tags' -TimeoutSec 2).models.name
if($Model -notin $available){throw "Ollama model is not installed: $Model"}
$env:HF_HUB_DISABLE_TELEMETRY='1';$env:PYTHONUTF8='1'
$serveScript=Join-Path $PSScriptRoot 'serve.py'
$python=Join-Path $RuntimePath 'python-portable/python.exe'
$tokenFile=Join-Path $RuntimePath 'api-token.txt'
$keyFile=$KeyFile
if([string]::IsNullOrWhiteSpace($keyFile)){$keyFile=Join-Path ([Environment]::GetFolderPath('UserProfile')) '.legal-reading/security/data-key.bin'}
$encryptedRuntime=Join-Path (Split-Path -Parent $keyFile) 'runtime.properties.enc'
$token=$null
$useEncryptedToken=Test-Path -LiteralPath $encryptedRuntime
if($useEncryptedToken){
    $projectRoot=Split-Path -Parent $PSScriptRoot
    $cryptoClasses=Join-Path $projectRoot 'target/crypto-tools'
    New-Item -ItemType Directory -Force $cryptoClasses | Out-Null
    & javac '-encoding' 'UTF-8' '-d' $cryptoClasses (Join-Path $projectRoot 'src/main/java/com/example/project/security/DataCipher.java') (Join-Path $projectRoot 'scripts/ReadRuntimeAiToken.java')
    if($LASTEXITCODE -ne 0){throw 'Could not compile the encrypted local AI token reader.'}
    $javaArgs=@()
    if(![string]::IsNullOrWhiteSpace($KeyFile)){$javaArgs+=('-Dlegal.crypto.key-file='+$keyFile)}
    $javaArgs+=@('-cp',$cryptoClasses,'ReadRuntimeAiToken',$encryptedRuntime)
    $token=(& java @javaArgs) -join ''
    if($LASTEXITCODE -ne 0){throw 'Could not read the local AI token from encrypted runtime settings.'}
    if($token.Length -gt 0 -and $token.Length -lt 32){throw 'Encrypted runtime settings contain an invalid local AI token.'}
    if($token.Length -eq 0){
        $token=$null
        $useEncryptedToken=$false
        if(!(Test-Path -LiteralPath $tokenFile)){throw 'No local AI token was found in encrypted runtime settings or the legacy token file.'}
    }
} elseif(!(Test-Path -LiteralPath $tokenFile)) { throw 'No encrypted runtime token or legacy local AI token file was found.' }
$startInfo=[System.Diagnostics.ProcessStartInfo]::new()
$startInfo.FileName=$python
$startInfo.UseShellExecute=$false
$startInfo.CreateNoWindow=$true
$startInfo.RedirectStandardInput=$useEncryptedToken
$startInfo.RedirectStandardOutput=$true
$startInfo.RedirectStandardError=$true
$startInfo.ArgumentList.Add($serveScript)
$startInfo.ArgumentList.Add('--model');$startInfo.ArgumentList.Add($Model)
if($useEncryptedToken){$startInfo.ArgumentList.Add('--token-stdin')}else{$startInfo.ArgumentList.Add('--token-file');$startInfo.ArgumentList.Add($tokenFile)}
$process=[System.Diagnostics.Process]::new();$process.StartInfo=$startInfo
if(!$process.Start()){throw 'Could not start the local AI process.'}
if($useEncryptedToken){$process.StandardInput.WriteLine($token);$process.StandardInput.Close();$token=$null}
$stdout=[System.IO.File]::Open("$RuntimePath/server.log",[System.IO.FileMode]::Append,[System.IO.FileAccess]::Write,[System.IO.FileShare]::ReadWrite)
$stderr=[System.IO.File]::Open("$RuntimePath/server.err",[System.IO.FileMode]::Append,[System.IO.FileAccess]::Write,[System.IO.FileShare]::ReadWrite)
$stdoutCopy=$process.StandardOutput.BaseStream.CopyToAsync($stdout)
$stderrCopy=$process.StandardError.BaseStream.CopyToAsync($stderr)
"Starting local legal AI (PID $($process.Id)). Check http://127.0.0.1:11435/health when ready."
