package com.example.lecture.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.lecture.entity.Registration;
import com.example.lecture.dto.LectureReportRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 报名记录Mapper接口
 */
@Mapper
public interface RegistrationMapper extends BaseMapper<Registration> {

    @Select("SELECT l.id, l.title, " +
            "COALESCE(SUM(CASE WHEN r.status = 1 THEN 1 ELSE 0 END), 0) AS applied, " +
            "COALESCE(SUM(CASE WHEN r.status = 1 AND r.checkin_status = 1 THEN 1 ELSE 0 END), 0) AS checked, " +
            "COALESCE(SUM(CASE WHEN r.status = 2 THEN 1 ELSE 0 END), 0) AS cancelled, " +
            "DATE_FORMAT(l.lecture_time, '%Y-%m') AS period " +
            "FROM lecture l LEFT JOIN registration r ON r.lecture_id = l.id AND r.deleted = 0 " +
            "WHERE l.deleted = 0 GROUP BY l.id, l.title, l.lecture_time " +
            "ORDER BY l.lecture_time DESC LIMIT #{limit}")
    List<LectureReportRow> selectLectureReport(@Param("limit") int limit);
    
    /**
     * 查询用户是否已报名讲座
     */
    @Select("SELECT COUNT(*) FROM registration WHERE user_id = #{userId} AND lecture_id = #{lectureId} AND status = 1 AND deleted = 0")
    int countByUserIdAndLectureId(Long userId, Long lectureId);
    
    /**
     * 统计教师所有讲座的有效报名人数
     */
    @Select("SELECT COUNT(*) FROM registration r JOIN lecture l ON r.lecture_id = l.id WHERE l.organizer_id = #{teacherId} AND r.status = 1 AND r.deleted = 0 AND l.deleted = 0")
    int countRegistrationsByTeacherId(Long teacherId);
}
