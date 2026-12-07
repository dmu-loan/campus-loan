export function ItemFields({ item }) {
  return (
    <>
      <label>품목명<input name="title" defaultValue={item?.title} required maxLength={80} /></label>
      <label>반납 방식<select name="nextDay" defaultValue={String(item?.nextDay ?? false)}>
        <option value="false">당일</option><option value="true">다음 운영일</option>
      </select></label>
      <label>수령 안내<input name="pickupNote" defaultValue={item?.pickupNote} maxLength={200} /></label>
      <label>표시 순서<input name="displayOrder" type="number" defaultValue={item?.displayOrder ?? 0} required /></label>
      {!item && <label>초기 수량<input name="quantity" type="number" min="0" max="100" defaultValue="1" required /></label>}
    </>
  );
}
