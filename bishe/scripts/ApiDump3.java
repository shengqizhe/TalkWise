import java.lang.reflect.Method;
public class ApiDump3 {
    public static void main(String[] args) throws Exception {
        String[] names = {"com.change_vision.jude.api.inf.editor.UseCaseModelEditor","com.change_vision.jude.api.inf.editor.ModelEditorFactory"};
        for (String n : names) {
            Class<?> c = Class.forName(n);
            System.out.println("=== " + n + " ===");
            for (Method m : c.getDeclaredMethods()) System.out.println(m);
        }
    }
}