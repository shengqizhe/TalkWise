import java.util.List;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 检查工程结构：列出所有顶层元素与 ER 相关内容 */
public class InspectER {
    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            System.out.println("=== 顶层元素（两层） ===");
            for (INamedElement el : project.getOwnedElements()) {
                System.out.println("  [" + el.getClass().getSimpleName() + "] " + el.getName());
                if (el instanceof IPackage) {
                    for (INamedElement child : ((IPackage) el).getOwnedElements()) {
                        String extra = "";
                        if (child instanceof INamedElement) {
                            extra = child.getName();
                        }
                        System.out.println("      [" + child.getClass().getSimpleName() + "] " + extra);
                    }
                }
            }

            // 用 findElements 找 ER 实体
            try {
                Class<?> erEntityCls = Class.forName("com.change_vision.jude.api.inf.model.IEREntity");
                List<?> list = (List<?>) pa.getClass().getMethod("findElements", Class.class).invoke(pa, erEntityCls);
                System.out.println("=== ER 实体 (" + list.size() + ") ===");
                for (Object e : list) {
                    INamedElement ne = (INamedElement) e;
                    String owner = (ne.getOwner() instanceof INamedElement)
                            ? ((INamedElement) ne.getOwner()).getName() : "?";
                    System.out.println("  " + ne.getName() + "  (owner: " + owner + ")");
                }
            } catch (Throwable t) {
                System.out.println("findElements/IEREntity 不可用: " + t);
            }

            pa.close();
        } catch (Throwable e) {
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
