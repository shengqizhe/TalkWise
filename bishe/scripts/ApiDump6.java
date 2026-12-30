import java.lang.reflect.Method;
public class ApiDump6 {
    public static void main(String[] args) throws Exception {
        for (String n : new String[]{"com.change_vision.jude.api.inf.presentation.ILinkPresentation","com.change_vision.jude.api.inf.presentation.INodePresentation","com.change_vision.jude.api.inf.presentation.IPresentation"}) {
            Class<?> c = Class.forName(n);
            System.out.println("=== " + n + " ===");
            for (Method m : c.getMethods()) {
                if (m.getDeclaringClass().getName().startsWith("com.change_vision")) System.out.println("  " + m);
            }
        }
    }
}