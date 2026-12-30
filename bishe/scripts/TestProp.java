import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
public class TestProp {
    public static void main(String[] args) throws Exception {
        ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
        pa.open(args[0]);
        IModel project = pa.getProject();
        IPackage erPkg = null;
        for (INamedElement el : project.getOwnedElements())
            if (el instanceof IPackage && "ER图".equals(el.getName())) { erPkg = (IPackage) el; break; }
        Object[] dgs = (Object[]) erPkg.getClass().getMethod("getDiagrams").invoke(erPkg);
        IDiagram diag = (IDiagram) dgs[0];
        IPresentation[] all = (IPresentation[]) diag.getClass().getMethod("getPresentations").invoke(diag);
        INodePresentation target = null;
        for (IPresentation p : all) {
            if (p instanceof INodePresentation) {
                INodePresentation n = (INodePresentation) p;
                if ("Text".equals(n.getType()) && "评价".equals(n.getLabel())) { target = n; break; }
            }
        }
        com.change_vision.jude.api.inf.editor.TransactionManager.beginTransaction();
        Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
        Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
        editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);
        String[][] tries = {
            {"font.size", "18"},
            {"fontSize", "18"},
            {"font.size", "16"},
        };
        for (String[] t : tries) {
            try {
                target.setProperty(t[0], t[1]);
                System.out.println("OK: " + t[0] + "=" + t[1] + " -> 现在=" + target.getProperty("font.size"));
                com.change_vision.jude.api.inf.editor.TransactionManager.abortTransaction();
                pa.close();
                return;
            } catch (Throwable e) {
                System.out.println("FAIL: " + t[0] + "=" + t[1] + " : " + e.getMessage());
            }
        }
        com.change_vision.jude.api.inf.editor.TransactionManager.abortTransaction();
        pa.close();
    }
}