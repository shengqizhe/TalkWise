package com.example.lecture.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.ExcelIgnore;
import lombok.Data;

/** 管理端讲座报名聚合报表行 */
@Data
public class LectureReportRow {
    @ExcelIgnore
    private Long id;

    @ExcelProperty("讲座名称")
    private String title;

    @ExcelProperty("预约人数")
    private Integer applied;

    @ExcelProperty("签到人数")
    private Integer checked;

    @ExcelProperty("取消预约")
    private Integer cancelled;

    @ExcelProperty("统计周期")
    private String period;
}
