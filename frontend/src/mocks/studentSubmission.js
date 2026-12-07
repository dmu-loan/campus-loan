// 각 데모 서버의 신청·대여 목록을 공유해 다른 브라우저의 요청도 함께 판단한다.
export function createStudentSubmission(applications, loans, home) {
  const receipts = new Map();
  return function submit(body) {
    const {
      requestToken,
      studentNo,
      itemId,
      consent,
      faculty,
      department,
      name,
      phone,
    } = body;
    const reject = (status, message) => ({ status, body: { message } });
    if (!requestToken || !consent || !/^\d{8}$/.test(studentNo))
      return reject(400, "학번과 동의 여부를 확인해 주세요.");
    if (receipts.has(requestToken))
      return { status: 201, body: receipts.get(requestToken) };
    if (
      applications.some(
        (a) => a.studentNo === studentNo && a.status === "PENDING",
      )
    )
      return reject(409, "같은 학번으로 대기 중인 신청이 있어요.");
    if (loans.some((l) => l.studentNo === studentNo && !l.returnedAt))
      return reject(
        409,
        "아직 반납하지 않은 물품이 있어요. 반납 후 신청해 주세요.",
      );
    const item = home.items.find((i) => i.id === itemId);
    if (!item || item.available <= 0)
      return reject(409, "현재 대여 가능한 재고가 없습니다.");
    const id = Math.max(0, ...applications.map((a) => a.id)) + 1;
    const receipt = {
      id,
      status: "PENDING",
      itemTitle: item.name,
      dueAt: item.due,
    };
    applications.push({
      id,
      status: "PENDING",
      itemTitle: item.name,
      itemId,
      studentNo,
      name,
      phone,
      faculty,
      department,
      createdAt: home.now,
      cancelReason: null,
    });
    receipts.set(requestToken, receipt);
    return { status: 201, body: receipt };
  };
}
