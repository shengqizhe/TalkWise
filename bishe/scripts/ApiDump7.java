import java.lang.reflect.Method;
import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
public class ApiDump7 {
    public static void main(String[] args) throws Exception {
        ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
        Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
        System.out.println("=== DiagramEditorFactory(" + factory.getClass().getName() + ") 方法 ===");
        for (Method m : factory.getClass().getMethods()) {
            if (m.getDeclaringClass().getName().startsWith("com.change_vision")) System.out.println("  " + m);
        }
    }
}