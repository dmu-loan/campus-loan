import { apiClient } from "../../../lib/apiClient.js";

export function loadStudentHome({ request }) {
  return apiClient("/api/home", { signal: request.signal });
}
