import java.lang.reflect.Method;
import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
public class ApiDump8 {
    public static void main(String[] args) throws Exception {
        ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
        Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
        System.out.println("=== " + factory.getClass().getName() + " 全部方法 ===");
        for (Method m : factory.getClass().getMethods()) System.out.println("  " + m);
    }
}