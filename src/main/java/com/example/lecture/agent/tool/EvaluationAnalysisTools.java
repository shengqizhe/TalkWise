package com.example.lecture.agent.tool;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.lecture.agent.AgentContext;
import com.example.lecture.agent.AgentParam;
import com.example.lecture.agent.AgentRoleHelper;
import com.example.lecture.agent.AgentTool;
import com.example.lecture.agent.ToolType;
import com.example.lecture.agent.service.EvaluationAnalysisService;
import com.example.lecture.entity.Evaluation;
import com.example.lecture.entity.Lecture;
import com.example.lecture.mapper.EvaluationMapper;
import com.example.lecture.mapper.LectureMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 评价分析工具（只读）：
 * - 对话内同步分析，自动分批（Map-Reduce），直接返回报告
 * 分析逻辑在 EvaluationAnalysisService，本类只做权限校验与调用编排。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EvaluationAnalysisTools {

    private final LectureMapper lectureMapper;
    private final EvaluationMapper evaluationMapper;
    private final AgentRoleHelper roleHelper;
    private final EvaluationAnalysisService analysisService;

    @AgentTool(
            name = "analyzeEvaluations",
            domain = "analysis",
            roles = {"admin", "teacher"},
            description = "分析指定讲座的学生评价：从评价中提炼主要问题、正面反馈与可行动的改进建议（按问题提及次数排序）。" +
                    "评价很多时自动分批分析，直接返回完整报告。" +
                    "适用：教师/管理员想了解某场讲座的口碑与改进方向。教师只能分析自己的讲座；lectureId 来自讲座列表。",
            type = ToolType.READ
    )
    public String analyzeEvaluations(
            @AgentParam(name = "lectureId", description = "讲座 ID（数字）") Long lectureId
    ) {
        Long userId = AgentContext.getUserId();
        if (userId == null) {
            return "请先登录后再分析评价。";
        }
        Lecture lecture = lectureMapper.selectById(lectureId);
        if (lecture == null) {
            return "讲座不存在（ID=" + lectureId + "）。";
        }
        boolean admin = roleHelper.isAdmin(userId);
        if (!admin && !userId.equals(lecture.getOrganizerId())) {
            return "只能分析自己讲座的评价。";
        }

        List<Evaluation> all = evaluationMapper.selectList(
                new LambdaQueryWrapper<Evaluation>().eq(Evaluation::getLectureId, lectureId));
        if (all.isEmpty()) {
            return "《" + lecture.getTitle() + "》暂无学生评价，无需分析。";
        }

        EvaluationAnalysisService.PreparedData prepared = analysisService.preprocess(all);
        if (prepared.items().isEmpty()) {
            return "《" + lecture.getTitle() + "》共 " + prepared.totalCount() + " 条评价，"
                    + "均为简短或重复内容（" + prepared.shortCount() + " 条简短、"
                    + prepared.dupCount() + " 条重复），暂无需要深度分析的内容。";
        }
        List<List<Evaluation>> batches = analysisService.packBatches(prepared.items());

        // 对话内同步分析（自动分批 Map-Reduce），直接返回报告
        return analysisService.analyze(lecture, prepared, batches, null);
    }
}
