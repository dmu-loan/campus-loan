import test from "node:test";
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { createServer } from "node:http";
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

test("실제 Chromium 화면에서 이미지·신청 유효성·동일 토큰 재시도·오류 복구 확인", { timeout: 120000 }, async (t) => {
  const executable = await browserPath();
  if (!executable) {
    t.skip("Chrome/Chromium not installed; set CHROME_BIN to run browser QA");
    return;
  }
  const root = fileURLToPath(new URL("../", import.meta.url));
  const temp = await mkdtemp(join(tmpdir(), "campus-browser-qa-"));
  let backend, app, chrome, cdp;
  // One ordered hook: stop the browser and both servers before deleting files.
  // All cleanup stages run even if an earlier one fails.
  t.after(async () => {
    try {
      try {
        if (cdp) {
          await Promise.race([cdp.send("Browser.close").catch(() => {}), delay(1000)]);
          cdp.close();
        }
      } finally { await closeChrome(chrome); }
    } finally {
      try {
        if (app) await closeHttp(app.httpServer);
      } finally {
        try { if (backend) await closeHttp(backend); }
        finally { await rm(temp, { recursive: true, force: true, maxRetries: 10, retryDelay: 200 }); }
      }
    }
  });
  const outDir = join(temp, "dist");
  await build({ root, logLevel: "silent", mode: "production", build: { outDir, emptyOutDir: true } });
  const home = JSON.parse(await readFile(join(root, "src/mocks/student.json"), "utf8"));
  const make = (id, title, imageUrl) => ({
    id, title, imageUrl, available: 1, total: 1, rented: 0, disabled: 0,
    nextDay: false, pickupNote: "", displayOrder: id, dueAt: home.items[0].dueAt, units: [],
  });
  const items = [make(1, "QA 정상 사진", "/api/items/1/image"), make(2, "QA 사진 없음", null),
    make(3, "QA 잘못된 사진", "/api/items/999/image")];
  let availableItems = items;
  let homeRequests = 0;
  const applicationPayloads = [];
  let badImageRequests = 0;
  let dashboardFails = true;
  let dashboardRequests = 0;
  backend = createServer((req, res) => {
    const pathname = new URL(req.url, "http://localhost").pathname;
    const respond = (code, value) => {
      res.writeHead(code, { "Content-Type": "application/json" });
      res.end(JSON.stringify(value));
    };
    if (pathname === "/api/home") {
      homeRequests++;
      return respond(200, { ...home, items: availableItems });
    }
    if (pathname === "/api/applications" && req.method === "POST") {
      let raw = "";
      req.on("data", chunk => { raw += chunk; });
      req.on("end", () => {
        applicationPayloads.push(JSON.parse(raw));
        if (applicationPayloads.length === 1) return respond(503, { message: "QA 응답 유실" });
        return respond(201, { id: 123, status: "APPROVED", itemTitle: items[0].title, dueAt: items[0].dueAt });
      });
      return;
    }
    if (pathname === "/api/duty/today") return respond(200, { date: home.now.slice(0, 10), slots: [] });
    if (pathname === "/api/auth/me") return respond(200, { username: "qa", name: "QA", role: "MASTER", staffId: null });
    if (pathname === "/api/admin/items") return respond(200, items);
    if (pathname === "/api/admin/applications") return respond(200, []);
    if (pathname === "/api/admin/dashboard") {
      dashboardRequests++;
      if (dashboardFails) return respond(503, { message: "QA 조회 오류" });
      return respond(200, { now: home.now, todayApplications: 0, pendingApplications: 0,
        awaitingSettlement: 0, rentedLoans: 0, overdueLoans: 0, week: { daily: [], items: [] } });
    }
    if (pathname === "/api/items/1/image") {
      res.writeHead(200, { "Content-Type": "image/png" });
      return res.end(Buffer.from("iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lS8AAAAASUVORK5CYII=", "base64"));
    }
    if (pathname === "/api/items/999/image") badImageRequests++;
    return respond(404, { message: "QA not found" });
  });
  backend.listen(0, "127.0.0.1");
  await once(backend, "listening");
  app = await preview({ root, mode: "production", logLevel: "silent", build: { outDir },
    preview: { host: "127.0.0.1", port: 0, strictPort: true,
      proxy: { "/api": "http://127.0.0.1:" + backend.address().port } } });
  const base = "http://127.0.0.1:" + app.httpServer.address().port;
  const profile = join(temp, "chrome");
  // Only a disposable profile and synthetic localhost services are used.
  chrome = spawn(executable, ["--headless", "--no-sandbox", "--disable-dev-shm-usage",
    "--disable-gpu", "--no-first-run", "--no-default-browser-check", "--disable-background-networking",
    "--remote-debugging-port=0", "--user-data-dir=" + profile, "about:blank"], { stdio: ["ignore", "ignore", "pipe"] });
  let chromeStderr = "";
  chrome.stderr.on("data", chunk => { chromeStderr = (chromeStderr + chunk).slice(-4000); });
  chrome.on("error", error => { chromeStderr = (chromeStderr + "\n" + error.message).slice(-4000); });
  try {
    const port = await until(async () => (await readFile(join(profile, "DevToolsActivePort"), "utf8")).split("\n")[0], "Chrome debug port", 30000);
    const tab = await until(async () => (await (await fetch("http://127.0.0.1:" + port + "/json/list")).json()).find(x => x.type === "page"), "Chrome tab");
    cdp = await openCDP(tab.webSocketDebuggerUrl);
    await cdp.send("Page.enable");
    const go = async path => { await cdp.send("Page.navigate", { url: base + path }); };
    const find = expression => until(() => cdp.eval(expression), expression);
    const width = value => cdp.send("Emulation.setDeviceMetricsOverride", { width: value, height: 900, deviceScaleFactor: 1, mobile: false });
    await width(390);
    await go("/");
    await find("document.querySelectorAll('.items .item').length === 3");
    await find("document.querySelector('.catalog-photo')?.naturalWidth > 0");
    assert.equal(await cdp.eval("document.querySelectorAll('.items .catalog-photo').length"), 1);
    assert.equal(await cdp.eval("document.querySelectorAll('.items .item-initial').length"), 2);
    for (const w of [320, 390, 768]) {
      await width(w);
      await find("innerWidth === " + w);
      assert.equal(await cdp.eval("document.documentElement.scrollWidth <= innerWidth"), true, "student layout overflow at " + w);
    }
    await cdp.eval("document.querySelector('.items .item').click()");
    await find("Boolean(document.querySelector('dialog[open] .catalog-photo'))");
    await cdp.send("Input.dispatchKeyEvent", { type: "keyDown", key: "Escape", code: "Escape", windowsVirtualKeyCode: 27 });
    await cdp.send("Input.dispatchKeyEvent", { type: "keyUp", key: "Escape", code: "Escape", windowsVirtualKeyCode: 27 });
    await find("!document.querySelector('dialog[open]')");
    await width(390);
    t.diagnostic("QA phase: application validation");
    await go("/apply");
    await find("Boolean(document.querySelector('.rule-cards'))");
    await cdp.eval("document.querySelector('.advance').click()");
    await find("Boolean(document.querySelector('#requestForm'))");
    await cdp.eval("document.querySelector('#requestForm .advance').click()");
    assert.equal(await cdp.eval("document.querySelector('[name=faculty]').validationMessage"), "학부를 선택해 주세요.");
    const setField = (name, value) => cdp.eval(`(() => {
      const field = document.querySelector('[name="' + ${JSON.stringify(name)} + '"]');
      const prototype = field.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(prototype, 'value').set.call(field, ${JSON.stringify(value)});
      field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input', { bubbles: true }));
    })()`);
    await setField("faculty", Object.keys(home.departments)[0]);
    await find("document.querySelector('[name=department]').options.length > 1");
    await setField("department", Object.values(home.departments)[0][0]);
    await setField("studentNo", "123");
    await setField("phone", "01012345678");
    await setField("name", "QA 가상 학생");
    await setField("item", "1");
    await cdp.eval("document.querySelector('#requestForm .advance').click()");
    assert.equal(await cdp.eval("document.querySelector('[name=studentNo]').validationMessage"), "학번은 숫자 8자리로 입력해 주세요.");
    await setField("studentNo", "20269999");
    assert.equal(await cdp.eval("document.querySelector('[name=studentNo]').validationMessage"), "");
    await cdp.eval("document.querySelector('#requestForm .advance').click()");
    await find("Boolean(document.querySelector('#consent-form'))");
    const refreshHome = async () => {
      const before = homeRequests;
      await cdp.eval("document.dispatchEvent(new Event('visibilitychange'))");
      await until(() => homeRequests > before, "home revalidation");
    };
    t.diagnostic("QA phase: item removed during review");
    availableItems = items.slice(1);
    await refreshHome();
    await find("document.body.innerText.includes('신청 물품을 다시 확인해 주세요.')");
    await cdp.eval("Array.from(document.querySelectorAll('button')).find(b => b.textContent === '신청 정보 수정하기').click()");
    await find("Boolean(document.querySelector('#requestForm'))");
    assert.equal(await cdp.eval("document.querySelector('[name=studentNo]').value"), "20269999");
    availableItems = items;
    await refreshHome();
    await find("Array.from(document.querySelector('[name=item]').options).some(o => o.value === '1' && !o.disabled)");
    await setField("item", "1");
    await cdp.eval("document.querySelector('#requestForm .advance').click()");
    await find("Boolean(document.querySelector('#consent-form'))");
    await cdp.eval("document.querySelector('[name=consent]').click()");
    await cdp.eval("document.querySelector('#consent-form .advance').click()");
    await find("document.body.innerText.includes('접수 결과를 확인할 수 없어요')");
    assert.equal(applicationPayloads.length, 1);
    t.diagnostic("QA phase: retry after item removal");
    availableItems = [];
    await refreshHome();
    await find("document.querySelector('#consent-form .advance')?.textContent.includes('같은 신청서로 다시 시도')");
    await cdp.eval("document.querySelector('#consent-form .advance').click()");
    await find("document.body.innerText.includes('이미 승인된 신청이에요')");
    assert.equal(applicationPayloads.length, 2);
    assert.deepEqual(applicationPayloads[1], applicationPayloads[0]);
    assert.ok(applicationPayloads[0].requestToken);
    availableItems = items;
    await width(1440);
    t.diagnostic("QA phase: admin stock and dashboard");
    await go("/admin/stock");
    await find("document.body.innerText.includes('QA 정상 사진')");
    const openItem = index => cdp.eval("Array.from(document.querySelectorAll('button')).filter(b => b.textContent === '물품·고유번호 관리')[" + index + "].click()");
    for (const index of [0, 1, 2]) {
      await openItem(index);
      await find("Boolean(document.querySelector('dialog[open]'))");
      if (index === 0) await find("document.querySelector('dialog img[alt=\"QA 정상 사진\"]')?.naturalWidth > 0");
      else assert.equal(await cdp.eval("document.querySelectorAll('dialog img[referrerpolicy]').length"), 0);
      await cdp.send("Input.dispatchKeyEvent", { type: "keyDown", key: "Escape", code: "Escape", windowsVirtualKeyCode: 27 });
      await cdp.send("Input.dispatchKeyEvent", { type: "keyUp", key: "Escape", code: "Escape", windowsVirtualKeyCode: 27 });
      await find("!document.querySelector('dialog[open]')");
    }
    await go("/admin");
    await find("document.body.innerText.includes('QA 조회 오류')");
    dashboardFails = false;
    await cdp.eval("Array.from(document.querySelectorAll('button')).find(b => b.textContent === '다시 조회').click()");
    await find("document.body.innerText.includes('최근 7일 대여 현황')");
    assert.ok(dashboardRequests >= 2);
    assert.equal(badImageRequests, 0, "invalid image path must never be requested");
    assert.equal(await cdp.eval("document.documentElement.scrollWidth <= innerWidth"), true);
  } catch (error) {
    t.diagnostic("QA failed: " + error.message);
    if (chromeStderr) t.diagnostic("Chrome stderr: " + chromeStderr);
    throw error;
  }
});
