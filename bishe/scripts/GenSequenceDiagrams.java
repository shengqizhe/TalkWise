import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.SequenceDiagramEditor;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.editor.UseCaseModelEditor;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IDiagram;
import com.change_vision.jude.api.inf.model.IMessage;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.model.ISequenceDiagram;
import com.change_vision.jude.api.inf.model.ILifeline;
import com.change_vision.jude.api.inf.presentation.ILinkPresentation;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.presentation.IPresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 在 bishe.asta 的「顺序图」包中生成细化用例顺序图（共 17 张）。
 * 单用例各自一张；管理类用例（管理签到/管理用户/管理权限/管理系别/管理地点/管理讲座分类）
 * 每张图内包含该管理用例下的全部子功能。
 *
 * 所有后端类/接口/方法均取自项目实际代码；UI 页面与事件方法取自 frontend/src 实际 .vue 文件。
 *
 * 运行（在 bishe/scripts 目录下）：
 *   javac -encoding UTF-8 -cp "D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenSequenceDiagrams.java
 *   java -Dfile.encoding=UTF-8 -cp ".;D:/astah-UML/astah-professional/astah-pro.jar;D:/astah-UML/astah-professional/astah-api.jar" GenSequenceDiagrams ../bishe.asta
 */
public class GenSequenceDiagrams {

    static final String PKG_NAME = "顺序图";
    static final String[] REMOVED_DIAGRAMS = {
            "标记签到顺序图", "取消签到顺序图",
            "添加用户顺序图", "查询用户顺序图", "修改用户顺序图", "删除用户顺序图",
            "修改权限顺序图",
            "添加系别顺序图", "删除系别顺序图", "修改系别顺序图", "查询系别顺序图",
            "添加地点顺序图", "删除地点顺序图", "修改地点顺序图", "查询地点顺序图",
            "添加分类顺序图", "删除分类顺序图", "查询分类顺序图", "修改分类顺序图"
    };

    static class Step {
        boolean isReturn;
        String from, to, method, args, retType, label;
        int refCall;
        static Step call(String from, String to, String method, String args, String retType) {
            Step s = new Step();
            s.from = from; s.to = to; s.method = method;
            s.args = args == null ? "" : args; s.retType = retType;
            return s;
        }
        static Step ret(int refCall, String label) {
            Step s = new Step();
            s.isReturn = true; s.refCall = refCall; s.label = label == null ? "" : label;
            return s;
        }
    }

    static class Spec {
        String title, actorName;
        List<String> lines = new ArrayList<String>();
        List<Step> steps = new ArrayList<Step>();
        int callCount = 0;
        Spec(String title, String actorName) { this.title = title; this.actorName = actorName; }
        Spec line(String cls) { lines.add(cls); return this; }
        int call(String from, String to, String method, String args, String retType) {
            steps.add(Step.call(from, to, method, args, retType));
            return callCount++;
        }
        void ret(int callIdx, String label) { steps.add(Step.ret(callIdx, label)); }
    }

    static List<Spec> specs = new ArrayList<Spec>();

    public static void main(String[] args) {
        String projectPath = args.length > 0 ? args[0] : "../bishe.asta";
        try {
            buildSpecs();
            ProjectAccessor pa = AstahAPI.getAstahAPI().getProjectAccessor();
            pa.open(projectPath);
            IModel project = pa.getProject();

            TransactionManager.beginTransaction();
            BasicModelEditor me = ModelEditorFactory.getBasicModelEditor();
            UseCaseModelEditor ue = ModelEditorFactory.getUseCaseModelEditor();
            SequenceDiagramEditor de = pa.getDiagramEditorFactory().getSequenceDiagramEditor();

            IPackage pkg = null;
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    pkg = (IPackage) el;
                    break;
                }
            }
            if (pkg == null) pkg = me.createPackage(project, PKG_NAME);

