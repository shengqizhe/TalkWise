import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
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
 * 在 bishe.asta 的「ER图」包中生成系统概念 E-R 图（Chen 表示法：矩形实体、菱形联系、椭圆属性）。
 * 覆盖用户与权限、系别、讲座及分类/地点、报名/评价/互动、兴趣标签、待确认动作等核心业务。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenErDiagram.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenErDiagram ../bishe.asta
 */
public class GenErDiagram {

    static final String PKG_NAME = "ER图";
    static final String DIAGRAM_NAME = "系统ER图";

    static final String LINE_COLOR = "#333333";
    static final String TEXT_COLOR = "#222222";

    static class Entity {
        String name, label;
        double cx, cy, w, h;
        Entity(String name, String label, double cx, double cy, double w, double h) {
            this.name = name; this.label = label; this.cx = cx; this.cy = cy; this.w = w; this.h = h;
        }
    }

    static class Attr {
        String label;
        double cx, cy;
        Attr(String label, double cx, double cy) {
            this.label = label; this.cx = cx; this.cy = cy;
        }
    }

    static class Diamond {
        String name, label;
        double cx, cy, w, h;
        Diamond(String name, String label, double cx, double cy, double w, double h) {
            this.name = name; this.label = label; this.cx = cx; this.cy = cy; this.w = w; this.h = h;
        }
    }

    static class Relation {
        Diamond diamond;
        Entity entity;
        String card;
        Relation(Diamond diamond, Entity entity, String card) {
            this.diamond = diamond; this.entity = entity; this.card = card;
        }
    }

    static class Link {
        double x1, y1, x2, y2;
        Link(double x1, double y1, double x2, double y2) {
            this.x1 = x1; this.y1 = y1; this.x2 = x2; this.y2 = y2;
        }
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
            if (pkg == null) pkg = me.createPackage(project, PKG_NAME);

            for (IDiagram old : pkg.getDiagrams()) {
                if (DIAGRAM_NAME.equals(old.getName())) de.delete(old);
            }
            IDiagram diagram = de.createClassDiagram(pkg, DIAGRAM_NAME);
            de.setDiagram(diagram);

            // ==================== 1. 实体 ====================
            List<Entity> entities = new ArrayList<Entity>();
            Map<String, Entity> em = new HashMap<String, Entity>();
            addEntity(entities, em, new Entity("待确认动作", "待确认动作", 160, 135, 132, 42));
            addEntity(entities, em, new Entity("用户", "用户", 560, 135, 106, 42));
            addEntity(entities, em, new Entity("通知", "通知", 960, 135, 96, 42));
            addEntity(entities, em, new Entity("系别", "系别", 220, 300, 104, 42));
            addEntity(entities, em, new Entity("角色", "角色", 130, 500, 96, 42));
            addEntity(entities, em, new Entity("权限", "权限", 110, 710, 96, 42));
            addEntity(entities, em, new Entity("兴趣标签", "兴趣标签", 290, 680, 116, 42));
            addEntity(entities, em, new Entity("讲座", "讲座", 800, 360, 104, 42));
            addEntity(entities, em, new Entity("讲座分类", "讲座分类", 1080, 255, 116, 42));
            addEntity(entities, em, new Entity("地点", "地点", 1080, 490, 100, 42));
            addEntity(entities, em, new Entity("报名记录", "报名记录", 560, 550, 116, 42));
            addEntity(entities, em, new Entity("评价", "评价", 560, 720, 96, 42));
            addEntity(entities, em, new Entity("互动", "互动", 940, 680, 96, 42));

