param([switch]$SkipData)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
Push-Location $root
try {
    $src = 'extract\GetFlix2'
    $bin = 'sources\GetFlix2-66334\bin'
    $work = '.build\android'
    $dexDir = "$work\dex"
    $genDir = "$work\gen"
    $appClasses = "$work\app-classes"

    $sdk = $env:ANDROID_HOME
    if (!$sdk) { $sdk = $env:ANDROID_SDK_ROOT }
    if (!$sdk) { $sdk = Join-Path $env:LOCALAPPDATA 'Android\Sdk' }
    if (!(Test-Path $sdk)) { throw "Android SDK not found at $sdk" }

    $androidJar = Join-Path $sdk 'platforms\android-34\android.jar'
    $bt = Join-Path $sdk 'build-tools\34.0.0'
    $aapt2 = Join-Path $bt 'aapt2.exe'
    $d8 = Join-Path $bt 'd8.bat'
    $zipalign = Join-Path $bt 'zipalign.exe'
    $apksigner = Join-Path $bt 'apksigner.bat'
    foreach ($tool in @($androidJar, $aapt2, $d8, $zipalign, $apksigner)) {
        if (!(Test-Path $tool)) { throw "Missing SDK component: $tool" }
    }

    $jdk25 = $env:JAVA25_HOME
    if (!$jdk25) { $jdk25 = (Get-ChildItem '.build\gf2\jdk-25*' -Directory | Select-Object -First 1).FullName }
    if (!$jdk25 -or !(Test-Path "$jdk25\bin\javac.exe")) { throw 'Set JAVA25_HOME to Temurin JDK 25' }

    if (!$SkipData -or !(Test-Path "$work\classes_getflix2_17.jar")) {
        foreach ($line in Get-Content 'sources\GetFlix2-66334\SHA256SUMS') {
            $hash, $name = $line -split '\s+', 2
            if ((Get-FileHash -LiteralPath "$bin\$name" -Algorithm SHA256).Hash -ne $hash) {
                throw "GetFlix2 66334 archive mismatch: $name"
            }
        }
    }

    New-Item -ItemType Directory -Force -Path $work, $dexDir, $genDir, $appClasses | Out-Null

    # 1. Downgrade GetFlix2 66334 classes (major 69 -> 61) & copy 79 resources from classes.ga2
    $classes17 = "$work\classes_getflix2_17.jar"
    if (!$SkipData -or !(Test-Path $classes17)) {
        Write-Host '[1/7] Building classes_getflix2_17.jar (JDK 25)...'
        $cp25 = "$work;$src\classes_getflix2.jar"
        & "$jdk25\bin\javac.exe" -cp $cp25 -d $work tools\AndroidGetFlixBuild.java
        if ($LASTEXITCODE) { throw 'AndroidGetFlixBuild compile failed' }
        & "$jdk25\bin\java.exe" -cp $cp25 AndroidGetFlixBuild $src "$classes17.tmp" "$bin\classes.ga2"
        if ($LASTEXITCODE) { throw 'AndroidGetFlixBuild run failed' }
        Move-Item -LiteralPath "$classes17.tmp" -Destination $classes17 -Force
    } else {
        Write-Host '[1/7] Reusing classes_getflix2_17.jar (-SkipData)'
    }

    # 2. Relocate desktop JDK packages (java.awt, javax.swing, javax.imageio, javax.sound, java.lang.management) -> ga2.compat.*
    Write-Host '[2/7] Relocating bytecode references for Android ART...'
    $classesAndroid = "$work\classes_getflix2_android.jar"
    javac --release 17 -encoding UTF-8 -d $work tools\AndroidRelocate.java
    if ($LASTEXITCODE) { throw 'AndroidRelocate compile failed' }
    java -cp $work AndroidRelocate $classes17 $classesAndroid
    if ($LASTEXITCODE) { throw 'AndroidRelocate run failed' }

    # 3. Compile Android resources & link base APK
    Write-Host '[3/7] Running aapt2 compile & link...'
    foreach ($d in @($genDir, $appClasses, $dexDir)) {
        if (Test-Path $d) { Remove-Item -LiteralPath $d -Recurse -Force }
        New-Item -ItemType Directory -Force -Path $d | Out-Null
    }
    & $aapt2 compile --dir android\res -o "$work\res.zip"
    if ($LASTEXITCODE) { throw 'aapt2 compile failed' }
    & $aapt2 link -I $androidJar --manifest android\AndroidManifest.xml -A android\assets --java $genDir -o "$work\base.apk" "$work\res.zip"
    if ($LASTEXITCODE) { throw 'aapt2 link failed' }

    # 4. Compile Android native Java app sources
    Write-Host '[4/7] Compiling Android app sources...'
    $appFiles = (Get-ChildItem android\app-src, $genDir -Recurse -Filter *.java).FullName
    javac --release 17 -encoding UTF-8 -cp $androidJar -d $appClasses @appFiles
    if ($LASTEXITCODE) { throw 'App javac failed' }
    jar cfM "$work\app.jar" -C $appClasses .
    if ($LASTEXITCODE) { throw 'app.jar failed' }

    # 5. Dex all JARs into multi-dex via d8
    Write-Host '[5/7] Running d8 multi-dex...'
    $libs = @(
        "$src\app\LZMA.jar",
        "$src\app\tomlj-1.1.1.jar",
        "$src\app\antlr-runtime-4.11.1.jar",
        "$src\app\jackson-core-asl-1.9.13.jar",
        "$src\app\jackson-mapper-asl-1.9.13.jar"
    )
    $d8Args = @('--min-api', '26', '--lib', $androidJar, '--output', $dexDir, "$work\app.jar", $classesAndroid) + $libs
    & $d8 @d8Args
    if ($LASTEXITCODE) { throw 'd8 failed' }
    $dexFiles = Get-ChildItem $dexDir -Filter 'classes*.dex' | Sort-Object Name
    Write-Host ("    Generated {0} dex file(s)" -f $dexFiles.Count)

    # 6. Assemble unaligned APK preserving ZIP_STORED for resources.arsc + add dex & resources
    Write-Host '[6/7] Assembling APK...'
    $unaligned = "$work\unaligned.apk"
    python -c @"
import os, zipfile, glob
base_apk = r'$work\base.apk'
dex_dir = r'$dexDir'
cls_jar = r'$classesAndroid'
out_apk = r'$unaligned'
seen = set()
with zipfile.ZipFile(out_apk, 'w') as zout:
    with zipfile.ZipFile(base_apk, 'r') as zbase:
        for info in zbase.infolist():
            data = zbase.read(info.filename)
            zi = zipfile.ZipInfo(info.filename, info.date_time)
            zi.compress_type = info.compress_type
            zi.external_attr = info.external_attr
            zout.writestr(zi, data)
            seen.add(info.filename)
    for dex in sorted(glob.glob(os.path.join(dex_dir, 'classes*.dex'))):
        name = os.path.basename(dex)
        with open(dex, 'rb') as f:
            zout.writestr(name, f.read(), compress_type=zipfile.ZIP_DEFLATED)
        seen.add(name)
    added_res = 0
    with zipfile.ZipFile(cls_jar, 'r') as zcls:
        for info in zcls.infolist():
            fn = info.filename
            if fn.endswith('/') or fn.endswith('.class') or fn.startswith('META-INF/') or fn in seen:
                continue
            zout.writestr(fn, zcls.read(fn), compress_type=zipfile.ZIP_DEFLATED)
            seen.add(fn)
            added_res += 1
print(f'    Assembled {len(seen)} entries ({added_res} game resources from classes.ga2)')
"@
    if ($LASTEXITCODE) { throw 'APK assembly failed' }

    # 7. Align & sign debug APK
    Write-Host '[7/7] Aligning & signing APK...'
    $aligned = "$work\aligned.apk"
    $finalApk = "$work\GA2-ZXD44-debug.apk"
    & $zipalign -f -p 4 $unaligned $aligned
    if ($LASTEXITCODE) { throw 'zipalign failed' }

    $ks = "$work\debug.keystore"
    if (!(Test-Path $ks)) {
        keytool -genkeypair -keystore $ks -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=GA2-ZXD44,O=Android,C=TH'
        if ($LASTEXITCODE) { throw 'keytool failed' }
    }
    & $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android --out $finalApk $aligned
    if ($LASTEXITCODE) { throw 'apksigner sign failed' }
    & $apksigner verify --verbose $finalApk
    if ($LASTEXITCODE) { throw 'apksigner verify failed' }

    $sizeMb = [Math]::Round((Get-Item $finalApk).Length / 1MB, 2)
    Write-Host "[done] $finalApk ($sizeMb MB)"
} finally { Pop-Location }
