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
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 在 bishe.asta 的「业务实体关系图」包中绘制业务实体类关系图（仿论文实体类关系图样例样式）。
 * 实体与字段均来自项目实际 schema.sql / entity 包（共 16 张表）；
 * 样例文字中的“学生档案、企业、简历、岗位”等属于其他系统模板，本项目按实际业务实体绘制。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenBusinessEntityDiagram.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenBusinessEntityDiagram ../bishe.asta
 */
public class GenBusinessEntityDiagram {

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

            // ==================== 关联关系（实际外键/角色字段，箭头指向子实体） ====================
            assoc(me, de, "Department", "User", "- departmentId");
            assoc(me, de, "Role", "UserRole", "- roleId");
            assoc(me, de, "User", "UserRole", "- userId");
            assoc(me, de, "Role", "RolePermission", "- roleId");
            assoc(me, de, "Permission", "RolePermission", "- permissionId");
            assoc(me, de, "User", "UserInterestTag", "- userId");
            assoc(me, de, "InterestTag", "UserInterestTag", "- tagId");
            assoc(me, de, "User", "PendingAction", "- userId");

            assoc(me, de, "Department", "Lecture", "- hostDepartmentId");
            assoc(me, de, "User", "Lecture", "- organizerId");
            assoc(me, de, "LectureCategory", "Lecture", "- categoryId");
            assoc(me, de, "Location", "Lecture", "- locationId");
            assoc(me, de, "SchoolProfile", "Location", "- schoolName");
            assoc(me, de, "LectureCategory", "LectureCategory", "- parentId");

            assoc(me, de, "User", "Registration", "- userId");
            assoc(me, de, "Lecture", "Registration", "- lectureId");
            assoc(me, de, "User", "Evaluation", "- userId");
            assoc(me, de, "Lecture", "Evaluation", "- lectureId");
            assoc(me, de, "Lecture", "Interaction", "- lectureId");
            assoc(me, de, "User", "Interaction", "- questionUserId", 730.0, 500.0);
            assoc(me, de, "User", "Interaction", "- answerUserId", 880.0, 640.0);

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

            // 打印实体实际尺寸以便检查布局
            for (Entity e : entities.values()) {
                System.out.println("ENTITY " + e.name + " loc=" + e.pres.getLocation() + " w=" + e.pres.getWidth() + " h=" + e.pres.getHeight());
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

    static void buildEntityData() {
        add("Department", 90, 50, new String[][]{
                {"id", "Long"}, {"departmentName", "String"}, {"description", "String"}
        }, null);
        add("User", 640, 40, new String[][]{
                {"id", "Long"}, {"username", "String"}, {"realName", "String"},
                {"studentTeacherId", "String"}, {"email", "String"}, {"phone", "String"},
                {"departmentId", "Long"}
        }, null);
        add("PendingAction", 960, 25, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"type", "String"},
                {"status", "String"}, {"targetId", "Long"}
        }, null);
        add("Role", 1300, 40, new String[][]{
                {"id", "Long"}, {"roleName", "String"}, {"roleDescription", "String"}
        }, null);
        add("Permission", 1580, 40, new String[][]{
                {"id", "Long"}, {"permissionCode", "String"}, {"permissionName", "String"}
        }, null);

        add("InterestTag", 70, 290, new String[][]{
                {"id", "Long"}, {"tagName", "String"}, {"type", "Integer"}, {"confidenceScore", "BigDecimal"}
        }, null);
        add("UserInterestTag", 330, 300, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"tagId", "Long"}, {"weight", "BigDecimal"}
        }, null);
        add("UserRole", 1290, 270, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"roleId", "Long"}
        }, null);
        add("RolePermission", 1560, 270, new String[][]{
                {"id", "Long"}, {"roleId", "Long"}, {"permissionId", "Long"}
        }, null);

        add("SchoolProfile", 70, 540, new String[][]{
                {"id", "Long"}, {"schoolName", "String"},
                {"minRoomCapacity", "Integer"}, {"maxRoomCapacity", "Integer"}
        }, null);
        add("Location", 330, 590, new String[][]{
                {"id", "Long"}, {"name", "String"}, {"schoolName", "String"},
                {"longitude", "BigDecimal"}, {"latitude", "BigDecimal"},
                {"type", "String"}, {"capacity", "Integer"}, {"address", "String"}
        }, null);
        add("Lecture", 1040, 430, new String[][]{
                {"id", "Long"}, {"title", "String"}, {"speaker", "String"},
                {"categoryId", "Long"}, {"hostDepartmentId", "Long"}, {"locationId", "Long"},
                {"lectureTime", "LocalDateTime"}, {"durationMinutes", "Integer"},
                {"capacity", "Integer"}, {"registeredCount", "Integer"},
                {"organizerId", "Long"}, {"status", "Integer"},
                {"publishStatus", "Integer"}, {"auditStatus", "Integer"}
        }, new String[][]{
                {"effectiveDurationMinutes", "int"}, {"endTime", "LocalDateTime"}
        });
        add("LectureCategory", 1390, 520, new String[][]{
                {"id", "Long"}, {"parentId", "Long"}, {"categoryName", "String"},
                {"level", "Integer"}, {"heatScore", "Double"}
        }, null);

        add("Evaluation", 330, 860, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"lectureId", "Long"},
                {"score", "BigDecimal"}, {"content", "String"},
                {"sentimentScore", "BigDecimal"}, {"improvementSuggestion", "String"}
        }, null);
        add("Registration", 660, 880, new String[][]{
                {"id", "Long"}, {"userId", "Long"}, {"lectureId", "Long"},
                {"registerTime", "LocalDateTime"}, {"cancelTime", "LocalDateTime"},
                {"status", "Integer"}, {"checkinStatus", "Integer"}, {"checkinTime", "LocalDateTime"}
        }, null);
        add("Interaction", 950, 850, new String[][]{
                {"id", "Long"}, {"lectureId", "Long"}, {"questionUserId", "Long"},
                {"answerUserId", "Long"}, {"content", "String"}, {"isQuestion", "Integer"}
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
