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
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDependency;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 在 bishe.asta 的「模块依赖图」包中生成系统模块依赖关系图（仿论文模块设计样例图）。
 * 使用 Astah 原生 Package（文件夹形状）+ Dependency（虚线箭头）绘制。
 * 模块划分依据项目实际目录/包结构：
 *   - 前端 frontend/src：views、components、stores、api、utils、composables、
 *   - 后端 com.example.lecture：config、controller、service(+impl)、agent(+web/tool/service)、
 *     mapper（BaseMapper + @Select/@Update/@Delete，无 XML 映射文件）、entity、dto、common、util
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenModuleDependency.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenModuleDependency ../bishe.asta
 */
public class GenModuleDependency {

    static final String PKG_NAME = "模块依赖图";
    static final String DIAGRAM_NAME = "模块依赖关系图";

    static class Node {
        IPackage pkg;
        INodePresentation pres;
        Node(IPackage pkg, INodePresentation pres) { this.pkg = pkg; this.pres = pres; }
    }

    static Map<String, Node> nodes = new HashMap<String, Node>();

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            ClassDiagramEditor de = pa.getDiagramEditorFactory().getClassDiagramEditor();

            // 幂等：删除旧的「模块依赖图」包后重建
            for (INamedElement el : new ArrayList<INamedElement>(Arrays.asList(project.getOwnedElements()))) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    me.delete(el);
                }
            }
            IPackage root = me.createPackage(project, PKG_NAME);
            IDiagram diagram = de.createClassDiagram(root, DIAGRAM_NAME);
            de.setDiagram(diagram);
            nodes.clear();

            // ==================== 1. web 前端 ====================
            Node web = outer(me, de, root, "web 前端", 30, 20, 1100, 150);
            inner(me, de, web, "views", 60, 75, 130);
            inner(me, de, web, "components", 235, 75, 180);
            inner(me, de, web, "stores", 460, 75, 130);
            inner(me, de, web, "api", 635, 75, 160);
            inner(me, de, web, "utils & composables", 840, 75, 250);

            // ==================== 2. access & config ====================
            Node cfg = outer(me, de, root, "access & config", 30, 210, 650, 140);
            inner(me, de, cfg, "SaTokenConfig", 60, 265, 140);
            inner(me, de, cfg, "WebMvcConfig / WebSocketConfig", 235, 265, 250);
            inner(me, de, cfg, "StpInterfaceImpl", 520, 265, 135);

            // ==================== 3. controller ====================
            Node ctrl = outer(me, de, root, "controller", 30, 385, 760, 150);
            inner(me, de, ctrl, "auth & user", 55, 440, 125);
            inner(me, de, ctrl, "lecture & base", 210, 440, 155);
            inner(me, de, ctrl, "registration & eval", 395, 440, 185);
            inner(me, de, ctrl, "admin & message", 610, 440, 150);

            // ==================== 4. AI Agent ====================
            Node ai = outer(me, de, root, "AI Agent", 830, 385, 300, 205);
            inner(me, de, ai, "agent.web", 850, 435, 115);
            inner(me, de, ai, "agent", 990, 435, 95);
            inner(me, de, ai, "agent.tool", 850, 500, 115);
            inner(me, de, ai, "agent.service", 985, 500, 125);

            // ==================== 5. service ====================
            Node svc = outer(me, de, root, "service", 30, 630, 1100, 155);
            inner(me, de, svc, "auth / user / role", 55, 685, 190);
            inner(me, de, svc, "lecture / base / school", 295, 685, 230);
            inner(me, de, svc, "registration / eval / stats", 575, 685, 270);
            inner(me, de, svc, "message / pending", 895, 685, 175);

            // ==================== 6. mapper ====================
            Node mapper = outer(me, de, root, "mapper", 30, 825, 450, 140);
            inner(me, de, mapper, "Mapper 接口", 55, 880, 190);
            inner(me, de, mapper, "SQL 注解", 275, 880, 150);

            // ==================== 7. entity & common ====================
            Node entity = outer(me, de, root, "entity & common", 530, 825, 600, 140);
            inner(me, de, entity, "entity", 555, 880, 115);
            inner(me, de, entity, "dto", 700, 880, 95);
            inner(me, de, entity, "common", 825, 880, 125);
            inner(me, de, entity, "util", 980, 880, 120);

            // ==================== 8. 依赖关系（虚线箭头） ====================
            // 前端内部：views -> components -> stores -> api -> utils & composables
            depend(me, de, "views", "components");
            depend(me, de, "components", "stores");
            depend(me, de, "stores", "api");
            depend(me, de, "api", "utils & composables");

            // 跨层依赖（手动指定竖直线路由，避免穿过其它包）
            ILinkPresentation l;
            l = depend(me, de, "web 前端", "controller");
            routeVertical(l, web, ctrl, 750);
            l = depend(me, de, "web 前端", "AI Agent");
            routeVertical(l, web, ai, 900);
            l = depend(me, de, "access & config", "controller");
            routeVertical(l, cfg, ctrl, 300);
            l = depend(me, de, "controller", "service");
            routeVertical(l, ctrl, svc, 400);
            l = depend(me, de, "AI Agent", "service");
            routeVertical(l, ai, svc, 950);
            l = depend(me, de, "service", "mapper");
            routeVertical(l, svc, mapper, 280);
            l = depend(me, de, "service", "entity & common");
            routeVertical(l, svc, entity, 820);
            depend(me, de, "mapper", "entity & common");

            // 隐藏类图框架
            for (IPresentation pr : new ArrayList<IPresentation>(Arrays.asList(diagram.getPresentations()))) {
                if (pr instanceof INodePresentation) {
                    String lab = pr.getLabel();
                    if ((lab != null && (lab.startsWith("pkg ") || lab.contains(DIAGRAM_NAME))) || pr.getModel() == diagram) {
                        trySet(pr, "visibility", "false");
                        try {
                            Object ip = internalPresentation(pr);
                            ip.getClass().getMethod("setVisibility", boolean.class).invoke(ip, false);
                        } catch (Throwable ignore) {}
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

    static Node outer(BasicModelEditor me, ClassDiagramEditor de, IPackage parent,
                      String name, double x, double y, double w, double h) throws Exception {
        IPackage p = me.createPackage(parent, name);
        INodePresentation pres = de.createNodePresentation(p, new Point2D.Double(x, y));
        pres.setWidth(w);
        pres.setHeight(h);
        trySet(pres, "fill.color", "#FFF9D9");
        trySet(pres, "line.color", "#333333");
        Node n = new Node(p, pres);
        nodes.put(name, n);
        return n;
    }

    static Node inner(BasicModelEditor me, ClassDiagramEditor de, Node parent,
                      String name, double x, double y, double w) throws Exception {
        IPackage p = me.createPackage(parent.pkg, name);
        INodePresentation pres = de.createNodePresentation(p, new Point2D.Double(x, y));
        pres.setWidth(w);
        trySet(pres, "fill.color", "#FFFFCC");
        trySet(pres, "line.color", "#333333");
        Node n = new Node(p, pres);
        nodes.put(name, n);
        return n;
    }

    /** 画依赖：client 依赖 supplier，箭头指向 supplier（与样例图方向一致） */
    static ILinkPresentation depend(BasicModelEditor me, ClassDiagramEditor de,
                                    String clientKey, String supplierKey) throws Exception {
        Node client = nodes.get(clientKey);
        Node supplier = nodes.get(supplierKey);
        if (client == null || supplier == null) {
            throw new IllegalStateException("module not found: " + clientKey + " -> " + supplierKey);
        }
        // Astah API 中 createDependency 第一个参数作为被指向的 supplier，第二个为 client
        IDependency dep = me.createDependency(supplier.pkg, client.pkg, "");
        return de.createLinkPresentation(dep, supplier.pres, client.pres);
    }

    /** 把一条上下方向的依赖线改为竖直直线（x 为统一横坐标） */
    static void routeVertical(ILinkPresentation lp, Node upper, Node lower, double x) throws Exception {
        double yLower = lower.pres.getLocation().getY();
        double yUpper = upper.pres.getLocation().getY() + upper.pres.getHeight();
        // getAllPoints 顺序为 [supplier 端, client 端]，supplier 在下、client 在上
        lp.setAllPoints(new Point2D.Double[]{
                new Point2D.Double(x, yLower),
                new Point2D.Double(x, yUpper)
        });
    }

    static void trySet(IPresentation p, String key, String value) {
        try { p.setProperty(key, value); } catch (Throwable ignore) {}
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
        return null;
    }
}
