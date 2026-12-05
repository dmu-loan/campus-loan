export const iconsByName = {
  "축구공": "soccer",
  "농구공": "basketball",
  "피구공": "ball",
  "우산": "umbrella",
  "보조배터리 C-type": "battery",
  "보조배터리 8pin": "battery",
  "야구 글러브 + 야구공": "glove",
  "배드민턴 라켓 + 셔틀콕": "racket"
};
export const dueLabel = (item) => item.returnPolicy === "NEXT_BUSINESS_DAY" ? "다음 운영일 반납" : "당일 반납";
