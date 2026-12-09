package kr.ac.dongyang.loan;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// 관리자 로그인은 AuthService가 직접 처리합니다. Spring 기본 계정(user)과 임의 비밀번호 로그를 만들지 않습니다.
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class CampusLoanApplication {

  // 업무 시각(신청·승인·반납 기한)은 서버 위치와 상관없이 서울 시간으로 기록합니다.
  static {
    TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
  }

  public static void main(String[] args) {
    SpringApplication.run(CampusLoanApplication.class, args);
  }
}
