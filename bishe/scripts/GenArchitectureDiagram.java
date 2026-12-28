import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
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

/**
 * 在 bishe.asta 的「系统架构图」包中生成系统分层架构图。
 * 样式仿照论文模板：左侧为分层标签，右侧为对应层的技术/组件卡片。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenArchitectureDiagram.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenArchitectureDiagram ../bishe.asta
 */
public class GenArchitectureDiagram {

    static final String PKG_NAME = "系统架构图";
    static final String DIAGRAM_NAME = "系统架构图";

    static final double MARGIN = 20;
    static final double LABEL_W = 68, LABEL_GAP = 14, CONTENT_W = 440;
    static final double CONTENT_X = MARGIN + LABEL_W + LABEL_GAP;
    static final double INNER_X = CONTENT_X + 10;

    static final String BORDER = "#6FAED2";
    static final String LABEL_BORDER = "#5B9BD5";
    static final String CARD_FILL = "#F8FBFE";
    static final String TEXT_BLUE = "#3A78A8";

    static class Box {
        double x, y, w, h;
        String text, fill, border, textColor;
        Box(double x, double y, double w, double h, String text, String fill, String border, String textColor) {
            this.x = x; this.y = y; this.w = w; this.h = h;
            this.text = text; this.fill = fill; this.border = border; this.textColor = textColor;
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

            List<Box> boxes = new ArrayList<Box>();

            // 1. 外框和左侧分层标签
            Object[][] rows = {
                    {"前端UI", 20.0, 96.0, "#EAF5FC"},
                    {"展示层", 126.0, 64.0, "#DEF3FC"},
                    {"业务层", 200.0, 64.0, "#D1F1FA"},
                    {"数据层", 274.0, 56.0, "#BFF0F8"}
            };
            for (Object[] r : rows) {
                double y = (Double) r[1], h = (Double) r[2];
                // 左侧标签框（白底蓝边）
                boxes.add(new Box(MARGIN, y, LABEL_W, h, (String) r[0], "#FFFFFF", LABEL_BORDER, TEXT_BLUE));
                // 右侧内容外框（浅蓝底蓝边）
                boxes.add(new Box(CONTENT_X, y, CONTENT_W, h, null, (String) r[3], BORDER, null));
            }

            // 2. 各层内部卡片
            // 前端UI：3 列 × 2 行
            String[][] frontCards = {
                    {"Vue 3", "Vite", "Element Plus"},
                    {"Pinia", "Vue Router", "Axios"}
            };
            double[][] frontPos = {
                    {112, 32}, {256, 32}, {400, 32},
                    {112, 72}, {256, 72}, {400, 72}
            };
            int fi = 0;
            for (String[] rowCards : frontCards) {
                for (String c : rowCards) {
                    boxes.add(new Box(frontPos[fi][0], frontPos[fi][1], 132, 32, c, CARD_FILL, BORDER, TEXT_BLUE));
                    fi++;
                }
            }

            // 展示层：3 张卡片
            String[] presentCards = {"GET 请求", "POST 请求", "WebSocket 消息"};
            double[] col3X = {112, 256, 400};
            for (int i = 0; i < presentCards.length; i++) {
                boxes.add(new Box(col3X[i], 142, 132, 32, presentCards[i], CARD_FILL, BORDER, TEXT_BLUE));
            }

            // 业务层：4 张不同宽度卡片
            String[] bizCards = {"Spring Boot 3.1.5", "Spring MVC", "Sa-Token", "LangChain4j"};
            double[] bizW = {134, 86, 76, 106};
            double bx = 112;
            for (int i = 0; i < bizCards.length; i++) {
                boxes.add(new Box(bx, 216, bizW[i], 32, bizCards[i], CARD_FILL, BORDER, TEXT_BLUE));
                bx += bizW[i] + 6;
            }

            // 数据层：3 张卡片
            String[] dataCards = {"MyBatis-Plus", "MySQL 8.0.33", "本地文件存储"};
            for (int i = 0; i < dataCards.length; i++) {
                boxes.add(new Box(col3X[i], 286, 132, 32, dataCards[i], CARD_FILL, BORDER, TEXT_BLUE));
            }

            // 3. 绘制所有框，再绘制居中文字
            for (Box b : boxes) {
                INodePresentation rect = de.createRect(new Point2D.Double(b.x, b.y), b.w, b.h);
                trySet(rect, "fill.color", b.fill);
                trySet(rect, "line.color", b.border);
            }
            for (Box b : boxes) {
                if (b.text == null) continue;
                INodePresentation txt = de.createText(b.text, new Point2D.Double(0, 0));
                trySet(txt, "fill.color", b.fill);
                trySet(txt, "line.color", b.fill);
                trySet(txt, "font.color", b.textColor);
                double tw = txt.getWidth(), th = txt.getHeight();
                txt.setLocation(new Point2D.Double(b.x + (b.w - tw) / 2.0, b.y + (b.h - th) / 2.0));
            }

            // 4. 隐藏类图默认图框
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

    static Object invoke(Object target, String name, Class<?>[] types, Object[] args) throws Exception {
        return target.getClass().getMethod(name, types).invoke(target, args);
    }
}
