import { dashboardDemo } from "./dashboardDemo.js";
import { createStudentSubmission } from "./studentSubmission.js";
import { statsDemo } from "./statsDemo.js";

// Vite 데모 서버 한 번의 실행 동안만 상태를 보관한다.
export function createLoanDemo(seed) {
  const applications = seed.requests.map(
    ({ itemName, created, state, ...rest }) => ({
      ...rest,
      itemTitle: itemName,
      createdAt: created,
      status: state,
    }),
  );
  const units = seed.units.map((unit) => ({ ...unit }));
  const staffOptions = seed.staff.map(({ id, name }) => ({ id, name }));
  const loans = seed.loans.map((l) => ({
    id: l.id,
    name: l.name,
    studentNo: l.studentNo,
    phone: l.phone,
    itemId: l.itemId,
    itemTitle: l.itemName,
    units: l.codes
      .split(",")
      .map((code, i) => ({ id: -(100 * l.id + i), code: code.trim() })),
    staff: staffOptions.find((s) => s.name === l.officer),
    issuedAt: l.issued,
    dueAt: l.due,
    returnedAt: l.returned,
    depositReceived: l.depositReceived,
    cardReceived: l.cardReceived,
    depositReturned: l.depositBack,
    cardReturned: l.cardBack,
    memo: l.memo,
    exceptionReason: l.exceptionReason,
    late: l.late,
    status: l.returned
      ? settlementStatus({
          depositReceived: l.depositReceived,
          cardReceived: l.cardReceived,
          depositReturned: l.depositBack,
          cardReturned: l.cardBack,
        })
      : l.due < seed.home.now
        ? "OVERDUE"
        : "RENTED",
  }));
  const submitStudent = createStudentSubmission(applications, loans, seed.home);
  function settlementStatus(l) {
    return (l.depositReceived && !l.depositReturned) ||
      (l.cardReceived && !l.cardReturned)
      ? "AWAITING_SETTLEMENT"
      : "COMPLETED";
  }
  const fail = (status, message) => ({ status, body: { message } });
  const ok = (body) => ({ status: 200, body });
  return function dispatch(method, target, body = {}) {
    const url = new URL(target, "http://localhost");
    const path = url.pathname;
    if (method === "GET" && path === "/api/admin/stats")
      return statsDemo(seed.home, loans, url.searchParams);
    if (path === "/api/applications" && method === "POST")
      return submitStudent(body);
    if (method === "GET" && path === "/api/admin/dashboard")
      return ok(dashboardDemo(seed.home.now, applications, loans));
    const match =
      /^\/api\/admin\/(applications|loans)(?:\/(\d+))?(?:\/(approve|return|settle|cancel|late))?$/.exec(
        path,
      );
    if (!match) return null;
    const [, resource, id, action] = match;
    const application = resource === "applications";
    const rows = application ? applications : loans;
    if (!id && method === "GET")
      return ok(
        application
          ? rows.filter(
              (a) => a.status === (url.searchParams.get("status") || "PENDING"),
            )
          : rows.filter((loan) => {
              const day = loan.issuedAt.slice(0, 10);
              const from = url.searchParams.get("from");
              const to = url.searchParams.get("to");
              return (!from || day >= from) && (!to || day <= to);
            }),
      );
    const record = rows.find((row) => row.id === Number(id));
    if (!record) return fail(404, "기록을 찾을 수 없습니다.");
    const availableUnits = units.filter(
      (u) => u.itemId === record.itemId && u.state === "AVAILABLE",
    );
    const dueAt = seed.home.items.find((i) => i.id === record.itemId)?.due;
    if (method === "GET" && !action)
      return ok(
        application
          ? { ...record, availableUnits, staffOptions, dueAt }
          : record,
      );
    if (!application && action === "late" && method === "PATCH") {
      if (!record.returnedAt) return fail(409, "반납한 기록만 정정할 수 있습니다.");
      if (typeof body.late !== "boolean" || !body.reason?.trim() || body.reason.trim().length > 180)
        return fail(400, "지각 여부와 정정 사유를 확인하세요.");
      record.late = body.late;
      return ok(record);
    }
    if (method !== "POST") return fail(405, "지원하지 않는 요청입니다.");
    if (application && action === "cancel") {
      if (record.status !== "PENDING")
        return fail(409, "이미 처리된 신청입니다.");
      const reason = typeof body.reason === "string" ? body.reason.trim() : "";
      if (!reason || reason.length > 180)
        return fail(400, "취소 사유를 1~180자로 입력하세요.");
      record.status = "CANCELED";
      record.cancelReason = reason;
      return { status: 204, body: null };
    }
    if (application && action === "approve") {
      const staff = staffOptions.find((s) => s.id === body.staffId);
      const assigned = availableUnits.filter((u) =>
        body.unitIds?.includes(u.id),
      );
      if (
        record.status !== "PENDING" ||
        !assigned.length ||
        assigned.length !== body.unitIds.length
      )
        return fail(409, "신청 상태 또는 배정 가능한 고유번호가 변경됐습니다.");
      if (
        !staff ||
        (!(body.depositReceived && body.cardReceived) &&
          !body.exceptionReason?.trim())
      )
        return fail(400, "담당 임원과 미수령 사유를 확인하세요.");
      assigned.forEach((u) => {
        u.state = "RENTED";
      });
      record.status = "APPROVED";
      const loan = {
        ...record,
        id: Math.max(0, ...loans.map((l) => l.id)) + 1,
        applicationId: record.id,
        units: assigned.map(({ id, code }) => ({ id, code })),
        staff,
        dueAt,
        issuedAt: seed.home.now,
        returnedAt: null,
        late: false,
        status: "RENTED",
        depositReturned: false,
        cardReturned: false,
        depositReceived: body.depositReceived,
        cardReceived: body.cardReceived,
        memo: body.memo,
        exceptionReason: body.exceptionReason,
      };
      loans.unshift(loan);
      return ok(loan);
    }
    if (!application && ["return", "settle"].includes(action)) {
      const returning = action === "return";
      if (
        returning
          ? !["RENTED", "OVERDUE"].includes(record.status)
          : record.status !== "AWAITING_SETTLEMENT"
      )
        return fail(409, "이미 처리된 기록입니다.");
      if (returning) {
        record.returnedAt = seed.home.now;
        units
          .filter((u) => record.units.some((t) => t.id === u.id))
          .forEach((u) => {
            u.state = "AVAILABLE";
          });
      }
      record.depositReturned ||= !!(
        record.depositReceived && body.depositReturned
      );
      record.cardReturned ||= !!(record.cardReceived && body.cardReturned);
      record.status = settlementStatus(record);
      return ok(record);
    }
    return fail(404, "지원하지 않는 경로입니다.");
  };
}
