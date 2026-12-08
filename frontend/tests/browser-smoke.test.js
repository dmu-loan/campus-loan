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
    socket.addEventListener("open", resolve, { once: true });
    socket.addEventListener("error", reject, { once: true });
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
    server.close(error => error ? reject(error) : resolve());
    server.closeAllConnections();
  });
}

test("실제 Chromium 빌드 화면에서 학생·관리자 이미지 fallback과 관리자 오류 재조회 확인", { timeout: 120000 }, async (t) => {
  const executable = await browserPath();
  if (!executable) {
    t.skip("Chrome/Chromium not installed; set CHROME_BIN to run browser QA");
    return;
  }
  const root = fileURLToPath(new URL("../", import.meta.url));
  const temp = await mkdtemp(join(tmpdir(), "campus-browser-qa-"));
  t.after(() => rm(temp, { recursive: true, force: true }));
  const outDir = join(temp, "dist");
  await build({ root, logLevel: "silent", mode: "production", build: { outDir, emptyOutDir: true } });
  const home = JSON.parse(await readFile(join(root, "src/mocks/student.json"), "utf8"));
  const make = (id, title, imageUrl) => ({
    id, title, imageUrl, available: 1, total: 1, rented: 0, disabled: 0,
    nextDay: false, pickupNote: "", displayOrder: id, dueAt: home.items[0].dueAt, units: [],
  });
  const items = [make(1, "QA 정상 사진", "/api/items/1/image"), make(2, "QA 사진 없음", null),
    make(3, "QA 잘못된 사진", "/api/items/999/image")];
  let badImageRequests = 0;
  let dashboardFails = true;
  let dashboardRequests = 0;
  const backend = createServer((req, res) => {
    const pathname = new URL(req.url, "http://localhost").pathname;
    const respond = (code, value) => {
      res.writeHead(code, { "Content-Type": "application/json" });
      res.end(JSON.stringify(value));
    };
    if (pathname === "/api/home") return respond(200, { ...home, items });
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
  t.after(() => closeHttp(backend));
  const app = await preview({ root, mode: "production", logLevel: "silent", build: { outDir },
    preview: { host: "127.0.0.1", port: 0, strictPort: true,
      proxy: { "/api": "http://127.0.0.1:" + backend.address().port } } });
  const base = "http://127.0.0.1:" + app.httpServer.address().port;
  const profile = join(temp, "chrome");
  // Only a disposable profile and synthetic localhost services are used.
  const chrome = spawn(executable, ["--headless", "--no-sandbox", "--disable-dev-shm-usage",
    "--disable-gpu", "--no-first-run", "--no-default-browser-check", "--disable-background-networking",
    "--remote-debugging-port=0", "--user-data-dir=" + profile, "about:blank"], { stdio: "ignore" });
  let cdp;
  try {
    const port = await until(async () => (await readFile(join(profile, "DevToolsActivePort"), "utf8")).split("\n")[0], "Chrome debug port");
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
    await width(1440);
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
  } finally {
    cdp?.close();
    const exited = chrome.exitCode !== null || chrome.signalCode !== null ? Promise.resolve() : once(chrome, "exit");
    chrome.kill();
    await exited;
    await closeHttp(app.httpServer);
  }
});
