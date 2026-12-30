import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
 * 重建 bishe.asta 中「ER图」包下的「系统ER图」。
 *
 * 只保留 9 个核心实体（用户、系别、角色、权限、讲座、讲座分类、地点、报名记录、评价），
 * 采用紧凑的 Chen 表示法布局：矩形实体 + 菱形联系 + 椭圆属性 + 1/n/m 基数，
 * 所有连线均为直线、零交叉、文字与图形互不遮挡。
 *
 * 编译（在 bishe/scripts 目录下；Astah 自带 JRE 为 Java 25，含 jdk.compiler）：
 *   "C:/Users/qizhe.shen/AppData/Local/astah/app/jre/bin/java.exe" ^
 *       -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 ^
 *       -cp "C:/Users/qizhe.shen/AppData/Local/astah/app/astah-pro.jar;C:/Users/qizhe.shen/AppData/Local/astah/app/astah-api.jar" ^
 *       -d . RebuildER.java
 *
 * 运行：
 *   "C:/Users/qizhe.shen/AppData/Local/astah/app/jre/bin/java.exe" -Dstdout.encoding=UTF-8 ^
 *       -cp ".;C:/Users/qizhe.shen/AppData/Local/astah/app/astah-pro.jar;C:/Users/qizhe.shen/AppData/Local/astah/app/astah-api.jar" ^
 *       RebuildER ../bishe.asta
 */
public class RebuildER {

    static final String PKG_NAME = "ER图";
    static final String DIAGRAM_NAME = "系统ER图";

    // 配色：深蓝线条 + 浅蓝实体 + 白底椭圆/菱形，打印成黑白也清晰
    static final String LINE_COLOR = "#2B3A55";
    static final String TEXT_COLOR = "#1B2A44";
    static final String ENTITY_FILL = "#EAF2FB";

    // 整体画布偏移，保证四周留白（紧凑版画布约 888x552，面积约为上一版的 54%）
    static final double XOFF = 28, YOFF = 10;
    static final double CANVAS_W = 888, CANVAS_H = 552;

    static class Entity {
        String name;
        double cx, cy, w, h;
        Entity(String name, double cx, double cy, double w, double h) {
            this.name = name; this.cx = cx; this.cy = cy; this.w = w; this.h = h;
        }
    }

    static class Attr {
        String label, entity;
        double cx, cy, w, h;
        Attr(String label, String entity, double cx, double cy, double w) {
            this.label = label; this.entity = entity;
            this.cx = cx; this.cy = cy; this.w = w; this.h = 32;
        }
    }

    static class Diamond {
        String name, label;
        double cx, cy, w, h;
        Diamond(String name, String label, double cx, double cy, double w, double h) {
            this.name = name; this.label = label;
            this.cx = cx; this.cy = cy; this.w = w; this.h = h;
        }
    }

    static class Relation {
        Diamond diamond;
        Entity entity;
        String card;
        int side; // 0=自动, -1=优先左侧, 1=优先右侧
        Relation(Diamond diamond, Entity entity, String card, int side) {
            this.diamond = diamond; this.entity = entity; this.card = card; this.side = side;
        }
    }

    static class Card {
        String text;
        double cx, cy;
        Card(String text, double cx, double cy) { this.text = text; this.cx = cx; this.cy = cy; }
    }

