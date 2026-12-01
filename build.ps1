# Gradi Budilica.apk bez Gradlea, samo s Android SDK alatima i JDK-om.
$ErrorActionPreference = 'Continue'
$root = $PSScriptRoot
$sdk = if ($env:ANDROID_HOME) { $env:ANDROID_HOME } else { "$env:LOCALAPPDATA\Android\Sdk" }
$bt = "$sdk\build-tools\36.0.0"
$jar = "$sdk\platforms\android-34\android.jar"
$out = "$root\build"

function Check($what) { if ($LASTEXITCODE -ne 0) { throw "$what nije uspio (kod $LASTEXITCODE)" } }

if (Test-Path $out) { Remove-Item -Recurse -Force $out }
New-Item -ItemType Directory -Force "$out\gen", "$out\classes", "$out\dex" | Out-Null

Write-Host '1/7 Zvukovi'
if (-not (Test-Path "$root\res\raw\zvono.wav")) {
    java "$root\tools\SoundGen.java" "$root\res\raw"; Check 'SoundGen'
}

Write-Host '2/7 Resursi (aapt2)'
& "$bt\aapt2.exe" compile --dir "$root\res" -o "$out\res.zip"; Check 'aapt2 compile'
& "$bt\aapt2.exe" link -o "$out\base.apk" -I $jar --manifest "$root\AndroidManifest.xml" `
    --java "$out\gen" "$out\res.zip"; Check 'aapt2 link'

Write-Host '3/7 Java'
$srcs = Get-ChildItem -Recurse "$root\src", "$out\gen" -Filter *.java | ForEach-Object { $_.FullName }
& javac -source 8 -target 8 -Xlint:-options -encoding UTF-8 -bootclasspath "$jar;$bt\core-lambda-stubs.jar" -d "$out\classes" @srcs; Check 'javac'

Write-Host '4/7 DEX (d8)'
# relativne putanje, da naredba ne prijeđe Windowsovo ograničenje od 8191 znaka
Push-Location "$out\classes"
$classes = Get-ChildItem -Recurse . -Filter *.class | Resolve-Path -Relative
& "$bt\d8.bat" --release --min-api 21 --lib $jar --output "$out\dex" @classes; Check 'd8'
Pop-Location

Write-Host '5/7 Pakiranje'
Copy-Item "$out\base.apk" "$out\unsigned.apk"
Push-Location "$out\dex"
& "$bt\aapt.exe" add "$out\unsigned.apk" classes.dex | Out-Null; Check 'aapt add'
Pop-Location
& "$bt\zipalign.exe" -p -f 4 "$out\unsigned.apk" "$out\aligned.apk"; Check 'zipalign'

Write-Host '6/7 Potpis'
$ks = "$root\budilica.keystore"
if (-not (Test-Path $ks)) {
    $kt = if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\keytool.exe")) { "$env:JAVA_HOME\bin\keytool.exe" } else { 'keytool' }
    & $kt -genkeypair -keystore $ks -storepass budilica -keypass budilica -alias budilica `
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Budilica" | Out-Null; Check 'keytool'
}
& "$bt\apksigner.bat" sign --ks $ks --ks-pass pass:budilica --key-pass pass:budilica `
    --out "$root\Budilica.apk" "$out\aligned.apk"; Check 'apksigner'

Write-Host '7/7 Provjera'
& "$bt\apksigner.bat" verify --verbose "$root\Budilica.apk"; Check 'apksigner verify'
Write-Host "Gotovo: $root\Budilica.apk"