            // ==================== 2. 联系（菱形） ====================
            List<Diamond> diamonds = new ArrayList<Diamond>();
            Map<String, Diamond> dm = new HashMap<String, Diamond>();
            addDiamond(diamonds, dm, new Diamond("发起", "发起", 355, 135, 106, 54));
            addDiamond(diamonds, dm, new Diamond("接收", "接收", 760, 135, 106, 54));
            addDiamond(diamonds, dm, new Diamond("属于_系别", "属于", 395, 220, 106, 54));
            addDiamond(diamonds, dm, new Diamond("拥有", "拥有", 345, 317, 106, 54));
            addDiamond(diamonds, dm, new Diamond("打标", "打标", 430, 430, 106, 54));
            addDiamond(diamonds, dm, new Diamond("产生", "产生", 560, 345, 106, 54));
            addDiamond(diamonds, dm, new Diamond("发布", "发布", 675, 245, 106, 54));
            addDiamond(diamonds, dm, new Diamond("属于_分类", "属于", 920, 295, 106, 54));
            addDiamond(diamonds, dm, new Diamond("举办于", "举办于", 935, 420, 108, 54));
            addDiamond(diamonds, dm, new Diamond("对应", "对应", 680, 450, 106, 54));
            addDiamond(diamonds, dm, new Diamond("包含", "包含", 875, 535, 106, 54));
            addDiamond(diamonds, dm, new Diamond("生成", "生成", 560, 640, 106, 54));
            addDiamond(diamonds, dm, new Diamond("授权", "授权", 185, 605, 106, 54));

            // 联系与实体关系（基数标注）
            List<Relation> relations = new ArrayList<Relation>();
            addRel(relations, dm, em, "发起", "待确认动作", "n");
            addRel(relations, dm, em, "发起", "用户", "1");
            addRel(relations, dm, em, "接收", "用户", "1");
            addRel(relations, dm, em, "接收", "通知", "n");
            addRel(relations, dm, em, "属于_系别", "用户", "n");
            addRel(relations, dm, em, "属于_系别", "系别", "1");
            addRel(relations, dm, em, "拥有", "用户", "m");
            addRel(relations, dm, em, "拥有", "角色", "n");
            addRel(relations, dm, em, "打标", "用户", "m");
            addRel(relations, dm, em, "打标", "兴趣标签", "n");
            addRel(relations, dm, em, "产生", "用户", "1");
            addRel(relations, dm, em, "产生", "报名记录", "n");
            addRel(relations, dm, em, "发布", "用户", "1");
            addRel(relations, dm, em, "发布", "讲座", "n");
            addRel(relations, dm, em, "属于_分类", "讲座", "n");
            addRel(relations, dm, em, "属于_分类", "讲座分类", "1");
            addRel(relations, dm, em, "举办于", "讲座", "n");
            addRel(relations, dm, em, "举办于", "地点", "1");
            addRel(relations, dm, em, "对应", "讲座", "1");
            addRel(relations, dm, em, "对应", "报名记录", "n");
            addRel(relations, dm, em, "包含", "讲座", "1");
            addRel(relations, dm, em, "包含", "互动", "n");
            addRel(relations, dm, em, "生成", "报名记录", "1");
            addRel(relations, dm, em, "生成", "评价", "1");
            addRel(relations, dm, em, "授权", "角色", "m");
            addRel(relations, dm, em, "授权", "权限", "n");

