import java.awt.geom.Point2D;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IAssociation;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IGeneralization;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 用 Astah API 自动生成类图（对应 JS 不可用的情况）。
 * 运行：java -cp "astah-pro.jar;astah-api.jar" -Djava.library.path=... GenDiagrams.java
 */
public class GenDiagrams {

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0]
                : "D:/opencode_data/20261215-TalkWise/bishe/bishe.asta";
        try {
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            ClassDiagramEditor de = pa.getDiagramEditorFactory().getClassDiagramEditor();

            // 1. 创建类
            IClass student = me.createClass(project, "学生");
            IClass lecture = me.createClass(project, "讲座");
            IClass teacher = me.createClass(project, "老师");

            // 2. 添加属性
            me.createAttribute(student, "学号", "String");
            me.createAttribute(student, "姓名", "String");
            me.createAttribute(lecture, "讲座编号", "int");
            me.createAttribute(lecture, "标题", "String");
            me.createAttribute(lecture, "讲座时间", "Date");
            me.createAttribute(lecture, "地点", "String");
            me.createAttribute(teacher, "工号", "String");
            me.createAttribute(teacher, "姓名", "String");

            // 3. 建立关联
            IAssociation signup = me.createAssociation(student, lecture, "报名", "0..*", "1");
            IAssociation hold   = me.createAssociation(teacher, lecture, "开设", "1", "0..*");

            // 4. 创建类图并摆放节点
            de.createClassDiagram(project, "自动生成类图");
            INodePresentation psTeacher = de.createNodePresentation(teacher, new Point2D.Double(60.0, 40.0));
            INodePresentation psLecture = de.createNodePresentation(lecture, new Point2D.Double(300.0, 120.0));
            INodePresentation psStudent = de.createNodePresentation(student, new Point2D.Double(60.0, 240.0));

            // 5. 画出关联连线
            de.createLinkPresentation(hold, psTeacher, psLecture);
            de.createLinkPresentation(signup, psStudent, psLecture);

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已生成「自动生成类图」并保存");

        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }
}
