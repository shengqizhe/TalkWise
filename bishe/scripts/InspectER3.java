import java.lang.reflect.Method;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 枚举「ER图」包内的所有元素与图 */
public class InspectER3 {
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
            if (erPkg == null) {
                System.out.println("未找到「ER图」包");
                pa.close();
                return;
            }

            System.out.println("=== ER图包 ownedElements (" + erPkg.getOwnedElements().length + ") ===");
            for (INamedElement el : erPkg.getOwnedElements()) {
                System.out.println("  [" + el.getClass().getSimpleName() + "] " + el.getName());
                if (el instanceof IPackage) {
                    for (INamedElement c : ((IPackage) el).getOwnedElements()) {
                        System.out.println("      [" + c.getClass().getSimpleName() + "] " + c.getName());
                    }
                }
            }

            // 包上的图
            System.out.println("=== ER图包的 diagrams ===");
            try {
                Object[] dgs = (Object[]) erPkg.getClass().getMethod("getDiagrams").invoke(erPkg);
                for (Object d : dgs) {
                    INamedElement ne = (INamedElement) d;
                    System.out.println("  [" + ne.getClass().getSimpleName() + "] " + ne.getName());
                }
            } catch (Throwable t) {
                System.out.println("getDiagrams 失败: " + t);
            }

            // findElements 找 ER 模型
            try {
                Object[] models = (Object[]) pa.getClass().getMethod("findElements", Class.class)
                        .invoke(pa, Class.forName("com.change_vision.jude.api.inf.model.IERModel"));
                System.out.println("=== IERModel (" + models.length + ") ===");
                for (Object m : models) {
                    INamedElement ne = (INamedElement) m;
                    System.out.println("  " + ne.getName() + " (id=" + ne.getId() + ")");
                    // 枚举其 ownedElements（IERModel 可能是 IPackage）
                    if (m instanceof IPackage) {
                        for (INamedElement c : ((IPackage) m).getOwnedElements()) {
                            System.out.println("      [" + c.getClass().getSimpleName() + "] " + c.getName());
                        }
                    }
                }
            } catch (Throwable t) {
                System.out.println("IERModel 查找失败: " + t);
            }

            pa.close();
        } catch (Throwable e) {
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
