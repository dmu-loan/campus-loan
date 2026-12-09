package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import kr.ac.dongyang.loan.auth.MasterAccountInitializer;
import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.AdminAccountRepository;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;
import kr.ac.dongyang.loan.staff.StaffRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** 로그인, 권한, CSRF, 세션 무효화, 최초 마스터 계정을 확인합니다. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AuthApiTests {

  private static final String MASTER_USERNAME = "hanultari";
  private static final String MASTER_PASSWORD = "test-master-password";

  @Autowired MockMvc mvc;
  @Autowired AdminAccountRepository accountRepository;
  @Autowired StaffRepository staffRepository;
  @Autowired PasswordEncoder passwordEncoder;
  @Autowired EntityManager em;
  @Autowired MasterAccountInitializer masterInitializer;

  @Test
  void 서버_시작_시_최고_관리자_계정이_만들어진다() {
    AdminAccount master = accountRepository.findByUsername(MASTER_USERNAME).orElseThrow();

    assertThat(master.getRole()).isEqualTo(Role.MASTER);
    assertThat(master.getStaff()).isNull();
    assertThat(master.getPasswordHash()).startsWith("{bcrypt}");
    assertThat(passwordEncoder.matches(MASTER_PASSWORD, master.getPasswordHash())).isTrue();
  }

  @Test
  void ADMIN_USERNAME을_바꾸고_재시작하면_예전_최고_관리자_계정은_로그인할_수_없다() throws Exception {
    // 예전 ADMIN_USERNAME으로 만들어진 계정 (임원과 연결되지 않음)
    accountRepository.save(
        new AdminAccount(null, "oldmaster", passwordEncoder.encode("old-password"), Role.MASTER));

    masterInitializer.run(null);

    assertThat(accountRepository.findByUsername("oldmaster")).isEmpty();
    mvc.perform(
            withCsrf(post("/api/auth/login"), csrfCookie())
                .content(loginJson("oldmaster", "old-password")))
        .andExpect(status().isUnauthorized());
    login(MASTER_USERNAME, MASTER_PASSWORD);
  }

  @Test
  void 로그인하지_않으면_401과_CSRF_쿠키를_받는다() throws Exception {
    mvc.perform(get("/api/auth/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("로그인이 필요합니다."))
        .andExpect(cookie().exists("XSRF-TOKEN"));
    mvc.perform(get("/api/admin/loans")).andExpect(status().isUnauthorized());
  }

  @Test
  void CSRF_토큰이_없으면_로그인할_수_없다() throws Exception {
    mvc.perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginJson(MASTER_USERNAME, MASTER_PASSWORD)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").exists());
  }

  @Test
  void 로그인하면_내_정보를_받고_세션과_CSRF_토큰이_바뀐다() throws Exception {
    Cookie before = csrfCookie();
    MvcResult result =
        mvc.perform(
                withCsrf(post("/api/auth/login"), before)
                    .content(loginJson(MASTER_USERNAME, MASTER_PASSWORD)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.username").value(MASTER_USERNAME))
            .andExpect(jsonPath("$.role").value("MASTER"))
            .andExpect(jsonPath("$.staffId").isEmpty())
            .andReturn();
    Cookie after = result.getResponse().getCookie("XSRF-TOKEN");
    assertThat(after).isNotNull();
    assertThat(after.getValue()).isNotEmpty().isNotEqualTo(before.getValue());

    MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
    mvc.perform(get("/api/auth/me").session(session))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("MASTER"));
  }

  @Test
  void 비밀번호가_틀리거나_없는_아이디면_401() throws Exception {
    Cookie csrf = csrfCookie();
    mvc.perform(
            withCsrf(post("/api/auth/login"), csrf)
                .content(loginJson(MASTER_USERNAME, "wrong-password")))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("아이디 또는 비밀번호가 올바르지 않습니다."));
    mvc.perform(
            withCsrf(post("/api/auth/login"), csrf)
                .content(loginJson("nobody", "whatever-password")))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void 비밀번호를_10번_틀리면_맞는_비밀번호로도_잠시_로그인할_수_없다() throws Exception {
    createAdmin("brute1", "right-password");
    Cookie csrf = csrfCookie();
    for (int i = 0; i < 10; i++) {
      mvc.perform(
              withCsrf(post("/api/auth/login"), csrf).content(loginJson("brute1", "wrong-" + i)))
          .andExpect(status().isUnauthorized());
    }

    // 아이디 대소문자만 바꿔도 같은 계정으로 셉니다.
    mvc.perform(
            withCsrf(post("/api/auth/login"), csrf).content(loginJson("BRUTE1", "right-password")))
        .andExpect(status().isTooManyRequests())
        .andExpect(jsonPath("$.message").value("로그인 시도가 너무 많습니다. 15분 뒤 다시 시도해 주세요."));
    // 다른 아이디는 영향받지 않습니다.
    login(MASTER_USERNAME, MASTER_PASSWORD);
  }

  @Test
  void 입력값이_비었거나_JSON이_아니면_400() throws Exception {
    Cookie csrf = csrfCookie();
    mvc.perform(withCsrf(post("/api/auth/login"), csrf).content(loginJson("", "password")))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("아이디를 입력해 주세요."));
    mvc.perform(withCsrf(post("/api/auth/login"), csrf).content("{"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("요청 형식이 올바르지 않습니다."));
  }

  @Test
  void ADMIN은_관리자_API를_쓰고_임원_계정_변경은_MASTER만_할_수_있다() throws Exception {
    createAdmin("staff1", "staff-password");
    Session admin = login("staff1", "staff-password");
    Session master = login(MASTER_USERNAME, MASTER_PASSWORD);

    // 권한 검사에서 막히면 403. 통과하면 각 API의 결과(200, 입력 오류 400 등)가 나옵니다.
    mvc.perform(get("/api/admin/loans").session(admin.session())).andExpect(status().isOk());
    mvc.perform(get("/api/admin/staff").session(admin.session())).andExpect(notForbidden());
    mvc.perform(
            withCsrf(post("/api/admin/staff"), admin.csrf()).session(admin.session()).content("{}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("이 작업을 할 권한이 없습니다."));
    mvc.perform(
            withCsrf(post("/api/admin/staff"), master.csrf())
                .session(master.session())
                .content("{}"))
        .andExpect(notForbidden());
    mvc.perform(get("/api/admin/loans").session(master.session())).andExpect(status().isOk());
  }

  private static ResultMatcher notForbidden() {
    return result -> assertThat(result.getResponse().getStatus()).isNotIn(401, 403);
  }

  @Test
  void 비밀번호를_바꾸면_기존_로그인이_끊긴다() throws Exception {
    AdminAccount account = createAdmin("staff1", "staff-password");
    Session admin = login("staff1", "staff-password");
    mvc.perform(get("/api/auth/me").session(admin.session())).andExpect(status().isOk());

    account.changePassword(passwordEncoder.encode("new-password"));
    em.flush();

    mvc.perform(get("/api/auth/me").session(admin.session())).andExpect(status().isUnauthorized());
  }

  @Test
  void 권한이_바뀌면_다음_요청부터_적용된다() throws Exception {
    AdminAccount account = createAdmin("staff1", "staff-password");
    Session admin = login("staff1", "staff-password");
    em.createQuery("update AdminAccount a set a.role = :role where a.id = :id")
        .setParameter("role", Role.MASTER)
        .setParameter("id", account.getId())
        .executeUpdate();
    em.clear();

    mvc.perform(get("/api/auth/me").session(admin.session()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("MASTER"));
  }

  @Test
  void 로그아웃하면_204이고_세션이_끝난다() throws Exception {
    Session master = login(MASTER_USERNAME, MASTER_PASSWORD);

    mvc.perform(withCsrf(post("/api/auth/logout"), master.csrf()).session(master.session()))
        .andExpect(status().isNoContent());
    mvc.perform(get("/api/auth/me").session(master.session())).andExpect(status().isUnauthorized());
  }

  @Test
  void 학생_API는_로그인_없이_접근할_수_있다() throws Exception {
    mvc.perform(get("/api/home")).andExpect(status().isOk());
  }

  private AdminAccount createAdmin(String username, String password) {
    Staff staff = staffRepository.save(new Staff("담당 임원 A", null, "01012345678"));
    return accountRepository.save(
        new AdminAccount(staff, username, passwordEncoder.encode(password), Role.ADMIN));
  }

  private Cookie csrfCookie() throws Exception {
    return mvc.perform(get("/api/auth/me")).andReturn().getResponse().getCookie("XSRF-TOKEN");
  }

  private Session login(String username, String password) throws Exception {
    MvcResult result =
        mvc.perform(
                withCsrf(post("/api/auth/login"), csrfCookie())
                    .content(loginJson(username, password)))
            .andExpect(status().isOk())
            .andReturn();
    MockHttpServletResponse response = result.getResponse();
    return new Session(
        (MockHttpSession) result.getRequest().getSession(false), response.getCookie("XSRF-TOKEN"));
  }

  /** 프론트엔드처럼 XSRF-TOKEN 쿠키 값을 X-XSRF-TOKEN 헤더로 보냅니다. */
  private static MockHttpServletRequestBuilder withCsrf(
      MockHttpServletRequestBuilder request, Cookie csrf) {
    return request
        .cookie(csrf)
        .header("X-XSRF-TOKEN", csrf.getValue())
        .contentType(MediaType.APPLICATION_JSON);
  }

  private static String loginJson(String username, String password) {
    return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
  }

  private record Session(MockHttpSession session, Cookie csrf) {}
}
