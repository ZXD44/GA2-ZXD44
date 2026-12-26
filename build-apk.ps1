param([switch]$SkipData, [switch]$Release)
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
    $compatClasses = "$work\compat-classes"
    $gameClasses = "$work\game-classes"
    $glGenDir = "$work\generated\kotori\gfx"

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

    New-Item -ItemType Directory -Force -Path $work, $dexDir, $genDir, $appClasses, $compatClasses, $gameClasses, $glGenDir | Out-Null

    # 1. Downgrade GetFlix2 66334 classes (major 69 -> 61) & copy 79 resources from classes.ga2
    $classes17 = "$work\classes_getflix2_17.jar"
    if (!$SkipData -or !(Test-Path $classes17)) {
        Write-Host '[1/9] Building classes_getflix2_17.jar (JDK 25)...'
        $cp25 = "$work;$src\classes_getflix2.jar"
        & "$jdk25\bin\javac.exe" -cp $cp25 -d $work tools\AndroidGetFlixBuild.java
        if ($LASTEXITCODE) { throw 'AndroidGetFlixBuild compile failed' }
        & "$jdk25\bin\java.exe" -cp $cp25 AndroidGetFlixBuild $src "$classes17.tmp" "$bin\classes.ga2"
        if ($LASTEXITCODE) { throw 'AndroidGetFlixBuild run failed' }
        Move-Item -LiteralPath "$classes17.tmp" -Destination $classes17 -Force
    } else {
        Write-Host '[1/9] Reusing classes_getflix2_17.jar (-SkipData)'
    }

    # 2. Relocate desktop JDK packages (java.awt, javax.swing, javax.imageio, javax.sound, java.lang.management) -> ga2.compat.*
    Write-Host '[2/9] Relocating bytecode references for Android ART...'
    $classesAndroid = "$work\classes_getflix2_android.jar"
    javac --release 17 -encoding UTF-8 -d $work tools\AndroidRelocate.java
    if ($LASTEXITCODE) { throw 'AndroidRelocate compile failed' }
    java -cp $work AndroidRelocate $classes17 $classesAndroid
    if ($LASTEXITCODE) { throw 'AndroidRelocate run failed' }

    # 3. Generate Android GLGraphics delegating to kotori.gfx.GLAndroid
    Write-Host '[3/9] Generating Android GLGraphics bridge...'
    if (Test-Path "$work\generated") { Remove-Item -LiteralPath "$work\generated" -Recurse -Force }
    New-Item -ItemType Directory -Force -Path $glGenDir | Out-Null
    python tools\gen_glandroid.py "$src\decompiled_getflix2\kotori\gfx\GLGraphics.java" $glGenDir | Out-Null
    if ($LASTEXITCODE) { throw 'gen_glandroid failed' }

    # 4. Compile ga2.compat.* Android shims & game-src overrides
    Write-Host '[4/9] Compiling ga2.compat shims and GLES3 game overrides...'
    foreach ($d in @($compatClasses, $gameClasses, $genDir, $appClasses, $dexDir)) {
        if (Test-Path $d) { Remove-Item -LiteralPath $d -Recurse -Force }
        New-Item -ItemType Directory -Force -Path $d | Out-Null
    }
    $compatFiles = (Get-ChildItem android\compat-src -Recurse -Filter *.java).FullName
    javac --release 17 -encoding UTF-8 -cp $androidJar -d $compatClasses @compatFiles
    if ($LASTEXITCODE) { throw 'compat javac failed' }
    $compatJar = "$work\compat.jar"
    jar cfM $compatJar -C $compatClasses .
    if ($LASTEXITCODE) { throw 'compat.jar failed' }

    $gameFiles = (Get-ChildItem android\game-src, "$work\generated" -Recurse -Filter *.java).FullName
    javac --release 17 -encoding UTF-8 -cp "$androidJar;$compatJar;$classesAndroid" -d $gameClasses @gameFiles
    if ($LASTEXITCODE) { throw 'game-src javac failed' }
    $gameOverridesJar = "$work\game-overrides.jar"
    jar cfM $gameOverridesJar -C $gameClasses .
    if ($LASTEXITCODE) { throw 'game-overrides.jar failed' }

    # Filter overridden classes out of classes_getflix2_android.jar to prevent d8 duplicate class errors
    $classesMerged = "$work\classes_getflix2_merged.jar"
    python -c @"
import zipfile
overrides = set()
with zipfile.ZipFile(r'$gameOverridesJar', 'r') as zo:
    for n in zo.namelist():
        if n.endswith('.class'):
            overrides.add(n)
skipped = 0
with zipfile.ZipFile(r'$classesAndroid', 'r') as zi, zipfile.ZipFile(r'$classesMerged', 'w', zipfile.ZIP_DEFLATED) as zout:
    for info in zi.infolist():
        if info.filename in overrides:
            skipped += 1
            continue
        zout.writestr(info, zi.read(info.filename))
