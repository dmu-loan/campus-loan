// 물품 이미지 응답은 /api/items/{id}/image 경로를 사용한다.
export function itemImagePath(item) {
  const id = String(item?.id ?? "");
  if (!/^[1-9][0-9]*$/.test(id)) return null;
  const expected = "/api/items/" + id + "/image";
  return item.imageUrl === expected ? expected : null;
}
