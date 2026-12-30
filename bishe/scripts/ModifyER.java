import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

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

/**
 * 修改 Astah「ER图 → 系统ER图」：删除 待确认动作/通知/兴趣标签/互动 四个实体
 * 及其属性椭圆、关系名、相关连线与基数标注。其余图形保持不变。幂等可重跑。
 */
public class ModifyER {

    static final String[] REMOVE_ENTITIES = {"待确认动作", "通知", "兴趣标签", "互动"};
    static final String[] REMOVE_REL_TEXTS = {"发起", "接收", "打标", "包含"};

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

            // ---------- 收集节点 ----------
            List<INodePresentation> rects = new ArrayList<>();
            List<INodePresentation> ovals = new ArrayList<>();
            List<INodePresentation> texts = new ArrayList<>();
            List<ILinkPresentation> links = new ArrayList<>();
            for (IPresentation p : all) {
                if (p instanceof INodePresentation) {
                    INodePresentation n = (INodePresentation) p;
                    String t = n.getType();
                    if ("Rectangle".equals(t)) rects.add(n);
                    else if ("Oval".equals(t)) ovals.add(n);
                    else if ("Text".equals(t)) texts.add(n);
                } else if (p instanceof ILinkPresentation) {
                    links.add((ILinkPresentation) p);
                }
            }

            // Text -> 所属框（文本中心被 Rectangle/Oval 包含）
            HashMap<INodePresentation, INodePresentation> textFrame = new HashMap<>();
            for (INodePresentation t : texts) {
                Point2D c = center(t);
                INodePresentation best = null;
                for (INodePresentation f : rects) {
                    if (frame(f).contains(c)) { best = f; break; }
                }
                if (best == null) {
                    for (INodePresentation f : ovals) {
                        if (frame(f).contains(c)) { best = f; break; }
                    }
                }
                if (best != null) textFrame.put(t, best);
            }
            HashMap<INodePresentation, INodePresentation> frameText = new HashMap<>();
            for (java.util.Map.Entry<INodePresentation, INodePresentation> e : textFrame.entrySet()) {
                frameText.put(e.getValue(), e.getKey());
            }

            // ---------- 确定删除集 ----------
            Set<Object> delNodes = new HashSet<>();
            List<String> log = new ArrayList<>();

            for (String name : REMOVE_ENTITIES) {
                INodePresentation rect = findRectByLabel(rects, frameText, name);
                if (rect == null) {
                    log.add("未找到实体矩形: " + name + "（可能已删除）");
                    continue;
                }
                delNodes.add(rect);
                delNodes.add(frameText.get(rect));
                log.add("删除实体: " + name);

                Rectangle2D rf = frame(rect);
                // 属性椭圆：存在一条连线，一端在椭圆内、另一端在该实体矩形内
                for (INodePresentation o : ovals) {
                    if (delNodes.contains(o)) continue;
                    if (linkedToWithin(o, rect, links)) {
                        delNodes.add(o);
                        INodePresentation ot = frameText.get(o);
                        if (ot != null) delNodes.add(ot);
                        log.add("  删除属性: " + (ot == null ? "?" : ot.getLabel()));
                    }
                }
            }

            // 关系名文本
            for (INodePresentation t : texts) {
                for (String rn : REMOVE_REL_TEXTS) {
                    if (rn.equals(t.getLabel())) {
                        delNodes.add(t);
                        log.add("删除关系名: " + rn);
                    }
                }
            }

            // ---------- 连线删除判定 ----------
            Set<Object> delLinks = new HashSet<>();
            for (ILinkPresentation l : links) {
                if (delLink(l, delNodes)) delLinks.add(l);
            }
            log.add("删除连线: " + delLinks.size() + " / " + links.size());

            // ---------- 基数文本：最近连线被删则删除 ----------
            for (INodePresentation t : texts) {
                String lb = t.getLabel();
                if (lb == null || !(lb.equals("n") || lb.equals("1") || lb.equals("m"))) continue;
                if (delNodes.contains(t)) continue;
                Point2D c = center(t);
                ILinkPresentation nearest = null;
                double best = Double.MAX_VALUE;
                for (ILinkPresentation l : links) {
                    double d = distToLink(c, l);
                    if (d < best) { best = d; nearest = l; }
                }
                if (nearest != null && delLinks.contains(nearest) && best < 60) {
                    delNodes.add(t);
                    log.add("删除基数标注: " + lb + " @ " + (int) c.getX() + "," + (int) c.getY());
                }
            }