            // 复用「用例模型」中的演员
            Map<String, IClass> actors = new HashMap<String, IClass>();
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && "用例模型".equals(el.getName())) {
                    for (INamedElement sub : ((IPackage) el).getOwnedElements()) {
                        if (sub instanceof IClass && isActorName(sub.getName())) {
                            actors.put(sub.getName(), (IClass) sub);
                        }
                    }
                }
            }
            for (Spec s : specs) {
                if (!actors.containsKey(s.actorName)) {
                    actors.put(s.actorName, ue.createActor(pkg, s.actorName));
                }
            }

            // 清理旧的 30 张拆分图以及本轮同名图
            List<String> toDelete = new ArrayList<String>(Arrays.asList(REMOVED_DIAGRAMS));
            for (Spec s : specs) toDelete.add(s.title + "顺序图");
            for (String name : toDelete) {
                for (IDiagram old : new ArrayList<IDiagram>(Arrays.asList(pkg.getDiagrams()))) {
                    if (name.equals(old.getName())) de.delete(old);
                }
            }

            for (Spec s : specs) generate(de, pkg, actors.get(s.actorName), s);

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已生成 " + specs.size() + " 张顺序图并保存");
            System.exit(0);
        } catch (Throwable e) {
            try { TransactionManager.abortTransaction(); } catch (Throwable ignore) {}
            System.err.println("FAILED: " + e);
            e.printStackTrace();
            System.exit(2);
        }
    }

    static boolean isActorName(String n) {
        return "学生".equals(n) || "教师".equals(n) || "管理员".equals(n) || "系统".equals(n);
    }

    static void generate(SequenceDiagramEditor de, IPackage pkg, IClass actor, Spec s) throws Exception {
        String dgName = s.title + "顺序图";
        ISequenceDiagram diagram = de.createSequenceDiagram(pkg, dgName);
        de.setDiagram(diagram);

        Map<String, INodePresentation> pres = new HashMap<String, INodePresentation>();
        double actorW = 84;
        List<String> keys = new ArrayList<String>();
        List<Double> wList = new ArrayList<Double>();
        keys.add("actor"); wList.add(actorW);
        for (String line : s.lines) {
            keys.add(line);
            wList.add(Math.max(104, textWidth(": " + line) + 24));
        }
        double gap = 38;
        double yStep = s.callCount > 9 ? 56 : 64;
        double lastY = 120 + Math.max(0, s.callCount - 1) * yStep;
        double lifelineLength = Math.max(300, lastY + 105);

        double cursor = 50;
        for (int i = 0; i < keys.size(); i++) {
            String key = keys.get(i);
            double w = wList.get(i);
            double cx = cursor + w / 2.0;
            INodePresentation lp;
            if ("actor".equals(key)) {
                lp = de.createLifeline("", cx);
                ((ILifeline) lp.getModel()).setBase(actor);
                try { lp.setWidth(Math.max(84, textWidth(" : " + s.actorName) + 20)); } catch (Throwable ignore) {}
            } else {
                lp = de.createLifeline(": " + key, cx);
                lp.setWidth(w);
            }
            try { lp.setProperty("lifeline_length", String.valueOf(lifelineLength)); } catch (Throwable ignore) {}
            pres.put(key, lp);
            cursor += w + gap;
        }

        List<ILinkPresentation> callPres = new ArrayList<ILinkPresentation>();
        int yIndex = 0, callsCreated = 0;
        for (Step st : s.steps) {
            if (!st.isReturn) {
                double y = 120 + yIndex * yStep;
                INodePresentation from = pres.get(st.from);
                INodePresentation to = pres.get(st.to);
                if (from == null || to == null) {
                    throw new IllegalStateException("lifeline not found: " + st.from + " -> " + st.to);
                }
                ILinkPresentation m = de.createMessage(st.method, from, to, y);
                IMessage model = (IMessage) m.getModel();
                model.setArgument(st.args == null ? "" : st.args);
                if (st.retType != null && st.retType.length() > 0) model.setReturnValue(st.retType);
                callPres.add(m);
                yIndex++;
                callsCreated++;
            } else {
                // Astah 的返回箭头固定位于原调用下方 25 处；只保留紧跟调用的叶子返回，避免嵌套错位
                if (st.refCall == callsCreated - 1) {
                    de.createReturnMessage(st.label, callPres.get(st.refCall));
                }
            }
        }

        // 隐藏顺序图框架
        for (IPresentation pr : new ArrayList<IPresentation>(Arrays.asList(diagram.getPresentations()))) {
            if (pr instanceof INodePresentation) {
                String lab = pr.getLabel();
                if ((lab != null && (lab.startsWith("sd ") || lab.contains(dgName))) || pr.getModel() == diagram) {
                    trySet(pr, "visibility", "false");
                    try {
                        Object ip = internalPresentation(pr);
                        ip.getClass().getMethod("setVisibility", boolean.class).invoke(ip, false);
                    } catch (Throwable ignore) {}
                }
            }
        }
    }

    static double textWidth(String s) {
        double w = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c > 255) w += 14.5;
            else if (c == ' ') w += 4.0;
            else if ("ilI.,:;'|!".indexOf(c) >= 0) w += 3.8;
            else if (c >= 'A' && c <= 'Z') w += 8.2;
            else w += 7.0;
        }
        return w;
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

    static void buildSpecs() {
        Spec s;

        // ==================== 单用例（11 张） ====================
        s = new Spec("报名讲座", "学生");
        s.line("StudentLectures").line("RegistrationController").line("RegistrationServiceImpl").line("LectureServiceImpl").line("RegistrationMapper");
        s.call("actor", "StudentLectures", "handleRegister", "lecture", null);
        int b = s.call("StudentLectures", "RegistrationController", "register", "userId: Long, lectureId: Long", "Result<Void>");
        s.call("RegistrationController", "RegistrationServiceImpl", "register", "userId: Long, lectureId: Long", "void");
        int d = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        int e = s.call("RegistrationServiceImpl", "RegistrationMapper", "selectCount", "queryWrapper: LambdaQueryWrapper<Registration>", "Long");
        s.ret(e, "count");
        s.call("RegistrationServiceImpl", "RegistrationServiceImpl", "save", "entity: Registration", "boolean");
        s.call("RegistrationServiceImpl", "LectureServiceImpl", "updateRegisteredCount", "id: Long, count: int", "void");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("取消报名", "学生");
        s.line("StudentRegistrations").line("RegistrationController").line("RegistrationServiceImpl").line("LectureServiceImpl").line("RegistrationMapper");
        s.call("actor", "StudentRegistrations", "handleCancel", "booking", null);
        b = s.call("StudentRegistrations", "RegistrationController", "cancel", "userId: Long, lectureId: Long", "Result<Void>");
        s.call("RegistrationController", "RegistrationServiceImpl", "cancel", "userId: Long, lectureId: Long", "void");
        d = s.call("RegistrationServiceImpl", "RegistrationMapper", "selectOne", "queryWrapper: LambdaQueryWrapper<Registration>", "Registration");
        s.ret(d, "registration");
        e = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(e, "lecture");
        s.call("RegistrationServiceImpl", "RegistrationServiceImpl", "updateById", "entity: Registration", "boolean");
        s.call("RegistrationServiceImpl", "LectureServiceImpl", "updateRegisteredCount", "id: Long, count: int", "void");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("签到", "学生");
        s.line("StudentRegistrations").line("RegistrationController").line("RegistrationServiceImpl").line("LectureServiceImpl").line("LocationServiceImpl").line("GeoUtil");
        s.call("actor", "StudentRegistrations", "handleCheckin", "booking", null);
        b = s.call("StudentRegistrations", "RegistrationController", "checkin", "registrationId: Long, latitude: Double, longitude: Double", "Result<Void>");
        s.call("RegistrationController", "RegistrationServiceImpl", "checkin", "registrationId: Long, latitude: Double, longitude: Double", "void");
        d = s.call("RegistrationServiceImpl", "RegistrationServiceImpl", "getById", "id: Serializable", "Registration");
        s.ret(d, "registration");
        e = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(e, "lecture");
        int f = s.call("RegistrationServiceImpl", "LocationServiceImpl", "getById", "id: Serializable", "Location");
        s.ret(f, "location");
        int g = s.call("RegistrationServiceImpl", "GeoUtil", "distanceMeters", "lat1: double, lng1: double, lat2: double, lng2: double", "double");
        s.ret(g, "distance");
        s.call("RegistrationServiceImpl", "RegistrationServiceImpl", "updateById", "entity: Registration", "boolean");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("评价讲座", "学生");
        s.line("StudentRegistrations").line("EvaluationController").line("EvaluationServiceImpl").line("LectureMapper").line("RegistrationMapper").line("EvaluationMapper");
        s.call("actor", "StudentRegistrations", "submitEvaluate", "", null);
        b = s.call("StudentRegistrations", "EvaluationController", "create", "evaluation: Evaluation", "Result<Void>");
        s.call("EvaluationController", "EvaluationServiceImpl", "createEvaluation", "evaluation: Evaluation", "void");
        d = s.call("EvaluationServiceImpl", "LectureMapper", "selectById", "id: Serializable", "Lecture");
        s.ret(d, "lecture");
        e = s.call("EvaluationServiceImpl", "RegistrationMapper", "selectCount", "queryWrapper: LambdaQueryWrapper<Registration>", "Long");
        s.ret(e, "regCount");
        f = s.call("EvaluationServiceImpl", "EvaluationMapper", "selectCount", "queryWrapper: LambdaQueryWrapper<Evaluation>", "Long");
        s.ret(f, "exists");
        s.call("EvaluationServiceImpl", "EvaluationServiceImpl", "save", "entity: Evaluation", "boolean");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("创建讲座", "教师");
        s.line("TeacherLectures").line("LectureController").line("LectureServiceImpl");
        s.call("actor", "TeacherLectures", "submitLecture", "", null);
        b = s.call("TeacherLectures", "LectureController", "publish", "lecture: Lecture", "Result<Void>");
        s.call("LectureController", "LectureServiceImpl", "publish", "lecture: Lecture", "void");
        s.call("LectureServiceImpl", "LectureServiceImpl", "save", "entity: Lecture", "boolean");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("发布讲座", "教师");
        s.line("TeacherLectures").line("LectureController").line("LectureServiceImpl").line("LectureMapper");
        s.call("actor", "TeacherLectures", "togglePublishStatus", "lecture, newStatus", null);
        b = s.call("TeacherLectures", "LectureController", "updatePublishStatus", "id: Long, publishStatus: Integer", "Result<Void>");
        s.call("LectureController", "LectureServiceImpl", "updatePublishStatus", "id: Long, publishStatus: Integer", "void");
        d = s.call("LectureServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        s.call("LectureServiceImpl", "LectureMapper", "updatePublishStatus", "lectureId: Long, publishStatus: Integer", "int");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("删除讲座", "教师");
        s.line("TeacherLectures").line("LectureController").line("LectureServiceImpl");
        s.call("actor", "TeacherLectures", "deleteLecture", "lecture", null);
        b = s.call("TeacherLectures", "LectureController", "cancel", "id: Long, reason: String", "Result<Void>");
        s.call("LectureController", "LectureServiceImpl", "cancel", "id: Long, reason: String", "void");
        d = s.call("LectureServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        s.call("LectureServiceImpl", "LectureServiceImpl", "updateById", "entity: Lecture", "boolean");
        s.call("LectureServiceImpl", "LectureServiceImpl", "update", "updateWrapper: LambdaUpdateWrapper<Lecture>", "boolean");
        s.ret(b, "Result.success()");
        specs.add(s);

        s = new Spec("查看报名信息", "教师");
        s.line("TeacherApplyList").line("RegistrationController").line("RegistrationServiceImpl").line("LectureServiceImpl").line("UserServiceImpl").line("DepartmentServiceImpl");
        s.call("actor", "TeacherApplyList", "loadRegistrations", "lectureId", null);
        b = s.call("TeacherApplyList", "RegistrationController", "getLectureRegistrations", "lectureId: Long", "Result<List<RegistrationUserDTO>>");
        int c = s.call("RegistrationController", "RegistrationServiceImpl", "getLectureRegistrations", "lectureId: Long", "List<RegistrationUserDTO>");
        d = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        e = s.call("RegistrationServiceImpl", "RegistrationServiceImpl", "list", "queryWrapper: LambdaQueryWrapper<Registration>", "List<Registration>");
        s.ret(e, "registrations");
        f = s.call("RegistrationServiceImpl", "UserServiceImpl", "listByIds", "ids: Collection<? extends Serializable>", "List<User>");
        s.ret(f, "users");
        g = s.call("RegistrationServiceImpl", "DepartmentServiceImpl", "listByIds", "ids: Collection<? extends Serializable>", "List<Department>");
        s.ret(g, "departments");
        s.ret(c, "resultList");
        s.ret(b, "Result.success(registrations)");
        specs.add(s);

        s = new Spec("导出名单", "教师");
        s.line("TeacherApplyList").line("RegistrationController").line("RegistrationServiceImpl").line("LectureServiceImpl");
        s.call("actor", "TeacherApplyList", "handleExport", "", null);
        b = s.call("TeacherApplyList", "RegistrationController", "exportRegistrationList", "lectureId: Long, response: HttpServletResponse", "void");
        c = s.call("RegistrationController", "RegistrationServiceImpl", "getRegistrationExportList", "lectureId: Long, currentUserId: Long", "List<RegistrationExportDTO>");
        d = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        e = s.call("RegistrationServiceImpl", "RegistrationServiceImpl", "getLectureRegistrations", "lectureId: Long", "List<RegistrationUserDTO>");
        s.ret(e, "registrations");
        s.ret(c, "list");
        specs.add(s);

        s = new Spec("查看讲座评价", "教师");
        s.line("TeacherEvaluations").line("EvaluationController").line("EvaluationServiceImpl").line("LectureMapper");
        s.call("actor", "TeacherEvaluations", "loadEvaluations", "", null);
        b = s.call("TeacherEvaluations", "EvaluationController", "page", "current: Integer, size: Integer, keyword: String, lectureId: Long, teacherId: Long, sort: String, order: String", "Result<Page<EvaluationDTO>>");
        c = s.call("EvaluationController", "EvaluationServiceImpl", "getEvaluationPage", "page: Page<Evaluation>, keyword: String, lectureId: Long, teacherId: Long, sort: String, order: String", "Page<EvaluationDTO>");
        d = s.call("EvaluationServiceImpl", "LectureMapper", "selectList", "queryWrapper: LambdaQueryWrapper<Lecture>", "List<Lecture>");
        s.ret(d, "teacherLectures");
        e = s.call("EvaluationServiceImpl", "EvaluationServiceImpl", "page", "page: Page<Evaluation>, queryWrapper: LambdaQueryWrapper<Evaluation>", "Page<Evaluation>");
        s.ret(e, "evaluationPage");
        s.ret(c, "resultPage");
        s.ret(b, "Result.success(resultPage)");
        specs.add(s);

        s = new Spec("审核讲座", "管理员");
        s.line("AdminAudit").line("LectureController").line("LectureServiceImpl").line("LectureMapper");
        s.call("actor", "AdminAudit", "approve", "lecture", null);
        b = s.call("AdminAudit", "LectureController", "audit", "id: Long, pass: Boolean, reason: String", "Result<Void>");
        s.call("LectureController", "LectureServiceImpl", "auditLecture", "id: Long, pass: boolean, reason: String", "void");
        d = s.call("LectureServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        s.call("LectureServiceImpl", "LectureMapper", "updateAuditStatus", "lectureId: Long, auditStatus: Integer", "int");
        s.ret(b, "Result.success()");
        specs.add(s);

        // ==================== 管理类用例（6 张，每张包含全部子功能） ====================

        // 管理签到：标记签到 + 取消签到
        s = new Spec("管理签到", "教师");
        s.line("TeacherApplyList").line("RegistrationController").line("RegistrationServiceImpl").line("LectureServiceImpl");
        s.call("actor", "TeacherApplyList", "handleCheckin", "reg, doCheckin=true", null);
        s.call("TeacherApplyList", "RegistrationController", "checkin", "registrationId: Long, latitude: Double, longitude: Double", "Result<Void>");
        s.call("RegistrationController", "RegistrationServiceImpl", "checkin", "registrationId: Long, latitude: Double, longitude: Double", "void");
        d = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        s.call("actor", "TeacherApplyList", "handleCheckin", "reg, doCheckin=false", null);
        s.call("TeacherApplyList", "RegistrationController", "cancelCheckin", "registrationId: Long", "Result<Void>");
        s.call("RegistrationController", "RegistrationServiceImpl", "cancelCheckin", "registrationId: Long", "void");
        d = s.call("RegistrationServiceImpl", "LectureServiceImpl", "getById", "id: Long", "Lecture");
        s.ret(d, "lecture");
        specs.add(s);

        // 管理用户：添加用户 + 查询用户 + 修改用户 + 删除用户
        s = new Spec("管理用户", "管理员");
        s.line("UserAdmin").line("UserAdminController").line("UserServiceImpl");
        s.call("actor", "UserAdmin", "handleSubmit", "", null);
        s.call("UserAdmin", "UserAdminController", "add", "role: String, user: User", "Result<Void>");
        s.call("UserAdminController", "UserServiceImpl", "save", "entity: User", "boolean");
        s.call("actor", "UserAdmin", "getUserList", "", null);
        s.call("UserAdmin", "UserAdminController", "list", "role: String, keyword: String, page: Integer, size: Integer", "Result<Page<User>>");
        s.call("UserAdminController", "UserServiceImpl", "page", "page: Page<User>, queryWrapper: LambdaQueryWrapper<User>", "Page<User>");
        s.call("actor", "UserAdmin", "submitEdit", "", null);
        s.call("UserAdmin", "UserAdminController", "update", "user: User", "Result<Void>");
        s.call("UserAdminController", "UserServiceImpl", "update", "updateWrapper: LambdaUpdateWrapper<User>", "boolean");
        s.call("actor", "UserAdmin", "handleDelete", "row", null);
        s.call("UserAdmin", "UserAdminController", "delete", "id: Long", "Result<Void>");
        s.call("UserAdminController", "UserServiceImpl", "removeById", "id: Serializable", "boolean");
        specs.add(s);

        // 管理权限：修改权限（项目实际为“将学生设为老师”的角色切换）
        s = new Spec("管理权限", "管理员");
        s.line("UserAdmin").line("UserAdminController").line("RoleServiceImpl").line("UserServiceImpl").line("UserRoleServiceImpl");
        s.call("actor", "UserAdmin", "setAsTeacher", "row", null);
        b = s.call("UserAdmin", "UserAdminController", "setAsTeacher", "id: Long", "Result<Void>");
        c = s.call("UserAdminController", "RoleServiceImpl", "getOne", "queryWrapper: LambdaQueryWrapper<Role>", "Role");
        s.ret(c, "teacherRole");
        d = s.call("UserAdminController", "UserServiceImpl", "getById", "id: Serializable", "User");
        s.ret(d, "user");
        s.call("UserAdminController", "UserServiceImpl", "updateById", "entity: User", "boolean");
        e = s.call("UserAdminController", "UserRoleServiceImpl", "count", "queryWrapper: LambdaQueryWrapper<UserRole>", "long");
        s.ret(e, "count");
        s.call("UserAdminController", "UserRoleServiceImpl", "save", "entity: UserRole", "boolean");
        f = s.call("UserAdminController", "RoleServiceImpl", "getOne", "queryWrapper: LambdaQueryWrapper<Role>", "Role");
        s.ret(f, "studentRole");
        s.call("UserAdminController", "UserRoleServiceImpl", "remove", "queryWrapper: LambdaQueryWrapper<UserRole>", "boolean");
        s.ret(b, "Result.success()");
        specs.add(s);

        // 管理系别：添加系别 + 查询系别 + 修改系别 + 删除系别
        s = new Spec("管理系别", "管理员");
        s.line("DepartmentManagement").line("DepartmentController").line("DepartmentServiceImpl");
        s.call("actor", "DepartmentManagement", "handleSubmit", "", null);
        s.call("DepartmentManagement", "DepartmentController", "createDepartment", "department: Department", "Result<Void>");
        s.call("DepartmentController", "DepartmentServiceImpl", "createDepartment", "department: Department", "boolean");
        s.call("actor", "DepartmentManagement", "getDepartmentList", "", null);
        s.call("DepartmentManagement", "DepartmentController", "searchDepartments", "keyword: String", "Result<List<Department>>");
        s.call("DepartmentController", "DepartmentServiceImpl", "searchDepartments", "keyword: String", "List<Department>");
        s.call("actor", "DepartmentManagement", "handleSubmit", "", null);
        s.call("DepartmentManagement", "DepartmentController", "updateDepartment", "department: Department", "Result<Void>");
        s.call("DepartmentController", "DepartmentServiceImpl", "updateDepartment", "department: Department", "void");
        s.call("actor", "DepartmentManagement", "handleDelete", "row", null);
        s.call("DepartmentManagement", "DepartmentController", "deleteDepartment", "id: Long", "Result<Void>");
        s.call("DepartmentController", "DepartmentServiceImpl", "deleteDepartment", "id: Long", "void");
        specs.add(s);

        // 管理地点：添加地点 + 查询地点 + 修改地点 + 删除地点
        s = new Spec("管理地点", "管理员");
        s.line("LocationManagement").line("LocationController").line("LocationServiceImpl");
        s.call("actor", "LocationManagement", "handleSubmit", "", null);
        s.call("LocationManagement", "LocationController", "createLocation", "location: Location", "Result<Void>");
        s.call("LocationController", "LocationServiceImpl", "createLocation", "location: Location", "void");
        s.call("actor", "LocationManagement", "getLocationList", "", null);
        s.call("LocationManagement", "LocationController", "getAllLocations", "", "Result<List<Location>>");
        s.call("LocationController", "LocationServiceImpl", "getAllLocations", "", "List<Location>");
        s.call("actor", "LocationManagement", "handleSubmit", "", null);
        s.call("LocationManagement", "LocationController", "updateLocation", "location: Location", "Result<Void>");
        s.call("LocationController", "LocationServiceImpl", "updateLocation", "location: Location", "void");
        s.call("actor", "LocationManagement", "handleDelete", "row", null);
        s.call("LocationManagement", "LocationController", "deleteLocation", "id: Long", "Result<Void>");
        s.call("LocationController", "LocationServiceImpl", "deleteLocation", "id: Long", "void");
        specs.add(s);

        // 管理讲座分类：添加分类 + 查询分类 + 修改分类 + 删除分类
        s = new Spec("管理讲座分类", "管理员");
        s.line("AdminCategory").line("LectureCategoryController").line("LectureCategoryServiceImpl");
        s.call("actor", "AdminCategory", "handleSubmit", "", null);
        s.call("AdminCategory", "LectureCategoryController", "create", "category: LectureCategory", "Result<LectureCategory>");
        s.call("LectureCategoryController", "LectureCategoryServiceImpl", "createCategory", "category: LectureCategory", "LectureCategory");
        s.call("actor", "AdminCategory", "loadData", "", null);
        s.call("AdminCategory", "LectureCategoryController", "list", "", "Result<List<LectureCategory>>");
        s.call("LectureCategoryController", "LectureCategoryServiceImpl", "list", "", "List<LectureCategory>");
        s.call("actor", "AdminCategory", "handleSubmit", "", null);
        s.call("AdminCategory", "LectureCategoryController", "update", "category: LectureCategory", "Result<Void>");
        s.call("LectureCategoryController", "LectureCategoryServiceImpl", "updateCategory", "category: LectureCategory", "void");
        s.call("actor", "AdminCategory", "handleDelete", "cat", null);
        s.call("AdminCategory", "LectureCategoryController", "delete", "id: Long", "Result<Void>");
        s.call("LectureCategoryController", "LectureCategoryServiceImpl", "deleteCategory", "id: Long", "void");
        specs.add(s);
    }
}
