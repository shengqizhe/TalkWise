package com.example.lecture.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.example.lecture.common.api.ResultCode;
import com.example.lecture.common.exception.ApiException;
import com.example.lecture.entity.Lecture;
import com.example.lecture.entity.LectureCategory;
import com.example.lecture.mapper.LectureCategoryMapper;
import com.example.lecture.mapper.LectureMapper;
import com.example.lecture.service.LectureCategoryService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 讲座分类Service实现类
 */
@Service
public class LectureCategoryServiceImpl extends ServiceImpl<LectureCategoryMapper, LectureCategory> implements LectureCategoryService {

    /** 分类名称最大长度（与表字段 category_name VARCHAR(100) 一致） */
    private static final int NAME_MAX_LENGTH = 100;

    /** 分类最大级别：1学科大类 / 2研究方向 / 3主题（与表字段 level 注释一致） */
    private static final int MAX_LEVEL = 3;

    @Autowired
    private LectureMapper lectureMapper;

    @Override
    public LectureCategory getByCategoryName(String categoryName) {
        return getOne(new LambdaQueryWrapper<LectureCategory>()
                .eq(LectureCategory::getCategoryName, categoryName), false);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public LectureCategory createCategory(LectureCategory category) {
        String name = validateName(category.getCategoryName());
        // 分类名称全局唯一：教师端的分类下拉为平铺列表，重名时无法区分
        if (getByCategoryName(name) != null) {
            throw new ApiException(ResultCode.DUPLICATE_CATEGORY_NAME);
        }

        // 未指定上级分类时作为一级分类，否则级别为上级分类 +1
        LectureCategory parent = resolveParent(category.getParentId());
        int level = parent == null ? 1 : requireChildLevel(parent);

        LectureCategory saved = new LectureCategory();
        saved.setCategoryName(name);
        saved.setParentId(parent == null ? null : parent.getId());
        saved.setLevel(level);
        save(saved);
        return saved;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateCategory(LectureCategory category) {
        LectureCategory existing = getById(category.getId());
        if (existing == null) {
            throw new ApiException(ResultCode.CATEGORY_NOT_EXIST);
        }

        String name = validateName(category.getCategoryName());
        LectureCategory sameName = getByCategoryName(name);
        if (sameName != null && !sameName.getId().equals(existing.getId())) {
            throw new ApiException(ResultCode.DUPLICATE_CATEGORY_NAME);
        }

        // 上级分类不能是自己或自己的下级，否则分类树会形成环
        List<LectureCategory> descendants = collectDescendants(existing.getId());
        Long parentId = category.getParentId();
        if (parentId != null && (parentId.equals(existing.getId()) || containsCategory(descendants, parentId))) {
            throw new ApiException("不能将分类移动到自己或其下级分类下");
        }

        LectureCategory parent = resolveParent(parentId);
        int newLevel = parent == null ? 1 : requireChildLevel(parent);

        // 移动后整棵子树的级别一起平移，最深一级不能超过最大级别
        int deepestLevel = descendants.stream()
                .mapToInt(LectureCategory::getLevel)
                .max()
                .orElse(existing.getLevel());
        int levelShift = newLevel - existing.getLevel();
        if (deepestLevel + levelShift > MAX_LEVEL) {
            throw new ApiException("移动后分类层级将超过" + MAX_LEVEL + "级");
        }

        // 用 UpdateWrapper 显式赋值：updateById 会忽略 null 字段，导致"移到一级分类"无法清空 parent_id
        update(new LambdaUpdateWrapper<LectureCategory>()
                .eq(LectureCategory::getId, existing.getId())
                .set(LectureCategory::getCategoryName, name)
                .set(LectureCategory::getParentId, parent == null ? null : parent.getId())
                .set(LectureCategory::getLevel, newLevel));

        if (levelShift != 0) {
            for (LectureCategory descendant : descendants) {
                descendant.setLevel(descendant.getLevel() + levelShift);
                updateById(descendant);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        if (getById(id) == null) {
            throw new ApiException(ResultCode.CATEGORY_NOT_EXIST);
        }

        // 仍有下级分类或仍被讲座引用时不允许删除，避免产生孤儿数据
        if (!collectDescendants(id).isEmpty()) {
            throw new ApiException(ResultCode.CATEGORY_HAS_CHILDREN);
        }
        if (isCategoryUsedByLecture(id)) {
            throw new ApiException(ResultCode.CATEGORY_IN_USE);
        }

        removeById(id);
    }

    @Override
    public Map<Long, Long> countLecturesByCategory() {
        Map<Long, Long> counts = new HashMap<>();
        for (Map<String, Object> row : lectureMapper.countLecturesByCategory()) {
            counts.put(((Number) row.get("categoryId")).longValue(),
                    ((Number) row.get("lectureCount")).longValue());
        }
        return counts;
    }

    /**
     * 校验分类名称并去除首尾空白
     */
    private String validateName(String categoryName) {
        String name = categoryName == null ? "" : categoryName.trim();
        if (name.isEmpty()) {
            throw new ApiException("分类名称不能为空");
        }
        if (name.length() > NAME_MAX_LENGTH) {
            throw new ApiException("分类名称不能超过" + NAME_MAX_LENGTH + "个字符");
        }
        return name;
    }

    /**
     * 校验并返回上级分类；parentId 为空表示一级分类
     */
    private LectureCategory resolveParent(Long parentId) {
        if (parentId == null) {
            return null;
        }
        LectureCategory parent = getById(parentId);
        if (parent == null) {
            throw new ApiException(ResultCode.CATEGORY_PARENT_NOT_EXIST);
        }
        return parent;
    }

    /**
     * 计算在 parent 下新增/挂载子分类时的级别，超过最大级别时拒绝
     */
    private int requireChildLevel(LectureCategory parent) {
        int level = parent.getLevel() + 1;
        if (level > MAX_LEVEL) {
            throw new ApiException("分类最多支持" + MAX_LEVEL + "级，不能在该分类下添加子分类");
        }
        return level;
    }

    /**
     * 收集某分类的全部下级分类（含多级，不含自身），逐层查询
     */
    private List<LectureCategory> collectDescendants(Long id) {
        List<LectureCategory> descendants = new ArrayList<>();
        // visited 同时用于防御脏数据（如 parent_id 指向自己）造成的环
        Set<Long> visited = new HashSet<>();
        visited.add(id);
        List<Long> parentIds = List.of(id);
        while (!parentIds.isEmpty()) {
            List<LectureCategory> children = list(new LambdaQueryWrapper<LectureCategory>()
                    .in(LectureCategory::getParentId, parentIds)
                    .orderByAsc(LectureCategory::getId));
            parentIds = new ArrayList<>();
            for (LectureCategory child : children) {
                if (visited.add(child.getId())) {
                    descendants.add(child);
                    parentIds.add(child.getId());
                }
            }
        }
        return descendants;
    }

    private boolean containsCategory(List<LectureCategory> categories, Long id) {
        return categories.stream().anyMatch(item -> item.getId().equals(id));
    }

    /**
     * 判断分类是否仍被未删除的讲座引用
     */
    private boolean isCategoryUsedByLecture(Long categoryId) {
        return lectureMapper.selectCount(new LambdaQueryWrapper<Lecture>()
                .eq(Lecture::getCategoryId, categoryId)) > 0;
    }
}
