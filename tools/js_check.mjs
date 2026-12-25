// Syntax-check web JS modules via stdin (PowerShell cannot use `<`)
import fs from 'node:fs';
for (const f of ['web/config.js', 'web/cloud.js', 'web/assets.js', 'web/audio.js', 'web/install.js', 'web/launcher.js', 'web/labels.js', 'web/rooms.js', 'web/runtime.js', 'web/webgl.js', 'web/font.js', 'web/gesture-guard.js', 'tools/cdp_probe.mjs', 'tools/flow_check.mjs', 'server/server.mjs', 'server/rooms.mjs', 'worker/src/index.mjs']) {
  const src = fs.readFileSync(f, 'utf8');
  try {
    // dynamic import via data URL would execute; instead use new Function-free approach:
    // use the built-in checker through child process
    const { execFileSync } = await import('node:child_process');
    execFileSync(process.execPath, ['--input-type=module', '--check'], { input: src, stdio: ['pipe', 'pipe', 'inherit'] });
    console.log(f + ': OK');
  } catch (e) {
    console.log(f + ': FAIL');
    console.error(e.stderr ? e.stderr.toString().slice(0, 2000) : e.message);
    process.exitCode = 1;
  }
}
