param([string]$RuntimePath=(Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Codex/local-legal-ai'),[string]$Model='legal-qwen3-8b-candidate:latest',[string]$KeyFile=$env:LEGAL_CRYPTO_KEY_FILE)
$ErrorActionPreference='Stop'
if($PSVersionTable.PSVersion.Major -lt 7){throw 'PowerShell 7 or newer is required. Run this script with pwsh.'}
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
    # 암호화된 설정에서 AI 토큰만 꺼내 메모리로 전달하는 보조 도구를 준비합니다.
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
        # 암호화 설정에 AI 토큰이 아직 없을 때만 이전 평문 파일을 사용합니다.
        $token=$null
        $useEncryptedToken=$false
        if(!(Test-Path -LiteralPath $tokenFile)){throw 'No local AI token was found in encrypted runtime settings or the legacy token file.'}
    }
} elseif(!(Test-Path -LiteralPath $tokenFile)) { throw 'No encrypted runtime token or legacy local AI token file was found.' }

# 암호화 설정 또는 이전 토큰 파일에서 읽은 비밀로 기존 서버의 챌린지 응답을 확인합니다.
function Test-LocalAiBridge([string]$Token,[string]$ExpectedModel) {
    if([string]::IsNullOrWhiteSpace($Token)){return $false}
    $nonceBytes=New-Object byte[] 32
    $random=[System.Security.Cryptography.RandomNumberGenerator]::Create()
    try {$random.GetBytes($nonceBytes)} finally {$random.Dispose()}
    $nonce=[Convert]::ToHexString($nonceBytes).ToLowerInvariant()
    try {$health=Invoke-RestMethod 'http://127.0.0.1:11435/health' -Headers @{'X-Local-AI-Challenge'=$nonce} -TimeoutSec 2 -SkipHttpErrorCheck}
    catch {return $false}
    if($health.model -cne $ExpectedModel -or $health.proof -notmatch '^[0-9a-f]{64}$'){return $false}
    $keyBytes=[Text.Encoding]::UTF8.GetBytes($Token)
    $hmac=[System.Security.Cryptography.HMACSHA256]::new($keyBytes)
    try {
        $message=[Text.Encoding]::UTF8.GetBytes("legal-reading/local-ai-health/v1:$nonce`:$($health.model)")
        $expected=[Convert]::ToHexString($hmac.ComputeHash($message)).ToLowerInvariant()
        return [Security.Cryptography.CryptographicOperations]::FixedTimeEquals(
            [Text.Encoding]::ASCII.GetBytes($expected),[Text.Encoding]::ASCII.GetBytes([string]$health.proof))
    } finally {
        [Array]::Clear($keyBytes,0,$keyBytes.Length)
        $hmac.Dispose()
    }
}

if(!$useEncryptedToken) {
    $token=[IO.File]::ReadAllText($tokenFile).Trim()
    if($token.Length -lt 32 -or $token.Contains("`n") -or $token.Contains("`r")){throw 'Legacy local AI token is invalid.'}
}
if(Test-LocalAiBridge $token $Model) {
    $token=$null
    'Verified the existing local legal AI server. The model may still be loading.'
    return
}
if(Get-NetTCPConnection -State Listen -LocalPort 11435 -ErrorAction SilentlyContinue) {
    $token=$null
    throw 'Port 11435 is occupied by an unverified or incompatible server. Stop that process, then run this script again. No token or question was sent to it.'
}
$available=(Invoke-RestMethod 'http://127.0.0.1:11434/api/tags' -TimeoutSec 2).models.name
if($Model -notin $available){$token=$null;throw "Ollama model is not installed: $Model"}
$env:HF_HUB_DISABLE_TELEMETRY='1';$env:PYTHONUTF8='1'
if(!$useEncryptedToken){$token=$null}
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
 # 토큰이 암호화 설정에서 왔으면 표준 입력으로 보내고 파일·명령행에는 남기지 않습니다.
if($useEncryptedToken){$process.StandardInput.WriteLine($token);$process.StandardInput.Close();$token=$null}
$stdout=[System.IO.File]::Open("$RuntimePath/server.log",[System.IO.FileMode]::Append,[System.IO.FileAccess]::Write,[System.IO.FileShare]::ReadWrite)
$stderr=[System.IO.File]::Open("$RuntimePath/server.err",[System.IO.FileMode]::Append,[System.IO.FileAccess]::Write,[System.IO.FileShare]::ReadWrite)
$stdoutCopy=$process.StandardOutput.BaseStream.CopyToAsync($stdout)
$stderrCopy=$process.StandardError.BaseStream.CopyToAsync($stderr)
"Starting local legal AI (PID $($process.Id)). Check http://127.0.0.1:11435/health when ready."
