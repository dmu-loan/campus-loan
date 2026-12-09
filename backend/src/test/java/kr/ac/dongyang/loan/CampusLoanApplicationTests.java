package kr.ac.dongyang.loan;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.userdetails.UserDetailsService;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CampusLoanApplicationTests {

  @Autowired ApplicationContext context;

  @Test
  void contextLoads() {}

  @Test
  void Spring_기본_계정을_만들지_않는다() {
    assertThat(context.getBeanNamesForType(UserDetailsService.class)).isEmpty();
  }
}
