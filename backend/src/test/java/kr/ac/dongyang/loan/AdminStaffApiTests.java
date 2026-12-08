package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import kr.ac.dongyang.loan.staff.AdminAccount;
import kr.ac.dongyang.loan.staff.Role;
import kr.ac.dongyang.loan.staff.Staff;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** 관리자 임원·계정 관리 (조회는 ADMIN, 변경은 MASTER) */
class AdminStaffApiTests extends AdminApiTestSupport {

  @Test
  void ADMIN은_임원_목록을_보지만_바꿀_수는_없다() throws Exception {
    getJson("/api/admin/staff")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].name", contains("담당 임원 A")))
        .andExpect(jsonPath("$[0].position").value("복지국장"))
        .andExpect(jsonPath("$[0].username").value("staff1"))
        .andExpect(jsonPath("$[0].role").value("ADMIN"));
    postJson("/api/admin/staff", "{\"name\":\"B\",\"phone\":\"01011112222\"}")
        .andExpect(status().isForbidden());
  }

  @Test
  void 마스터는_임원을_등록하고_전화번호의_하이픈은_지운다() throws Exception {
    loginAs(MASTER_USERNAME, MASTER_PASSWORD);

    postJson("/api/admin/staff", "{\"name\":\" 담당 임원 B \",\"phone\":\"010-1111-2222\"}")
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.name").value("담당 임원 B"))
        .andExpect(jsonPath("$.phone").value("01011112222"))
        .andExpect(jsonPath("$.position").isEmpty())
        .andExpect(jsonPath("$.active").value(true))
        .andExpect(jsonPath("$.username").isEmpty());
    postJson("/api/admin/staff", "{\"name\":\"B\",\"phone\":\"0101\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("전화번호는 숫자 10~11자리로 입력해 주세요."));
    postJson("/api/admin/staff", "{\"name\":\"\",\"phone\":\"01011112222\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("이름을 입력해 주세요."));
  }

  @Test
  void 수정은_보낸_필드만_바꾸고_직급은_null로_비울_수_있다() throws Exception {
    loginAs(MASTER_USERNAME, MASTER_PASSWORD);

    patchJson("/api/admin/staff/" + staff.getId(), "{\"position\":null,\"phone\":\"01099998888\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.position").isEmpty())
        .andExpect(jsonPath("$.phone").value("01099998888"))
        .andExpect(jsonPath("$.name").value("담당 임원 A"));
    patchJson("/api/admin/staff/999999", "{}").andExpect(status().isNotFound());
  }

  @Test
  void 계정을_발급하면_로그인할_수_있고_아이디_형식과_중복을_확인한다() throws Exception {
    loginAs(MASTER_USERNAME, MASTER_PASSWORD);
    Staff b = staffRepository.save(new Staff("담당 임원 B", null, "01011112222"));
    String url = "/api/admin/staff/" + b.getId() + "/account";

    putJson(url, "{\"username\":\"staff2\",\"role\":\"ADMIN\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("처음 발급할 때는 비밀번호를 입력해 주세요."));
    putJson(url, "{\"username\":\"Staff 2\",\"password\":\"password2\",\"role\":\"ADMIN\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("아이디는 영문 소문자·숫자 4~20자로 입력해 주세요."));
    putJson(url, "{\"username\":\"staff2\",\"password\":\"short\",\"role\":\"ADMIN\"}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("비밀번호는 8자 이상이어야 합니다."));
    putJson(url, "{\"username\":\"staff1\",\"password\":\"password2\",\"role\":\"ADMIN\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("다른 계정이 쓰고 있는 아이디입니다."));
    putJson(url, "{\"username\":\"staff2\",\"password\":\"password2\",\"role\":\"MASTER\"}")
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.username").value("staff2"))
        .andExpect(jsonPath("$.role").value("MASTER"));

    loginAs("staff2", "password2");
    getJson("/api/auth/me").andExpect(jsonPath("$.username").value("staff2"));
  }

  @Test
  void 비밀번호를_바꾸면_세션_키가_바뀌고_비우면_그대로다() throws Exception {
    loginAs(MASTER_USERNAME, MASTER_PASSWORD);
    String url = "/api/admin/staff/" + staff.getId() + "/account";
    String before = account.getSessionKey();

    putJson(url, "{\"username\":\"staff1\",\"password\":null,\"role\":\"ADMIN\"}")
        .andExpect(status().isOk());
    flushAndClear();
    assertThat(accountRepository.findByUsername("staff1").orElseThrow().getSessionKey())
        .isEqualTo(before);

    putJson(url, "{\"username\":\"staff1\",\"password\":\"new-password\",\"role\":\"ADMIN\"}")
        .andExpect(status().isOk());
    flushAndClear();
    assertThat(accountRepository.findByUsername("staff1").orElseThrow().getSessionKey())
        .isNotEqualTo(before);
  }

  @Test
  void 비활성화하면_로그인할_수_없고_아이디는_다시_쓸_수_있다() throws Exception {
    loginAs(MASTER_USERNAME, MASTER_PASSWORD);

    delete("/api/admin/staff/" + staff.getId()).andExpect(status().isNoContent());
    delete("/api/admin/staff/" + staff.getId())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("이미 비활성화된 임원입니다."));
    patchJson("/api/admin/staff/" + staff.getId(), "{\"name\":\"x\"}")
        .andExpect(status().isConflict());

    getJson("/api/admin/staff").andExpect(jsonPath("$.length()").value(0));
    getJson("/api/admin/staff?includeInactive=true")
        .andExpect(jsonPath("$[0].active").value(false))
        .andExpect(jsonPath("$[0].username").isEmpty());
    assertLoginFails("staff1", "staff-password");

    Staff b = staffRepository.save(new Staff("담당 임원 B", null, "01011112222"));
    putJson(
            "/api/admin/staff/" + b.getId() + "/account",
            "{\"username\":\"staff1\",\"password\":\"password2\",\"role\":\"ADMIN\"}")
        .andExpect(status().isOk());
  }

  @Test
  void 본인이나_마지막_남은_마스터는_비활성화하거나_권한을_낮출_수_없다() throws Exception {
    Staff boss = staffRepository.save(new Staff("회장", null, "01033334444"));
    accountRepository.save(
        new AdminAccount(boss, "boss", passwordEncoder.encode("boss-password"), Role.MASTER));
    // 최고 관리자 계정을 ADMIN으로 바꿔 boss가 유일한 마스터가 되게 함
    em.createQuery("update AdminAccount a set a.role = :role where a.username = :username")
        .setParameter("role", Role.ADMIN)
        .setParameter("username", MASTER_USERNAME)
        .executeUpdate();
    em.clear();
    loginAs("boss", "boss-password");

    delete("/api/admin/staff/" + boss.getId())
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("본인은 비활성화할 수 없습니다."));
    putJson(
            "/api/admin/staff/" + boss.getId() + "/account",
            "{\"username\":\"boss\",\"role\":\"ADMIN\"}")
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.message").value("마지막 남은 마스터의 권한은 낮출 수 없습니다."));
  }

  private void assertLoginFails(String username, String password) throws Exception {
    var csrf =
        mvc.perform(MockMvcRequestBuilders.get("/api/auth/me"))
            .andReturn()
            .getResponse()
            .getCookie("XSRF-TOKEN");
    mvc.perform(
            MockMvcRequestBuilders.post("/api/auth/login")
                .cookie(csrf)
                .header("X-XSRF-TOKEN", csrf.getValue())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password)))
        .andExpect(status().isUnauthorized());
  }
}
