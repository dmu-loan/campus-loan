package kr.ac.dongyang.loan.item;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.dto.AdminItemResponse;
import kr.ac.dongyang.loan.item.dto.AdminUnitResponse;
import kr.ac.dongyang.loan.item.dto.ItemCreateRequest;
import kr.ac.dongyang.loan.item.dto.ItemUpdateRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.rental.RequestStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

/** 관리자 물품·고유번호·사진 관리 */
@Service
public class AdminItemService {

  private static final String ITEM_NOT_FOUND = "없거나 삭제된 물품입니다.";
  private static final String UNIT_NOT_FOUND = "없는 고유번호입니다.";
  static final long MAX_IMAGE_BYTES = 5L * 1024 * 1024;

  private final Clock clock;
  private final ItemRepository items;
  private final UnitRepository units;
  private final ItemImageRepository images;
  private final RentalRequestRepository requests;
  private final AuditService audit;

  public AdminItemService(
      Clock clock,
      ItemRepository items,
      UnitRepository units,
      ItemImageRepository images,
      RentalRequestRepository requests,
      AuditService audit) {
    this.clock = clock;
    this.items = items;
    this.units = units;
    this.images = images;
    this.requests = requests;
    this.audit = audit;
  }

  /** 숨기지 않은 물품을 표시 순서대로, 고유번호와 함께 */
  @Transactional(readOnly = true)
  public List<AdminItemResponse> list() {
    Set<Long> withImage = images.findAllItemIds();
    Set<Long> withHistory = units.findIdsWithHistory();
    Map<Long, List<Unit>> unitsByItem =
        units.findAll().stream().collect(Collectors.groupingBy(u -> u.getItem().getId()));
    return items.findByRetiredAtIsNullOrderByDisplayOrderAscIdAsc().stream()
        .map(
            item ->
                toResponse(
                    item,
                    withImage.contains(item.getId()),
                    unitsByItem.getOrDefault(item.getId(), List.of()),
                    withHistory))
        .toList();
  }

  /** 물품 등록. quantity만큼 {물품ID}-{순번} 고유번호를 만듭니다 (이미 쓰는 번호는 건너뜀). */
  @Transactional
  public AdminItemResponse create(ItemCreateRequest body, AdminPrincipal admin) {
    int order = body.displayOrder() != null ? body.displayOrder() : items.findMaxDisplayOrder() + 1;
    Item item =
        items.save(
            new Item(
                body.title().strip(),
                body.nextDay() ? ReturnPolicy.NEXT_DAY : ReturnPolicy.SAME_DAY,
                blankToNull(body.pickupNote()),
                order));
    int quantity = body.quantity() == null ? 0 : body.quantity();
    int seq = 1;
    for (int made = 0; made < quantity; seq++) {
      String code = item.getId() + "-" + seq;
      if (!units.existsByCode(code)) {
        units.save(new Unit(item, code));
        made++;
      }
    }
    audit.record(
        admin,
        AuditAction.ITEM_CREATE,
        "물품 #" + item.getId() + " " + item.getName() + " 등록 (고유번호 " + quantity + "개)");
    return response(item);
  }

  /** 보낸 필드만 바꿉니다. 반납 방식을 바꿔도 이미 승인된 대여의 기한은 그대로입니다. */
  @Transactional
  public AdminItemResponse update(Long id, ItemUpdateRequest body, AdminPrincipal admin) {
    Item item = findItem(id);
    if (body.title() != null) {
      if (body.title().isBlank()) {
        throw ApiException.badRequest("품목명을 입력해 주세요.");
      }
      item.rename(body.title().strip());
    }
    if (body.nextDay() != null) {
      item.changeReturnPolicy(body.nextDay() ? ReturnPolicy.NEXT_DAY : ReturnPolicy.SAME_DAY);
    }
    if (body.pickupNote() != null) {
      item.changePickupNote(pickupNote(body.pickupNote()));
    }
    if (body.displayOrder() != null) {
      item.changeDisplayOrder(body.displayOrder());
    }
    audit.record(admin, AuditAction.ITEM_UPDATE, "물품 #" + id + " " + item.getName() + " 수정");
    return response(item);
  }

