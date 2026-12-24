package com.example.lecture.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.example.lecture.entity.Lecture;

import java.util.List;
import java.util.Map;
import com.example.lecture.dto.PromotionContentDTO;

/**
 * 讲座Service接口
 */
public interface LectureService extends IService<Lecture> {
    
    /**
     * 分页查询讲座列表
     */
    Page<Lecture> page(Page<Lecture> page, String keyword, Long categoryId, Long organizerId, Integer publishStatus);
    
    /**
     * 分页查询讲座列表（支持按状态筛选）
     */
    Page<Lecture> page(Page<Lecture> page, String keyword, Long categoryId, Long organizerId, Integer publishStatus, Integer status);
    
    /**
     * 发布讲座
     */
    void publish(Lecture lecture);
    
    /**
     * 更新讲座
     */
    void update(Lecture lecture);

    /**
     * 带归属校验与字段白名单的讲座更新（供确认流使用）：
     * 仅允许更新业务字段，organizerId/status/publishStatus/registeredCount 等服务端字段不受请求影响。
     */
    void updateByOwner(Long lectureId, Lecture patch, Long actorId, boolean admin);

    /**
     * 带归属校验的讲座取消（供确认流使用）
     */
    void cancelByOwner(Long lectureId, String reason, Long actorId, boolean admin);

    /**
     * 带归属校验的发布状态变更（供确认流使用）
     */
    void updatePublishStatusByOwner(Long lectureId, Integer publishStatus, Long actorId, boolean admin);
    
    /**
     * 取消讲座
     */
    void cancel(Long id, String reason);
    
    /**
     * 更新讲座状态
     */
    void updateStatus(Long id, Integer status);
    
    /**
     * 更新讲座发布状态
     */
    void updatePublishStatus(Long id, Integer publishStatus);

    /**
     * 管理员审核讲座：通过(将待审核置为审核通过/草稿)或驳回(标记为已驳回，不删除讲座)
     *
     * @param id      讲座ID
     * @param pass    true=通过，false=驳回
     * @param reason  驳回原因（驳回时使用）
     */
    void auditLecture(Long id, boolean pass, String reason);

    /**
     * 教师重新提交审核：已驳回 -> 待审核（仅讲座组织者或管理员）
     */
    void resubmitAudit(Long lectureId, Long actorId, boolean admin);

    /**
     * 更新报名人数
     */
    void updateRegisteredCount(Long id, int count);

    Lecture getById(Long id);

    /**
     * 检查数据是否自上次时间戳以来有变化
     *
     * @param lectures             当前讲座列表
     * @param lastUpdatedTimestamp 上次更新时间戳
     * @return 如果数据有变化返回true，否则返回false
     */
    boolean hasDataChangedSince(List<Lecture> lectures, Long lastUpdatedTimestamp);
    
    /**
     * 更新讲座宣传内容
     * @param lectureId 讲座ID
     * @param promotionContent 宣传内容
     */
    void updatePromotionContent(Long lectureId, PromotionContentDTO promotionContent);
    
    /**
     * 获取讲座宣传内容
     * @param lectureId 讲座ID
     * @return 宣传内容
     */
    PromotionContentDTO getPromotionContent(Long lectureId);
    
    /**
     * 删除讲座宣传内容
     *
     * @param lectureId 讲座ID
     */
    void deletePromotionContent(Long lectureId);
}