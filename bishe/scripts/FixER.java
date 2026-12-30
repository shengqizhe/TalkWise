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
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 清理残留的空菱形轮廓（已删实体的关系菱形边框） */
public class FixER {

    // 被删关系名文本的中心点（菱形所在位置）
    static final Point2D[] DEAD_REL_CENTERS = {
        new Point2D.Double(355, 134),   // 发起
        new Point2D.Double(430, 429),   // 打标
        new Point2D.Double(875, 534),   // 包含
        new Point2D.Double(760, 134),   // 接收
    };
    // 被删关系名文本的中心点（菱形所在位置）与保留实体中心 → 残段走廊
    static final Point2D[][] DEAD_CORRIDORS = {
        { new Point2D.Double(355, 134), new Point2D.Double(560, 135) },  // 发起 → 用户
        { new Point2D.Double(760, 134), new Point2D.Double(560, 135) },  // 接收 → 用户
        { new Point2D.Double(430, 429), new Point2D.Double(560, 140) },  // 打标 → 用户
        { new Point2D.Double(875, 534), new Point2D.Double(800, 360) },  // 包含 → 讲座
    };
    static final double BOX_W = 85;   // 菱形半宽
    static final double BOX_H = 60;   // 菱形半高
    static final double CORRIDOR_T = 60; // 走廊宽度阈值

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

            TransactionManager.beginTransaction();
            Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
            Object editor = factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
            editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);

            int deleted = 0;
            // 循环多轮：每轮删除后重新获取图形列表
            for (int round = 0; round < 10; round++) {
                all = (IPresentation[]) diag.getClass().getMethod("getPresentations").invoke(diag);
                List<IPresentation> toDelete = new ArrayList<>();
                for (IPresentation p : all) {
                    if (!(p instanceof ILinkPresentation)) continue;
                    ILinkPresentation l = (ILinkPresentation) p;
                    Point2D[] pts = l.getAllPoints();
                    if (pts.length < 2) continue;

                    // 判定1：菱形轮廓（所有顶点都在被删关系中心附近）
                    boolean hit = false;
                    for (Point2D c : DEAD_REL_CENTERS) {
                        boolean allIn = true;
                        for (Point2D pt : pts) {
                            if (Math.abs(pt.getX() - c.getX()) > BOX_W
                                    || Math.abs(pt.getY() - c.getY()) > BOX_H) {
                                allIn = false;
                                break;
                            }
                        }
                        if (allIn) { hit = true; break; }
                    }

                    // 判定2：残段走廊（两端点都在 菱形中心→保留实体中心 的连线附近）
                    if (!hit) {
                        for (Point2D[] cor : DEAD_CORRIDORS) {
                            boolean both = true;
                            for (Point2D pt : pts) {
                                if (distToSeg(pt, cor[0], cor[1]) > CORRIDOR_T) { both = false; break; }
                            }
                            if (both) { hit = true; break; }
                        }
                    }

                    if (hit) toDelete.add(p);
                }
                if (toDelete.isEmpty()) break;
                for (IPresentation p : toDelete) {
                    editor.getClass().getMethod("deletePresentation", IPresentation.class).invoke(editor, p);
                    deleted++;
                }
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 删除残留菱形线段 " + deleted + " 条");

        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static double distToSeg(Point2D p, Point2D a, Point2D b) {
        return java.awt.geom.Line2D.ptSegDist(a.getX(), a.getY(), b.getX(), b.getY(),
                p.getX(), p.getY());
    }
}
