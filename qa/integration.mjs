// Real Spring/MySQL browser QA, invoked only by the isolated integration workflow.
import assert from "node:assert/strict";
import { spawn } from "node:child_process";
import { once } from "node:events";
import { access, mkdtemp, readFile, rm } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { setTimeout as delay } from "node:timers/promises";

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


const base = "http://127.0.0.1:5173";
const studentNo = "20269999";
const studentName = "QA 가상 학생";
const itemTitle = "QA 우산";
const staffName = "QA 임원";
assert.equal(process.env.CAMPUS_QA_ISOLATED, "1", "Only run on the disposable integration runner");
assert.ok(process.env.ADMIN_PASSWORD, "Test-only admin password is required");
const executable = await browserPath();
assert.ok(executable, "Chromium is required, no skipped browser verification");
const temp = await mkdtemp(join(tmpdir(), "campus-real-qa-"));
const chrome = spawn(executable, ["--headless", "--no-sandbox", "--disable-dev-shm-usage",
  "--disable-gpu", "--no-first-run", "--no-default-browser-check", "--disable-background-networking",
  "--remote-debugging-port=0", "--user-data-dir=" + temp, "about:blank"], { stdio: ["ignore", "ignore", "pipe"] });
let stderr = "", cdp;
chrome.stderr.on("data", chunk => { stderr = (stderr + chunk).slice(-3000); });
chrome.on("error", error => { stderr += error.message; });
const pass = name => console.log("PASS " + name);
try {
  const port = await until(async () => (await readFile(join(temp, "DevToolsActivePort"), "utf8")).split("\n")[0], "Chrome debug port", 30000);
  const tab = await until(async () => (await (await fetch("http://127.0.0.1:" + port + "/json/list")).json()).find(x => x.type === "page"), "Chrome tab");
  cdp = await openCDP(tab.webSocketDebuggerUrl);
  await cdp.send("Page.enable");
  const evaluate = expression => cdp.eval(expression);
  const find = (expression, description = expression) => until(() => evaluate(expression), description, 20000);
  const waitText = (text, scope = "body") => find(`document.querySelector(${JSON.stringify(scope)})?.innerText.includes(${JSON.stringify(text)})`, text);
  const go = async (path, marker) => {
    await cdp.send("Page.navigate", { url: base + path });
    await find(`location.pathname === ${JSON.stringify(path)} && Boolean(document.querySelector(${JSON.stringify(marker)}))`, path);
  };
  const click = async (text, scope = "body") => {
    const expr = `Array.from(document.querySelectorAll(${JSON.stringify(scope + " button")})).find(b => b.textContent.trim() === ${JSON.stringify(text)} && !b.disabled)`;
    await find("Boolean(" + expr + ")", text);
    await evaluate(expr + ".click()");
  };
  const set = async (selector, value) => {
    await find(`Boolean(document.querySelector(${JSON.stringify(selector)}))`, selector);
    await evaluate(`(() => {
      const field = document.querySelector(${JSON.stringify(selector)});
      const proto = field.tagName === 'SELECT' ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(proto, 'value').set.call(field, ${JSON.stringify(String(value))});
      field.dispatchEvent(new Event(field.tagName === 'SELECT' ? 'change' : 'input', { bubbles: true }));
    })()`);
  };
  const check = async selector => {
    await find(`Boolean(document.querySelector(${JSON.stringify(selector)}))`, selector);
    await evaluate(`(() => { const field = document.querySelector(${JSON.stringify(selector)}); if (!field.checked) field.click(); })()`);
  };
  const api = async (path, method = "GET", data) => evaluate(`(async () => {
    const token = document.cookie.split('; ').find(c => c.startsWith('XSRF-TOKEN='))?.slice(11);
    const headers = {};
    if (token) headers['X-XSRF-TOKEN'] = decodeURIComponent(token);
    if (${JSON.stringify(data !== undefined)}) headers['Content-Type'] = 'application/json';
    const r = await fetch(${JSON.stringify(path)}, {method: ${JSON.stringify(method)}, headers, credentials: 'same-origin',
      body: ${data === undefined ? "undefined" : JSON.stringify(JSON.stringify(data))}});
    const body = r.status === 204 ? null : await r.json();
    return {status:r.status,body};
  })()`);
  const closeDialog = () => click("×", "dialog[open]");
  await cdp.send("Emulation.setDeviceMetricsOverride", {width:1440,height:900,deviceScaleFactor:1,mobile:false});
  await cdp.send("Page.navigate", {url:base+"/admin/loans"});
  await find("location.pathname === '/admin/login' && Boolean(document.querySelector('[name=username]'))","unauthenticated redirect");
  assert.equal((await api("/api/auth/me")).status,401);
  const csrfBefore = await evaluate("document.cookie.split('; ').find(c=>c.startsWith('XSRF-TOKEN='))");
  assert.ok(csrfBefore);
  await set("[name=username]", process.env.ADMIN_USERNAME);
  await set("[name=password]", "wrong-test-password");
  await click("로그인");
  await waitText("아이디 또는 비밀번호가 올바르지 않습니다.");
  await set("[name=password]", process.env.ADMIN_PASSWORD);
  await click("로그인");
  await find("location.pathname === '/admin' && Boolean(document.querySelector('.week-report'))","login and dashboard");
  const me = await api("/api/auth/me");
  assert.equal(me.body.role,"MASTER");
  assert.notEqual(await evaluate("document.cookie.split('; ').find(c=>c.startsWith('XSRF-TOKEN='))"),csrfBefore);
  pass("real session, invalid password, CSRF rotation and dashboard");
  await go("/admin/settings","[name=opens]");
  // Change only the disposable DB policy, independently of the runner time.
  await evaluate("document.querySelectorAll('[name=weekday]').forEach(el=>{if(!el.checked)el.click()}); if(document.querySelector('[name=useHolidays]').checked)document.querySelector('[name=useHolidays]').click()");
  await set("[name=opens]","00:00:00");
  await set("[name=closes]","23:59:59");
  await set("[name=applyCutoff]","23:59:59");
  await click("운영 정책 저장");
  await until(async () => (await api("/api/admin/policy")).body?.weekdays?.length === 7,"saved policy");
  assert.equal((await api("/api/home")).body.open,true);
  pass("real policy save and student availability");
  await go("/admin/staff",".sectiontitle button");
  await click("임원 등록");
  await set("dialog [name=name]",staffName);
  await set("dialog [name=position]","QA");
  await set("dialog [name=phone]","01000000000");
  await click("저장","dialog[open]");
  await waitText(staffName,"#app");
  await find("!document.querySelector('dialog[open]')");
  const staff = (await api("/api/admin/staff")).body.find(x=>x.name===staffName);
  assert.ok(staff?.id);
  pass("real staff registration");
  await go("/admin/stock",".catalog-list");
  await click("물품 등록");
  await set("dialog [name=title]",itemTitle);
  await set("dialog [name=nextDay]","true");
  await set("dialog [name=quantity]","2");
  await click("등록","dialog[open]");
  await waitText("변경 사항을 저장했습니다.","dialog[open]");
  await closeDialog();
  await waitText(itemTitle,"#app");
  const item = (await api("/api/admin/items")).body.find(x=>x.title===itemTitle);
  assert.equal(item.available,2);
  assert.equal(item.units.length,2);
  await click("물품·고유번호 관리");
  await find("Boolean(document.querySelector('dialog input[type=file]'))");
  await evaluate(`(() => {
    const data = Uint8Array.from(atob('iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+/lS8AAAAASUVORK5CYII='),c=>c.charCodeAt(0));
    const transfer = new DataTransfer();
    transfer.items.add(new File([data],'qa.png',{type:'image/png'}));
    const field = document.querySelector('dialog input[type=file]');
    field.files = transfer.files; field.dispatchEvent(new Event('change',{bubbles:true}));
  })()`);
  await click("사진 저장","dialog[open]");
  await find("document.querySelector('dialog img[referrerpolicy]')?.naturalWidth > 0","real photo upload");
  await closeDialog();
  pass("real inventory creation, units and image upload");
  // The student must not inherit the administrator's authenticated session.
  await click("로그아웃","header");
  await find("location.pathname === '/admin/login' && Boolean(document.querySelector('[name=username]'))","logout before student flow");
  await cdp.send("Network.clearBrowserCookies");
  await cdp.send("Emulation.setDeviceMetricsOverride", {width:390,height:900,deviceScaleFactor:1,mobile:false});
  await go("/",".items");
  assert.equal((await api("/api/auth/me")).status,401,"student session must be unauthenticated");
  await waitText(itemTitle);
  await find("document.querySelector('.catalog-photo')?.naturalWidth > 0","student image");
  await go("/apply",".rule-cards");
  await click("다음으로");
  await find("Boolean(document.querySelector('#requestForm'))");
  await click("다음으로","#requestForm");
  assert.equal(await evaluate("document.querySelector('[name=faculty]').validationMessage"),"학부를 선택해 주세요.");
  const home = (await api("/api/home")).body;
  const faculty = Object.keys(home.departments)[0];
  await set("[name=faculty]",faculty);
  await find("document.querySelector('[name=department]').options.length>1");
  await set("[name=department]",home.departments[faculty][0]);
  await set("[name=studentNo]",studentNo);
  await set("[name=phone]","01000000000");
  await set("[name=name]",studentName);
  await set("[name=item]",item.id);
  await click("다음으로","#requestForm");
  await find("Boolean(document.querySelector('#consent-form'))");
  await check("[name=consent]");
  await click("신청하기","#consent-form");
  await waitText("대여 신청이 접수됐어요");
  assert.equal((await api("/api/auth/me")).status,401,"student application must not authenticate the student");
  assert.equal(await evaluate(`JSON.stringify(localStorage).includes(${JSON.stringify(studentNo)})`),false);
  // Establish a fresh authenticated session before reading protected application data.
  await cdp.send("Emulation.setDeviceMetricsOverride", {width:1440,height:900,deviceScaleFactor:1,mobile:false});
  await go("/admin/login","[name=username]");
  await set("[name=username]",process.env.ADMIN_USERNAME);
  await set("[name=password]",process.env.ADMIN_PASSWORD);
  await click("로그인");
  await find("location.pathname === '/admin' && Boolean(document.querySelector('.week-report'))","fresh admin login");
  const pending = (await api("/api/admin/applications?status=PENDING")).body;
  assert.equal(pending.filter(x=>x.studentNo===studentNo).length,1);
  pass("real unauthenticated student application, CSRF and no local student number");
  await cdp.send("Emulation.setDeviceMetricsOverride", {width:1440,height:900,deviceScaleFactor:1,mobile:false});
  await go("/admin/loans",".status-filter");
  await waitText(studentName,"#app");
  await click("신청 상세·승인");
  await find("Boolean(document.querySelector('dialog [name=unitId]'))");
  await check("dialog [name=unitId]");
  await set("dialog [name=staffId]",staff.id);
  await check("dialog [name=depositReceived]");
  await check("dialog [name=cardReceived]");
  await click("승인하기","dialog[open]");
  await waitText("대여를 승인했습니다.");
  const loan = (await api("/api/admin/loans")).body.find(x=>x.studentNo===studentNo);
  assert.equal(loan.status,"RENTED");
  assert.equal((await api("/api/admin/items")).body.find(x=>x.id===item.id).available,1);
  pass("real application approval and inventory decrement");
  await click("상세 보기");
  await find("Boolean(document.querySelector('dialog [name=depositReturned]'))");
  await check("dialog [name=depositReturned]");
  await check("dialog [name=cardReturned]");
  await click("물품 반납 처리","dialog[open]");
  await waitText("물품을 반납 처리했습니다.");
  assert.equal((await api("/api/admin/loans/"+loan.id)).body.status,"COMPLETED");
  assert.equal((await api("/api/admin/items")).body.find(x=>x.id===item.id).available,2);
  pass("real return, settlement and inventory restored");
  await go("/admin/people","[name=q]");
  await set("[name=q]",studentNo);
  await click("조회","#app");
  await waitText(studentName,"#app");
  await click("상세 보기","#app");
  await waitText("대여 이력","dialog[open]");
  await set("dialog form:first-of-type [name=reason]","QA 제한");
  await click("이용 제한","dialog[open]");
  await find("document.querySelector('dialog')?.innerText.includes('이용 제한 이력') && Array.from(document.querySelectorAll('dialog button')).some(b=>b.textContent==='제한 해제')");
  assert.equal((await api("/api/admin/borrowers/"+studentNo)).body.suspended,true);
  await set("dialog form:first-of-type [name=reason]","QA 해제");
  await click("제한 해제","dialog[open]");
  await until(async()=>!(await api("/api/admin/borrowers/"+studentNo)).body.suspended,"restriction released");
  await closeDialog();
  assert.equal(await evaluate("location.search"),"");
  pass("real borrower search, history, restriction and release");
  await go("/admin/stats",".charts");
  await waitText("물품별 대여 횟수");
  const stats = (await api("/api/admin/stats")).body;
  assert.equal(stats.summary.approved,1);
  assert.equal(stats.byItem.find(x=>x.itemId===item.id).count,1);
  await go("/admin/audit","#app .panel");
  await waitText("최근 작업 이력");
  assert.ok((await api("/api/admin/audit")).body.length>0);
  await go("/admin/duty","input[type=month]");
  await waitText("당직표 시트가 연결되지 않았습니다.");
  await go("/admin/requests","#app select");
  await go("/admin",".week-report");
  pass("real stats, audit, duty unconnected, requests and dashboard");
  await click("로그아웃","header");
  await find("location.pathname === '/admin/login' && Boolean(document.querySelector('[name=username]'))","logout");
  assert.equal((await api("/api/auth/me")).status,401);
  await cdp.send("Page.navigate",{url:base+"/admin/loans"});
  await find("location.pathname === '/admin/login'","post-logout redirect");
  pass("real logout and protected route");
  console.log("INTEGRATION QA PASSED");
} catch (error) {
  console.error("INTEGRATION QA FAILED:",error.message);
  if(stderr) console.error(stderr);
  throw error;
} finally {
  try {
    if (cdp) {
      await Promise.race([cdp.send("Browser.close").catch(()=>{}),delay(1000)]);
      cdp.close();
    }
  } finally {
    try { await closeChrome(chrome); }
    finally { await rm(temp,{recursive:true,force:true,maxRetries:10,retryDelay:200}); }
  }
}
