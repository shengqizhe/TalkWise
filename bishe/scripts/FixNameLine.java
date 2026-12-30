import java.awt.geom.Point2D;
import java.util.List;
import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import java.awt.geom.Rectangle2D;
public class FixNameLine {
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
        // 用户矩形新框 和 真实姓名椭圆新框
        Rectangle2D userRect = new Rectangle2D.Double(390-53, 70-21, 106, 42);
        Rectangle2D nameOval = new Rectangle2D.Double(515-56, 30-20, 112, 40);
        com.change_vision.jude.api.inf.editor.TransactionManager.beginTransaction();
        Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
        Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
        editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);
        // 找游离连线（端点不在任何已知新位置附近的）
        int fixed = 0;
        for (IPresentation p : all) {
            if (!(p instanceof ILinkPresentation)) continue;
            ILinkPresentation l = (ILinkPresentation) p;
            Point2D[] pts = l.getAllPoints();
            boolean touchesUser = userRect.intersects(new Rectangle2D.Double(pts[0].getX()-2, pts[0].getY()-2, 4, 4))
                || userRect.intersects(new Rectangle2D.Double(pts[pts.length-1].getX()-2, pts[pts.length-1].getY()-2, 4, 4));
            boolean touchesName = nameOval.intersects(new Rectangle2D.Double(pts[0].getX()-2, pts[0].getY()-2, 4, 4))
                || nameOval.intersects(new Rectangle2D.Double(pts[pts.length-1].getX()-2, pts[pts.length-1].getY()-2, 4, 4));
            if (touchesUser && touchesName) {
                // 已是正确连线，跳过
                continue;
            }
            // 判断是否游离：两端点都不在已知实体/椭圆新框集合内 → 认定为目标连线
            boolean end0Known = false, end1Known = false;
            for (IPresentation q : all) {
                if (!(q instanceof INodePresentation) || q == p) continue;
                INodePresentation n = (INodePresentation) q;
                Rectangle2D f = new Rectangle2D.Double(n.getLocation().getX()-4, n.getLocation().getY()-4, n.getWidth()+8, n.getHeight()+8);
                if (f.contains(pts[0])) end0Known = true;
                if (f.contains(pts[pts.length-1])) end1Known = true;
            }
            if (!end0Known && !end1Known) {
                Point2D rc = new Point2D.Double(390, 70);
                Point2D oc = new Point2D.Double(515, 30);
                double dx = oc.getX()-rc.getX(), dy = oc.getY()-rc.getY();
                double t1 = Math.min(53/Math.abs(dx), 21/Math.abs(dy));
                double a2 = 56, b2 = 20;
                double t2 = 1/Math.sqrt((dx*dx)/(a2*a2) + (dy*dy)/(b2*b2));
                l.setAllPoints(new Point2D[]{ new Point2D.Double(rc.getX()+dx*t1, rc.getY()+dy*t1),
                                              new Point2D.Double(rc.getX()+dx*t2, rc.getY()+dy*t2)});
                System.out.println("修复游离连线 -> 真实姓名");
                fixed++;
                if (fixed >= 1) break;
            }
        }
        com.change_vision.jude.api.inf.editor.TransactionManager.endTransaction();
        pa.save();
        pa.close();
        System.out.println("OK 修复 " + fixed);
    }
}