    static class Link {
        double x1, y1, x2, y2;
        Link(double x1, double y1, double x2, double y2) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
        }
    }

    static final List<Entity> entities = new ArrayList<Entity>();
    static final Map<String, Entity> em = new HashMap<String, Entity>();
    static final List<Attr> attrs = new ArrayList<Attr>();
    static final List<Diamond> diamonds = new ArrayList<Diamond>();
    static final Map<String, Diamond> dm = new HashMap<String, Diamond>();
    static final List<Relation> relations = new ArrayList<Relation>();

    static void addEntity(String name, double cx, double cy, double w, double h) {
        Entity e = new Entity(name, cx + XOFF, cy + YOFF, w, h);
        entities.add(e); em.put(name, e);
    }

    static void addAttr(String label, String entity, double cx, double cy, double w) {
        attrs.add(new Attr(label, entity, cx + XOFF, cy + YOFF, w));
    }

    static void addDiamond(String name, String label, double cx, double cy, double w, double h) {
        Diamond d = new Diamond(name, label, cx + XOFF, cy + YOFF, w, h);
        diamonds.add(d); dm.put(name, d);
    }

    static void addRel(String diamond, String entity, String card, int side) {
        relations.add(new Relation(dm.get(diamond), em.get(entity), card, side));
    }

    static void buildModel() {
        // ==================== 实体（9 个核心表，紧凑尺寸） ====================
        addEntity("系别", 130, 80, 88, 38);
        addEntity("用户", 360, 80, 88, 38);
        addEntity("讲座分类", 665, 70, 104, 38);
        addEntity("角色", 130, 240, 88, 38);
        addEntity("讲座", 530, 220, 88, 38);
        addEntity("地点", 710, 330, 88, 38);
        addEntity("权限", 130, 405, 88, 38);
        addEntity("报名记录", 350, 360, 104, 38);
        addEntity("评价", 350, 495, 88, 38);

        // ==================== 属性（椭圆，80/92/104 x 32） ====================
        addAttr("系别ID", "系别", 48, 38, 92);
        addAttr("系别名称", "系别", 150, 22, 104);
        addAttr("系别描述", "系别", 58, 120, 104);

        addAttr("用户ID", "用户", 268, 40, 92);
        addAttr("登录账号", "用户", 370, 22, 104);
        addAttr("真实姓名", "用户", 478, 40, 104);

        addAttr("角色ID", "角色", 46, 190, 92);
        addAttr("角色名称", "角色", 28, 240, 104);
        addAttr("角色描述", "角色", 40, 292, 104);

        addAttr("权限ID", "权限", 46, 364, 92);
        addAttr("权限编码", "权限", 46, 452, 104);
        addAttr("权限名称", "权限", 150, 455, 104);

        addAttr("分类ID", "讲座分类", 580, 32, 92);
        addAttr("分类名称", "讲座分类", 705, 18, 104);
        addAttr("层级", "讲座分类", 775, 80, 80);

        addAttr("标题", "讲座", 665, 183, 80);
        addAttr("讲座ID", "讲座", 670, 220, 92);
        addAttr("讲座时间", "讲座", 715, 255, 104);

        addAttr("地点ID", "地点", 615, 385, 92);
        addAttr("地点名称", "地点", 728, 418, 104);
        addAttr("容量", "地点", 805, 330, 80);
        addAttr("类型", "地点", 805, 382, 80);

        addAttr("报名ID", "报名记录", 240, 325, 92);
        addAttr("报名时间", "报名记录", 232, 365, 104);
        addAttr("签到状态", "报名记录", 475, 358, 104);
        addAttr("签到时间", "报名记录", 468, 400, 104);

        addAttr("评价ID", "评价", 250, 480, 92);
        addAttr("评分", "评价", 248, 514, 80);
        addAttr("评价内容", "评价", 462, 496, 104);

        // ==================== 联系（菱形，72x40 / 82x44） ====================
        addDiamond("属于_系别", "属于", 245, 80, 72, 40);
        addDiamond("拥有", "拥有", 245, 160, 72, 40);
        addDiamond("授权", "授权", 130, 322.5, 72, 40);
        addDiamond("发布", "发布", 445, 150, 72, 40);
        addDiamond("产生", "产生", 355, 220, 72, 40);
        addDiamond("对应", "对应", 440, 290, 72, 40);
        addDiamond("属于_分类", "属于", 597.5, 145, 72, 40);
        addDiamond("举办于", "举办于", 620, 275, 82, 44);
        addDiamond("生成", "生成", 350, 427.5, 72, 40);

        // ==================== 联系两端与基数 ====================
        addRel("属于_系别", "系别", "1", 0);
        addRel("属于_系别", "用户", "n", 0);
        addRel("拥有", "用户", "m", 0);
        addRel("拥有", "角色", "n", 0);
        addRel("授权", "角色", "m", 0);
        addRel("授权", "权限", "n", 0);
        addRel("发布", "用户", "1", 0);
        addRel("发布", "讲座", "n", 0);
        addRel("产生", "用户", "1", 0);
        addRel("产生", "报名记录", "n", -1);
        addRel("对应", "讲座", "1", 0);
        addRel("对应", "报名记录", "n", 0);
        addRel("属于_分类", "讲座", "n", 0);
        addRel("属于_分类", "讲座分类", "1", 0);
        addRel("举办于", "讲座", "n", 0);
        addRel("举办于", "地点", "1", 0);
        addRel("生成", "报名记录", "1", 0);
        addRel("生成", "评价", "1", 0);
    }

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            buildModel();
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
            if (pkg == null) pkg = me.createPackage(project, PKG_NAME);

            for (IDiagram old : pkg.getDiagrams()) {
                if (DIAGRAM_NAME.equals(old.getName())) de.delete(old);
            }
            IDiagram diagram = de.createClassDiagram(pkg, DIAGRAM_NAME);
            de.setDiagram(diagram);

            // ---------- 1. 先画所有连接线（置于最底层） ----------
            List<Link> relationLines = new ArrayList<Link>();
            for (Relation r : relations) {
                double[] ep = rectBoundary(r.entity, r.diamond.cx, r.diamond.cy);
                double[] dp = diamondBoundary(r.diamond, r.entity.cx, r.entity.cy);
                relationLines.add(new Link(ep[0], ep[1], dp[0], dp[1]));
            }
            List<Link> attrLines = new ArrayList<Link>();
            for (Attr a : attrs) {
                Entity e = em.get(a.entity);
                attrLines.add(new Link(e.cx, e.cy, a.cx, a.cy));
            }
            for (Link l : relationLines) line(diagram, l.x1, l.y1, l.x2, l.y2);
            for (Link l : attrLines) line(diagram, l.x1, l.y1, l.x2, l.y2);
            for (Diamond d : diamonds) {
                double left = d.cx - d.w / 2, right = d.cx + d.w / 2;
                double top = d.cy - d.h / 2, bottom = d.cy + d.h / 2;
                line(diagram, d.cx, top, right, d.cy);
                line(diagram, right, d.cy, d.cx, bottom);
                line(diagram, d.cx, bottom, left, d.cy);
                line(diagram, left, d.cy, d.cx, top);
            }

            // ---------- 2. 实体矩形 + 名称 ----------
            for (Entity e : entities) {
                INodePresentation rect = de.createRect(
                        new Point2D.Double(e.cx - e.w / 2.0, e.cy - e.h / 2.0), e.w, e.h);
                trySet(rect, "fill.color", ENTITY_FILL);
                trySet(rect, "line.color", LINE_COLOR);
                drawCenteredText(de, e.name, e.cx, e.cy, ENTITY_FILL, TEXT_COLOR, 14, "BOLD");
            }

            // ---------- 3. 属性椭圆 + 名称 ----------
            for (Attr a : attrs) {
                INodePresentation oval = de.createRect(
                        new Point2D.Double(a.cx - a.w / 2.0, a.cy - a.h / 2.0), a.w, a.h);
                trySet(oval, "fill.color", "#FFFFFF");
                trySet(oval, "line.color", LINE_COLOR);
                Object ip = internalPresentation(oval);
                ip.getClass().getMethod("addStyleMap", String.class, String.class)
                        .invoke(ip, "rect.type", "oval");
                drawCenteredText(de, a.label, a.cx, a.cy, "#FFFFFF", TEXT_COLOR, 12, "PLAIN");
            }

            // ---------- 4. 菱形文字 ----------
            for (Diamond d : diamonds) {
                drawCenteredText(de, d.label, d.cx, d.cy, "#FFFFFF", TEXT_COLOR, 13, "BOLD");
            }

            // ---------- 5. 基数标注（自动避让） ----------
            List<Card> cards = placeCards(relationLines, attrLines);
            for (Card c : cards) {
                drawCenteredText(de, c.text, c.cx, c.cy, "#FFFFFF", TEXT_COLOR, 12, "BOLD");
            }

            // ---------- 6. 隐藏类图默认图框 ----------
            for (IPresentation pr : new ArrayList<IPresentation>(java.util.Arrays.asList(diagram.getPresentations()))) {
                if (pr instanceof INodePresentation) {
                    String lab = pr.getLabel();
                    if ((lab != null && (lab.startsWith("pkg ") || lab.contains(DIAGRAM_NAME)))
                            || pr.getModel() == diagram) {
                        trySet(pr, "visibility", "false");
                        try {
                            Object fip = internalPresentation(pr);
                            invoke(fip, "setVisibility", new Class<?>[]{boolean.class}, new Object[]{false});
                        } catch (Throwable ignore) {}
                    }
                }
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已在「" + PKG_NAME + "」包中重建「" + DIAGRAM_NAME + "」并保存");
            System.out.println("实体=" + entities.size() + " 属性=" + attrs.size()
                    + " 联系=" + diamonds.size() + " 连线=" + (relationLines.size() + attrLines.size() + diamonds.size() * 4));
            System.exit(0);
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    // ==================== 基数标注自动摆放 ====================
    static List<Card> placeCards(List<Link> relationLines, List<Link> attrLines) {
        List<double[]> staticBoxes = new ArrayList<double[]>();
        for (Entity e : entities) staticBoxes.add(new double[]{e.cx - e.w / 2 - 2, e.cy - e.h / 2 - 2, e.w + 4, e.h + 4});
        for (Attr a : attrs) staticBoxes.add(new double[]{a.cx - a.w / 2 - 2, a.cy - a.h / 2 - 2, a.w + 4, a.h + 4});
        for (Diamond d : diamonds) staticBoxes.add(new double[]{d.cx - d.w / 2 - 2, d.cy - d.h / 2 - 2, d.w + 4, d.h + 4});

        List<Card> cards = new ArrayList<Card>();
        List<double[]> cardBoxes = new ArrayList<double[]>();
        for (int idx = 0; idx < relations.size(); idx++) {
            Link l = relationLines.get(idx);
            int side = relations.get(idx).side;
            double dx = l.x2 - l.x1, dy = l.y2 - l.y1;
            double len = Math.sqrt(dx * dx + dy * dy);
            double ux = dx / len, uy = dy / len;
            double[][] normals = new double[][]{{-uy, ux}, {uy, -ux}};
            final int sd = side;
            java.util.Arrays.sort(normals, new Comparator<double[]>() {
                public int compare(double[] a, double[] b) {
                    if (sd == -1) {
                        int c = Double.compare(a[0], b[0]);
                        return c != 0 ? c : Double.compare(Math.abs(a[1]), Math.abs(b[1]));
                    }
                    if (sd == 1) {
                        int c = Double.compare(b[0], a[0]);
                        return c != 0 ? c : Double.compare(Math.abs(a[1]), Math.abs(b[1]));
                    }
                    boolean au = a[1] > 0.05, bu = b[1] > 0.05;
                    if (au != bu) return au ? 1 : -1;
                    return Double.compare(b[0], a[0]);
                }
            });
            double[] chosen = null;
            outer:
            for (double[] n : normals) {
                double off = 15 * Math.abs(n[0]) + 11.5 * Math.abs(n[1]) + 5;
                for (int t = 12; t <= (int) len - 2; t++) {
                    double mx = l.x1 + ux * t + n[0] * off;
                    double my = l.y1 + uy * t + n[1] * off;
                    double[] box = new double[]{mx - 15, my - 11.5, 30, 23};
                    if (lineRectIntersect(l.x1, l.y1, l.x2, l.y2, box)) continue;
                    boolean bad = false;
                    for (double[] sb : staticBoxes) if (overlap(box, sb)) { bad = true; break; }
                    if (bad) continue;
                    // 与其它基数标注至少留 4px 间距
                    double[] boxPad = {box[0] - 4, box[1] - 4, box[2] + 8, box[3] + 8};
                    for (double[] cb : cardBoxes) if (overlap(boxPad, cb)) { bad = true; break; }
                    if (bad) continue;
                    for (int j = 0; j < relationLines.size(); j++) {
                        if (j == idx) continue;
                        Link o = relationLines.get(j);
                        if (lineRectIntersect(o.x1, o.y1, o.x2, o.y2, box)) { bad = true; break; }
                    }
                    if (bad) continue;
                    // 也避开属性连线
                    for (Link o : attrLines) {
                        if (lineRectIntersect(o.x1, o.y1, o.x2, o.y2, box)) { bad = true; break; }
                    }
                    if (bad) continue;
                    chosen = new double[]{mx, my, box[0], box[1]};
                    break outer;
                }
            }
            if (chosen == null) {
                double mx = l.x1 + ux * 30, my = l.y1 + uy * 30 - 18;
                chosen = new double[]{mx, my, mx - 15, my - 11.5};
            }
            cards.add(new Card(relations.get(idx).card, chosen[0], chosen[1]));
            cardBoxes.add(new double[]{chosen[2], chosen[3], 30, 23});
        }
        return cards;
    }

    static boolean overlap(double[] a, double[] b) {
        return a[0] < b[0] + b[2] && b[0] < a[0] + a[2] && a[1] < b[1] + b[3] && b[1] < a[1] + a[3];
    }

    static boolean lineRectIntersect(double x1, double y1, double x2, double y2, double[] box) {
        double xmin = box[0], xmax = box[0] + box[2], ymin = box[1], ymax = box[1] + box[3];
        double dx = x2 - x1, dy = y2 - y1;
        double[] p = {-dx, dx, -dy, dy};
        double[] q = {x1 - xmin, xmax - x1, y1 - ymin, ymax - y1};
        double u1 = 0, u2 = 1;
        for (int i = 0; i < 4; i++) {
            if (p[i] == 0) {
                if (q[i] < 0) return false;
            } else {
                double t = q[i] / p[i];
                if (p[i] < 0) u1 = Math.max(u1, t);
                else u2 = Math.min(u2, t);
                if (u1 > u2) return false;
            }
        }
        return true;
    }

    // ==================== 几何 ====================
    static double[] rectBoundary(Entity e, double tx, double ty) {
        double dx = tx - e.cx, dy = ty - e.cy;
        if (dx == 0 && dy == 0) return new double[]{e.cx, e.cy};
        double k = Math.max(Math.abs(dx) / (e.w / 2.0), Math.abs(dy) / (e.h / 2.0));
        return new double[]{e.cx + dx / k, e.cy + dy / k};
    }

    static double[] diamondBoundary(Diamond d, double tx, double ty) {
        double dx = tx - d.cx, dy = ty - d.cy;
        double k = Math.abs(dx) / (d.w / 2.0) + Math.abs(dy) / (d.h / 2.0);
        if (k == 0) return new double[]{d.cx, d.cy};
        return new double[]{d.cx + dx / k, d.cy + dy / k};
    }

    // ==================== Astah 绘制工具 ====================
    static void drawCenteredText(ClassDiagramEditor de, String label, double cx, double cy,
                                 String fill, String color, int fontSize, String style) throws Exception {
        INodePresentation txt = de.createText(label, new Point2D.Double(0, 0));
        trySet(txt, "fill.color", fill);
        trySet(txt, "line.color", fill);
        trySet(txt, "font.color", color);
        try {
            Object ip = internalPresentation(txt);
            ip.getClass().getMethod("addStyleMap", String.class, String.class)
                    .invoke(ip, "font.size", String.valueOf(fontSize));
            ip.getClass().getMethod("addStyleMap", String.class, String.class)
                    .invoke(ip, "font.style", style);
            // 文字背景完全透明：避免文本框遮挡菱形边线/连接线（必须走内部 style map）
            ip.getClass().getMethod("addStyleMap", String.class, String.class)
                    .invoke(ip, "isfilled.color", "false");
            ip.getClass().getMethod("addStyleMap", String.class, String.class)
                    .invoke(ip, "fill.color.alpha", "00");
            ip.getClass().getMethod("addStyleMap", String.class, String.class)
                    .invoke(ip, "line.color.alpha", "00");
        } catch (Throwable t) {
            System.out.println("WARN set text style failed: " + t);
        }
        // 按字号估算文本外框（Astah 默认 12 号：宽 = 字数*12 + 20，高 ≈ 23.1）
        double w = 0;
        for (int i = 0; i < label.length(); i++) {
            char ch = label.charAt(i);
            w += (ch < 128) ? fontSize * 0.6 : fontSize;
        }
        w = Math.max(30, w + 20);
        double h = fontSize * 1.26 + 8;
        txt.setLocation(new Point2D.Double(cx - w / 2.0, cy - h / 2.0));
    }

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
        lp.addStyleMap("line.color", LINE_COLOR);

        SimpleDiagram sd = new SimpleDiagram(doc, udiagram);
        sd.addPresentation(lp, null);
    }

    static void trySet(IPresentation p, String key, String value) {
        try { p.setProperty(key, value); }
        catch (Throwable t) { System.out.println("WARN setProperty " + key + "=" + value + " failed: " + t); }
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

    static void invoke(Object target, String name, Class<?>[] types, Object[] args) throws Exception {
        target.getClass().getMethod(name, types).invoke(target, args);
    }
}
