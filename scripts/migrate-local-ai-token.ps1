param([string]$RuntimePath=(Join-Path ([Environment]::GetFolderPath('MyDocuments')) 'Codex/local-legal-ai'),[string]$KeyFile=$env:LEGAL_CRYPTO_KEY_FILE)
$ErrorActionPreference='Stop'
# 파일 경로와 키 경로를 정한 뒤 Java 마이그레이션 도구에 실제 암호화 작업을 맡깁니다.
$projectRoot=Split-Path -Parent $PSScriptRoot
$tokenFile=Join-Path $RuntimePath 'api-token.txt'
$keyFile=$KeyFile
if([string]::IsNullOrWhiteSpace($keyFile)){$keyFile=Join-Path ([Environment]::GetFolderPath('UserProfile')) '.legal-reading/security/data-key.bin'}
$encryptedRuntime=Join-Path (Split-Path -Parent $keyFile) 'runtime.properties.enc'
$classes=Join-Path $projectRoot 'target/crypto-tools'
New-Item -ItemType Directory -Force $classes | Out-Null
& javac '-encoding' 'UTF-8' '-d' $classes (Join-Path $projectRoot 'src/main/java/com/example/project/security/DataCipher.java') (Join-Path $PSScriptRoot 'MigrateLocalAiToken.java')
if($LASTEXITCODE -ne 0){throw 'Could not compile the local AI token migration tool.'}
$javaArgs=@()
if(![string]::IsNullOrWhiteSpace($KeyFile)){$javaArgs+=('-Dlegal.crypto.key-file='+$keyFile)}
$javaArgs+=@('-cp',$classes,'MigrateLocalAiToken',$tokenFile,$encryptedRuntime)
& java @javaArgs
if($LASTEXITCODE -ne 0){throw 'Local AI token migration failed; the plaintext token was kept unless the tool reported success.'}
