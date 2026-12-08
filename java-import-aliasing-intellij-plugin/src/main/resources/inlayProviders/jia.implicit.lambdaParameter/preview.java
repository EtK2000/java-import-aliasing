import com.etk2000.jia.Import;

import java.util.List;

@Import(type = java.util.Date.class, as = "JDate")
class HintsDemo {

  void hintsDemo(List<JDate> list, JDate date) {
    List<JDate> filteredList = list.stream()
	  .filter(/*<# Date #>*/el -> el.after(date))
	  .toList();
  }
}