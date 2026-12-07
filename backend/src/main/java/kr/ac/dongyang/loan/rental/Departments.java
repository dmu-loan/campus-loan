package kr.ac.dongyang.loan.rental;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 신청서에서 고르는 학부·학과 목록. 화면에 보여 주는 순서대로입니다. */
public final class Departments {

  public static final Map<String, List<String>> ALL;

  static {
    Map<String, List<String>> map = new LinkedHashMap<>();
    map.put("기계공학부", List.of("기계공학과", "기계설계공학과"));
    map.put("로봇자동화공학부", List.of("로봇소프트웨어과", "자동화공학과"));
    map.put("전기전자통신공학부", List.of("전기공학과", "정보통신공학과", "반도체전자공학과", "소방안전관리과"));
    map.put("컴퓨터공학부", List.of("웹응용소프트웨어공학과", "컴퓨터소프트웨어공학과", "인공지능소프트웨어학과"));
    map.put("생활환경공학부", List.of("건축과", "실내건축디자인과", "생명화학공학과", "바이오융합공학과", "시각디자인과", "AR·VR콘텐츠디자인과"));
    map.put("경영학부", List.of("경영학과", "세무회계학과", "유통마케팅학과", "호텔관광학과", "경영정보학과", "빅데이터경영과"));
    map.put("자유전공학과", List.of("자유전공학과"));
    ALL = Collections.unmodifiableMap(map);
  }

  private Departments() {}

  /** 목록에 있는 학부·학과 조합인지 */
  public static boolean contains(String faculty, String department) {
    List<String> departments = ALL.get(faculty);
    return departments != null && departments.contains(department);
  }
}
