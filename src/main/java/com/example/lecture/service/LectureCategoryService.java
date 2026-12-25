package com.example.lecture.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.example.lecture.entity.LectureCategory;

import java.util.Map;

/**
 * 讲座分类Service接口
 */
public interface LectureCategoryService extends IService<LectureCategory> {

    /**
     * 根据分类名称查询分类
     */
    LectureCategory getByCategoryName(String categoryName);

    /**
     * 新增分类（未指定上级分类时作为一级分类）
     * @param category 分类信息（分类名称、上级分类ID）
     * @return 新增后的分类（含ID与级别）
     */
    LectureCategory createCategory(LectureCategory category);

    /**
     * 更新分类（分类名称、上级分类）；移动分类时同步更新其下级分类的级别
     */
    void updateCategory(LectureCategory category);

    /**
     * 删除分类（逻辑删除）；存在下级分类或仍被讲座使用时拒绝删除
     */
    void deleteCategory(Long id);

    /**
     * 统计各分类直接挂载的讲座数量（不含下级分类）
     * @return key=分类ID，value=讲座数量
     */
    Map<Long, Long> countLecturesByCategory();
}
