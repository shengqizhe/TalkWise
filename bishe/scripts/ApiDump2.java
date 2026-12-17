import java.lang.reflect.Method;
public class ApiDump2 {
    public static void main(String[] args) throws Exception {
        Class<?> c = Class.forName("com.change_vision.jude.api.inf.editor.BasicModelEditor");
        for (Method m : c.getDeclaredMethods()) System.out.println(m);
        Class<?> u = Class.forName("com.change_vision.jude.api.inf.editor.UseCaseDiagramEditor");
        System.out.println("=== UseCaseDiagramEditor own methods ===");
        for (Method m : u.getDeclaredMethods()) System.out.println(m);
        System.out.println("=== BasicDiagramEditor own methods ===");
        Class<?> b = Class.forName("com.change_vision.jude.api.inf.editor.BasicDiagramEditor");
        for (Method m : b.getDeclaredMethods()) System.out.println(m);
    }
}