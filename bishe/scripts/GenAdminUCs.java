import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.editor.UseCaseDiagramEditor;
import com.change_vision.jude.api.inf.editor.UseCaseModelEditor;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IInclude;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.model.IUseCase;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 批量生成管理类细化用例图（管理员 — 管理XX — «include» 增删改查子用例），
 * 全部放在已有「用例模型」包内，复用「管理员」参与者，幂等可重跑。
 */
public class GenAdminUCs {

    static class Spec {
        String main;          // 主用例名
        String actor = "管理员";
        String[][] subs;      // 子用例 {名称, x, y}
        Spec(String main, String[][] subs) { this.main = main; this.subs = subs; }
    }

    static final String PKG_NAME = "用例模型";
    static final String[] ACTORS = {"管理员"};

    // 五张图的定义
    static final List<Spec> SPECS = new ArrayList<>(Arrays.asList(
        new Spec("管理用户", new String[][]{
            {"添加用户", "900", "140"}, {"删除用户", "1050", "260"},
            {"修改用户", "1050", "430"}, {"查询用户", "900", "560"},
            {"批量导入用户", "740", "660"}}),
        new Spec("管理权限", new String[][]{
            {"添加权限", "900", "180"}, {"删除权限", "1020", "330"},
            {"修改权限", "1020", "480"}, {"查询权限", "900", "630"}}),
        new Spec("管理系别", new String[][]{
            {"添加系别", "900", "180"}, {"删除系别", "1020", "330"},
            {"修改系别", "1020", "480"}, {"查询系别", "900", "630"}}),
        new Spec("管理地点", new String[][]{
            {"添加地点", "900", "180"}, {"删除地点", "1020", "330"},
            {"修改地点", "1020", "480"}, {"查询地点", "900", "630"}}),
        new Spec("管理讲座分类", new String[][]{
            {"添加分类", "900", "180"}, {"删除分类", "1020", "330"},
            {"修改分类", "1020", "480"}, {"查询分类", "900", "630"}}),
        // 备用：管理签到（保持既有图不变，此处仅登记名称便于幂等）
        new Spec("管理签到", new String[][]{
            {"标记签到", "900", "180"}, {"取消签到", "1020", "330"},
            {"重置签到", "1020", "480"}, {"查看签到统计", "900", "630"}})
    ));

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

            // 找到（或创建）「用例模型」包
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

            // 复用「管理员」参与者
            IClass admin = null;
            for (INamedElement el : pkg.getOwnedElements()) {
                if (el instanceof IClass && "管理员".equals(el.getName())) {
                    admin = (IClass) el;
                    break;
                }
            }
            if (admin == null) {
                admin = ue.createActor(pkg, "管理员");
            }

            int created = 0;
            for (Spec spec : SPECS) {
                String diagramName = spec.main + "用例图";

                // 收集该图专属用例名（主用例 + 子用例）
                Set<String> own = new HashSet<>();
                own.add(spec.main);
                for (String[] s : spec.subs) own.add(s[0]);

                // 幂等清理：删除旧图与该图专属用例
                for (INamedElement el : new ArrayList<>(Arrays.asList(pkg.getOwnedElements()))) {
                    if (el instanceof IUseCase && own.contains(el.getName())) {
                        me.delete(el);
                    }
                }
                for (IDiagram dg : pkg.getDiagrams()) {
                    if (diagramName.equals(dg.getName())) {
                        de.delete(dg);
                    }
                }

                // 跳过已存在的管理签到图（由 GenManageCheckin 维护）
                if ("管理签到".equals(spec.main)) {
                    boolean exists = false;
                    for (IDiagram dg : pkg.getDiagrams()) {
                        if (diagramName.equals(dg.getName())) { exists = true; break; }
                    }
                    if (exists) continue;
                }

                // 创建图
                de.createUseCaseDiagram(pkg, diagramName);
                INodePresentation psActor = de.createNodePresentation(admin, pt("150", "400"));

                // 主用例
                IUseCase main = ue.createUseCase(pkg, spec.main);
                INodePresentation psMain = de.createNodePresentation(main, pt("480", "400"));
                com.change_vision.jude.api.inf.model.IAssociation assoc =
                        me.createAssociation(admin, main, "", "", "");
                de.createLinkPresentation(assoc, psActor, psMain);

                // 子用例 + «include»
                for (String[] s : spec.subs) {
                    IUseCase sub = ue.createUseCase(pkg, s[0]);
                    INodePresentation psSub = de.createNodePresentation(sub, pt(s[1], s[2]));
                    IInclude inc = ue.createInclude(main, sub, "");
                    if (inc.getIncludingCase() == null || !spec.main.equals(inc.getIncludingCase().getName())) {
                        me.delete(inc);
                        inc = ue.createInclude(sub, main, "");
                    }
                    de.createLinkPresentation(inc, psMain, psSub);
                }
                created++;
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已生成 " + created + " 张管理类用例图");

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
}
