package kr.ac.dongyang.loan.staff;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import kr.ac.dongyang.loan.auth.PasswordRules;
import kr.ac.dongyang.loan.global.audit.AuditAction;
import kr.ac.dongyang.loan.global.audit.AuditService;
import kr.ac.dongyang.loan.global.error.ApiException;
import kr.ac.dongyang.loan.global.security.AdminPrincipal;
import kr.ac.dongyang.loan.staff.dto.AccountRequest;
import kr.ac.dongyang.loan.staff.dto.StaffCreateRequest;
import kr.ac.dongyang.loan.staff.dto.StaffResponse;
import kr.ac.dongyang.loan.staff.dto.StaffUpdateRequest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;

/** 임원·계정 관리. 조회는 관리자 모두, 변경은 마스터만 (SecurityConfig) */
@Service
public class AdminStaffService {

  private static final String NOT_FOUND = "없는 임원입니다.";
  private static final String PHONE_PATTERN = "\\d{10,11}";

  private final StaffRepository staffs;
  private final AdminAccountRepository accounts;
  private final PasswordEncoder passwordEncoder;
  private final AuditService audit;

  public AdminStaffService(
      StaffRepository staffs,
      AdminAccountRepository accounts,
      PasswordEncoder passwordEncoder,
      AuditService audit) {
    this.staffs = staffs;
    this.accounts = accounts;
    this.passwordEncoder = passwordEncoder;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public List<StaffResponse> list(boolean includeInactive) {
    List<Staff> found =
        includeInactive ? staffs.findAllByOrderByIdAsc() : staffs.findByActiveTrueOrderByIdAsc();
    Map<Long, AdminAccount> byStaff =
        accounts.findByStaffIdIn(found.stream().map(Staff::getId).toList()).stream()
            .collect(Collectors.toMap(a -> a.getStaff().getId(), Function.identity()));
    return found.stream().map(s -> StaffResponse.of(s, byStaff.get(s.getId()))).toList();
  }

  @Transactional
  public StaffResponse create(StaffCreateRequest body, AdminPrincipal admin) {
    Staff staff =
        staffs.save(
            new Staff(body.name().strip(), blankToNull(body.position()), phone(body.phone())));
    audit.record(
        admin, AuditAction.STAFF_CREATE, "임원 #" + staff.getId() + " " + staff.getName() + " 등록");
    return StaffResponse.of(staff, null);
  }

  @Transactional
  public StaffResponse update(Long id, StaffUpdateRequest body, AdminPrincipal admin) {
    Staff staff = findActive(id);
    if (body.name() != null) {
      String name = body.name().strip();
      if (name.isEmpty() || name.length() > 20) {
        throw ApiException.badRequest("이름은 1~20자로 입력해 주세요.");
      }
      staff.rename(name);
    }
    if (body.position() != null) {
      staff.changePosition(position(body.position()));
    }
    if (body.phone() != null) {
      staff.changePhone(phone(body.phone()));
    }
    audit.record(admin, AuditAction.STAFF_UPDATE, "임원 #" + id + " " + staff.getName() + " 수정");
    return StaffResponse.of(staff, accounts.findByStaffId(id).orElse(null));
  }

  /** 비활성화하고 계정을 해제합니다. 본인이거나 마지막 남은 마스터면 409 */
  @Transactional
  public void deactivate(Long id, AdminPrincipal admin) {
    Staff staff = staffs.findById(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    if (!staff.isActive()) {
      throw ApiException.conflict("이미 비활성화된 임원입니다.");
    }
    AdminAccount account = accounts.findByStaffId(id).orElse(null);
    if (account != null) {
      if (account.getId().equals(admin.accountId())) {
        throw ApiException.conflict("본인은 비활성화할 수 없습니다.");
      }
      if (account.getRole() == Role.MASTER && accounts.lockActiveMasters().size() <= 1) {
        throw ApiException.conflict("마지막 남은 마스터는 비활성화할 수 없습니다.");
      }
      account.revoke(passwordEncoder.encode(UUID.randomUUID().toString()));
    }
    staff.deactivate();
    audit.record(admin, AuditAction.STAFF_DELETE, "임원 #" + id + " " + staff.getName() + " 비활성화");
  }

  /** 계정 발급·변경. 비밀번호를 바꾸면 그 임원의 기존 로그인이 끊깁니다. */
  @Transactional
  public StaffResponse changeAccount(Long id, AccountRequest body, AdminPrincipal admin) {
    Staff staff = findActive(id);
    AdminAccount account = accounts.findByStaffId(id).orElse(null);
    String password = body.password();
    if (password != null) {
      String violation = PasswordRules.violation(password);
      if (violation != null) {
        throw ApiException.badRequest(violation);
      }
    } else if (account == null) {
      throw ApiException.badRequest("처음 발급할 때는 비밀번호를 입력해 주세요.");
    }
    Long currentId = account == null ? null : account.getId();
    if (accounts
        .findByUsername(body.username())
        .filter(other -> !other.getId().equals(currentId))
        .isPresent()) {
      throw ApiException.conflict("다른 계정이 쓰고 있는 아이디입니다.");
    }

    if (account == null) {
      account =
          accounts.save(
              new AdminAccount(
                  staff, body.username(), passwordEncoder.encode(password), body.role()));
    } else {
      if (account.getRole() == Role.MASTER
          && body.role() != Role.MASTER
          && accounts.lockActiveMasters().size() <= 1) {
        throw ApiException.conflict("마지막 남은 마스터의 권한은 낮출 수 없습니다.");
      }
      account.changeUsername(body.username());
      account.changeRole(body.role());
      if (password != null) {
        account.changePassword(passwordEncoder.encode(password));
      }
    }
    audit.record(
        admin,
        AuditAction.STAFF_ACCOUNT,
        "임원 #"
            + id
            + " "
            + staff.getName()
            + " 계정 "
            + body.username()
            + " ("
            + body.role()
            + (password != null ? ", 비밀번호 변경" : "")
            + ")");
    return StaffResponse.of(staff, account);
  }

  private Staff findActive(Long id) {
    Staff staff = staffs.findById(id).orElseThrow(() -> ApiException.notFound(NOT_FOUND));
    if (!staff.isActive()) {
      throw ApiException.conflict("비활성화된 임원입니다.");
    }
    return staff;
  }

  /** 하이픈을 지우고 숫자 10~11자리인지 확인 */
  private static String phone(String raw) {
    String phone = raw.replace("-", "").strip();
    if (!phone.matches(PHONE_PATTERN)) {
      throw ApiException.badRequest("전화번호는 숫자 10~11자리로 입력해 주세요.");
    }
    return phone;
  }

  private static String position(JsonNode node) {
    if (node.isNull()) {
      return null;
    }
    if (!node.isString()) {
      throw ApiException.badRequest("직급은 문자열로 입력해 주세요.");
    }
    String position = blankToNull(node.asString());
    if (position != null && position.length() > 30) {
      throw ApiException.badRequest("직급은 30자 이내로 입력해 주세요.");
    }
    return position;
  }

  private static String blankToNull(String value) {
    return value == null || value.isBlank() ? null : value.strip();
  }
}
