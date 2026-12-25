param([switch]$SkipData)
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot
Push-Location $root
try {
    $src = 'extract\GetFlix2'
    $bin = 'sources\GetFlix2-66334\bin'
    $work = '.build\gf2'
    $web = 'web'
    $game = "$web\game"
    if (!$SkipData -or !(Test-Path "$game\build-manifest.json")) {
        foreach ($line in Get-Content 'sources\GetFlix2-66334\SHA256SUMS') {
            $hash, $name = $line -split '\s+', 2
            if ((Get-FileHash -LiteralPath "$bin\$name" -Algorithm SHA256).Hash -ne $hash) {
                throw "GetFlix2 66334 archive mismatch: $name"
            }
        }
    }
    $jdk = $env:JAVA25_HOME
    if (!$jdk) { $jdk = (Get-ChildItem "$work\jdk-25*" -Directory | Select-Object -First 1).FullName }
    if (!$jdk -or !(Test-Path "$jdk\bin\javac.exe")) { throw 'Set JAVA25_HOME to Temurin JDK 25' }
    $classes = "$work\classes_getflix2_17.jar"
    $patch = "$work\patch"
    New-Item -ItemType Directory -Force -Path "$game\bin","$game\lang","$game\music","$work\generated\kotori\gfx" | Out-Null
    if (Test-Path $patch) {
        $target = (Resolve-Path -LiteralPath $patch).Path
        if ($target -ne "$root\.build\gf2\patch" -or (Get-Item -LiteralPath $target).Attributes -band [IO.FileAttributes]::ReparsePoint) { throw 'Unexpected output path' }
        Remove-Item -LiteralPath $target -Recurse -Force
    }
    New-Item -ItemType Directory -Path $patch | Out-Null
    $inputs = Get-Item tools\GetFlixBuild.java,"$src\classes_getflix2.jar","$bin\classes.ga2"
    if (!$SkipData -or !(Test-Path $classes) -or ($inputs | Where-Object { $_.LastWriteTimeUtc -gt (Get-Item $classes).LastWriteTimeUtc })) {
        $cp = "$work;$src\classes_getflix2.jar"
        & "$jdk\bin\javac.exe" -cp $cp -d $work tools\GetFlixBuild.java
        if ($LASTEXITCODE) { throw 'Build helper failed' }
        & "$jdk\bin\java.exe" -cp $cp GetFlixBuild $src "$classes.tmp" "$bin\classes.ga2"
        if ($LASTEXITCODE) { throw 'GetFlix2 package failed' }
        Move-Item -LiteralPath "$classes.tmp" -Destination $classes -Force
    }
    python tools\gen_glweb.py "$src\decompiled_getflix2\kotori\gfx\GLGraphics.java" "$work\generated\kotori\gfx" "$web\glweb-natives.json"
    if ($LASTEXITCODE) { throw 'WebGL generation failed' }
    $files = (Get-ChildItem patch\src,"$work\generated" -Recurse -Filter *.java).FullName
    javac --release 17 -encoding UTF-8 -cp $classes -d $patch @files
    if ($LASTEXITCODE) { throw 'GetFlix2 browser patch failed' }
    $assist = 'tools\jdk6\lib\javassist.jar'
    javac -cp $assist -d $work tools\GetFlixNetwork.java
    if ($LASTEXITCODE) { throw 'Network helper failed' }
    java -cp "$work;$assist" GetFlixNetwork $classes $patch
    if ($LASTEXITCODE) { throw 'Network patch failed' }
    jar cfM "$game\patch.jar" -C $patch .
    if ($LASTEXITCODE) { throw 'patch.jar failed' }
    Copy-Item $classes -Destination $game
    if (!$SkipData -or !(Test-Path "$game\build-manifest.json")) {
        foreach ($f in '1.ga2','2.ga2','3.ga2','4.ga2','5.ga2','gs.ga2','fs.ga2','msyh.ttf','msyhbd.ttf','mingliu.ttc','icon.png') {
            $from = if ($f.EndsWith('.ga2')) { $bin } else { "$src\bin" }
            Copy-Item -LiteralPath "$from\$f" -Destination "$game\bin"
        }
        Copy-Item "$src\lang\tw.txt" "$game\lang"
        Get-ChildItem "$src\music" -File | Copy-Item -Destination "$game\music"
    }
    $libs = @('ffdec_lib.jar','LZMA.jar','antlr-runtime-4.11.1.jar','tomlj-1.1.1.jar','jackson-core-asl-1.9.13.jar','jackson-mapper-asl-1.9.13.jar')
    foreach ($lib in $libs) { Copy-Item -LiteralPath "$src\app\$lib" -Destination $game }
    $entries = @('patch.jar','classes_getflix2_17.jar') + $libs
    $manifest = [ordered]@{dataFlavor='GetFlix2'; java=17; main='ga2.client.WebClient'; entries=$entries} | ConvertTo-Json
    if (!(Test-Path "$game\build-manifest.json") -or (Get-Content "$game\build-manifest.json" -Raw).Trim() -ne $manifest.Trim()) {
        [IO.File]::WriteAllText("$root\$game\build-manifest.json", $manifest)
    }
    $versions = [ordered]@{}
    $gameFull = (Resolve-Path -LiteralPath $game).Path.TrimEnd('\') + '\'
    Get-ChildItem -LiteralPath $game -Recurse -File | Sort-Object FullName | ForEach-Object {
        $rel = $_.FullName.Substring($gameFull.Length).Replace('\', '/')
        $enc = ($rel -split '/' | ForEach-Object { [Uri]::EscapeDataString($_) }) -join '/'
        $mtime = [DateTimeOffset]$_.LastWriteTimeUtc
        $versions["/game/$enc"] = "$($_.Length)-$($mtime.ToUnixTimeMilliseconds())"
    }
    [IO.File]::WriteAllText("$root\$web\game-versions.json", ($versions | ConvertTo-Json -Compress))
    $test = "$work\jvm"
    New-Item -ItemType Directory -Force -Path "$test\server\userdb\getflix2","$test\lang" | Out-Null
    Copy-Item "$game\lang\tw.txt" "$test\lang" -Force
    $dir = (Resolve-Path $game).Path
    $cp = ($entries | ForEach-Object { "$dir\$_" }) -join ';'
    javac --release 17 -encoding UTF-8 -cp $cp -d $work tools\GetFlixCheck.java tools\ChannelCheck.java
    if ($LASTEXITCODE) { throw 'Compile checks failed' }
    Push-Location $test
    try {
        java '-Djava.awt.headless=true' -Xverify:all -cp "..;$cp" ChannelCheck "$dir\classes_getflix2_17.jar" $dir
        if ($LASTEXITCODE) { throw 'GetFlix2 verification failed' }
    } finally { Pop-Location }
    Write-Host "[done] $web"
} finally { Pop-Location }


