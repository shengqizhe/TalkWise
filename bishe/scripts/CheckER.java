import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
public class CheckER {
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
        java.util.List<ILinkPresentation> links = new java.util.ArrayList<>();
        java.util.List<INodePresentation> texts = new java.util.ArrayList<>();
        for (IPresentation p : all) {
            if (p instanceof ILinkPresentation) links.add((ILinkPresentation) p);
            else if (p instanceof INodePresentation) {
                INodePresentation n = (INodePresentation) p;
                String lb = n.getLabel();
                if ("Text".equals(n.getType()) && lb != null && (lb.equals("1") || lb.equals("n") || lb.equals("m"))) texts.add(n);
            }
        }
        for (INodePresentation t : texts) {
            Point2D c = new Point2D.Double(t.getLocation().getX() + t.getWidth()/2, t.getLocation().getY() + t.getHeight()/2);
            double best = Double.MAX_VALUE;
            for (ILinkPresentation l : links) {
                Point2D[] pts = l.getAllPoints();
                for (int i = 0; i + 1 < pts.length; i++) {
                    double d = Line2D.ptSegDist(pts[i].getX(), pts[i].getY(), pts[i+1].getX(), pts[i+1].getY(), c.getX(), c.getY());
                    if (d < best) best = d;
                }
            }
            System.out.println(t.getLabel() + " @ " + (int)c.getX() + "," + (int)c.getY() + "  最近连线=" + (int)best);
        }
        pa.close();
    }
}