import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.List;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 清理游离的基数标注（1/n/m 文本附近没有任何连线） */
public class FixER2 {
    public static void main(String[] args) throws Exception {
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
            IPresentation[] all = (IPresentation[]) diag.getClass()
                    .getMethod("getPresentations").invoke(diag);

            List<ILinkPresentation> links = new ArrayList<>();
            List<INodePresentation> texts = new ArrayList<>();
            for (IPresentation p : all) {
                if (p instanceof ILinkPresentation) links.add((ILinkPresentation) p);
                else if (p instanceof INodePresentation) {
                    INodePresentation n = (INodePresentation) p;
                    String lb = n.getLabel();
                    if ("Text".equals(n.getType()) && lb != null
                            && (lb.equals("1") || lb.equals("n") || lb.equals("m"))) {
                        texts.add(n);
                    }
                }
            }

            TransactionManager.beginTransaction();
            Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
            Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
            editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);

            int deleted = 0;
            for (INodePresentation t : texts) {
                Point2D c = new Point2D.Double(
                        t.getLocation().getX() + t.getWidth() / 2,
                        t.getLocation().getY() + t.getHeight() / 2);
                double best = Double.MAX_VALUE;
                for (ILinkPresentation l : links) {
                    Point2D[] pts = l.getAllPoints();
                    for (int i = 0; i + 1 < pts.length; i++) {
                        double d = Line2D.ptSegDist(pts[i].getX(), pts[i].getY(),
                                pts[i + 1].getX(), pts[i + 1].getY(), c.getX(), c.getY());
                        if (d < best) best = d;
                    }
                }
                if (best > 40) {
                    editor.getClass().getMethod("deletePresentation", IPresentation.class)
                            .invoke(editor, t);
                    System.out.println("删除游离标注: " + t.getLabel() + " @ "
                            + (int) c.getX() + "," + (int) c.getY() + "  最近连线距离=" + (int) best);
                    deleted++;
                }
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 删除游离标注 " + deleted + " 个");
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
