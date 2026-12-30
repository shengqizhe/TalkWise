import java.awt.geom.Point2D;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IAssociation;
import com.change_vision.jude.api.inf.model.IAttribute;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IOperation;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 重建 bishe.asta 中「业务实体关系图」包下的「业务实体关系图」。
 *
 * 按项目实际代码（com.example.lecture.entity 与 schema.sql）只保留 8 个核心业务实体类：
 *   Department / User / Role / Lecture / LectureCategory / Location / Registration / Evaluation
 * 去掉关联表、AI 辅助表以及项目代码中已不存在的 Permission / RolePermission / Interaction /
 * InterestTag / UserInterestTag，使类图与项目实际情况一致，并采用紧凑布局。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   "C:/Users/qizhe.shen/AppData/Local/astah/app/jre/bin/java.exe" ^
 *       -m jdk.compiler/com.sun.tools.javac.Main -encoding UTF-8 ^
 *       -cp "C:/Users/qizhe.shen/AppData/Local/astah/app/astah-pro.jar;C:/Users/qizhe.shen/AppData/Local/astah/app/astah-api.jar" ^
 *       -d C:/Users/qizhe.shen/AppData/Local/Temp/opencode/erwork/build RebuildBizEntity.java
 *   "C:/Users/qizhe.shen/AppData/Local/astah/app/jre/bin/java.exe" -Xmx384m -Dstdout.encoding=UTF-8 ^
 *       -cp "C:/Users/qizhe.shen/AppData/Local/Temp/opencode/erwork/build;C:/Users/qizhe.shen/AppData/Local/astah/app/astah-pro.jar;C:/Users/qizhe.shen/AppData/Local/astah/app/astah-api.jar" ^
 *       RebuildBizEntity ../bishe.asta
 */
public class RebuildBizEntity {

    static final String PKG_NAME = "业务实体关系图";
    static final String DIAGRAM_NAME = "业务实体关系图";

    static class Entity {
        String name;
        double x, y;
        String[][] attrs;
        String[][] ops;
        IClass cls;
        INodePresentation pres;
        Entity(String name, double x, double y, String[][] attrs, String[][] ops) {
            this.name = name; this.x = x; this.y = y; this.attrs = attrs; this.ops = ops;
        }
    }

    static Map<String, Entity> entities = new LinkedHashMap<String, Entity>();

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            ClassDiagramEditor de = pa.getDiagramEditorFactory().getClassDiagramEditor();

