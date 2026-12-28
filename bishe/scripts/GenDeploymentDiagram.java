import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IAssociation;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.INode;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 在 bishe.asta 的「设备分布图」包中生成部署图（设备分布图）。
 * 布局仿照论文中的设备分布图：终端在上、应用服务器居中（左本地存储、右外部大模型）、数据库在下。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenDeploymentDiagram.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenDeploymentDiagram ../bishe.asta
 *
 * 说明：Astah 公开 API 未提供创建部署图及调整部署节点尺寸/位置的方法，因此部署图创建与节点排版
 *      借助 Astah 内部命令与内部 presentation 完成；其余模型元素、关联与保存均使用公开 API。
 */
public class GenDeploymentDiagram {

    static final String PKG_NAME = "设备分布图";
    static final String DIAGRAM_NAME = "设备分布图";

    static class Box {
        String name;
        double x, y, w, h;
        String fill, line;
        INode model;
        INodePresentation pres;
        Box(String name, double x, double y, double w, double h, String fill, String line) {
            this.name = name; this.x = x; this.y = y; this.w = w; this.h = h;
            this.fill = fill; this.line = line;
        }
    }

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);

            IPackage pkg = null;
            for (INamedElement el : pa.getProject().getOwnedElements()) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    pkg = (IPackage) el;
                    break;
                }
            }
            if (pkg == null) throw new IllegalStateException("找不到包：" + PKG_NAME);

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            ClassDiagramEditor de = pa.getDiagramEditorFactory().getClassDiagramEditor();

            // 幂等：如已存在同名图，先删除后重建
            for (IDiagram old : pkg.getDiagrams()) {
                if (DIAGRAM_NAME.equals(old.getName())) {
                    de.delete(old);
                }
            }

            // 1. 创建 Deployment Diagram
            IDiagram diagram = createDeploymentDiagram(pkg, DIAGRAM_NAME);
            de.setDiagram(diagram);

            // 2. 设备节点（位置、大小、颜色参照论文示例图）
            List<Box> boxes = new ArrayList<Box>();
            // 终端行
            boxes.add(new Box("学生终端\nWindows/macOS\nChrome 或 Edge", 40, 30, 230, 86, "#EAF2FF", "#5B8DEF"));
            boxes.add(new Box("教师终端\nWindows/macOS\nChrome 或 Edge", 335, 30, 230, 86, "#EAF2FF", "#5B8DEF"));
            boxes.add(new Box("管理员终端\nWindows/macOS\nChrome 或 Edge", 630, 30, 230, 86, "#EAF2FF", "#5B8DEF"));
            // 中间行
            boxes.add(new Box("本地文件存储\n头像、讲座图片", 20, 252, 205, 96, "#FFF3E0", "#F0A23B"));
            boxes.add(new Box("应用服务器\nSpring Boot 3.1.5（内嵌 Tomcat 10.1）\nJDK 17 + MyBatis-Plus", 250, 240, 400, 120, "#E6F7F3", "#2BB89A"));
            boxes.add(new Box("外部大模型服务\nDeepSeek（OpenAI 兼容）\nHTTPS / JSON", 675, 252, 210, 96, "#F1ECFF", "#8B72E8"));
            // 底部数据库
            boxes.add(new Box("MySQL 8.0.33 数据库服务器\n3306 端口 / InnoDB / utf8mb4", 250, 470, 400, 76, "#EAF2FF", "#5B8DEF"));

            for (Box b : boxes) {
                String firstLine = b.name.indexOf('\n') >= 0 ? b.name.substring(0, b.name.indexOf('\n')) : b.name;
                INode node = me.createNode(pkg, firstLine);
                // 绕过公开 API 对换行的限制，写入多行名称
                Object internalModel = node.getClass().getMethod("j").invoke(node);
                internalModel.getClass().getMethod("setNameString", String.class).invoke(internalModel, b.name);
                b.model = node;

                b.pres = de.createNodePresentation(node, new Point2D.Double(b.x, b.y));
                trySet(b.pres, "fill.color", b.fill);
                trySet(b.pres, "line.color", b.line);
                trySet(b.pres, "text.color", "#222222");

                // 通过内部 presentation 关闭自动缩放并设置尺寸/位置
                Object ip = internalPresentation(b.pres);
                invoke(ip, "setAutoResize", new Class<?>[]{boolean.class}, new Object[]{false});
                invoke(ip, "setSize", new Class<?>[]{double.class, double.class}, new Object[]{b.w, b.h});
                Object pnt = Class.forName("JP.co.esm.caddies.golf.geom2D.Pnt2d")
                        .getConstructor(double.class, double.class).newInstance(b.x, b.y);
                invoke(ip, "setLocation", new Class<?>[]{pnt.getClass()}, new Object[]{pnt});
                invoke(ip, "resize", new Class<?>[0], new Object[0]);
            }

            // 3. 隐藏部署图默认的图框（pkg 设备分布图）
            for (IPresentation pr : new ArrayList<IPresentation>(java.util.Arrays.asList(diagram.getPresentations()))) {
                if (pr instanceof INodePresentation) {
                    String lab = pr.getLabel();
                    if ((lab != null && lab.contains(DIAGRAM_NAME)) || pr.getModel() == diagram) {
                        trySet(pr, "visibility", "false");
                        Object fip = internalPresentation(pr);
                        invoke(fip, "setVisibility", new Class<?>[]{boolean.class}, new Object[]{false});
                    }
                }
            }

            // 4. 通信关系（关联，折线 + 箭头 + 标签）
            // 终端 -> 应用服务器（HTTPS / JSON）
            connect(me, de, boxes.get(0), boxes.get(4), "HTTPS / JSON", "endarrow", true);
            connect(me, de, boxes.get(1), boxes.get(4), "", "endarrow", false);
            connect(me, de, boxes.get(2), boxes.get(4), "", "endarrow", false);
            // 本地存储 <-> 应用服务器
            connect(me, de, boxes.get(3), boxes.get(4), "", "botharrow", false);
            // 应用服务器 <-> 外部大模型服务
            connect(me, de, boxes.get(5), boxes.get(4), "", "botharrow", false);
            // 应用服务器 -> MySQL
            connect(me, de, boxes.get(4), boxes.get(6), "JDBC 连接池", "endarrow", true);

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

    static void connect(BasicModelEditor me, ClassDiagramEditor de, Box from, Box to,
                        String label, String arrowType, boolean showName) throws Exception {
        IAssociation assoc = me.createAssociation(from.model, to.model, label == null ? "" : label, "", "");
        ILinkPresentation link = de.createLinkPresentation(assoc, from.pres, to.pres);
        trySet(link, "line.shape", "line_right_angle");
        trySet(link, "line.color", "#444444");
        trySet(link, "name_direction_visibility", "false");
        trySet(link, "name_visibility", showName ? "true" : "false");
        trySet(link, "text.color", "#222222");
        // 通过关联端的可导航性绘制端点箭头
        if (assoc.getMemberEnds().length == 2) {
            for (com.change_vision.jude.api.inf.model.IAttribute end : assoc.getMemberEnds()) {
                IClass owner = end.getType();
                boolean isTarget = owner == to.model;
                String nav;
                if ("botharrow".equals(arrowType)) nav = "Navigable";
                else if ("endarrow".equals(arrowType)) nav = isTarget ? "Navigable" : "Unspecified";
                else nav = "Unspecified";
                try {
                    end.setNavigability(nav);
                } catch (Throwable t) {
                    System.out.println("WARN navigability " + nav + " failed: " + t);
                }
            }
        }
        if ("HTTPS / JSON".equals(label)) {
            trySet(link, "name.point.x", "520");
            trySet(link, "name.point.y", "182");
        } else if ("JDBC 连接池".equals(label)) {
            trySet(link, "name.point.x", "465");
            trySet(link, "name.point.y", "408");
        }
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
        Method m = target.getClass().getMethod(name, types);
        return m.invoke(target, args);
    }

    static IDiagram createDeploymentDiagram(IPackage pkg, String name) throws Exception {
        Object umlPkg = pkg.getClass().getMethod("j").invoke(pkg);
        Object bObj = Class.forName("JP.co.esm.caddies.jomt.jsystem.c").getField("h").get(null);
        Object proj = bObj.getClass().getMethod("p").invoke(bObj);
        Object doc = proj.getClass().getField("doc").get(proj);

        Class<?> cmdCls = Class.forName("JP.co.esm.caddies.jomt.jcontrol.CreateDeploymentDiagramFromPrjCommand");
        Object cmd = cmdCls.getDeclaredConstructor().newInstance();
        cmdCls.getMethod("a", boolean.class).invoke(cmd, false);
        Class<?> umlElCls = Class.forName("JP.co.esm.caddies.uml.Foundation.Core.UModelElement");
        cmdCls.getMethod("a", umlElCls).invoke(cmd, umlPkg);
        Class<?> esCls = Class.forName("JP.co.esm.caddies.golf.model.EntityStore");
        cmdCls.getMethod("b", esCls).invoke(cmd, doc);
        Object udiagram = cmdCls.getMethod("h").invoke(cmd);
        Class<?> udiCls = Class.forName("JP.co.esm.caddies.uml.Foundation.Core.UDiagram");
        udiCls.getMethod("setNameString", String.class).invoke(udiagram, name);
        umlElCls.getMethod("ensureWellFormed").invoke(umlPkg);

        for (IDiagram d : pkg.getDiagrams()) {
            if (name.equals(d.getName())) return d;
        }
        throw new IllegalStateException("部署图创建后未在包中找到：" + name);
    }
}
