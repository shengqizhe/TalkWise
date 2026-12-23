import java.awt.geom.Point2D;
import java.util.Arrays;
import java.util.HashSet;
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
 * 在已有「用例模型」包内生成「管理签到」用例图（教师 — 管理签到 — «include» 子用例）。
 * 复用包内已有的「教师」参与者；幂等：重跑会先删除旧的图与相关用例。
 */
public class GenManageCheckin {

    // 子用例: {名称, x, y}
    static final String[][] SUB_UCS = {
        {"标记签到",     "900", "180"},
        {"取消签到",     "1020", "330"},
        {"重置签到",     "1020", "480"},
        {"查看签到统计",  "900", "630"},
    };

    static final String PKG_NAME = "用例模型";          // 放进已有的「用例模型」包
    static final String DIAGRAM_NAME = "管理签到用例图";
    static final String MAIN_UC = "管理签到";
    static final Set<String> OWN_UCS = new HashSet<>(Arrays.asList(
            MAIN_UC, "标记签到", "取消签到", "重置签到", "查看签到统计"));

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

            // 幂等清理：删除本图中旧的同名图与本用例专属的用例（不动包内其他元素）
            for (INamedElement el : pkg.getOwnedElements()) {
                if (el instanceof IUseCase && OWN_UCS.contains(el.getName())) {
                    me.delete(el);
                }
            }
            for (IDiagram dg : pkg.getDiagrams()) {
                if (DIAGRAM_NAME.equals(dg.getName())) {
                    de.delete(dg);
                }
            }

            // 在「用例模型」包内创建图
            de.createUseCaseDiagram(pkg, DIAGRAM_NAME);

            // 参与者：复用包内已有的「教师」，没有才新建
            IClass teacher = null;
            for (INamedElement el : pkg.getOwnedElements()) {
                if (el instanceof IClass && "教师".equals(el.getName())) {
                    teacher = (IClass) el;
                    break;
                }
            }
            if (teacher == null) {
                teacher = ue.createActor(pkg, "教师");
            }
            INodePresentation psTeacher = de.createNodePresentation(teacher, pt("150", "400"));

            // 主用例：管理签到
            IUseCase manage = ue.createUseCase(pkg, MAIN_UC);
            INodePresentation psManage = de.createNodePresentation(manage, pt("480", "400"));

            // 教师 — 管理签到 关联
            com.change_vision.jude.api.inf.model.IAssociation assoc =
                    me.createAssociation(teacher, manage, "", "", "");
            de.createLinkPresentation(assoc, psTeacher, psManage);

            // 子用例 + «include»
            for (String[] s : SUB_UCS) {
                IUseCase sub = ue.createUseCase(pkg, s[0]);
                INodePresentation psSub = de.createNodePresentation(sub, pt(s[1], s[2]));

                IInclude inc = ue.createInclude(manage, sub, "");
                // 校验方向：includingCase 应是「管理签到」；若反了则删除重建
                if (inc.getIncludingCase() == null || !MAIN_UC.equals(inc.getIncludingCase().getName())) {
                    me.delete(inc);
                    inc = ue.createInclude(sub, manage, "");
                }
                de.createLinkPresentation(inc, psManage, psSub);
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已在「" + PKG_NAME + "」包内生成「" + DIAGRAM_NAME + "」");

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
