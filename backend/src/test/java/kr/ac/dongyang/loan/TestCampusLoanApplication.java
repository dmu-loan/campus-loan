package kr.ac.dongyang.loan;

import org.springframework.boot.SpringApplication;

public class TestCampusLoanApplication {

  public static void main(String[] args) {
    SpringApplication.from(CampusLoanApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
