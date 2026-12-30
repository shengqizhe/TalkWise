import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.*;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
public class ApiDump9 {
    public static void main(String[] args) throws Exception {
        ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
        pa.open(args.length > 0 ? args[0] : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta");
        IModel project = pa.getProject();
        for (INamedElement el : project.getOwnedElements()) {
            if (el instanceof IPackage && "ER图".equals(el.getName())) {
                Object[] dgs = (Object[]) ((IPackage) el).getClass().getMethod("getDiagrams").invoke(el);
                IDiagram d = (IDiagram) dgs[0];
                System.out.println("class=" + d.getClass().getName());
                Class<?>[] ifs = d.getClass().getInterfaces();
                for (Class<?> i : ifs) System.out.println("  implements " + i.getName());
                Class<?> sup = d.getClass().getSuperclass();
                while (sup != null) {
                    System.out.println("  extends " + sup.getName());
                    for (Class<?> i : sup.getInterfaces()) System.out.println("    implements " + i.getName());
                    sup = sup.getSuperclass();
                }
            }
        }
        pa.close();
    }
}