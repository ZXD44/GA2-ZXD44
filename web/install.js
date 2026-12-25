(() => {
  const button = document.getElementById('install');
  const help = document.getElementById('installHelp');
  const standalone = matchMedia('(display-mode: standalone)');
  let pending;
  const sync = () => { button.hidden = standalone.matches || !!navigator.standalone; };
  sync();
  standalone.addEventListener('change', sync);
  window.addEventListener('beforeinstallprompt', event => {
    event.preventDefault();
    pending = event;
    if (help.open) help.close();
  });
  window.addEventListener('appinstalled', () => {
    pending = null;
    button.hidden = true;
    help.close();
  });
  button.onclick = async () => {
    if (pending) {
      const prompt = pending;
      pending = null;
      try {
        await prompt.prompt();
        if ((await prompt.userChoice).outcome === 'accepted') button.hidden = true;
        return;
      } catch (error) { console.warn(error); }
    }
    const apple = /iPhone|iPad|iPod/.test(navigator.userAgent) ||
      (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
    const en = document.documentElement.lang === 'en';
    document.getElementById('installSteps').textContent = en
      ? !window.isSecureContext ? 'Open the game over HTTPS to install it on your phone.'
        : apple ? 'Open this page in Safari. Tap Share, Add to Home Screen, then Add. Enable Open as Web App if available.'
        : 'In the Chrome menu, choose Install app or Add to Home screen. If unavailable, wait a moment and try again.'
      : !window.isSecureContext
      ? 'ที่อยู่นี้ใช้ HTTP หากต้องการติดตั้งบนมือถือ ให้เปิดเกมผ่านลิงก์ HTTPS แล้วกดติดตั้งอีกครั้ง'
      : apple
        ? 'เปิดหน้านี้ใน Safari แตะปุ่มแชร์ เลือก “เพิ่มไปยังหน้าจอโฮม” เปิด “เปิดเป็นเว็บแอป” หากมี แล้วแตะ “เพิ่ม”'
        : 'เปิดเมนู ⋮ ใน Chrome แล้วเลือก “ติดตั้งแอป” หรือ “เพิ่มลงในหน้าจอหลัก” ถ้ายังไม่เห็นตัวเลือก ให้รอสักครู่แล้วลองอีกครั้ง';
    help.showModal();
  };
  help.addEventListener('close', () => {
    if (document.body.classList.contains('playing')) document.getElementById('game')?.focus();
  });
})();
