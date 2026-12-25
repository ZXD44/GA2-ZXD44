// One-off CDP evaluate against the already-running headless page (debugging aid).
// usage: node tools/cdp_eval.mjs "<js expression>" [port]
const port = parseInt(process.argv[3] || '9333', 10);
const expr = process.argv[2] || "1+1";
const list = await (await fetch(`http://127.0.0.1:${port}/json/list`)).json();
const page = list.find(t => t.type === 'page');
if (!page) { console.error('no page target'); process.exit(1); }
const ws = new WebSocket(page.webSocketDebuggerUrl);
await new Promise((res, rej) => { ws.onopen = res; ws.onerror = rej; });
const result = await new Promise((resolve) => {
  const timer = setTimeout(() => resolve({ timeout: true }), 15000);
  ws.onmessage = ev => {
    const m = JSON.parse(ev.data);
    if (m.id === 1) { clearTimeout(timer); resolve(m); }
  };
  ws.send(JSON.stringify(expr === '--shot' ? {id:1, method:'Page.captureScreenshot', params:{format:'png'}} :
    { id: 1, method: 'Runtime.evaluate', params: { expression: expr, returnByValue: true, awaitPromise: true } }));
});
if (expr === '--shot' && result.result?.data) (await import('node:fs')).writeFileSync(process.argv[4],Buffer.from(result.result.data,'base64'));
else console.log(JSON.stringify(result, null, 1).slice(0, 12000));
try { ws.close(); } catch {}
process.exit(0);
