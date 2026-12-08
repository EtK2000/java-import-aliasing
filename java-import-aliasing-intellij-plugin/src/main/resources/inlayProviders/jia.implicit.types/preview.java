import com.etk2000.jia.Import;

@Import(type = java.util.Date.class, as = "JDate")
class HintsDemo {

	public static void main(String[] args) {
		var date/*<# : Date #>*/ = getDate();
	}

	private static JDate getDate() {
		return new JDate();
	}
}