  /** 숨김 처리. 대기 중인 신청이나 대여 중인 고유번호가 있으면 409 */
  @Transactional
  public void retire(Long id, AdminPrincipal admin) {
    // 품목 행을 먼저 잠가 진행 중인 신청이 끝나기를 기다립니다. 이 잠금 조회가 트랜잭션의 첫 조회라
    // 아래 대기 신청 확인은 방금 커밋된 신청까지 봅니다. 잠금 뒤 들어오는 신청은 숨김을 보고 404입니다.
    Item item =
        items
            .findForUpdate(id)
            .filter(found -> !found.isRetired())
            .orElseThrow(() -> ApiException.notFound(ITEM_NOT_FOUND));
    if (requests.existsByItemIdAndStatus(id, RequestStatus.PENDING)) {
      throw ApiException.conflict("승인 대기 중인 신청이 있어 삭제할 수 없습니다. 먼저 승인하거나 취소해 주세요.");
    }
    if (units.existsByItemIdAndStatus(id, UnitStatus.RENTED)) {
      throw ApiException.conflict("대여 중인 고유번호가 있어 삭제할 수 없습니다.");
    }
    item.retire(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS));
    audit.record(admin, AuditAction.ITEM_DELETE, "물품 #" + id + " " + item.getName() + " 삭제");
  }

  /** 사진 등록·교체. 형식은 확장자가 아니라 파일 내용(앞부분 바이트)으로 확인합니다. */
  @Transactional
  public String replaceImage(Long id, MultipartFile file, AdminPrincipal admin) {
    Item item = findItem(id);
    if (file == null || file.isEmpty()) {
      throw ApiException.badRequest("사진 파일을 선택해 주세요.");
    }
    if (file.getSize() > MAX_IMAGE_BYTES) {
      throw ApiException.badRequest("사진은 5MB 이하만 올릴 수 있습니다.");
    }
    byte[] data;
    try {
      data = file.getBytes();
    } catch (IOException e) {
      throw ApiException.badRequest("사진 파일을 읽을 수 없습니다.");
    }
    String contentType =
        ImageFormat.detect(data)
            .orElseThrow(() -> ApiException.badRequest("JPG, PNG, WebP 사진만 올릴 수 있습니다."));
    images
        .findById(id)
        .ifPresentOrElse(
            image -> image.replace(contentType, data),
            () -> images.save(new ItemImage(item, contentType, data)));
    audit.record(admin, AuditAction.ITEM_IMAGE, "물품 #" + id + " " + item.getName() + " 사진 변경");
    return "/api/items/" + id + "/image";
  }

  @Transactional
  public AdminUnitResponse addUnit(Long itemId, String code, AdminPrincipal admin) {
    Item item = findItem(itemId);
    String stripped = code.strip();
    if (units.existsByCode(stripped)) {
      throw ApiException.conflict("이미 있는 고유번호입니다.");
    }
    Unit unit = units.save(new Unit(item, stripped));
    audit.record(admin, AuditAction.UNIT_CREATE, "물품 #" + itemId + " 고유번호 " + stripped + " 추가");
    return AdminUnitResponse.of(unit, false);
  }

  /** AVAILABLE ↔ DISABLED. 승인과 겹치지 않도록 고유번호 행을 잠급니다. */
  @Transactional
  public AdminUnitResponse changeUnitStatus(Long unitId, UnitStatus next, AdminPrincipal admin) {
    if (next == UnitStatus.RENTED) {
      throw ApiException.badRequest("AVAILABLE 또는 DISABLED만 고를 수 있습니다.");
    }
    Unit unit = lockUnit(unitId);
    if (unit.getStatus() == UnitStatus.RENTED) {
      throw ApiException.conflict("대여 중인 고유번호는 상태를 바꿀 수 없습니다. 반납 처리 후 바꿔 주세요.");
    }
    unit.changeStatus(next);
    audit.record(admin, AuditAction.UNIT_UPDATE, "고유번호 " + unit.getCode() + " → " + next.name());
    return AdminUnitResponse.of(unit, units.hasHistory(unitId));
  }

  /** 잘못 등록한 고유번호 삭제. 대여 중이거나 대여 이력이 있으면 409 */
  @Transactional
  public void deleteUnit(Long unitId, AdminPrincipal admin) {
    Unit unit = lockUnit(unitId);
    if (unit.getStatus() == UnitStatus.RENTED) {
      throw ApiException.conflict("대여 중인 고유번호는 지울 수 없습니다.");
    }
    if (units.hasHistory(unitId)) {
      throw ApiException.conflict("대여 이력이 있는 고유번호는 지울 수 없습니다. 사용 불가로 바꿔 주세요.");
    }
    units.delete(unit);
    audit.record(admin, AuditAction.UNIT_DELETE, "고유번호 " + unit.getCode() + " 삭제");
  }

  private Item findItem(Long id) {
    return items
        .findById(id)
        .filter(item -> !item.isRetired())
        .orElseThrow(() -> ApiException.notFound(ITEM_NOT_FOUND));
  }

  private Unit lockUnit(Long id) {
    return units.findAllForUpdate(List.of(id)).stream()
        .findFirst()
        .orElseThrow(() -> ApiException.notFound(UNIT_NOT_FOUND));
  }

  private AdminItemResponse response(Item item) {
    return toResponse(
        item,
        images.existsById(item.getId()),
        units.findByItemIdOrderByIdAsc(item.getId()),
        units.findIdsWithHistory());
  }

  private static AdminItemResponse toResponse(
      Item item, boolean hasImage, List<Unit> itemUnits, Set<Long> withHistory) {
    List<AdminUnitResponse> unitResponses = new ArrayList<>();
    itemUnits.stream()
        .sorted((a, b) -> Long.compare(a.getId(), b.getId()))
        .forEach(u -> unitResponses.add(AdminUnitResponse.of(u, withHistory.contains(u.getId()))));
    return AdminItemResponse.of(item, hasImage, unitResponses);
  }

  /** null이면 비우기, 문자열이면 200자 이내인지 확인 */
  private static String pickupNote(JsonNode node) {
    if (node.isNull()) {
      return null;
    }
    if (!node.isString()) {
      throw ApiException.badRequest("수령 안내는 문자열로 입력해 주세요.");
    }
    String note = blankToNull(node.asString());
    if (note != null && note.length() > 200) {
      throw ApiException.badRequest("수령 안내는 200자 이내로 입력해 주세요.");
    }
    return note;
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
