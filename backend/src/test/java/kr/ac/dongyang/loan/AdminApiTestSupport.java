package kr.ac.dongyang.loan;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.transaction.annotation.Transactional;

/**
 * 관리자 API 테스트 공통 준비.
 *
 * <p>임원 "담당 임원 A"(ADMIN 계정 staff1)로 실제 로그인 API를 거쳐 로그인하고, 프론트엔드처럼 CSRF 쿠키 값을 헤더에 담아 요청합니다.
 */
@Import({TestcontainersConfiguration.class, MutableClock.Config.class})
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
public abstract class AdminApiTestSupport {

  protected static final String MASTER_USERNAME = "hanultari";
  protected static final String MASTER_PASSWORD = "test-master-password";

  @Autowired protected MockMvc mvc;
  @Autowired protected MutableClock clock;
  @Autowired protected EntityManager em;
  @Autowired protected PasswordEncoder passwordEncoder;
  @Autowired protected StaffRepository staffRepository;
  @Autowired protected AdminAccountRepository accountRepository;

  /** 로그인한 임원 */
  protected Staff staff;

  protected AdminAccount account;

  private Session session;

  @BeforeEach
  void loginAsStaff() throws Exception {
    staff = staffRepository.save(new Staff("담당 임원 A", "복지국장", "01012345678"));
    account =
        accountRepository.save(
            new AdminAccount(
                staff, "staff1", passwordEncoder.encode("staff-password"), Role.ADMIN));
    session = login("staff1", "staff-password");
  }

  /** 다른 계정으로 바꿔 로그인합니다. */
  protected void loginAs(String username, String password) throws Exception {
    session = login(username, password);
  }

  protected ResultActions getJson(String url) throws Exception {
    return mvc.perform(MockMvcRequestBuilders.get(url).session(session.session()));
  }

  protected ResultActions postJson(String url, String json) throws Exception {
    return mvc.perform(json(MockMvcRequestBuilders.post(url), json));
  }

  protected ResultActions putJson(String url, String json) throws Exception {
    return mvc.perform(json(MockMvcRequestBuilders.put(url), json));
  }

  protected ResultActions patchJson(String url, String json) throws Exception {
    return mvc.perform(json(MockMvcRequestBuilders.patch(url), json));
  }

  protected ResultActions delete(String url) throws Exception {
    return mvc.perform(withCsrf(MockMvcRequestBuilders.delete(url)));
  }

  /** 세션과 CSRF 헤더를 붙입니다 (multipart 등 직접 만든 요청에도 씀). */
  protected <T extends AbstractMockHttpServletRequestBuilder<T>> T withCsrf(T request) {
    request
        .session(session.session())
        .cookie(session.csrf())
        .header("X-XSRF-TOKEN", session.csrf().getValue());
    return request;
  }

  private MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String json) {
    return withCsrf(request).contentType(MediaType.APPLICATION_JSON).content(json);
  }

  /** DB에 쓴 내용을 반영하고 영속성 컨텍스트를 비워, 다음 조회가 DB에서 다시 읽게 합니다. */
  protected void flushAndClear() {
    em.flush();
    em.clear();
  }

  private Session login(String username, String password) throws Exception {
    Cookie csrf =
        mvc.perform(MockMvcRequestBuilders.get("/api/auth/me"))
            .andReturn()
            .getResponse()
            .getCookie("XSRF-TOKEN");
    MvcResult result =
        mvc.perform(
                MockMvcRequestBuilders.post("/api/auth/login")
                    .cookie(csrf)
                    .header("X-XSRF-TOKEN", csrf.getValue())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(
                        "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
            .andExpect(status().isOk())
            .andReturn();
    return new Session(
        (MockHttpSession) result.getRequest().getSession(false),
        result.getResponse().getCookie("XSRF-TOKEN"));
  }

  private record Session(MockHttpSession session, Cookie csrf) {}
}