            for (INamedElement el : new ArrayList<INamedElement>(Arrays.asList(project.getOwnedElements()))) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    me.delete(el);
                }
            }
            IPackage root = me.createPackage(project, PKG_NAME);
            IDiagram diagram = de.createClassDiagram(root, DIAGRAM_NAME);
            de.setDiagram(diagram);
            entities.clear();

            buildEntityData();
            for (Entity e : entities.values()) createEntity(me, de, root, e);

            // ==================== 关联关系（字段来自实际实体类） ====================
            // 用户与权限
            assoc(me, de, "Department", "User", "- departmentId");
            assoc(me, de, "User", "Role", "- roleId", 878.0, 560.0);
            // 讲座与基础数据
            assoc(me, de, "LectureCategory", "Lecture", "- categoryId", 192.0, 110.0);
            assoc(me, de, "LectureCategory", "LectureCategory", "- parentId");
            assoc(me, de, "Location", "Lecture", "- locationId", 448.0, 224.0);
            assoc(me, de, "User", "Lecture", "- organizerId");
            // 报名与评价
            assoc(me, de, "User", "Registration", "- userId");
            assoc(me, de, "Lecture", "Registration", "- lectureId");
            assoc(me, de, "User", "Evaluation", "- userId");
            assoc(me, de, "Lecture", "Evaluation", "- lectureId");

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

            for (Entity e : entities.values()) {
                System.out.println("ENTITY " + e.name + " loc=" + e.pres.getLocation()
                        + " w=" + e.pres.getWidth() + " h=" + e.pres.getHeight());
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已在「" + PKG_NAME + "」包中重建「" + DIAGRAM_NAME + "」并保存");
            System.out.println("实体类=" + entities.size() + " 关联=" + 10);
            System.exit(0);
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static void buildEntityData() {
        // 位置为类框左上角坐标；尺寸由 Astah 按字段自动计算
        add("LectureCategory", 40, 30, new String[][]{
                {"id", "Long"}, {"parentId", "Long"}, {"categoryName", "String"},
                {"level", "Integer"}, {"heatScore", "Double"}
        }, null);
        add("Location", 540, 30, new String[][]{
                {"id", "Long"}, {"name", "String"}, {"schoolName", "String"},
                {"longitude", "BigDecimal"}, {"latitude", "BigDecimal"},
                {"type", "String"}, {"capacity", "Integer"}, {"address", "String"}
        }, null);
        add("Lecture", 250, 130, new String[][]{
                {"id", "Long"}, {"title", "String"}, {"speaker", "String"},
                {"categoryId", "Long"}, {"locationId", "Long"},
                {"lectureTime", "LocalDateTime"}, {"durationMinutes", "Integer"},
                {"capacity", "Integer"}, {"registeredCount", "Integer"},
                {"organizerId", "Long"}, {"status", "Integer"},
                {"publishStatus", "Integer"}, {"auditStatus", "Integer"}
        }, new String[][]{
                {"effectiveDurationMinutes", "int"}, {"endTime", "LocalDateTime"}
        });
        add("Evaluation", 760, 110, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"lectureId", "Long"},
                {"score", "BigDecimal"}, {"content", "String"},
                {"sentimentScore", "BigDecimal"}, {"improvementSuggestion", "String"}
        }, null);
        add("Registration", 250, 460, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"lectureId", "Long"},
                {"registerTime", "LocalDateTime"}, {"cancelTime", "LocalDateTime"},
                {"status", "Integer"}, {"checkinStatus", "Integer"}, {"checkinTime", "LocalDateTime"}
        }, null);
        add("User", 700, 480, new String[][]{
                {"id", "Long"}, {"username", "String"}, {"realName", "String"},
                {"studentTeacherId", "String"}, {"email", "String"}, {"phone", "String"},
                {"departmentId", "Long"}
        }, null);
        add("Department", 700, 700, new String[][]{
                {"id", "Long"}, {"departmentName", "String"}, {"description", "String"}
        }, null);
        add("Role", 930, 510, new String[][]{
                {"id", "Long"}, {"roleName", "String"}, {"roleDescription", "String"}
        }, null);
    }

    static void add(String name, double x, double y, String[][] attrs, String[][] ops) {
        entities.put(name, new Entity(name, x, y, attrs, ops));
    }

    static void createEntity(BasicModelEditor me, ClassDiagramEditor de, IPackage root, Entity e) throws Exception {
        IClass cls = me.createClass(root, e.name);
        e.cls = cls;
        for (String[] a : e.attrs) {
            IAttribute attr = me.createAttribute(cls, a[0], a[1]);
            try { attr.setVisibility(INamedElement.PRIVATE_VISIBILITY); } catch (Throwable ignore) {}
        }
        if (e.ops != null) {
            for (String[] op : e.ops) {
                me.createOperation(cls, op[0], op[1]);
            }
        }
        INodePresentation pres = de.createNodePresentation(cls, new Point2D.Double(e.x, e.y));
        trySet(pres, "fill.color", "#FFF7CC");
        trySet(pres, "line.color", "#333333");
        trySet(pres, "font.color", "#222222");
        e.pres = pres;
    }

    static void assoc(BasicModelEditor me, ClassDiagramEditor de,
                      String parentKey, String childKey, String label) throws Exception {
        assoc(me, de, parentKey, childKey, label, null, null);
    }

    static void assoc(BasicModelEditor me, ClassDiagramEditor de,
                      String parentKey, String childKey, String label,
                      Double labelX, Double labelY) throws Exception {
        Entity parent = entities.get(parentKey);
        Entity child = entities.get(childKey);
        if (parent == null || child == null) {
            throw new IllegalStateException("entity not found: " + parentKey + " -> " + childKey);
        }
        IAssociation a = me.createAssociation(parent.cls, child.cls, label, "", "");
        IAttribute[] ends = a.getMemberEnds();
        if (ends.length == 2) {
            if (parent == child) {
                try { ends[0].setNavigability("Unspecified"); ends[1].setNavigability("Navigable"); } catch (Throwable ignore) {}
            } else {
                for (IAttribute end : ends) {
                    boolean isChild = end.getType() == child.cls;
                    try { end.setNavigability(isChild ? "Navigable" : "Unspecified"); } catch (Throwable ignore) {}
                }
            }
        }
        ILinkPresentation link = de.createLinkPresentation(a, parent.pres, child.pres);
        trySet(link, "name_direction_visibility", "false");
        trySet(link, "line.color", "#333333");
        trySet(link, "font.color", "#222222");
        if (labelX != null) trySet(link, "name.point.x", String.valueOf(labelX));
        if (labelY != null) trySet(link, "name.point.y", String.valueOf(labelY));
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
