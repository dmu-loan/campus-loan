import { iconsByName } from "./items";
import { itemImagePath } from "../../../utils/itemImagePath";
export function ItemImage({ item }) {
  const icon = Object.hasOwn(iconsByName, item.title) && iconsByName[item.title];
  const imagePath = itemImagePath(item);
  return imagePath ? (
    <img className="catalog-photo" alt="" src={imagePath} referrerPolicy="no-referrer" />
  ) : icon ? (
    <img src={"/img/" + icon + ".svg"} alt="" />
  ) : (
    <span className="item-initial" aria-hidden="true">
      {item.title.slice(0, 1)}
    </span>
  );
}
