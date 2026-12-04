import { iconsByName } from "./items";
export function ItemImage({ item }) {
  const icon = Object.hasOwn(iconsByName, item.name) && iconsByName[item.name];
  return item.photo ? (
    <img
      className="catalog-photo"
      alt=""
      src={
        "/api/items/" + item.id + "/photo?v=" + encodeURIComponent(item.photo)
      }
    />
  ) : icon ? (
    <img src={"/img/" + icon + ".svg"} alt="" />
  ) : (
    <span className="item-initial" aria-hidden="true">
      {item.name.slice(0, 1)}
    </span>
  );
}