            // ---------- 获取编辑器并执行删除 ----------
            TransactionManager.beginTransaction();
            Object editor = getEditor(pa, diag);
            // 绑定目标图
            editor.getClass().getMethod("setDiagram", IDiagram.class).invoke(editor, diag);

            int nLink = 0, nNode = 0;
            for (ILinkPresentation l : links) {
                if (delLinks.contains(l)) {
                    invokeDel(editor, l);
                    nLink++;
                }
            }
            for (INodePresentation n : rects) if (delNodes.contains(n)) { invokeDel(editor, n); nNode++; }
            for (INodePresentation o : ovals) if (delNodes.contains(o)) { invokeDel(editor, o); nNode++; }
            for (INodePresentation t : texts) if (delNodes.contains(t)) { invokeDel(editor, t); nNode++; }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();

            for (String s : log) System.out.println(s);
            System.out.println("OK - 删除连线 " + nLink + " 条、图形 " + nNode + " 个");

        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    // ===== 工具方法 =====

    static INodePresentation findRectByLabel(List<INodePresentation> rects,
            HashMap<INodePresentation, INodePresentation> frameText, String label) {
        for (INodePresentation r : rects) {
            INodePresentation t = frameText.get(r);
            if (t != null && label.equals(t.getLabel())) return r;
        }
        return null;
    }

    static boolean intersects(Rectangle2D a, Rectangle2D b) {
        return a.intersects(b);
    }

    static boolean linkedToWithin(INodePresentation oval, INodePresentation rect,
            List<ILinkPresentation> links) {
        // 遍历全图连线（手绘线可能未挂到节点的 getLinks 上）
        for (ILinkPresentation l : links) {
            Point2D[] pts = l.getAllPoints();
            if (pts.length < 2) continue;
            boolean nearOval = frame(oval).contains(pts[0]) || frame(oval).contains(pts[pts.length - 1]);
            boolean nearRect = frame(rect).contains(pts[0]) || frame(rect).contains(pts[pts.length - 1]);
            if (nearOval && nearRect) return true;
        }
        return false;
    }

    static boolean delLink(ILinkPresentation l, Set<Object> delNodes) {
        try {
            INodePresentation s = l.getSource();
            INodePresentation t = l.getTarget();
            if (s != null && delNodes.contains(s)) return true;
            if (t != null && delNodes.contains(t)) return true;
        } catch (Throwable ignore) {}
        Point2D[] pts = l.getAllPoints();
        if (pts.length == 0) return false;
        Point2D p0 = pts[0], p1 = pts[pts.length - 1];
        for (Object n : delNodes) {
            if (n instanceof INodePresentation) {
                Rectangle2D f = frame((INodePresentation) n);
                if (f.contains(p0) || f.contains(p1)) return true;
            }
        }
        return false;
    }

    static double distToLink(Point2D c, ILinkPresentation l) {
        Point2D[] pts = l.getAllPoints();
        double best = Double.MAX_VALUE;
        for (int i = 0; i + 1 < pts.length; i++) {
            double d = Line2D.ptSegDist(pts[i].getX(), pts[i].getY(),
                    pts[i + 1].getX(), pts[i + 1].getY(), c.getX(), c.getY());
            if (d < best) best = d;
        }
        return best;
    }

    static Rectangle2D frame(INodePresentation n) {
        Point2D p = n.getLocation();
        return new Rectangle2D.Double(p.getX() - 3, p.getY() - 3,
                n.getWidth() + 6, n.getHeight() + 6);
    }

    static Point2D center(INodePresentation n) {
        Point2D p = n.getLocation();
        return new Point2D.Double(p.getX() + n.getWidth() / 2, p.getY() + n.getHeight() / 2);
    }

    static Object getEditor(ProjectAccessor pa, IDiagram diag) throws Exception {
        Object factory = pa.getClass().getMethod("getDiagramEditorFactory").invoke(pa);
        // 「系统ER图」是 IClassDiagram（图形工具绘制），使用类图编辑器
        return factory.getClass().getMethod("getClassDiagramEditor").invoke(factory);
    }

    static void invokeDel(Object editor, Object pres) throws Exception {
        editor.getClass().getMethod("deletePresentation", IPresentation.class)
                .invoke(editor, (IPresentation) pres);
    }
}
