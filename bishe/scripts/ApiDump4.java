import java.lang.reflect.Method;
public class ApiDump4 {
    public static void main(String[] args) throws Exception {
        for (String n : new String[]{"com.change_vision.jude.api.inf.model.IAssociation","com.change_vision.jude.api.inf.model.IAttribute"}) {
            Class<?> c = Class.forName(n);
            System.out.println("=== " + n + " ===");
            for (Method m : c.getDeclaredMethods()) {
                String s = m.toString();
                if (s.contains("ultip") || s.contains("Member") || s.contains("End") || s.contains("ype") || s.contains("nitial"))
                    System.out.println("  " + s);
            }
        }
    }
}