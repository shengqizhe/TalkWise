package com.example.lecture.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.example.lecture.common.api.Result;
import com.example.lecture.entity.LectureCategory;
import com.example.lecture.service.LectureCategoryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 讲座分类Controller
 */
@Tag(name = "讲座分类管理", description = "讲座分类相关接口")
@RestController
@RequestMapping("/lecture/category")
public class LectureCategoryController {
    
    @Autowired
    private LectureCategoryService lectureCategoryService;
    
    @Operation(summary = "获取所有讲座分类")
    @GetMapping("/list")
    public Result<List<LectureCategory>> list() {
        List<LectureCategory> categories = lectureCategoryService.list();
        return Result.success(categories);
    }

    @Operation(summary = "统计各分类下的讲座数量（管理员）")
    @SaCheckRole("admin")
    @GetMapping("/lecture-counts")
    public Result<Map<Long, Long>> lectureCounts() {
        return Result.success(lectureCategoryService.countLecturesByCategory());
    }

    @Operation(summary = "新增讲座分类（管理员）")
    @SaCheckRole("admin")
    @PostMapping("/create")
    public Result<LectureCategory> create(@RequestBody LectureCategory category) {
        LectureCategory created = lectureCategoryService.createCategory(category);
        return Result.success(created, "新增分类成功");
    }

    @Operation(summary = "更新讲座分类（管理员）")
    @SaCheckRole("admin")
    @PutMapping("/update")
    public Result<Void> update(@RequestBody LectureCategory category) {
        lectureCategoryService.updateCategory(category);
        return Result.success(null, "更新分类成功");
    }

    @Operation(summary = "删除讲座分类（管理员）")
    @SaCheckRole("admin")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        lectureCategoryService.deleteCategory(id);
        return Result.success(null, "删除分类成功");
    }
}
