import java.awt.geom.Point2D;
import java.util.LinkedHashMap;
import java.util.Map;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.editor.UseCaseDiagramEditor;
import com.change_vision.jude.api.inf.editor.UseCaseModelEditor;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IAssociation;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.model.IUseCase;
import com.change_vision.jude.api.inf.model.IUseCaseDiagram;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 按《表2.1 用例摘要描述》自动生成系统用例图。
 * 参与者：学生、教师、管理员、系统(AI)。
 * 用法: java ... GenUseCase.java [projectPath]
 */
public class GenUseCase {

    // ===== 用例定义: {名称, x, y}（坐标已通过连线避让几何校验）=====

    // 学生的用例（左侧圆弧分布）
    static final String[][] STUDENT_UCS = {
        {"浏览/搜索讲座", "170", "200"},
        {"报名讲座",     "60",  "350"},
        {"取消报名",     "50",  "700"},
        {"签到",        "110", "860"},
        {"评价讲座",     "300", "960"},
        {"查看地点导航",  "430", "880"},
        {"查看消息",     "350", "120"},
    };
    // 教师的用例（右侧圆弧分布）
    static final String[][] TEACHER_UCS = {
        {"创建讲座",     "1460", "170"},
        {"发布讲座",     "1620", "250"},
        {"取消讲座",     "1670", "420"},
        {"导出名单",     "1620", "590"},
        {"查看报名信息",  "1470", "680"},
        {"管理签到",     "1310", "720"},
        {"查看讲座评价",  "1150", "720"},
    };
    // 管理员的用例（底部圆弧分布）
    static final String[][] ADMIN_UCS = {
        {"用户管理",     "550",  "950"},
        {"管理权限",     "560",  "1090"},
        {"管理系别",     "760",  "1130"},
        {"管理地点",     "960",  "1120"},
        {"管理讲座分类",  "1130", "1030"},
        {"统计数据",     "1230", "930"},
        {"配置系统",     "1290", "830"},
    };
    // 系统(AI)的用例（中部）
    static final String[][] AI_UCS = {
        {"AI操作",     "560",  "720"},
        {"个性化推荐",   "600",  "400"},
        {"生成讲座内容",  "1130", "320"},
        {"分析评价",     "1150", "500"},
        {"推送消息",     "760",  "150"},
    };
    // 公共用例
    static final String[][] COMMON_UCS = {
        {"登录", "700", "280"},
    };
    // 参与者位置: {名称, x, y}
    static final String[][] ACTORS = {
        {"学生",   "170",  "560"},
        {"系统",   "860",  "560"},
        {"教师",   "1520", "470"},
        {"管理员",  "850",  "1020"},
    };

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            UseCaseModelEditor ue = ModelEditorFactory.getUseCaseModelEditor();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            UseCaseDiagramEditor de = pa.getDiagramEditorFactory().getUseCaseDiagramEditor();

            // 幂等：先删除旧的「用例模型」包（连同其中的图），再重新生成
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && "用例模型".equals(el.getName())) {
                    me.delete(el);
                }
            }

            // 独立包，避免与已有元素重名
            IPackage pkg = me.createPackage(project, "用例模型");
            IUseCaseDiagram diag = de.createUseCaseDiagram(pkg, "系统用例图");

            // ---- 创建参与者 ----
            Map<String, INodePresentation> actorNodes = new LinkedHashMap<>();
            Map<String, IClass> actors = new LinkedHashMap<>();
            for (String[] a : ACTORS) {
                IClass actor = ue.createActor(pkg, a[0]);
                actors.put(a[0], actor);
                actorNodes.put(a[0], de.createNodePresentation(actor, pt(a[1], a[2])));
            }

            // ---- 创建用例（模型 + 图上节点） ----
            Map<String, IUseCase> ucs = new LinkedHashMap<>();
            Map<String, INodePresentation> nodes = new LinkedHashMap<>();
            createUCs(ue, de, pkg, ucs, nodes, STUDENT_UCS);
            createUCs(ue, de, pkg, ucs, nodes, TEACHER_UCS);
            createUCs(ue, de, pkg, ucs, nodes, ADMIN_UCS);
            createUCs(ue, de, pkg, ucs, nodes, AI_UCS);
            createUCs(ue, de, pkg, ucs, nodes, COMMON_UCS);

            // ---- 参与者-用例 关联 ----
            IClass student = actors.get("学生");
            IClass teacher = actors.get("教师");
            IClass admin   = actors.get("管理员");
            IClass sys     = actors.get("系统");

            for (String[] u : STUDENT_UCS) associate(me, de, student, u[0], ucs, nodes, actorNodes);
            for (String[] u : TEACHER_UCS) associate(me, de, teacher, u[0], ucs, nodes, actorNodes);
            for (String[] u : ADMIN_UCS)   associate(me, de, admin,   u[0], ucs, nodes, actorNodes);
            // 系统(AI)拥有的用例
            for (String[] u : AI_UCS)      associate(me, de, sys,    u[0], ucs, nodes, actorNodes);
            // AI 用例由对应角色共同发起（见用例摘要备注）
            associate(me, de, student, "AI操作", ucs, nodes, actorNodes);
            associate(me, de, student, "个性化推荐", ucs, nodes, actorNodes);
            associate(me, de, teacher, "AI操作", ucs, nodes, actorNodes);
            associate(me, de, teacher, "生成讲座内容", ucs, nodes, actorNodes);
            associate(me, de, teacher, "评价情感分析", ucs, nodes, actorNodes);
            // 公共用例：三角色均需登录（账号由管理员统一管理，无自助注册）
            associate(me, de, student, "登录", ucs, nodes, actorNodes);
            associate(me, de, teacher, "登录", ucs, nodes, actorNodes);
            associate(me, de, admin,   "登录", ucs, nodes, actorNodes);
            // 查看消息：学生与管理员均可查看
            associate(me, de, admin, "查看消息", ucs, nodes, actorNodes);

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已按用例摘要生成「系统用例图」并保存到 " + projectPath);

        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static Point2D pt(String x, String y) {
        return new Point2D.Double(Double.parseDouble(x), Double.parseDouble(y));
    }

    static void createUCs(UseCaseModelEditor ue, UseCaseDiagramEditor de, IPackage pkg,
            Map<String, IUseCase> ucs, Map<String, INodePresentation> nodes, String[][] defs) throws Exception {
        for (String[] d : defs) {
            IUseCase uc = ue.createUseCase(pkg, d[0]);
            ucs.put(d[0], uc);
            nodes.put(d[0], de.createNodePresentation(uc, pt(d[1], d[2])));
        }
    }

    static void associate(BasicModelEditor me, UseCaseDiagramEditor de, IClass actor, String ucName,
            Map<String, IUseCase> ucs, Map<String, INodePresentation> nodes,
            Map<String, INodePresentation> actorNodes) throws Exception {
        IAssociation assoc = me.createAssociation(actor, ucs.get(ucName), "", "", "");
        de.createLinkPresentation(assoc, actorNodes.get(actor.getName()), nodes.get(ucName));
    }
}
