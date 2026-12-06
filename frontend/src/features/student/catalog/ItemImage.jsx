import { iconsByName } from "./items";
export function ItemImage({ item }) {
  const icon = Object.hasOwn(iconsByName, item.title) && iconsByName[item.title];
  return item.imageUrl ? (
    <img className="catalog-photo" alt="" src={item.imageUrl} />
  ) : icon ? (
    <img src={"/img/" + icon + ".svg"} alt="" />
  ) : (
    <span className="item-initial" aria-hidden="true">
      {item.title.slice(0, 1)}
    </span>
  );
}
