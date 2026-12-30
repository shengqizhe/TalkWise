import java.lang.reflect.Method;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 枚举「系统ER图」上的所有图形元素 */
public class InspectER4 {
    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            IPackage erPkg = null;
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && "ER图".equals(el.getName())) {
                    erPkg = (IPackage) el;
                    break;
                }
            }
            Object[] dgs = (Object[]) erPkg.getClass().getMethod("getDiagrams").invoke(erPkg);
            IDiagram diag = (IDiagram) dgs[0];
            System.out.println("图: " + diag.getName() + "  类:" + diag.getClass().getName());

            // IDiagram 的方法
            System.out.println("=== IDiagram 方法 ===");
            for (Method m : diag.getClass().getMethods()) {
                if (m.getDeclaringClass().getName().startsWith("com.change_vision")
                        && (m.getName().startsWith("get") || m.getName().startsWith("is"))) {
                    System.out.println("  " + m.getName());
                }
            }

            // 尝试 getPresentations
            try {
                Object pres = diag.getClass().getMethod("getPresentations").invoke(diag);
                System.out.println("getPresentations -> " + pres.getClass().getName());
            } catch (Throwable t) {
                System.out.println("无 getPresentations: " + t.getMessage());
            }

            pa.close();
        } catch (Throwable e) {
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
