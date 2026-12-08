import com.etk2000.jia.Import;

import java.util.List;

@Import(type = java.util.Date.class, as = "JDate")
class HintsDemo {

  void demo(List<JDate> dates) {
    dates.stream()/*<# Stream<Date> #>*/
        .findFirst()/*<# Optional<Date> #>*/
        .orElseThrow();
  }
}