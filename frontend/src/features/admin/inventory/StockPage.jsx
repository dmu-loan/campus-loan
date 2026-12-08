import { useState } from "react";
import { useFetcher, useLoaderData, useRevalidator, useRouteError } from "react-router-dom";
import { Dialog } from "../../../components/Dialog";
import { itemImagePath } from "../../../utils/itemImagePath";
import { Record } from "../components/Record";
import { LoadErrorPanel } from "../components/LoadErrorPanel";
import { ItemFields } from "./ItemFields";
import { imageTypes } from "./inventory";
export { loadInventory, inventoryAction } from "./inventory";

const states = { AVAILABLE: "대여 가능", RENTED: "대여 중", DISABLED: "사용 불가" };

export function LoadError() {
  const error = useRouteError();
  const { revalidate, state } = useRevalidator();
  return <LoadErrorPanel className="panel" message={error?.message || "물품을 불러오지 못했습니다."} busy={state === "loading"} onRetry={revalidate} />;
}

function ItemEditor({ item, onClose }) {
  const fetcher = useFetcher();
  const busy = fetcher.state !== "idle";
  const Form = fetcher.Form;
  const imagePath = itemImagePath(item);
  return (
    <Dialog onClose={() => { if (!busy) onClose(); }}>
      <h2>{item ? item.title : "물품 등록"}</h2>
      <fieldset disabled={busy}>
        <Form method="post">
          <input type="hidden" name="id" value={item?.id ?? ""} />
          <input type="hidden" name="intent" value={item ? "edit" : "create"} />
          <ItemFields item={item} />
          <button className="primary" disabled={!item && !!fetcher.data?.message}>{item ? "물품 수정" : "등록"}</button>
        </Form>
        {item && <>
          <h3>물품 사진</h3>
          {imagePath && <img src={imagePath} alt={item.title} width="96" referrerPolicy="no-referrer" />}
          <Form method="post" encType="multipart/form-data">
            <input type="hidden" name="id" value={item.id} />
            <input aria-label="물품 사진" type="file" name="file" accept={imageTypes.join(",")} required />
            <button name="intent" value="image">사진 저장</button>
          </Form>
          <h3>고유번호</h3>
          {item.units.map((unit) => (
            <Form key={unit.id} method="post" className="inline">
              <input type="hidden" name="id" value={unit.id} />
              <span>{unit.code} · {states[unit.status]}</span>
              <input type="hidden" name="status" value={unit.status === "DISABLED" ? "AVAILABLE" : "DISABLED"} />
              <button disabled={unit.status === "RENTED"} name="intent" value="status">
                {unit.status === "DISABLED" ? "사용 재개" : "사용 중지"}
              </button>
              <button disabled={unit.hasHistory || unit.status === "RENTED"} name="intent" value="deleteUnit"
                onClick={(event) => { if (!window.confirm(unit.code + " 고유번호를 삭제할까요?")) event.preventDefault(); }}>삭제</button>
            </Form>
          ))}
          {!item.units.length && <p>등록된 고유번호가 없습니다.</p>}
          <Form method="post" className="inline">
            <input type="hidden" name="id" value={item.id} />
            <input name="code" aria-label="새 고유번호" required maxLength={32} />
            <button name="intent" value="addUnit">고유번호 추가</button>
          </Form>
          <Form method="post" onSubmit={(event) => { if (!window.confirm("이 물품을 숨길까요?")) event.preventDefault(); }}>
            <input type="hidden" name="id" value={item.id} />
            <button name="intent" value="hide">물품 숨기기</button>
          </Form>
        </>}
      </fieldset>
      {fetcher.data?.error && <p role="alert">{fetcher.data.error}</p>}
      {fetcher.data?.message && <p role="status">{fetcher.data.message}</p>}
    </Dialog>
  );
}

export function StockPage() {
  const items = useLoaderData();
  const [selection, setSelection] = useState(null);
  const item = items.find((row) => row.id === selection);
  return (
    <div className="catalog-list">
      <button className="primary" onClick={() => setSelection("new")}>물품 등록</button>
      {items.map((row) => (
        <Record key={row.id} title={row.title}
          info={`전체 ${row.total}개 · 대여 가능 ${row.available}개 · 대여 중 ${row.rented}개 · 사용 불가 ${row.disabled}개`}>
          <button onClick={() => setSelection(row.id)}>물품·고유번호 관리</button>
        </Record>
      ))}
      {!items.length && <p className="empty">등록된 물품이 없습니다.</p>}
      {(item || selection === "new") && <ItemEditor key={selection} item={item} onClose={() => setSelection(null)} />}
    </div>
  );
}
