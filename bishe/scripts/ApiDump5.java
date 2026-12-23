import java.lang.reflect.Method;
public class ApiDump5 {
    public static void main(String[] args) throws Exception {
        Class<?> c = Class.forName("com.change_vision.jude.api.inf.model.IInclude");
        for (Method m : c.getDeclaredMethods()) System.out.println(m);
    }
}