import java.awt.geom.Point2D;
import java.util.LinkedHashMap;
import java.util.Map;

import com.change_vision.jude.api.inf.AstahAPI;
import com.change_vision.jude.api.inf.editor.BasicModelEditor;
import com.change_vision.jude.api.inf.editor.ClassDiagramEditor;
import com.change_vision.jude.api.inf.editor.ModelEditorFactory;
import com.change_vision.jude.api.inf.editor.TransactionManager;
import com.change_vision.jude.api.inf.model.IAttribute;
import com.change_vision.jude.api.inf.model.IClass;
import com.change_vision.jude.api.inf.model.IModel;
import com.change_vision.jude.api.inf.model.INamedElement;
import com.change_vision.jude.api.inf.model.IPackage;
import com.change_vision.jude.api.inf.presentation.INodePresentation;
import com.change_vision.jude.api.inf.project.ProjectAccessor;

/**
 * 按数据库 schema.sql（university_lecture_management，21 张表）自动生成中文领域模型（类图）。
 * 21 个类、29 条关联（含重数，可空外键用 0..1）。
 * 与 bishe.asta 中当前「领域模型」图完全一致（类名/属性/关联/重数/布局坐标）。
 * 用法: java ... GenDomainModel.java [projectPath]
 */
public class GenDomainModel {

