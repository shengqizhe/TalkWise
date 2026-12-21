package com.example.lecture.dto;

import com.alibaba.excel.annotation.ExcelProperty;
import com.alibaba.excel.annotation.format.DateTimeFormat;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 报名名单导出DTO（EasyExcel 输出）
 */
@Data
public class RegistrationExportDTO {

    @ExcelProperty("学号/编号")
    private String studentTeacherId;

    @ExcelProperty("姓名")
    private String realName;

    @ExcelProperty("系别")
    private String departmentName;

    @ExcelProperty("邮箱")
    private String email;

    @ExcelProperty("手机号")
    private String phone;

    @ExcelProperty("报名状态")
    private String statusDesc;

    @ExcelProperty("签到状态")
    private String checkinDesc;

    @DateTimeFormat("yyyy-MM-dd HH:mm")
    @ExcelProperty("报名时间")
    private LocalDateTime registerTime;

    public static RegistrationExportDTO from(RegistrationUserDTO dto) {
        RegistrationExportDTO export = new RegistrationExportDTO();
        export.setStudentTeacherId(dto.getStudentTeacherId());
        export.setRealName(dto.getRealName());
        export.setDepartmentName(dto.getDepartmentName());
        export.setEmail(dto.getEmail());
        export.setPhone(dto.getPhone());
        export.setStatusDesc(dto.getStatus() != null && dto.getStatus() == 1 ? "已报名" : "已取消");
        export.setCheckinDesc(dto.getCheckinStatus() != null && dto.getCheckinStatus() == 1 ? "已签到" : "未签到");
        export.setRegisterTime(dto.getRegisterTime());
        return export;
    }
}
