package kr.ac.dongyang.loan.staff;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface StaffRepository extends JpaRepository<Staff, Long> {

  /** 활동 중인 임원 (승인 화면의 담당자 선택, 당직자 이름 매칭) */
  List<Staff> findByActiveTrueOrderByIdAsc();

  List<Staff> findAllByOrderByIdAsc();
}
