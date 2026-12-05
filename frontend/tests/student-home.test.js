import assert from "node:assert/strict";
import test from "node:test";
import { loadStudentHome } from "../src/features/student/catalog/loadStudentHome.js";

test("홈 API의 운영 상태, 물품, 휴무 기간을 학생 화면에 전달한다", async (t) => {
  const origin = "http://localhost:5173";
  globalThis.window = { location: { origin } };
  t.after(() => {
    delete globalThis.window;
  });
  const item = {
    id: 27,
    title: "우산",
    imageUrl: "/api/items/27/image",
    nextDay: true,
    available: 2,
    dueAt: "2026-12-07T17:00:00",
  };
  const data = {
    open: false,
    closedReason: "임시 휴무",
    items: [item],
    closures: [{ startsOn: "2026-12-05", endsOn: "2026-12-06" }],
  };
  const http = t.mock.method(globalThis, "fetch", async () =>
    Response.json(data),
  );
  const request = new Request(origin);
  const home = await loadStudentHome({ request });
  const [url, options] = http.mock.calls[0].arguments;
  assert.equal(url.pathname, "/api/home");
  assert.equal(options.credentials, "include");
  assert.equal(options.signal, request.signal);
  assert.equal(home.closed, "임시 휴무");
  assert.deepEqual(home.items[0], {
    ...item,
    name: "우산",
    due: item.dueAt,
    returnPolicy: "NEXT_BUSINESS_DAY",
  });
  assert.equal(home.closures[0].ends, "2026-12-06");
});
