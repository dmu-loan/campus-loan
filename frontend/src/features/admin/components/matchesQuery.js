export const matchesQuery = (r, query) =>
  [r.name, r.studentNo, r.phone, r.itemName, r.codes, r.officer].some((v) =>
    String(v ?? "").includes(query),
  );
