package kr.ac.dongyang.loan.global.setting;

import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** app_setting 키-값 읽기·쓰기 */
@Service
public class AppSettingService {

  private final AppSettingRepository settings;

  public AppSettingService(AppSettingRepository settings) {
    this.settings = settings;
  }

  @Transactional(readOnly = true)
  public Optional<String> get(String key) {
    return settings.findById(key).map(AppSetting::getValue);
  }

  /** 값이 없으면 false */
  @Transactional(readOnly = true)
  public boolean getBoolean(String key) {
    return get(key).map(Boolean::parseBoolean).orElse(false);
  }

  /** 있으면 바꾸고 없으면 만듭니다. */
  @Transactional
  public void put(String key, String value) {
    settings
        .findById(key)
        .ifPresentOrElse(
            setting -> setting.changeValue(value), () -> settings.save(new AppSetting(key, value)));
  }
}
