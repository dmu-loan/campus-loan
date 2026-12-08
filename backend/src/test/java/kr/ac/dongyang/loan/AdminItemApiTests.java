package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemImageRepository;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 관리자 물품·고유번호·사진 관리 */
class AdminItemApiTests extends AdminApiTestSupport {

  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0};

  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired ItemImageRepository imageRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired LoanRepository loanRepository;

  @BeforeEach
  void setUp() {
    clock.set(LocalDateTime.of(2026, 12, 9, 14, 30));
  }

  @Test
  void 물품을_등록하면_수량만큼_고유번호가_생기고_맨_뒤에_붙는다() throws Exception {
    itemRepository.save(new Item("농구공", ReturnPolicy.SAME_DAY, null, 3));

    String json =
        postJson(
                "/api/admin/items",
                "{\"title\":\" 우산 \",\"nextDay\":true,\"pickupNote\":\"상태 확인\",\"quantity\":3}")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.title").value("우산"))
            .andExpect(jsonPath("$.nextDay").value(true))
            .andExpect(jsonPath("$.displayOrder").value(4))
            .andExpect(jsonPath("$.total").value(3))
            .andExpect(jsonPath("$.available").value(3))
            .andExpect(jsonPath("$.imageUrl").isEmpty())
            .andReturn()
            .getResponse()
            .getContentAsString();
    int id = JsonPath.read(json, "$.id");

    getJson("/api/admin/items")
        .andExpect(jsonPath("$[*].title", contains("농구공", "우산")))
        .andExpect(jsonPath("$[1].units[*].code", contains(id + "-1", id + "-2", id + "-3")))
        .andExpect(jsonPath("$[1].units[0].hasHistory").value(false));
  }

  @Test
  void 품목명이_없거나_수량이_범위를_벗어나면_400() throws Exception {
    postJson("/api/admin/items", "{\"title\":\"\",\"nextDay\":true}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("품목명을 입력해 주세요."));
    postJson("/api/admin/items", "{\"title\":\"우산\",\"nextDay\":true,\"quantity\":101}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("수량은 0~100개로 입력해 주세요."));
  }

  @Test
  void 수정은_보낸_필드만_바꾸고_수령_안내는_null로_비울_수_있다() throws Exception {
    Item item = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, "상태 확인", 1));

    patchJson("/api/admin/items/" + item.getId(), "{\"title\":\"장우산\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("장우산"))
        .andExpect(jsonPath("$.pickupNote").value("상태 확인"))
        .andExpect(jsonPath("$.nextDay").value(true));
    patchJson("/api/admin/items/" + item.getId(), "{\"pickupNote\":null,\"nextDay\":false}")
        .andExpect(jsonPath("$.pickupNote").isEmpty())
        .andExpect(jsonPath("$.nextDay").value(false))
        .andExpect(jsonPath("$.title").value("장우산"));
    patchJson("/api/admin/items/999999", "{}").andExpect(status().isNotFound());
  }

  @Test
  void 삭제하면_목록과_학생_홈에서_빠지고_대기_중인_신청이_있으면_409() throws Exception {
    Item item = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    RentalRequest pending = request(item);

    delete("/api/admin/items/" + item.getId())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("승인 대기 중인 신청이 있어 삭제할 수 없습니다. 먼저 승인하거나 취소해 주세요."));
    pending.cancel("테스트");

    delete("/api/admin/items/" + item.getId()).andExpect(status().isNoContent());
    getJson("/api/admin/items").andExpect(jsonPath("$.length()").value(0));
    mvc.perform(MockMvcRequestBuilders.get("/api/home"))
        .andExpect(jsonPath("$.items.length()").value(0));
    delete("/api/admin/items/" + item.getId()).andExpect(status().isNotFound());
  }

  @Test
  void 사진은_파일_내용으로_형식을_확인하고_다시_올리면_바뀐다() throws Exception {
    Item item = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    String url = "/api/admin/items/" + item.getId() + "/image";

    upload(url, new MockMultipartFile("file", "a.png", "image/png", PNG))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.imageUrl").value("/api/items/" + item.getId() + "/image"));
    byte[] webp = {'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P'};
    upload(url, new MockMultipartFile("file", "b.webp", "image/webp", webp))
        .andExpect(status().isOk());
    flushAndClear();
    assertThat(imageRepository.findById(item.getId()).orElseThrow().getContentType())
        .isEqualTo("image/webp");

    upload(url, new MockMultipartFile("file", "fake.png", "image/png", "<svg/>".getBytes()))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("JPG, PNG, WebP 사진만 올릴 수 있습니다."));
    upload(
            url,
            new MockMultipartFile("file", "big.png", "image/png", new byte[5 * 1024 * 1024 + 1]))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("사진은 5MB 이하만 올릴 수 있습니다."));
    upload(url, null)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("사진 파일을 선택해 주세요."));
  }

  @Test
  void 고유번호는_전체에서_중복될_수_없다() throws Exception {
    Item item = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    unitRepository.save(new Unit(item, "U-1"));

    postJson("/api/admin/items/" + item.getId() + "/units", "{\"code\":\"U-2\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.code").value("U-2"))
        .andExpect(jsonPath("$.status").value("AVAILABLE"));
    postJson("/api/admin/items/" + item.getId() + "/units", "{\"code\":\"U-1\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 있는 고유번호입니다."));
    postJson("/api/admin/items/" + item.getId() + "/units", "{\"code\":\"\"}")
        .andExpect(status().isBadRequest());
  }

  @Test
  void 고유번호_상태는_사용_불가와_대여_가능_사이만_바꿀_수_있고_이력이_있으면_지울_수_없다() throws Exception {
    Item item = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, null, 1));
    Unit fresh = unitRepository.save(new Unit(item, "U-1"));
    Unit used = unitRepository.save(new Unit(item, "U-2"));
    Unit rented = unitRepository.save(new Unit(item, "U-3"));
    loanWith(request(item), used);
    rented.rent();

    patchJson("/api/admin/units/" + used.getId(), "{\"status\":\"DISABLED\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("DISABLED"))
        .andExpect(jsonPath("$.hasHistory").value(true));
    patchJson("/api/admin/units/" + fresh.getId(), "{\"status\":\"RENTED\"}")
        .andExpect(status().isBadRequest());
    patchJson("/api/admin/units/" + rented.getId(), "{\"status\":\"DISABLED\"}")
        .andExpect(status().isConflict());
    patchJson("/api/admin/units/" + fresh.getId(), "{\"status\":\"LOST\"}")
        .andExpect(status().isBadRequest());

    delete("/api/admin/units/" + used.getId())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("대여 이력이 있는 고유번호는 지울 수 없습니다. 사용 불가로 바꿔 주세요."));
    delete("/api/admin/units/" + rented.getId()).andExpect(status().isConflict());
    delete("/api/admin/units/" + fresh.getId()).andExpect(status().isNoContent());
    delete("/api/admin/units/" + fresh.getId()).andExpect(status().isNotFound());
  }

  // ---------------------------------------------------------------- helpers

  private ResultActions upload(String url, MockMultipartFile file) throws Exception {
    var request = MockMvcRequestBuilders.multipart(HttpMethod.PUT, url);
    if (file != null) {
      request.file(file);
    }
    return mvc.perform(withCsrf(request));
  }

  private RentalRequest request(Item item) {
    Borrower borrower = borrowerRepository.save(new Borrower("20231234"));
    return requestRepository.save(
        new RentalRequest(
            UUID.randomUUID().toString(),
            borrower,
            item,
            "홍길동",
            "01012345678",
            "컴퓨터공학부",
            "웹응용소프트웨어공학과",
            LocalDateTime.now(clock)));
  }

  private void loanWith(RentalRequest request, Unit unit) {
    LocalDateTime now = LocalDateTime.now(clock);
    request.approve();
    Loan loan =
        loanRepository.save(
            new Loan(request, staff, Set.of(unit), now, now.plusDays(1), true, true, null, ""));
    loan.markReturned(now.plusHours(1), true, true);
  }
}
