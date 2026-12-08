package kr.ac.dongyang.loan.item;

import java.util.Optional;

/** 파일 앞부분 바이트로 사진 형식을 알아냅니다. 확장자나 브라우저가 보낸 형식은 믿지 않습니다. */
final class ImageFormat {

  private ImageFormat() {}

  /** JPG·PNG·WebP면 Content-Type, 아니면 빈 값 */
  static Optional<String> detect(byte[] data) {
    if (startsWith(data, 0, 0xFF, 0xD8, 0xFF)) {
      return Optional.of("image/jpeg");
    }
    if (startsWith(data, 0, 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A)) {
      return Optional.of("image/png");
    }
    if (startsWith(data, 0, 'R', 'I', 'F', 'F') && startsWith(data, 8, 'W', 'E', 'B', 'P')) {
      return Optional.of("image/webp");
    }
    return Optional.empty();
  }

  private static boolean startsWith(byte[] data, int offset, int... expected) {
    if (data.length < offset + expected.length) {
      return false;
    }
    for (int i = 0; i < expected.length; i++) {
      if ((data[offset + i] & 0xFF) != expected[i]) {
        return false;
      }
    }
    return true;
  }
}
