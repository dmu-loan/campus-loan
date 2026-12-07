package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasKey;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;
import kr.ac.dongyang.loan.borrower.Borrower;
import kr.ac.dongyang.loan.borrower.BorrowerRepository;
import kr.ac.dongyang.loan.item.Item;
import kr.ac.dongyang.loan.item.ItemImage;
import kr.ac.dongyang.loan.item.ItemImageRepository;
import kr.ac.dongyang.loan.item.ItemRepository;
import kr.ac.dongyang.loan.item.ReturnPolicy;
import kr.ac.dongyang.loan.item.Unit;
import kr.ac.dongyang.loan.item.UnitRepository;
import kr.ac.dongyang.loan.item.UnitStatus;
import kr.ac.dongyang.loan.policy.Closure;
import kr.ac.dongyang.loan.policy.ClosureRepository;
import kr.ac.dongyang.loan.policy.Holiday;
import kr.ac.dongyang.loan.policy.HolidayRepository;
import kr.ac.dongyang.loan.rental.Loan;
import kr.ac.dongyang.loan.rental.LoanRepository;
import kr.ac.dongyang.loan.rental.RentalRequest;
import kr.ac.dongyang.loan.rental.RentalRequestRepository;
import kr.ac.dongyang.loan.rental.RequestStatus;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** GET /api/home, POST /api/applications, GET /api/items/{id}/image */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class})
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StudentApiTests {

  // 2026-12-09(수) 14:30
  private static final LocalDateTime WED_AFTERNOON = LocalDateTime.of(2026, 12, 9, 14, 30);

  @Autowired MockMvc mvc;
  @Autowired MutableClock clock;
  @Autowired EntityManager em;
  @Autowired ItemRepository itemRepository;
  @Autowired UnitRepository unitRepository;
  @Autowired ItemImageRepository imageRepository;
  @Autowired ClosureRepository closureRepository;
  @Autowired HolidayRepository holidayRepository;
  @Autowired BorrowerRepository borrowerRepository;
  @Autowired RentalRequestRepository requestRepository;
  @Autowired LoanRepository loanRepository;
  @Autowired StaffRepository staffRepository;

  Item umbrella;
  Item basketball;

  @BeforeEach
  void setUp() {
    clock.set(WED_AFTERNOON);
    umbrella = itemRepository.save(new Item("우산", ReturnPolicy.NEXT_DAY, "상태를 확인하세요.", 1));
    basketball = itemRepository.save(new Item("농구공", ReturnPolicy.SAME_DAY, null, 2));
    Unit rented = unitRepository.save(new Unit(umbrella, umbrella.getId() + "-1"));
    Unit disabled = unitRepository.save(new Unit(umbrella, umbrella.getId() + "-2"));
    unitRepository.save(new Unit(umbrella, umbrella.getId() + "-3"));
    unitRepository.save(new Unit(basketball, basketball.getId() + "-1"));
    setStatus(rented, UnitStatus.RENTED);
    setStatus(disabled, UnitStatus.DISABLED);
  }

  // ---------------------------------------------------------------- GET /api/home

  @Test
  void 홈은_운영_상태와_물품별_재고와_반납_기한을_돌려준다() throws Exception {
    mvc.perform(get("/api/home"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.now").value("2026-12-09T14:30:00"))
        .andExpect(jsonPath("$.open").value(true))
        .andExpect(jsonPath("$.closedReason").isEmpty())
        .andExpect(jsonPath("$.policy.weekdays", contains(1, 2, 3, 4, 5)))
        .andExpect(jsonPath("$.policy.opens").value("09:00:00"))
        .andExpect(jsonPath("$.policy.applyCutoff").value("16:30:00"))
        .andExpect(jsonPath("$.items[0].title").value("우산"))
        .andExpect(jsonPath("$.items[0].nextDay").value(true))
        .andExpect(jsonPath("$.items[0].total").value(3))
        .andExpect(jsonPath("$.items[0].rented").value(1))
        .andExpect(jsonPath("$.items[0].available").value(1))
        .andExpect(jsonPath("$.items[0].dueAt").value("2026-12-10T17:00:00"))
        .andExpect(jsonPath("$.items[0].pickupNote").value("상태를 확인하세요."))
        .andExpect(jsonPath("$.items[0].imageUrl").isEmpty())
        .andExpect(jsonPath("$.items[1].title").value("농구공"))
        .andExpect(jsonPath("$.items[1].dueAt").value("2026-12-09T17:00:00"))
        .andExpect(jsonPath("$.departments", hasKey("컴퓨터공학부")))
        .andExpect(header().exists("Set-Cookie"));
  }

  @Test
  void 운영하지_않을_때는_이유를_알려_주고_반납_기한은_비운다() throws Exception {
    clock.set(LocalDateTime.of(2026, 12, 12, 12, 0)); // 토요일

    mvc.perform(get("/api/home"))
        .andExpect(jsonPath("$.open").value(false))
        .andExpect(jsonPath("$.closedReason").value("운영하지 않는 요일입니다."))
        .andExpect(jsonPath("$.items[0].dueAt").isEmpty());
  }

  @Test
  void 우산_반납_기한은_공휴일을_건너뛰고_대여_중단_기간을_함께_보여_준다() throws Exception {
    holidayRepository.save(new Holiday(LocalDate.of(2026, 12, 10), "임시 공휴일", LocalDateTime.now()));
    closureRepository.save(
        new Closure(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3), "지난 기간"));
    closureRepository.save(
        new Closure(LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18), "기말고사 기간"));

    mvc.perform(get("/api/home"))
        .andExpect(jsonPath("$.items[0].dueAt").value("2026-12-11T17:00:00"))
        .andExpect(jsonPath("$.closures.length()").value(1))
        .andExpect(jsonPath("$.closures[0].startsOn").value("2026-12-14"))
        .andExpect(jsonPath("$.closures[0].reason").value("기말고사 기간"));
  }

  // ---------------------------------------------------------------- POST /api/applications

  @Test
  void 신청하면_201과_접수_결과를_돌려주고_하이픈을_뺀_번호로_저장한다() throws Exception {
    String token = UUID.randomUUID().toString();

    apply(application(token, umbrella.getId()).replace("01012345678", "010-1234-5678"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("PENDING"))
        .andExpect(jsonPath("$.itemTitle").value("우산"))
        .andExpect(jsonPath("$.dueAt").value("2026-12-10T17:00:00"));

    RentalRequest saved = requestRepository.findByRequestToken(token).orElseThrow();
    assertThat(saved.getPhone()).isEqualTo("01012345678");
    assertThat(saved.getConsentAt()).isEqualTo(WED_AFTERNOON);
    assertThat(borrowerRepository.findById("20231234")).isPresent();
  }

  @Test
  void 같은_신청서를_다시_보내면_새로_접수하지_않는다() throws Exception {
    String body = application(UUID.randomUUID().toString(), umbrella.getId());
    Number first = readId(apply(body).andExpect(status().isCreated()));
    Number second = readId(apply(body).andExpect(status().isCreated()));

    assertThat(second).isEqualTo(first);
    assertThat(requestRepository.count()).isEqualTo(1);
  }

  @Test
  void 운영시간이_지난_뒤_같은_신청서를_다시_보내도_처음과_같은_결과를_돌려준다() throws Exception {
    String body = application(UUID.randomUUID().toString(), umbrella.getId());
    apply(body).andExpect(jsonPath("$.dueAt").value("2026-12-10T17:00:00"));

    clock.set(LocalDateTime.of(2026, 12, 9, 18, 0));

    apply(body)
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.dueAt").value("2026-12-10T17:00:00"));
  }

  @Test
  void 입력_형식이_틀리면_400() throws Exception {
    String valid = application(UUID.randomUUID().toString(), umbrella.getId());

    apply(valid.replace("\"consent\":true", "\"consent\":false"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("개인정보 수집·이용에 동의해 주세요."));
    apply(valid.replace("20231234", "2023123"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("학번은 숫자 8자리로 입력해 주세요."));
    apply(valid.replace("웹응용소프트웨어공학과", "경영학과"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("학부와 학과를 다시 선택해 주세요."));
    apply(valid.replace("01012345678", "0212345678"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("전화번호를 다시 확인해 주세요. (예: 01012345678)"));
    assertThat(requestRepository.count()).isZero();
  }

  @Test
  void 운영시간이_아니면_409() throws Exception {
    clock.set(LocalDateTime.of(2026, 12, 9, 17, 0));

    apply(application(UUID.randomUUID().toString(), umbrella.getId()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("운영시간이 아닙니다. (운영 시간 09:00~17:00)"));
  }

  @Test
  void 신청_마감_후에는_당일_반납_물품만_막는다() throws Exception {
    clock.set(LocalDateTime.of(2026, 12, 9, 16, 45));

    apply(application(UUID.randomUUID().toString(), basketball.getId()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("당일 반납 물품은 16:30까지 신청할 수 있습니다."));
    apply(application(UUID.randomUUID().toString(), umbrella.getId()))
        .andExpect(status().isCreated());
  }

  @Test
  void 대여_가능한_재고가_없으면_409() throws Exception {
    unitRepository
        .findByItemIdOrderByIdAsc(basketball.getId())
        .forEach(unit -> setStatus(unit, UnitStatus.RENTED));

    apply(application(UUID.randomUUID().toString(), basketball.getId()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("대여 가능한 재고가 없습니다."));
  }

  @Test
  void 이용_제한된_학번이면_409() throws Exception {
    borrowerRepository.save(new Borrower("20231234"));
    em.flush();
    em.createQuery("update Borrower b set b.suspended = true where b.studentNo = '20231234'")
        .executeUpdate();
    em.clear();

    apply(application(UUID.randomUUID().toString(), umbrella.getId()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이용이 제한된 학번입니다. 총학생회실에 문의해 주세요."));
  }

  @Test
  void 반납하지_않은_물품이_있는_학번이면_409() throws Exception {
    Borrower borrower = borrowerRepository.save(new Borrower("20231234"));
    Staff staff = staffRepository.save(new Staff("담당 임원 A", null, "01011112222"));
    RentalRequest earlier =
        requestRepository.save(
            new RentalRequest(
                UUID.randomUUID().toString(),
                borrower,
                basketball,
                "홍길동",
                "01012345678",
                "컴퓨터공학부",
                "웹응용소프트웨어공학과",
                WED_AFTERNOON.minusDays(1)));
    loanRepository.save(
        new Loan(
            earlier,
            staff,
            Set.of(),
            WED_AFTERNOON.minusDays(1),
            WED_AFTERNOON.minusHours(20),
            true,
            true,
            null,
            null));

    apply(application(UUID.randomUUID().toString(), umbrella.getId()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("반납하지 않은 물품이 있어 신청할 수 없습니다."));
  }

  @Test
  void 승인_대기_중인_신청이_있는_학번이면_409이고_취소되면_다시_신청할_수_있다() throws Exception {
    apply(application(UUID.randomUUID().toString(), umbrella.getId()))
        .andExpect(status().isCreated());

    apply(application(UUID.randomUUID().toString(), basketball.getId()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("승인 대기 중인 신청이 있어 새로 신청할 수 없습니다."));
    assertThat(requestRepository.count()).isEqualTo(1);

    em.createQuery("update RentalRequest r set r.status = :status")
        .setParameter("status", RequestStatus.CANCELED)
        .executeUpdate();
    em.clear();

    apply(application(UUID.randomUUID().toString(), basketball.getId()))
        .andExpect(status().isCreated());
  }

  @Test
  void CSRF_토큰이_없으면_403() throws Exception {
    mvc.perform(
            post("/api/applications")
                .contentType(MediaType.APPLICATION_JSON)
                .content(application(UUID.randomUUID().toString(), umbrella.getId())))
        .andExpect(status().isForbidden());
  }

  // ---------------------------------------------------------------- GET /api/items/{id}/image

  @Test
  void 사진이_있으면_홈에_주소가_나오고_사진을_받을_수_있다() throws Exception {
    imageRepository.save(new ItemImage(umbrella, "image/png", new byte[] {1, 2, 3}));
    em.flush();

    mvc.perform(get("/api/home"))
        .andExpect(
            jsonPath("$.items[0].imageUrl").value("/api/items/" + umbrella.getId() + "/image"))
        .andExpect(jsonPath("$.items[1].imageUrl").isEmpty());
    mvc.perform(get("/api/items/" + umbrella.getId() + "/image"))
        .andExpect(status().isOk())
        .andExpect(content().contentType("image/png"))
        .andExpect(content().bytes(new byte[] {1, 2, 3}));
    mvc.perform(get("/api/items/" + basketball.getId() + "/image"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("사진이 없습니다."));
  }

  // ---------------------------------------------------------------- helpers

  private void setStatus(Unit unit, UnitStatus status) {
    em.flush();
    em.createQuery("update Unit u set u.status = :status where u.id = :id")
        .setParameter("status", status)
        .setParameter("id", unit.getId())
        .executeUpdate();
    em.clear();
  }

  /** 프론트엔드처럼 홈에서 받은 CSRF 쿠키를 헤더에 담아 신청합니다. */
  private ResultActions apply(String body) throws Exception {
    Cookie csrf = mvc.perform(get("/api/home")).andReturn().getResponse().getCookie("XSRF-TOKEN");
    return mvc.perform(
        post("/api/applications")
            .cookie(csrf)
            .header("X-XSRF-TOKEN", csrf.getValue())
            .contentType(MediaType.APPLICATION_JSON)
            .content(body));
  }

  private static String application(String token, Long itemId) {
    return """
    {"requestToken":"%s","faculty":"컴퓨터공학부","department":"웹응용소프트웨어공학과",
     "studentNo":"20231234","name":"홍길동","phone":"01012345678","itemId":%d,"consent":true}
    """
        .formatted(token, itemId);
  }

  private static Number readId(ResultActions result) throws Exception {
    String json = result.andReturn().getResponse().getContentAsString();
    return Long.valueOf(json.replaceAll(".*\"id\":(\\d+).*", "$1"));
  }
}
