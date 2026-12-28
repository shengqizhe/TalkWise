import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;
import JP.co.esm.caddies.golf.geom2D.Pnt2d;
import JP.co.esm.caddies.golf.model.EntityStore;
import JP.co.esm.caddies.jomt.jmodel.LinePresentation;
import JP.co.esm.caddies.jomt.jmodel.PresentationUtil;
import JP.co.esm.caddies.uml.Foundation.Core.UDiagram;
import JP.co.esm.caddies.uml.SimpleUML.SimpleDiagram;

/**
 * 在 bishe.asta 的「功能结构图」包中生成系统功能结构图（功能层次图）。
 *
 * 结构仿照论文示例：根节点在上，第二层为三大功能模块，第三层为竖向功能叶子节点。
 *   高校讲座管理系统
 *   ├─ 用户管理：用户信息管理 / 讲师信息管理 / 角色权限管理 / 消息通知管理 / 个人资料管理
 *   ├─ 讲座管理：讲座发布管理 / 讲座审核管理 / 报名预约管理 / 现场签到管理 / 评价反馈管理 / 讲座分类管理
 *   └─ AI 助手：智能对话问答 / 统计数据查询 / 宣传文案生成 / 评价分析总结
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenFunctionStructure.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenFunctionStructure ../bishe.asta
 */
public class GenFunctionStructure {

    static final String PKG_NAME = "功能结构图";
    static final String DIAGRAM_NAME = "系统功能结构图";
    static final String ROOT_NAME = "高校讲座管理系统";

    static final String[] MODULE_NAMES = {"用户管理", "讲座管理", "AI 助手"};
    static final String[][] LEAF_NAMES = {
            {"用户信息管理", "讲师信息管理", "角色权限管理", "消息通知管理", "个人资料管理"},
            {"讲座发布管理", "讲座审核管理", "报名预约管理", "现场签到管理", "评价反馈管理", "讲座分类管理"},
            {"智能对话问答", "统计数据查询", "宣传文案生成", "评价分析总结"}
    };

    static final double LEAF_W = 36, LEAF_H = 108, LEAF_PITCH = 48, LEAF_TOP = 210;
    static final double MARGIN_X = 60;
    static final double MODULE_Y = 118, MODULE_H = 38;
    static final double ROOT_Y = 20, ROOT_H = 40, ROOT_W = 300;

    static class Box {
        double x, y, w, h;
        String label;
        Box(double x, double y, double w, double h, String label) {
            this.x = x; this.y = y; this.w = w; this.h = h; this.label = label;
        }
        double cx() { return x + w / 2; }
        double cy() { return y + h / 2; }
        double bottom() { return y + h; }
    }

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            ClassDiagramEditor de = pa.getDiagramEditorFactory().getClassDiagramEditor();