            // ==================== 3. 属性（椭圆） ====================
            Map<String, List<Attr>> attrs = new HashMap<String, List<Attr>>();
            attrs.put("待确认动作", Arrays.asList(
                    new Attr("动作ID", 75, 55),
                    new Attr("动作类型", 180, 45),
                    new Attr("状态", 265, 88)
            ));
            attrs.put("用户", Arrays.asList(
                    new Attr("用户ID", 505, 55),
                    new Attr("登录账号", 610, 55),
                    new Attr("真实姓名", 470, 95)
            ));
            attrs.put("通知", Arrays.asList(
                    new Attr("通知ID", 870, 55),
                    new Attr("是否已读", 980, 55)
            ));
            attrs.put("系别", Arrays.asList(
                    new Attr("系别ID", 150, 220),
                    new Attr("系别名称", 275, 205),
                    new Attr("系别描述", 110, 390)
            ));
            attrs.put("角色", Arrays.asList(
                    new Attr("角色ID", 55, 430),
                    new Attr("角色名称", 55, 535),
                    new Attr("角色描述", 55, 605)
            ));
            attrs.put("权限", Arrays.asList(
                    new Attr("权限ID", 55, 660),
                    new Attr("权限编码", 55, 770),
                    new Attr("权限名称", 170, 770)
            ));
            attrs.put("兴趣标签", Arrays.asList(
                    new Attr("标签ID", 420, 680),
                    new Attr("标签名称", 290, 760),
                    new Attr("类型", 400, 750)
            ));
            attrs.put("讲座", Arrays.asList(
                    new Attr("讲座ID", 680, 300),
                    new Attr("标题", 812, 268),
                    new Attr("讲座时间", 675, 395)
            ));
            attrs.put("讲座分类", Arrays.asList(
                    new Attr("分类ID", 1040, 160),
                    new Attr("分类名称", 1130, 115),
                    new Attr("层级", 1160, 190)
            ));
            attrs.put("地点", Arrays.asList(
                    new Attr("地点ID", 1050, 390),
                    new Attr("地点名称", 1140, 430),
                    new Attr("容量", 1040, 555),
                    new Attr("类型", 1120, 565)
            ));
            attrs.put("报名记录", Arrays.asList(
                    new Attr("报名时间", 430, 620),
                    new Attr("报名ID", 700, 545),
                    new Attr("签到状态", 760, 605),
                    new Attr("签到时间", 700, 680)
            ));
            attrs.put("评价", Arrays.asList(
                    new Attr("评价ID", 450, 790),
                    new Attr("评分", 560, 795),
                    new Attr("评价内容", 675, 790)
            ));
            attrs.put("互动", Arrays.asList(
                    new Attr("互动ID", 1045, 650),
                    new Attr("内容", 1045, 720),
                    new Attr("是否提问", 980, 765)
            ));

            // ==================== 4. 先绘制连接线（置底，后方图元覆盖在线条之上） ====================
            List<Link> links = new ArrayList<Link>();

            // 实体 -- 菱形
            for (Relation r : relations) {
                double[] dp = diamondBoundary(r.diamond, r.entity.cx, r.entity.cy);
                double[] ep = rectBoundary(r.entity, r.diamond.cx, r.diamond.cy);
                links.add(new Link(ep[0], ep[1], dp[0], dp[1]));
            }

            // 实体 -- 属性
            for (Entity e : entities) {
                List<Attr> list = attrs.get(e.name);
                if (list == null) continue;
                for (Attr a : list) links.add(new Link(e.cx, e.cy, a.cx, a.cy));
            }

            // 菱形边框
            for (Diamond d : diamonds) addDiamondOutline(links, d.cx - d.w / 2, d.cx + d.w / 2,
                    d.cy - d.h / 2, d.cy + d.h / 2, d.cx);

            for (Link l : links) line(diagram, l.x1, l.y1, l.x2, l.y2);

            // ==================== 5. 绘制实体与属性 ====================
            for (Entity e : entities) drawEntity(de, e);
            for (Entity e : entities) {
                List<Attr> list = attrs.get(e.name);
                if (list == null) continue;
                for (Attr a : list) drawAttr(de, a);
            }

            // ==================== 6. 菱形文字与基数标注 ====================
            for (Diamond d : diamonds) drawCenteredText(de, d.label, d.cx, d.cy, "#FFFFFF", TEXT_COLOR);

            for (Relation r : relations) {
                double[] ep = rectBoundary(r.entity, r.diamond.cx, r.diamond.cy);
                double[] dp = diamondBoundary(r.diamond, r.entity.cx, r.entity.cy);
                double t = 0.34;
                double mx = ep[0] + (dp[0] - ep[0]) * t;
                double my = ep[1] + (dp[1] - ep[1]) * t;
                double dx = r.entity.cx - r.diamond.cx, dy = r.entity.cy - r.diamond.cy;
                double len = Math.sqrt(dx * dx + dy * dy);
                double nx = -dy / len, ny = dx / len;
                if (ny > 0) { nx = -nx; ny = -ny; }
                drawCardinality(de, r.card, mx + nx * 14, my + ny * 14);
            }

