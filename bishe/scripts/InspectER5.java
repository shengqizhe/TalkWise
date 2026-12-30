import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 枚举「系统ER图」所有图形：类型、文字、模型、连接 */
public class InspectER5 {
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

            IPresentation[] all = (IPresentation[]) diag.getClass().getMethod("getPresentations").invoke(diag);
            System.out.println("总数: " + all.length);

            // 先输出所有节点
            int idx = 0;
            for (IPresentation p : all) {
                String cls = p.getClass().getSimpleName();
                if (p instanceof INodePresentation) {
                    INodePresentation n = (INodePresentation) p;
                    Object model = n.getModel();
                    String modelTxt = model instanceof INamedElement ? ((INamedElement) model).getName() : String.valueOf(model);
                    System.out.println("NODE[" + idx + "] type=" + n.getType() + " label=" + n.getLabel()
                            + " model=" + modelTxt + " pos=" + n.getLocation() + " size=" + n.getWidth() + "x" + n.getHeight());
                }
                idx++;
            }
            // 再输出所有连线
            idx = 0;
            for (IPresentation p : all) {
                if (p instanceof ILinkPresentation) {
                    ILinkPresentation l = (ILinkPresentation) p;
                    String s = l.getSource() instanceof INodePresentation ? String.valueOf(((INodePresentation) l.getSource()).getLabel()) : "?";
                    String t = l.getTarget() instanceof INodePresentation ? String.valueOf(((INodePresentation) l.getTarget()).getLabel()) : "?";
                    System.out.println("LINK[" + idx + "] type=" + l.getType() + " label=" + l.getLabel()
                            + "  " + s + " -> " + t);
                }
                idx++;
            }

            pa.close();
        } catch (Throwable e) {
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