    // ===== 类定义: {名称, x, y, 属性名:类型, ...} =====
    static final String[][] CLASSES = {
        // 用户中心
        {"用户", "450", "800",
            "编号:long", "用户名:String", "密码:String", "真实姓名:String", "学号/教师编号:String",
            "邮箱:String", "手机号:String", "头像:String", "职称:String", "个人简介:String",
            "兴趣标签JSON:String", "系别编号:long", "参与度评分:decimal",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"系别", "412", "337",
            "编号:long", "系别名称:String", "系别描述:String",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"角色", "175", "792",
            "编号:long", "角色名称:String", "角色描述:String",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"用户角色", "287", "952",
            "编号:long", "用户编号:long", "角色编号:long",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"角色权限", "125", "988",
            "编号:long", "角色编号:long", "权限编号:long",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"权限", "60", "1176",
            "编号:long", "权限编码:String", "权限名称:String",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"消息", "108", "573",
            "编号:long", "类型:int", "标题:String", "内容:String", "发送者编号:long",
            "发送渠道:int", "发送状态:int", "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"消息用户", "313", "573",
            "编号:long", "消息编号:long", "用户编号:long", "阅读状态:int", "阅读时间:Date",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        // 讲座中心
        {"讲座", "986", "462",
            "编号:long", "标题:String", "摘要:String", "内容:String", "SEO标题:String", "关键词:String",
            "类别编号:long", "主办系别编号:long", "主讲人:String", "地点编号:long", "讲座时间:Date",
            "时长分钟:int", "容量:int", "已报名人数:int", "组织者编号:long", "宣传图片:String",
            "状态:int", "发布状态:int", "推荐分数:decimal",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"讲座类别", "1170", "860",
            "编号:long", "父类别编号:long", "类别名称:String", "级别:int", "热度评分:decimal",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"地点", "1235", "621",
            "编号:long", "名称:String", "所属学校:String", "经度:decimal", "纬度:decimal",
            "类型:String", "容量:int", "详细地址:String", "创建时间:Date", "更新时间:Date"},
        {"学校画像", "1176", "415",
            "编号:long", "学校名称:String", "画像内容:String", "最小教室容量:int", "最大教室容量:int",
            "创建时间:Date", "更新时间:Date"},
        // 用户-讲座 之间的关联实体
        {"报名记录", "572", "504",
            "编号:long", "用户编号:long", "讲座编号:long", "报名时间:Date", "取消时间:Date",
            "状态:int", "签到状态:int", "签到时间:Date", "推荐理由:String",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"互动", "864", "860",
            "编号:long", "讲座编号:long", "提问用户编号:long", "回答用户编号:long",
            "内容:String", "是否提问:int", "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"签到", "1078", "1102",
            "编号:long", "用户编号:long", "讲座编号:long", "签到时间:Date", "签到方式:int",
            "状态:int", "人脸识别分数:decimal", "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"评价", "702", "652",
            "编号:long", "用户编号:long", "讲座编号:long", "评分:decimal", "评价内容:String",
            "情感分数:decimal", "改进建议:String", "是否删除:int", "创建时间:Date", "更新时间:Date"},
        // AI 相关
        {"兴趣标签", "542", "1223",
            "编号:long", "标签名称:String", "类型:int", "置信度:decimal",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"用户标签", "403", "1131",
            "编号:long", "用户编号:long", "标签编号:long", "权重:decimal",
            "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"推荐记录", "883", "1130",
            "编号:long", "用户编号:long", "讲座编号:long", "推荐时间:Date", "匹配分数:decimal",
            "推荐渠道:int", "状态:int", "是否删除:int", "创建时间:Date", "更新时间:Date"},
        {"待确认动作", "241", "1131",
            "编号:long", "用户编号:long", "动作类型:String", "动作草稿:String", "状态:String",
            "生成讲座编号:long", "目标讲座编号:long", "创建时间:Date", "更新时间:Date"},
        {"Agent任务", "680", "1161",
            "编号:long", "用户编号:long", "任务类型:String", "幂等键:String", "任务名称:String",
            "参数:String", "优先级:int", "已重试次数:int", "最大重试次数:int", "下次重试时间:Date",
            "状态:String", "进度:int", "进度说明:String", "结果:String", "失败原因:String",
            "创建时间:Date", "开始时间:Date", "完成时间:Date"},
    };

    // ===== 关联定义: {类A, 类A端重数, 类B, 类B端重数, 关联名} =====
    // createAssociation(A, B, name) 后，ends[0] 类型为 A、ends[1] 类型为 B。
    // 可空外键的 1 端写 0..1（user.department_id、lecture.location_id、lecture.host_department_id、
    // lecture_category.parent_id、interaction.answer_user_id 均可空）。
    static final String[][] ASSOCS = {
        {"用户",   "*",  "系别",     "0..1", "属于"},
        {"用户",   "1",  "讲座",     "*",    "组织"},
        {"用户",   "1",  "用户角色", "*",    "拥有"},
        {"用户",   "1",  "报名记录", "*",    "产生"},
        {"用户",   "1",  "签到",     "*",    "完成"},
        {"用户",   "1",  "互动",     "*",    "提问"},
        {"用户",   "1",  "评价",     "*",    "发表"},
        {"用户",   "1",  "消息",     "*",    "发送"},
        {"消息用户", "*", "用户",     "1",    "接收"},
        {"用户",   "1",  "用户标签", "*",    "打标"},
        {"用户",   "1",  "推荐记录", "*",    "接收"},
        {"用户",   "1",  "待确认动作", "*",  "发起"},
        {"用户",   "1",  "Agent任务", "*",   "发起"},
        {"用户角色", "*", "角色",     "1",    "对应"},
        {"角色",   "1",  "角色权限", "*",    "包含"},
        {"角色权限", "*", "权限",     "1",    "授予"},
        {"消息",   "1",  "消息用户", "*",    "推送至"},
        {"讲座",   "*",  "地点",     "0..1", "举行于"},
        {"讲座",   "*",  "讲座类别", "1",    "属于"},
        {"报名记录", "*", "讲座",     "1",    "被报名"},
        {"签到",   "*",  "讲座",     "1",    "对应"},
        {"互动",   "*",  "讲座",     "1",    "围绕"},
        {"评价",   "*",  "讲座",     "1",    "被评价"},
        {"推荐记录", "*", "讲座",     "1",    "被推荐"},
        {"用户标签", "*", "兴趣标签", "1",    "命中"},
        {"地点",   "*",  "学校画像", "1",    "隶属于"},
        {"讲座",   "*",  "系别",     "0..1", "主办"},
        {"讲座类别", "0..1", "讲座类别", "*", "父类别"},   // 自关联: ends[0]=父, ends[1]=子
        {"互动",   "*",  "用户",     "0..1", "回答"},
    };

    static final String PKG_NAME = "领域模型_数据库版";

    @SuppressWarnings("unchecked")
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

            // 幂等：删除旧的生成包
            for (INamedElement el : project.getOwnedElements()) {
                if (el instanceof IPackage && PKG_NAME.equals(el.getName())) {
                    me.delete(el);
                }
            }

            IPackage pkg = me.createPackage(project, PKG_NAME);
            de.createClassDiagram(pkg, "领域模型");

            // ---- 创建类与属性 ----
            Map<String, IClass> classes = new LinkedHashMap<>();
            Map<String, INodePresentation> nodes = new LinkedHashMap<>();
            for (String[] d : CLASSES) {
                IClass c = me.createClass(pkg, d[0]);
                classes.put(d[0], c);
                for (int i = 3; i < d.length; i++) {
                    int idx = d[i].lastIndexOf(':');
                    me.createAttribute(c, d[i].substring(0, idx), d[i].substring(idx + 1));
                }
                nodes.put(d[0], de.createNodePresentation(c, pt(d[1], d[2])));
            }

            // ---- 创建关联并设置重数 ----
            for (String[] a : ASSOCS) {
                com.change_vision.jude.api.inf.model.IAssociation assoc =
                        me.createAssociation(classes.get(a[0]), classes.get(a[2]), a[4], "", "");
                setMultiplicity(assoc, a[0], a[1], a[2], a[3]);
                de.createLinkPresentation(assoc, nodes.get(a[0]), nodes.get(a[2]));
            }

            TransactionManager.endTransaction();
            pa.save();
            pa.close();
            System.out.println("OK - 已生成中文领域模型并保存到 " + projectPath);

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

    /** 把重数写到指定类型所在的那一端；自关联（类A == 类B）时按 ends[0]=类A端、ends[1]=类B端设置 */
    static void setMultiplicity(com.change_vision.jude.api.inf.model.IAssociation assoc,
            String classNameA, String multA, String classNameB, String multB) throws Exception {
        IAttribute[] ends = assoc.getMemberEnds();
        if (classNameA.equals(classNameB)) {
            ends[0].setMultiplicityString(multA);
            ends[1].setMultiplicityString(multB);
            return;
        }
        setEnd(ends, classNameA, multA);
        setEnd(ends, classNameB, multB);
    }

    static void setEnd(IAttribute[] ends, String className, String mult) throws Exception {
        for (IAttribute end : ends) {
            if (end.getType() != null && className.equals(end.getType().getName())) {
                end.setMultiplicityString(mult);
                return;
            }
        }
        throw new IllegalStateException("关联端未找到类型: " + className);
    }
}
