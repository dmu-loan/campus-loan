import test from "node:test";
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { once } from "node:events";
import { access, mkdtemp, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { setTimeout as delay } from "node:timers/promises";
import { build, preview } from "vite";

async function until(action, description, timeout = 15000) {
  const end = Date.now() + timeout;
  let lastError;
  while (Date.now() < end) {
    try {
      const value = await action();
      if (value) return value;
    } catch (error) { lastError = error; }
    await delay(100);
  }
  throw new Error("Timed out: " + description, { cause: lastError });
}

async function browserPath() {
  const candidates = [
    process.env.CHROME_BIN, process.env.CHROMIUM_BIN,
    "/usr/bin/google-chrome", "/usr/bin/google-chrome-stable", "/usr/bin/chromium",
    "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
    process.env.PROGRAMFILES && join(process.env.PROGRAMFILES, "Google/Chrome/Application/chrome.exe"),
    process.env["PROGRAMFILES(X86)"] && join(process.env["PROGRAMFILES(X86)"], "Google/Chrome/Application/chrome.exe"),
  ].filter(Boolean);
  for (const path of candidates) {
    try { await access(path); return path; } catch { /* Try the next location. */ }
  }
  return null;
}

async function openCDP(url) {
  const socket = new WebSocket(url);
  await new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      socket.close();
      reject(new Error("CDP connection timed out"));
    }, 10000);
    socket.addEventListener("open", () => { clearTimeout(timer); resolve(); }, { once: true });
    socket.addEventListener("error", () => { clearTimeout(timer); reject(new Error("CDP connection failed")); }, { once: true });
  });
  let id = 0;
  const pending = new Map();
  socket.addEventListener("message", ({ data }) => {
    const reply = JSON.parse(data);
    const task = pending.get(reply.id);
    if (!task) return;
    pending.delete(reply.id);
    clearTimeout(task.timer);
    if (reply.error) task.reject(new Error(reply.error.message));
    else task.resolve(reply.result);
  });
  const send = (method, params = {}) => new Promise((resolve, reject) => {
    const messageId = ++id;
    const timer = setTimeout(() => {
      pending.delete(messageId);
      reject(new Error("CDP command timed out: " + method));
    }, 10000);
    pending.set(messageId, { resolve, reject, timer });
    socket.send(JSON.stringify({ id: messageId, method, params }));
  });
  return {
    send,
    async eval(expression) {
      const result = await send("Runtime.evaluate", { expression, returnByValue: true, awaitPromise: true });
      if (result.exceptionDetails) throw new Error("Browser expression failed: " + expression);
      return result.result.value;
    },
    close() {
      for (const task of pending.values()) {
        clearTimeout(task.timer);
        task.reject(new Error("Browser closed"));
      }
      pending.clear();
      socket.close();
    },
  };
}

function closeHttp(server) {
  return new Promise((resolve, reject) => {
    if (!server.listening) return resolve();
    const timer = setTimeout(() => reject(new Error("HTTP server cleanup timed out")), 5000);
    server.close(error => {
      clearTimeout(timer);
      if (error) reject(error);
      else resolve();
    });
    server.closeAllConnections();
  });
}

async function closeChrome(chrome) {
  if (!chrome?.pid || chrome.exitCode !== null || chrome.signalCode !== null) return;
  const exited = once(chrome, "exit");
  const ended = await Promise.race([exited.then(() => true), delay(2000, false)]);
  if (ended) return;
  chrome.kill();
  if (!await Promise.race([exited.then(() => true), delay(3000, false)])) {
    chrome.kill("SIGKILL");
    await Promise.race([exited, delay(3000)]);
  }
}

