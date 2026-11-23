param(
    [Parameter(Mandatory=$true)][ValidateSet('encrypt','decrypt','encrypt-runtime','decrypt-runtime')][string]$Mode,
    [Parameter(Mandatory=$true)][string]$InputFile,
    [Parameter(Mandatory=$true)][string]$OutputFile,
    [string]$KeyFile
)
$ErrorActionPreference='Stop'
# 독립 도구도 앱과 같은 키를 쓰도록 선택한 경우 JVM 시작 옵션으로 전달합니다.
$projectRoot=Split-Path -Parent $PSScriptRoot
$classes=Join-Path $projectRoot 'target/crypto-tools'
New-Item -ItemType Directory -Force $classes | Out-Null
& javac '-encoding' 'UTF-8' '-d' $classes (Join-Path $projectRoot 'src/main/java/com/example/project/security/DataCipher.java') (Join-Path $PSScriptRoot 'SecureFileTool.java')
if($LASTEXITCODE -ne 0){throw 'Could not compile encryption tool.'}
$javaArgs=@()
if(![string]::IsNullOrWhiteSpace($KeyFile)){$javaArgs+=('-Dlegal.crypto.key-file='+$KeyFile)}
$javaArgs+=@('-cp',$classes,'SecureFileTool',$Mode,$InputFile,$OutputFile)
& java @javaArgs
if($LASTEXITCODE -ne 0){throw 'Encryption/decryption failed. Verify the key and input file; existing output files are never overwritten.'}
