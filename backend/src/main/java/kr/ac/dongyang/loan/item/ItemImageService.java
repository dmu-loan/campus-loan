package kr.ac.dongyang.loan.item;

import java.time.LocalDateTime;
import kr.ac.dongyang.loan.global.error.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ItemImageService {

  private final ItemImageRepository images;

  public ItemImageService(ItemImageRepository images) {
    this.images = images;
  }

  /** 품목 사진. 사진이 없거나 숨긴 품목이면 404 */
  @Transactional(readOnly = true)
  public Image find(Long itemId) {
    return images
        .findById(itemId)
        .filter(image -> !image.getItem().isRetired())
        .map(image -> new Image(image.getContentType(), image.getData(), image.getUpdatedAt()))
        .orElseThrow(() -> ApiException.notFound("사진이 없습니다."));
  }

  public record Image(String contentType, byte[] data, LocalDateTime updatedAt) {}
}