            // ==================== 7. 隐藏类图默认图框 ====================
            for (IPresentation pr : new ArrayList<IPresentation>(Arrays.asList(diagram.getPresentations()))) {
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

    static void addEntity(List<Entity> list, Map<String, Entity> map, Entity e) {
        list.add(e); map.put(e.name, e);
    }
    static void addDiamond(List<Diamond> list, Map<String, Diamond> map, Diamond d) {
        list.add(d); map.put(d.name, d);
    }
    static void addRel(List<Relation> list, Map<String, Diamond> dm, Map<String, Entity> em,
                       String diamond, String entity, String card) {
        list.add(new Relation(dm.get(diamond), em.get(entity), card));
    }

    static void addDiamondOutline(List<Link> links, double left, double right, double top, double bottom, double cx) {
        double cy = (top + bottom) / 2.0;
        links.add(new Link(cx, top, right, cy));
        links.add(new Link(right, cy, cx, bottom));
        links.add(new Link(cx, bottom, left, cy));
        links.add(new Link(left, cy, cx, top));
    }

    static double[] diamondBoundary(Diamond d, double tx, double ty) {
        double dx = tx - d.cx, dy = ty - d.cy;
        double hw = d.w / 2.0, hh = d.h / 2.0;
        double k = Math.abs(dx) / hw + Math.abs(dy) / hh;
        if (k == 0) return new double[]{d.cx, d.cy};
        return new double[]{d.cx + dx / k, d.cy + dy / k};
    }

    static double[] rectBoundary(Entity e, double tx, double ty) {
        double dx = tx - e.cx, dy = ty - e.cy;
        if (dx == 0 && dy == 0) return new double[]{e.cx, e.cy};
        double k = Math.max(Math.abs(dx) / (e.w / 2.0), Math.abs(dy) / (e.h / 2.0));
        if (k == 0) return new double[]{e.cx, e.cy};
        return new double[]{e.cx + dx / k, e.cy + dy / k};
    }

    static void drawEntity(ClassDiagramEditor de, Entity e) throws Exception {
        double x = e.cx - e.w / 2.0, y = e.cy - e.h / 2.0;
        INodePresentation rect = de.createRect(new Point2D.Double(x, y), e.w, e.h);
        trySet(rect, "fill.color", "#FFFFFF");
        trySet(rect, "line.color", LINE_COLOR);
        drawCenteredText(de, e.label, e.cx, e.cy, "#FFFFFF", TEXT_COLOR);
    }

    static void drawAttr(ClassDiagramEditor de, Attr a) throws Exception {
        INodePresentation tmp = de.createText(a.label, new Point2D.Double(0, 0));
        double tw = tmp.getWidth();
        de.deletePresentation(tmp);

        double ow = Math.max(68, Math.ceil(tw) + 40);
        double oh = 36;
        INodePresentation oval = de.createRect(new Point2D.Double(a.cx - ow / 2.0, a.cy - oh / 2.0), ow, oh);
        trySet(oval, "fill.color", "#FFFFFF");
        trySet(oval, "line.color", LINE_COLOR);
        Object ip = internalPresentation(oval);
        ip.getClass().getMethod("addStyleMap", String.class, String.class).invoke(ip, "rect.type", "oval");
        drawCenteredText(de, a.label, a.cx, a.cy, "#FFFFFF", TEXT_COLOR);
    }

    static void drawCenteredText(ClassDiagramEditor de, String label, double cx, double cy,
                                 String fill, String color) throws Exception {
        INodePresentation txt = de.createText(label, new Point2D.Double(0, 0));
        trySet(txt, "fill.color", fill);
        trySet(txt, "line.color", fill);
        trySet(txt, "font.color", color);
        double tw = txt.getWidth(), th = txt.getHeight();
        txt.setLocation(new Point2D.Double(cx - tw / 2.0, cy - th / 2.0));
    }

    static void drawCardinality(ClassDiagramEditor de, String label, double cx, double cy) throws Exception {
        INodePresentation txt = de.createText(label, new Point2D.Double(0, 0));
        trySet(txt, "fill.color", "#FFFFFF");
        trySet(txt, "line.color", "#FFFFFF");
        trySet(txt, "font.color", TEXT_COLOR);
        double tw = txt.getWidth(), th = txt.getHeight();
        txt.setLocation(new Point2D.Double(cx - tw / 2.0, cy - th / 2.0));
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
