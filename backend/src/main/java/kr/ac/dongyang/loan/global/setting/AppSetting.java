package kr.ac.dongyang.loan.global.setting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.UpdateTimestamp;

/** 키-값 형태의 앱 설정. 쓰는 키: duty_sheet_id, use_holidays */
@Entity
@Table(name = "app_setting")
public class AppSetting {

  public static final String DUTY_SHEET_ID = "duty_sheet_id";
  public static final String USE_HOLIDAYS = "use_holidays";

  @Id
  @Column(name = "setting_key", length = 64)
  private String key;

  @Column(name = "setting_value", nullable = false)
  private String value;

  @UpdateTimestamp
  @Column(name = "updated_at", nullable = false)
  private LocalDateTime updatedAt;

  protected AppSetting() {}

  public AppSetting(String key, String value) {
    this.key = key;
    this.value = value;
  }

  public void changeValue(String value) {
    this.value = value;
  }

  public String getKey() {
    return key;
  }

  public String getValue() {
    return value;
  }

  public LocalDateTime getUpdatedAt() {
    return updatedAt;
  }
}
