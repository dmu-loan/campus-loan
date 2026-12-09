import { applicationUnavailable } from "./itemAvailability.js";
import { validateApplication } from "./validation.js";

export function validateNewApplication(form, item, home) {
  const unavailable = applicationUnavailable(item, home);
  if (unavailable) return { error: unavailable };
  const result = validateApplication(
    { ...form, itemId: String(form.item ?? "") },
    home.items.map((entry) => ({ ...entry, id: String(entry.id) })),
  );
  return { data: result.data, error: Object.values(result.errors)[0] || "" };
}

// A retry must reuse the exact original payload, not newly revalidated stock.
export function prepareApplicationAttempt(
  form, item, home, previousAttempt, createToken = () => crypto.randomUUID(),
) {
  if (previousAttempt) return { attempt: previousAttempt };
  const result = validateNewApplication(form, item, home);
  if (result.error) return { error: result.error };
  return {
    attempt: {
      item: { ...item },
      payload: {
        ...result.data,
        faculty: form.faculty,
        itemId: Number(result.data.itemId),
        consent: true,
        requestToken: createToken(),
      },
    },
  };
}

// No response, server failure or a pre-processing rejection is not proof that
// an earlier request failed. Keep its token until a definitive result arrives.
// A 409 from overlapping requests is not a business rule rejection either:
// the same token may already have been accepted by the request it overlapped.
export function isUncertainApplicationError(error) {
  if (error?.code === "CONCURRENT_REQUEST") return true;
  const status = error?.status;
  return ![400, 404, 409, 422].includes(status);
}