test("실제 demo preview 당직 빈 목록 및 가상 응답 UI 계약 검증", { timeout: 90000 }, async (t) => {
  const executable = await browserPath();
  if (!executable) {
    if (process.env.CI) assert.fail("Chromium required for demo browser QA");
    t.skip("Chrome/Chromium not installed");
    return;
  }
  const root = fileURLToPath(new URL("../", import.meta.url));
  const temp = await mkdtemp(join(tmpdir(), "campus-demo-duty-"));
  let app, chrome, cdp;
  t.after(async () => {
    try {
      try {
        if (cdp) {
          await Promise.race([cdp.send("Browser.close").catch(() => {}), delay(1000)]);
          cdp.close();
        }
      } finally { await closeChrome(chrome); }
    } finally {
      try { if (app) await closeHttp(app.httpServer); }
      finally { await rm(temp, { recursive: true, force: true, maxRetries: 10, retryDelay: 200 }); }
    }
  });
  const outDir = join(temp, "dist");
  await build({ root, mode: "production", logLevel: "silent", build: { outDir, emptyOutDir: true } });
  app = await preview({ root, mode: "demo", logLevel: "silent", build: { outDir },
    preview: { host: "127.0.0.1", port: 0, strictPort: true } });
  const base = "http://127.0.0.1:" + app.httpServer.address().port;
  const profile = join(temp, "chrome");
  chrome = spawn(executable, ["--headless", "--no-sandbox", "--disable-dev-shm-usage",
    "--disable-gpu", "--no-first-run", "--no-default-browser-check", "--disable-background-networking",
    "--remote-debugging-port=0", "--user-data-dir=" + profile, "about:blank"], { stdio: ["ignore", "ignore", "pipe"] });
  let stderr = "";
  chrome.stderr.on("data", chunk => { stderr = (stderr + chunk).slice(-3000); });
  chrome.on("error", error => { stderr += error.message; });
  try {
    const port = await until(async () => (await readFile(join(profile, "DevToolsActivePort"), "utf8")).split("\n")[0], "Chrome debug port", 30000);
    const tab = await until(async () => (await (await fetch("http://127.0.0.1:" + port + "/json/list")).json()).find(x => x.type === "page"), "Chrome tab");
    cdp = await openCDP(tab.webSocketDebuggerUrl);
    await cdp.send("Page.enable");
    await cdp.send("Emulation.setDeviceMetricsOverride", { width:390, height:900, deviceScaleFactor:1, mobile:false });
    for (const path of ["/", "/contact"]) {
      await cdp.send("Page.navigate", { url:base + path });
      await until(() => cdp.eval(`location.pathname === ${JSON.stringify(path)} && document.querySelector('.callbox')?.innerText.includes('오늘 등록된 당직자가 없습니다.')`), "empty duty display " + path);
      assert.equal(await cdp.eval("document.querySelectorAll('.callbox [role=alert], .callbox a[href^=tel], .callbox button').length"),0);
      assert.equal(await cdp.eval("document.documentElement.scrollWidth <= innerWidth"),true);
      t.diagnostic("PASS demo duty empty state: " + path);
    }
    // Synthetic response contract only; never connect external Sheets or call a phone.
    const {identifier} = await cdp.send("Page.addScriptToEvaluateOnNewDocument", {source:`(() => {
      const original=window.fetch.bind(window);
      let connected=false;
      window.__qaDutyReads=0; window.__qaSheetSaved=null;
      const json=(body,status=200)=>new Response(JSON.stringify(body),{status,headers:{"Content-Type":"application/json"}});
      window.fetch=async(input,init)=>{
        const u=new URL(input instanceof Request?input.url:input,location.href);
        if(u.pathname==="/api/duty/today") {
          if(++window.__qaDutyReads===1) return json({message:"QA 당직 조회 오류"},503);
          return json({date:"2026-12-09",slots:[
            {label:"1교시",phone:"010-0000-0000",name:"QA 가상 임원",position:"QA 직급"},
            {label:"2교시",phone:"invalid",name:"QA 가상 임원",position:"QA 직급"}
          ]});
        }
        if(u.pathname==="/api/admin/duty/source" && init?.method==="PUT") {
          window.__qaSheetSaved=JSON.parse(init.body).sheet;
          connected=true; return json({sheetConnected:true});
        }
        if(u.pathname==="/api/admin/duty") {
          const month=u.searchParams.get("month")||"2026-12";
          return json({month,sheetConnected:connected,monthAvailable:connected&&month==="2026-12",
            days:connected&&month==="2026-12"?[{date:"2026-12-09",slots:[{label:"1교시",name:"QA 가상 임원",staffId:1}]}]:[]});
        }
        return original(input,init);
      };
    })()`});
    const find=expression=>until(()=>cdp.eval(expression),expression);
    try {
      await cdp.send("Page.navigate",{url:base+"/contact"});
      await find("document.querySelector('.callbox [role=alert]')?.innerText.includes('QA 당직 조회 오류')");
      await cdp.eval("document.querySelector('.callbox button').click()");
      await find("document.querySelector('.callbox a[href^=tel]')?.innerText==='1교시에게 전화'");
      assert.equal(await cdp.eval("document.querySelector('.callbox a[href^=tel]').getAttribute('href')"),"tel:01000000000");
      assert.equal(await cdp.eval("document.querySelectorAll('.callbox a[href^=tel]').length"),1);
      assert.equal(await cdp.eval("document.querySelector('.callbox').innerText.includes('2교시 연락처 미등록')"),true);
      assert.equal(await cdp.eval("/QA 가상 임원|QA 직급|01000000000|010-0000-0000/.test(document.querySelector('.callbox').innerText)"),false);
      t.diagnostic("PASS synthetic student duty error recovery, phone formatting and no visible private fields");
      assert.equal(await cdp.eval(`(async()=> (await fetch('/api/auth/login',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({username:'demo',password:'demo'})})).status)()`),200);
      await cdp.send("Emulation.setDeviceMetricsOverride",{width:1440,height:900,deviceScaleFactor:1,mobile:false});
      await cdp.send("Page.navigate",{url:base+"/admin/duty"});
      await find("document.body.innerText.includes('당직표 시트가 연결되지 않았습니다.')");
      const set=(selector,value)=>cdp.eval(`(() => {
        const el=document.querySelector(${JSON.stringify(selector)});
        Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set.call(el,${JSON.stringify(value)});
        el.dispatchEvent(new Event('input',{bubbles:true})); el.dispatchEvent(new Event('change',{bubbles:true}));
      })()`);
      await set("#app form input","qa-synthetic-sheet");
      await find("Array.from(document.querySelectorAll('#app button')).some(b=>b.textContent==='연결'&&!b.disabled)");
      await cdp.eval("Array.from(document.querySelectorAll('#app button')).find(b=>b.textContent==='연결').click()");
      await find("document.body.innerText.includes('당직표 시트를 연결했습니다.') && document.body.innerText.includes('QA 가상 임원')");
      assert.equal(await cdp.eval("window.__qaSheetSaved"),"qa-synthetic-sheet");
      await set("input[type=month]","2027-01");
      await find("location.search.includes('month=2027-01') && document.body.innerText.includes('해당 월의 당직표 탭이 없습니다.')");
      t.diagnostic("PASS synthetic admin duty source save, refresh and month selection");
    } finally { await cdp.send("Page.removeScriptToEvaluateOnNewDocument",{identifier}); }
  } catch (error) {
    if (stderr) t.diagnostic(stderr);
    throw error;
  }
});