print(f'    Filtered {skipped} overridden class(es) from classes_getflix2_android.jar')
"@
    if ($LASTEXITCODE) { throw 'Merge filter failed' }

    # 4b. Surgical Javassist patch (AndroidPaths, APK resources, JPEG/VecMovie, null guards)
    Write-Host '[4b/9] Running AndroidPatch (Javassist)...'
    $classesPatched = "$work\classes_getflix2_patched.jar"
    $javassist = 'tools\jdk6\lib\javassist.jar'
    javac --release 17 -encoding UTF-8 -cp $javassist -d $work tools\AndroidPatch.java
    if ($LASTEXITCODE) { throw 'AndroidPatch compile failed' }
    java -cp "$work;$javassist" AndroidPatch $classesMerged $classesPatched $androidJar $compatJar $gameOverridesJar
    if ($LASTEXITCODE) { throw 'AndroidPatch run failed' }

    # 5. Compile Android resources & link base APK
    Write-Host '[5/9] Running aapt2 compile & link...'
    & $aapt2 compile --dir android\res -o "$work\res.zip"
    if ($LASTEXITCODE) { throw 'aapt2 compile failed' }
    & $aapt2 link -I $androidJar --manifest android\AndroidManifest.xml -A android\assets --java $genDir -o "$work\base.apk" "$work\res.zip"
    if ($LASTEXITCODE) { throw 'aapt2 link failed' }

    # 6. Compile Android native Java app sources
    Write-Host '[6/9] Compiling Android app sources...'
    $appFiles = (Get-ChildItem android\app-src, $genDir -Recurse -Filter *.java).FullName
    javac --release 17 -encoding UTF-8 -cp "$androidJar;$compatJar;$gameOverridesJar;$classesPatched" -d $appClasses @appFiles
    if ($LASTEXITCODE) { throw 'App javac failed' }
    jar cfM "$work\app.jar" -C $appClasses .
    if ($LASTEXITCODE) { throw 'app.jar failed' }

    # 7. Dex all JARs into multi-dex via d8
    Write-Host '[7/9] Running d8 multi-dex...'
    $libs = @(
        "$src\app\LZMA.jar",
        "$src\app\tomlj-1.1.1.jar",
        "$src\app\antlr-runtime-4.11.1.jar",
        "$src\app\jackson-core-asl-1.9.13.jar",
        "$src\app\jackson-mapper-asl-1.9.13.jar"
    )
    $d8Args = @('--min-api', '26', '--lib', $androidJar, '--output', $dexDir, "$work\app.jar", $compatJar, $gameOverridesJar, $classesPatched) + $libs
    & $d8 @d8Args
    if ($LASTEXITCODE) { throw 'd8 failed' }
    $dexFiles = Get-ChildItem $dexDir -Filter 'classes*.dex' | Sort-Object Name
    Write-Host ("    Generated {0} dex file(s)" -f $dexFiles.Count)

    # 8. Assemble unaligned APK preserving ZIP_STORED for resources.arsc + add dex & resources
    Write-Host '[8/9] Assembling APK...'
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
    added_dirs = set()
    with zipfile.ZipFile(cls_jar, 'r') as zcls:
        for info in zcls.infolist():
            fn = info.filename
            if fn.endswith('/') or fn.endswith('.class') or fn.startswith('META-INF/') or fn in seen:
                continue
            parts = fn.split('/')
            for i in range(1, len(parts)):
                d = '/'.join(parts[:i]) + '/'
                if d not in added_dirs and d not in seen:
                    zi = zipfile.ZipInfo(d)
                    zi.external_attr = 0o040755 << 16
                    zout.writestr(zi, b'', compress_type=zipfile.ZIP_STORED)
                    added_dirs.add(d)
                    seen.add(d)
            zout.writestr(fn, zcls.read(fn), compress_type=zipfile.ZIP_DEFLATED)
            seen.add(fn)
            added_res += 1
print(f'    Assembled {len(seen)} entries ({added_res} game resources, {len(added_dirs)} dirs from classes.ga2)')
"@
    if ($LASTEXITCODE) { throw 'APK assembly failed' }

    # 9. Align & sign APK
    Write-Host '[9/9] Aligning & signing APK...'
    $aligned = "$work\aligned.apk"
    $finalApk = if ($Release) { "$work\GA2-ZXD44-release.apk" } else { "$work\GA2-ZXD44-debug.apk" }
    & $zipalign -f -p 4 $unaligned $aligned
    if ($LASTEXITCODE) { throw 'zipalign failed' }

    if ($Release) {
        New-Item -ItemType Directory -Force -Path 'local' | Out-Null
        $ks = 'local\release.keystore'
        $passFile = 'local\release.keystore.pass'
        if (!(Test-Path $ks)) {
            $pass = -join ((48..57 + 65..90 + 97..122) | Get-Random -Count 24 | ForEach-Object { [char]$_ })
            Set-Content -Path $passFile -Value $pass -NoNewline
            keytool -genkeypair -keystore $ks -storepass $pass -keypass $pass -alias ga2release -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=GA2-ZXD44,O=Android,C=TH'
            if ($LASTEXITCODE) { throw 'keytool failed' }
        }
        $ksPass = (Get-Content -Path $passFile -Raw).Trim()
        & $apksigner sign --ks $ks --ks-key-alias ga2release --ks-pass "pass:$ksPass" --key-pass "pass:$ksPass" --out $finalApk $aligned
    } else {
        $ks = "$work\debug.keystore"
        if (!(Test-Path $ks)) {
            keytool -genkeypair -keystore $ks -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname 'CN=GA2-ZXD44,O=Android,C=TH'
            if ($LASTEXITCODE) { throw 'keytool failed' }
        }
        & $apksigner sign --ks $ks --ks-pass pass:android --key-pass pass:android --out $finalApk $aligned
    }
    if ($LASTEXITCODE) { throw 'apksigner sign failed' }
    & $apksigner verify --verbose $finalApk
    if ($LASTEXITCODE) { throw 'apksigner verify failed' }

    $sizeMb = [Math]::Round((Get-Item $finalApk).Length / 1MB, 2)
    Write-Host "[done] $finalApk ($sizeMb MB)"
} finally { Pop-Location }
