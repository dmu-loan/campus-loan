import { applicationUnavailable } from "../application/itemAvailability";
import { useNavigate } from "react-router-dom";
import { Dialog } from "../../../components/Dialog";
import { Pair } from "../../../components/Pair";
import { ItemImage } from "./ItemImage";
import { dueLabel } from "./items";
export function ItemDetail({ item, home, onClose }) {
  const navigate = useNavigate();
  const unavailable = applicationUnavailable(item, home);
  return (
    <Dialog onClose={onClose}>
      <ItemImage item={item} />
      <h2>{item.title}</h2>
      {[
        ["전체 수량", item.total + "개"],
        ["대여 중", item.rented + "개"],
        ["대여 가능", item.available + "개"],
        ["반납 원칙", dueLabel(item)],
      ].map(([k, v]) => (
        <Pair key={k} label={k} value={v} />
      ))}
      {item.pickupNote && <p className="pickup-note">{item.pickupNote}</p>}
      <button
        className="primary wide"
        disabled={Boolean(unavailable)}
        onClick={() => {
          navigate("/apply", { state: { itemId: item.id } });
        }}
      >
        {unavailable || "이 물품 대여하기"}
      </button>
      <p id="modalError" className="error" role="alert" />
    </Dialog>
  );
}
