package kr.ac.dongyang.loan.item;

import kr.ac.dongyang.loan.global.time.ClockConfig;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/** 학생 홈의 imageUrl이 가리키는 물품 사진 */
@RestController
public class ItemImageController {

  private final ItemImageService imageService;

  public ItemImageController(ItemImageService imageService) {
    this.imageService = imageService;
  }

  @GetMapping("/api/items/{id}/image")
  public ResponseEntity<byte[]> image(@PathVariable Long id) {
    ItemImageService.Image image = imageService.find(id);
    // 사진을 바꾸면 바로 보이도록, 브라우저가 매번 바뀌었는지 확인하게 합니다 (안 바뀌었으면 304).
    return ResponseEntity.ok()
        .contentType(MediaType.parseMediaType(image.contentType()))
        .cacheControl(CacheControl.noCache())
        .lastModified(image.updatedAt().atZone(ClockConfig.SEOUL))
        .header("X-Content-Type-Options", "nosniff")
        .body(image.data());
  }
}
