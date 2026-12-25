# Compile each release independently and require output from Java inside Chrome.
$ErrorActionPreference = 'Stop'
Set-Location (Split-Path $PSScriptRoot)
$root = Join-Path (Get-Location) '.build\cheerpj-probe'
New-Item -Type Directory -Force -Path $root | Out-Null
@'
public class Probe {
    public static void main(String[] args) {
        System.out.println("PROBE major=" + args[0] + " runtime=" + System.getProperty("java.specification.version"));
    }
}
'@ | Set-Content "$root\Probe.java" -Encoding Ascii
@'
<!doctype html><title>Class version test</title><div id="status">loading</div>
<script src="https://cjrtnc.leaningtech.com/4.3/loader.js"></script>
<script type="module">
const v = Number(location.search.slice(1));
const status = document.querySelector('#status');
try {
  await cheerpjInit({version:v, status:'none'});
  status.textContent = 'exit ' + await cheerpjRunMain('Probe','/app/' + v + '.jar',String(44+v));
} catch(e) { console.error(e); status.textContent = 'fatal'; }
</script>
'@ | Set-Content "$root\index.html" -Encoding Ascii
$server = Start-Process node -ArgumentList 'server/server.mjs --web .build/cheerpj-probe --port 18779' -PassThru -WindowStyle Hidden -RedirectStandardOutput "$root\requests.log"
try {
    foreach ($v in 8,11,17) {
        javac --release $v -d $root "$root\Probe.java"
        if ($LASTEXITCODE) { throw "javac $v" }
        jar cf "$root\$v.jar" -C $root Probe.class
        if ($LASTEXITCODE) { throw "jar $v" }
        $env:CDP_PORT = 19400 + $v
        node tools/cdp_probe.mjs "http://127.0.0.1:18779/?$v" 80 ".build/probe-$v"
    }
    foreach ($v in 8,11,17) {
        $spec = if ($v -eq 8) {'1.8'} else {"$v"}
        $log = Get-Content ".build/probe-$v/events.log" -Raw
        if (!$log.Contains("PROBE major=$($v+44) runtime=$spec") -or !$log.Contains('[status] exit 0')) { throw "CheerpJ $v failed" }
        Write-Host "PASS Java $v"
    }
} finally { if (!$server.HasExited) { Stop-Process -Id $server.Id } }
