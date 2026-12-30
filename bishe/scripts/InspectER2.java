import java.lang.reflect.Method;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 深入检查 ER 模型：实体、属性、关系 */
public class InspectER2 {
    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);

            Object[] result = (Object[]) pa.getClass()
                    .getMethod("findElements", Class.class)
                    .invoke(pa, Class.forName("com.change_vision.jude.api.inf.model.IEREntity"));
            System.out.println("=== ER 实体 (" + result.length + ") ===");
            for (Object e : result) {
                INamedElement ne = (INamedElement) e;
                String owner = (ne.getOwner() instanceof INamedElement)
                        ? ((INamedElement) ne.getOwner()).getName() : "?";
                System.out.println("  " + ne.getName() + "  (owner: " + owner + ", id=" + ne.getId() + ")");
            }

            // IEREntity 的方法（反射查看属性/关系访问器）
            Class<?> erEntityCls = Class.forName("com.change_vision.jude.api.inf.model.IEREntity");
            System.out.println("=== IEREntity 方法 ===");
            for (Method m : erEntityCls.getMethods()) {
                if (m.getDeclaringClass().getName().startsWith("com.change_vision")) {
                    System.out.println("  " + m.getName());
                }
            }

            Object[] rels = (Object[]) pa.getClass()
                    .getMethod("findElements", Class.class)
                    .invoke(pa, Class.forName("com.change_vision.jude.api.inf.model.IERRelationship"));
            System.out.println("=== ER 关系 (" + rels.length + ") ===");
            for (Object r : rels) {
                INamedElement ne = (INamedElement) r;
                System.out.println("  " + ne.getName() + " (id=" + ne.getId() + ")");
            }

            pa.close();
        } catch (Throwable e) {
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
