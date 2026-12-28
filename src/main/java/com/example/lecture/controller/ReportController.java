package com.example.lecture.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.alibaba.excel.EasyExcel;
import com.example.lecture.common.api.Result;
import com.example.lecture.dto.LectureReportRow;
import com.example.lecture.mapper.RegistrationMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@Tag(name = "报表管理", description = "讲座报名统计报表")
@RestController
@RequestMapping("/report")
@SaCheckRole("admin")
public class ReportController {
    private final RegistrationMapper registrationMapper;

    public ReportController(RegistrationMapper registrationMapper) {
        this.registrationMapper = registrationMapper;
    }

    @Operation(summary = "获取讲座报名统计")
    @GetMapping("/lecture")
    public Result<List<LectureReportRow>> lectureReport() {
        return Result.success(registrationMapper.selectLectureReport(15));
    }

    @Operation(summary = "导出讲座报名Excel")
    @GetMapping("/lecture/export")
    public void exportLectureReport(HttpServletResponse response) throws Exception {
        List<LectureReportRow> rows = registrationMapper.selectLectureReport(15);
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        String fileName = URLEncoder.encode("讲座预约报表_" + LocalDate.now(), StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=UTF-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), LectureReportRow.class)
                .autoCloseStream(false)
                .sheet("讲座预约报表")
                .doWrite(rows);
    }
}
