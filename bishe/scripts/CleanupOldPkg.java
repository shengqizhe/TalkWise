import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/** 清理：删除旧的顶层「管理签到用例」包（图已迁入「用例模型」包） */
public class CleanupOldPkg {
    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();
            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && "管理签到用例".equals(el.getName())) {
                    me.delete(el);
                    System.out.println("已删除旧包: 管理签到用例");
                }
            }
            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK");
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            System.exit(2);
        }
    }
}
