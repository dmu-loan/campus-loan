package kr.ac.dongyang.loan.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import kr.ac.dongyang.loan.global.error.ApiException;
import org.springframework.stereotype.Component;

/**
 * 아이디별 로그인 실패를 세어, 짧은 시간에 여러 번 틀리면 잠시 로그인을 막습니다 (비밀번호 대입 방지).
 *
 * <p>IP별 제한은 Nginx(limit_req)가 맡고, 여기서는 여러 IP로 나눠 시도하는 경우를 막습니다. 잠긴 동안에는 비밀번호가 맞아도 막아야 대입을 이어갈 수
 * 없습니다. 서버를 다시 시작하면 기록이 사라집니다.
 */
@Component
public class LoginAttemptLimiter {

  static final int MAX_FAILURES = 10;
  static final Duration WINDOW = Duration.ofMinutes(15);
  static final Duration LOCK = Duration.ofMinutes(15);
  static final String LOCKED = "로그인 시도가 너무 많습니다. 15분 뒤 다시 시도해 주세요.";

  /** 없는 아이디로 기록을 쌓아 메모리를 채우지 못하게, 이 수를 넘으면 지난 기록을 지웁니다. */
  private static final int CLEANUP_THRESHOLD = 10_000;

  private final Clock clock;
  private final Map<String, Attempt> attempts = new ConcurrentHashMap<>();

  public LoginAttemptLimiter(Clock clock) {
    this.clock = clock;
  }

  /** 잠긴 아이디면 429 */
  public void checkAllowed(String username) {
    Attempt attempt = attempts.get(key(username));
    if (attempt != null && attempt.lockedAt(clock.instant())) {
      throw ApiException.tooManyRequests(LOCKED);
    }
  }

  public void recordFailure(String username) {
    Instant now = clock.instant();
    if (attempts.size() >= CLEANUP_THRESHOLD) {
      attempts.values().removeIf(a -> a.expiredAt(now));
    }
    attempts.compute(key(username), (k, old) -> next(old, now));
  }

  public void recordSuccess(String username) {
    attempts.remove(key(username));
  }

  private static Attempt next(Attempt old, Instant now) {
    if (old == null || old.expiredAt(now)) {
      return new Attempt(1, now, null);
    }
    int failures = old.failures() + 1;
    Instant lockedUntil = failures >= MAX_FAILURES ? now.plus(LOCK) : old.lockedUntil();
    return new Attempt(failures, old.firstFailureAt(), lockedUntil);
  }

  /** 아이디는 DB에서 대소문자를 구분하지 않으므로 같은 계정이 한 기록을 쓰게 맞춥니다. */
  private static String key(String username) {
    return username.strip().toLowerCase(Locale.ROOT);
  }

  private record Attempt(int failures, Instant firstFailureAt, Instant lockedUntil) {

    boolean lockedAt(Instant now) {
      return lockedUntil != null && now.isBefore(lockedUntil);
    }

    /** 잠금이 풀렸거나, 잠기지 않은 채 실패 집계 기간이 지났으면 새로 셉니다. */
    boolean expiredAt(Instant now) {
      if (lockedUntil != null) {
        return !now.isBefore(lockedUntil);
      }
      return !now.isBefore(firstFailureAt.plus(WINDOW));
    }
  }
}
