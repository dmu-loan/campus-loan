import { apiClient } from "../../../lib/apiClient.js";

const itemsPath = "/api/admin/items";
export const imageTypes = ["image/jpeg", "image/png", "image/webp"];

export function itemFields(form) {
  const title = form.get("title").trim();
  if (!title) throw new Error("품목명을 입력해 주세요.");
  const fields = {
    title,
    nextDay: form.get("nextDay") === "true",
    pickupNote: form.get("pickupNote").trim() || null,
    displayOrder: Number(form.get("displayOrder")),
  };
  if (form.has("quantity")) fields.quantity = Number(form.get("quantity"));
  return fields;
}

export function imageBody(file) {
  if (!file?.size || !imageTypes.includes(file.type) || file.size > 5 * 1024 * 1024)
    throw new Error("5MB 이하의 JPG, PNG, WebP 사진을 선택해 주세요.");
  const body = new FormData();
  body.append("file", file);
  return body;
}

export const loadInventory = ({ request }) => apiClient(itemsPath, { signal: request.signal });

export async function inventoryAction({ request }) {
  const form = await request.formData();
  const id = form.get("id");
  const itemPath = itemsPath + "/" + id;
  const unitPath = "/api/admin/units/" + id;
  const json = (method, body) => ({
    method, headers: { "Content-Type": "application/json" }, body: JSON.stringify(body),
  });
  try {
    switch (form.get("intent")) {
      case "create": await apiClient(itemsPath, json("POST", itemFields(form))); break;
      case "edit": await apiClient(itemPath, json("PATCH", itemFields(form))); break;
      case "hide": await apiClient(itemPath, { method: "DELETE" }); break;
      case "image": await apiClient(itemPath + "/image", { method: "PUT", body: imageBody(form.get("file")) }); break;
      case "addUnit": await apiClient(itemPath + "/units", json("POST", { code: form.get("code").trim() })); break;
      case "status": await apiClient(unitPath, json("PATCH", { status: form.get("status") })); break;
      case "deleteUnit": await apiClient(unitPath, { method: "DELETE" }); break;
      default: throw new Error("알 수 없는 물품 변경 요청입니다.");
    }
    return { message: "변경 사항을 저장했습니다." };
  } catch (error) {
    return { error: error.message };
  }
}