            IPackage pkg = null;
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    pkg = (IPackage) el;
                    break;
                }
            }
            if (pkg == null) {
                pkg = me.createPackage(project, PKG_NAME);
            }

            // 幂等：删除包内旧的同名图后重建
            for (IDiagram old : pkg.getDiagrams()) {
                if (DIAGRAM_NAME.equals(old.getName())) {
                    de.delete(old);
                }
            }

            IDiagram diagram = de.createClassDiagram(pkg, DIAGRAM_NAME);
            de.setDiagram(diagram);

            // 1. 计算各层节点坐标
            int totalLeaves = 0;
            for (String[] arr : LEAF_NAMES) totalLeaves += arr.length;
            double totalWidth = MARGIN_X * 2 + (totalLeaves - 1) * LEAF_PITCH + LEAF_W;
            double canvasCenter = totalWidth / 2.0;

            Box root = new Box(canvasCenter - ROOT_W / 2, ROOT_Y, ROOT_W, ROOT_H, ROOT_NAME);
            List<Box> modules = new ArrayList<Box>();
            List<List<Box>> leafGroups = new ArrayList<List<Box>>();

            int leafIndex = 0;
            for (int g = 0; g < MODULE_NAMES.length; g++) {
                String[] names = LEAF_NAMES[g];
                List<Box> leaves = new ArrayList<Box>();
                int startIdx = leafIndex;
                for (int i = 0; i < names.length; i++, leafIndex++) {
                    double lx = MARGIN_X + leafIndex * LEAF_PITCH;
                    leaves.add(new Box(lx, LEAF_TOP, LEAF_W, LEAF_H, names[i]));
                }
                leafGroups.add(leaves);
                double firstCx = leaves.get(0).cx();
                double lastCx = leaves.get(leaves.size() - 1).cx();
                double groupCenter = (firstCx + lastCx) / 2.0;
                double moduleW = (g == 2) ? 110 : 120;
                modules.add(new Box(groupCenter - moduleW / 2, MODULE_Y, moduleW, MODULE_H, MODULE_NAMES[g]));
            }

            // 2. 框与文字
            drawBoxWithText(de, root, false);
            for (int g = 0; g < modules.size(); g++) {
                drawBoxWithText(de, modules.get(g), false);
                for (Box leaf : leafGroups.get(g)) {
                    drawBoxWithText(de, leaf, true);
                }
            }

            // 3. 树形连接线
            double rootJoinerY = 92;
            double leafJoinerY = 188;
            line(diagram, root.cx(), root.bottom(), root.cx(), rootJoinerY);
            line(diagram, modules.get(0).cx(), rootJoinerY, modules.get(modules.size() - 1).cx(), rootJoinerY);
            for (Box m : modules) {
                line(diagram, m.cx(), rootJoinerY, m.cx(), m.y);
            }
            for (int g = 0; g < modules.size(); g++) {
                Box m = modules.get(g);
                List<Box> leaves = leafGroups.get(g);
                line(diagram, m.cx(), m.bottom(), m.cx(), leafJoinerY);
                line(diagram, leaves.get(0).cx(), leafJoinerY, leaves.get(leaves.size() - 1).cx(), leafJoinerY);
                for (Box leaf : leaves) {
                    line(diagram, leaf.cx(), leafJoinerY, leaf.cx(), leaf.y);
                }
            }

            // 4. 隐藏类图默认图框
            for (IPresentation pr : new ArrayList<IPresentation>(java.util.Arrays.asList(diagram.getPresentations()))) {
                if (pr instanceof INodePresentation) {
                    String lab = pr.getLabel();
                    if ((lab != null && (lab.startsWith("pkg ") || lab.contains(DIAGRAM_NAME))) || pr.getModel() == diagram) {
                        trySet(pr, "visibility", "false");
                        Object fip = internalPresentation(pr);
                        invoke(fip, "setVisibility", new Class<?>[]{boolean.class}, new Object[]{false});
                    }
                }
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已在「" + PKG_NAME + "」包中生成「" + DIAGRAM_NAME + "」并保存");
            System.exit(0);
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static void drawBoxWithText(ClassDiagramEditor de, Box b, boolean vertical) throws Exception {
        INodePresentation rect = de.createRect(new Point2D.Double(b.x, b.y), b.w, b.h);
        trySet(rect, "fill.color", "#FFFFFF");
        trySet(rect, "line.color", "#666666");

        String text = vertical ? verticalText(b.label) : b.label;
        INodePresentation txt = de.createText(text, new Point2D.Double(0, 0));
        trySet(txt, "fill.color", "#FFFFFF");
        trySet(txt, "line.color", "#FFFFFF");
        trySet(txt, "font.color", "#333333");
        double tw = txt.getWidth();
        double th = txt.getHeight();
        txt.setLocation(new Point2D.Double(b.x + (b.w - tw) / 2.0, b.y + (b.h - th) / 2.0));
    }

    static String verticalText(String s) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            if (i > 0) sb.append('\n');
            sb.append(s.charAt(i));
        }
        return sb.toString();
    }

    /**
     * Astah 的公开 API createLine 在无界面模式下会因内部 mode 管理器为空而抛 NPE，
     * 这里按 Astah 创建自由线条的同样方式，直接向当前图添加 LinePresentation。
     */
    static void line(IDiagram diagram, double x1, double y1, double x2, double y2) throws Exception {
        Object bObj = Class.forName("JP.co.esm.caddies.jomt.jsystem.c").getField("h").get(null);
        Object proj = bObj.getClass().getMethod("p").invoke(bObj);
        EntityStore doc = (EntityStore) proj.getClass().getField("doc").get(proj);
        UDiagram udiagram = (UDiagram) diagram.getClass().getMethod("j").invoke(diagram);

        LinePresentation lp = new LinePresentation();
        lp.setStartLocation(new Pnt2d(x1, y1));
        lp.setEndLocation(new Pnt2d(x2, y2));
        lp.setDepth(PresentationUtil.getMinDepth(udiagram) - 1);
        lp.setDefaultColor();
        lp.addStyleMap("line.color", "#555555");

        SimpleDiagram sd = new SimpleDiagram(doc, udiagram);
        sd.addPresentation(lp, null);
    }

    static void trySet(IPresentation p, String key, String value) {
        try {
            p.setProperty(key, value);
        } catch (Throwable t) {
            System.out.println("WARN setProperty " + key + "=" + value + " failed: " + t);
        }
    }

    static Object internalPresentation(IPresentation p) throws Exception {
        Class<?> c = p.getClass();
        while (c != null) {
            try {
                Field f = c.getDeclaredField("a");
                f.setAccessible(true);
                Object o = f.get(p);
                if (o != null) return o;
            } catch (NoSuchFieldException ignore) {}
            c = c.getSuperclass();
        }
        throw new IllegalStateException("找不到内部 presentation");
    }

    static Object invoke(Object target, String name, Class<?>[] types, Object[] args) throws Exception {
        return target.getClass().getMethod(name, types).invoke(target, args);
    }
}
