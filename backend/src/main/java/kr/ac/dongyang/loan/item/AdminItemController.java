package kr.ac.dongyang.loan.item;

import jakarta.validation.Valid;
import java.util.List;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.item.dto.AdminItemResponse;
import kr.ac.dongyang.loan.item.dto.AdminUnitResponse;
import kr.ac.dongyang.loan.item.dto.ImageResponse;
import kr.ac.dongyang.loan.item.dto.ItemCreateRequest;
import kr.ac.dongyang.loan.item.dto.ItemUpdateRequest;
import kr.ac.dongyang.loan.item.dto.UnitCreateRequest;
import kr.ac.dongyang.loan.item.dto.UnitStatusRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/admin")
public class AdminItemController {

  private final AdminItemService itemService;

  public AdminItemController(AdminItemService itemService) {
    this.itemService = itemService;
  }

  @GetMapping("/items")
  public List<AdminItemResponse> list() {
    return itemService.list();
  }

  @PostMapping("/items")
  public ResponseEntity<AdminItemResponse> create(
      @Valid @RequestBody ItemCreateRequest body, @AuthenticationPrincipal AdminPrincipal admin) {
    return ResponseEntity.status(HttpStatus.CREATED).body(itemService.create(body, admin));
  }

  @PatchMapping("/items/{id}")
  public AdminItemResponse update(
      @PathVariable Long id,
      @Valid @RequestBody ItemUpdateRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return itemService.update(id, body, admin);
  }

  @DeleteMapping("/items/{id}")
  public ResponseEntity<Void> retire(
      @PathVariable Long id, @AuthenticationPrincipal AdminPrincipal admin) {
    itemService.retire(id, admin);
    return ResponseEntity.noContent().build();
  }

  @PutMapping("/items/{id}/image")
  public ImageResponse replaceImage(
      @PathVariable Long id,
      @RequestPart(name = "file", required = false) MultipartFile file,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return new ImageResponse(itemService.replaceImage(id, file, admin));
  }

  @PostMapping("/items/{id}/units")
  public ResponseEntity<AdminUnitResponse> addUnit(
      @PathVariable Long id,
      @Valid @RequestBody UnitCreateRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(itemService.addUnit(id, body.code(), admin));
  }

  @PatchMapping("/units/{id}")
  public AdminUnitResponse changeUnitStatus(
      @PathVariable Long id,
      @Valid @RequestBody UnitStatusRequest body,
      @AuthenticationPrincipal AdminPrincipal admin) {
    return itemService.changeUnitStatus(id, body.status(), admin);
  }

  @DeleteMapping("/units/{id}")
  public ResponseEntity<Void> deleteUnit(
      @PathVariable Long id, @AuthenticationPrincipal AdminPrincipal admin) {
    itemService.deleteUnit(id, admin);
    return ResponseEntity.noContent().build();
  }
}
