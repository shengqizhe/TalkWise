import java.util.HashMap;
import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import java.lang.reflect.Method;
public class InspectProps {
    public static void main(String[] args) throws Exception {
        ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
        pa.open(args.length > 0 ? args[0] : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta");
        IModel project = pa.getProject();
        IPackage erPkg = null;
        for (INamedElement el : project.getOwnedElements())
            if (el instanceof IPackage && "ER图".equals(el.getName())) { erPkg = (IPackage) el; break; }
        Object[] dgs = (Object[]) erPkg.getClass().getMethod("getDiagrams").invoke(erPkg);
        IDiagram diag = (IDiagram) dgs[0];
        IPresentation[] all = (IPresentation[]) diag.getClass().getMethod("getPresentations").invoke(diag);
        for (IPresentation p : all) {
            if (p instanceof INodePresentation) {
                INodePresentation n = (INodePresentation) p;
                if ("Text".equals(n.getType()) && "用户".equals(n.getLabel())) {
                    HashMap props = n.getProperties();
                    System.out.println("=== Text(用户) properties ===");
                    for (Object k : props.keySet()) System.out.println("  " + k + " = " + props.get(k));
                    break;
                }
            }
        }
        Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
        Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
        System.out.println("=== ClassDiagramEditor create 方法 ===");
        for (Method m : editor.getClass().getMethods()) {
            if (m.getName().startsWith("create")) System.out.println("  " + m);
        }
        pa.close();
    }
}