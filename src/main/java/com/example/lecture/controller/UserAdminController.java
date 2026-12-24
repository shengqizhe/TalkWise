package com.example.lecture.controller;

import cn.dev33.satoken.annotation.SaCheckRole;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.lecture.common.api.Result;
import com.example.lecture.common.exception.ApiException;
import com.example.lecture.entity.Department;
import com.example.lecture.entity.Role;
import com.example.lecture.entity.User;
import com.example.lecture.entity.UserRole;
import com.example.lecture.service.DepartmentService;
import com.example.lecture.service.RoleService;
import com.example.lecture.service.UserRoleService;
import com.example.lecture.service.UserService;
import com.example.lecture.util.PasswordUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 用户管理Controller（管理员）
 *
 * <p>原「学生用户管理」(StudentController/StudentUserController) 与「教师用户管理」(TeacherController)
 * 的接口逻辑高度重复，统一合并至此，通过 role 参数(student/teacher)区分角色，
 * 列表/编辑/删除/导入/导出全部复用同一套实现。</p>
 */
@Tag(name = "用户管理(管理员)", description = "管理员维护学生/教师用户的统一接口")
@Slf4j
@SaCheckRole("admin")
@RestController
@RequestMapping("/admin-user")
public class UserAdminController {

    /** 角色参数：学生 */
    public static final String ROLE_STUDENT = "student";
    /** 角色参数：教师 */
    public static final String ROLE_TEACHER = "teacher";

    /** 默认密码常量 */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 手机号格式：11位国内手机号 */
    private static final java.util.regex.Pattern PHONE_PATTERN =
            java.util.regex.Pattern.compile("^1[3-9]\\d{9}$");

    /** 邮箱格式：常规邮箱（如 name@example.com） */
    private static final java.util.regex.Pattern EMAIL_PATTERN =
            java.util.regex.Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)+$");

    /** 邮箱格式校验（填写时才校验） */
    private void validateEmail(String email) {
        if (StringUtils.hasText(email) && !EMAIL_PATTERN.matcher(email).matches()) {
            throw new ApiException("邮箱格式不正确：" + email);
        }
    }

    /** 手机号格式校验（填写时才校验） */
    private void validatePhone(String phone) {
        if (StringUtils.hasText(phone) && !PHONE_PATTERN.matcher(phone).matches()) {
            throw new ApiException("手机号格式不正确，需为11位国内手机号：" + phone);
        }
    }

    @Autowired
    private UserService userService;

    @Autowired
    private RoleService roleService;

    @Autowired
    private UserRoleService userRoleService;

    @Autowired
    private DepartmentService departmentService;

    // ==================== 查询 ====================

    @Operation(summary = "按角色分页查询用户列表")
    @GetMapping("/list")
    public Result<Page<User>> list(
            @RequestParam(value = "role", defaultValue = ROLE_STUDENT) String role,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "page", defaultValue = "1") Integer page,
            @RequestParam(value = "size", defaultValue = "10") Integer size) {

        List<Long> userIds = userIdsByRole(resolveRoleName(role));
        if (userIds.isEmpty()) {
            return Result.success(new Page<>());
        }

        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<User>()
                .in(User::getId, userIds);

        // 关键字搜索：用户名/姓名/学号(工号)
        if (StringUtils.hasText(keyword)) {
            String likeKeyword = "%" + keyword + "%";
            queryWrapper.and(wrapper -> wrapper
                    .like(User::getUsername, likeKeyword)
                    .or()
                    .like(User::getRealName, likeKeyword)
                    .or()
                    .like(User::getStudentTeacherId, likeKeyword));
        }

        return Result.success(userService.page(new Page<>(page, size), queryWrapper));
    }

    @Operation(summary = "按角色查询全部用户（不分页，用于导出）")
    @GetMapping("/all")
    public Result<List<User>> getAll(
            @RequestParam(value = "role", defaultValue = ROLE_STUDENT) String role,
            @RequestParam(value = "keyword", required = false) String keyword,
            @RequestParam(value = "departmentId", required = false) Long departmentId) {

        List<Long> userIds = userIdsByRole(resolveRoleName(role));
        if (userIds.isEmpty()) {
            return Result.success(List.of());
        }

        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<User>()
                .in(User::getId, userIds);

        if (StringUtils.hasText(keyword)) {
            String likeKeyword = "%" + keyword + "%";
            queryWrapper.and(wrapper -> wrapper
                    .like(User::getUsername, likeKeyword)
                    .or()
                    .like(User::getRealName, likeKeyword)
                    .or()
                    .like(User::getStudentTeacherId, likeKeyword));
        }

        if (departmentId != null) {
            queryWrapper.eq(User::getDepartmentId, departmentId);
        }

        return Result.success(userService.list(queryWrapper));
    }

    // ==================== 维护 ====================

    @Operation(summary = "新增用户（教师支持工号留空自动生成）")
    @PostMapping("/add")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> add(
            @RequestParam(value = "role", defaultValue = ROLE_TEACHER) String role,
            @RequestBody User user) {
        String roleName = resolveRoleName(role);

        if (!StringUtils.hasText(user.getPassword())) {
            user.setPassword(DEFAULT_PASSWORD);
        }
        user.setPassword(PasswordUtil.encode(user.getPassword()));

        // 邮箱/电话格式校验
        validateEmail(user.getEmail());
        validatePhone(user.getPhone());
        if (StringUtils.hasText(user.getPhone()) && userService.getByPhone(user.getPhone()) != null) {
            throw new ApiException("手机号已被其他用户使用：" + user.getPhone());
        }

        // 工号/学号留空时按角色前缀自动生成
        if (!StringUtils.hasText(user.getStudentTeacherId())) {
            String prefix = ROLE_TEACHER.equals(roleName) ? "T" : "S";
            String formattedTimestamp = String.format("%07d", System.currentTimeMillis() % 10000000L);
            user.setStudentTeacherId(prefix + formattedTimestamp);
        }

        userService.save(user);
        bindRole(user.getId(), roleName);
        return Result.success();
    }

    @Operation(summary = "更新用户（仅允许修改邮箱/电话/系别，需符合格式规范）")
    @PutMapping("/update")
    public Result<Void> update(@RequestBody User user) {
        if (user.getId() == null) {
            throw new ApiException("用户ID不能为空");
        }
        User existing = userService.getById(user.getId());
        if (existing == null) {
            throw new ApiException("用户不存在");
        }

        // 字段白名单：仅允许修改邮箱/电话/系别，用户名、姓名、学号(工号)、密码等不受请求影响
        String email = user.getEmail();
        String phone = user.getPhone();
        Long departmentId = user.getDepartmentId();

        // 邮箱/电话格式校验（填写时才校验，允许留空清除）
        validateEmail(email);
        validatePhone(phone);
        if (StringUtils.hasText(phone)) {
            // 手机号查重（排除本人）
            User samePhone = userService.getByPhone(phone);
            if (samePhone != null && !samePhone.getId().equals(user.getId())) {
                throw new ApiException("手机号已被其他用户使用：" + phone);
            }
        }

        LambdaUpdateWrapper<User> update = new LambdaUpdateWrapper<User>()
                .eq(User::getId, user.getId())
                .set(email != null, User::getEmail, email)
                .set(phone != null, User::getPhone, phone)
                .set(departmentId != null, User::getDepartmentId, departmentId);
        userService.update(update);
        return Result.success();
    }

    @Operation(summary = "删除用户（逻辑删除用户并移除角色关联）")
    @DeleteMapping("/{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> delete(@PathVariable Long id) {
        userService.removeById(id); // 逻辑删除
        userRoleService.remove(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, id));
        return Result.success();
    }

    @Operation(summary = "重置密码为默认密码")
    @PostMapping("/reset-password/{id}")
    public Result<Void> resetPassword(@PathVariable Long id) {
        User user = userService.getById(id);
        if (user == null) {
            return Result.failed("用户不存在");
        }
        user.setPassword(PasswordUtil.encode(DEFAULT_PASSWORD));
        userService.updateById(user);
        return Result.success();
    }

    @Operation(summary = "将学生升级为教师（学号S前缀改T前缀，角色切换）")
    @PostMapping("/set-teacher/{id}")
    @Transactional(rollbackFor = Exception.class)
    public Result<Void> setAsTeacher(@PathVariable Long id) {
        Role teacherRole = roleService.getOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleName, ROLE_TEACHER));
        if (teacherRole == null) {
            return Result.failed("教师角色不存在");
        }

        User user = userService.getById(id);
        if (user == null) {
            return Result.failed("用户不存在");
        }

        // 学号改教师编号（S改为T，其他不变），用户名同步
        String studentId = user.getStudentTeacherId();
        if (StringUtils.hasText(studentId) && studentId.startsWith("S")) {
            user.setStudentTeacherId("T" + studentId.substring(1));
            String username = user.getUsername();
            if (StringUtils.hasText(username) && username.startsWith("S")) {
                user.setUsername("T" + username.substring(1));
            }
            userService.updateById(user);
        }

        // 分配教师角色并移除学生角色
        if (userRoleService.count(new LambdaQueryWrapper<UserRole>()
                .eq(UserRole::getUserId, id)
                .eq(UserRole::getRoleId, teacherRole.getId())) == 0) {
            UserRole userRole = new UserRole();
            userRole.setUserId(id);
            userRole.setRoleId(teacherRole.getId());
            userRoleService.save(userRole);
        }
        Role studentRole = roleService.getOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleName, ROLE_STUDENT));
        if (studentRole != null) {
            userRoleService.remove(new LambdaQueryWrapper<UserRole>()
                    .eq(UserRole::getUserId, id)
                    .eq(UserRole::getRoleId, studentRole.getId()));
        }

        return Result.success();
    }

    // ==================== 导入 ====================

    /**
     * 统一名单导入（JSON，前端解析Excel后提交）
     *
     * <p>学生导入：学号+姓名必填，学号默认作为用户名；教师导入：教师编号或姓名至少一项，
     * 编号留空自动生成（T+时间戳后7位）。系别支持名称或ID，手机号校验并查重，
     * 默认密码123456，导入后自动绑定对应角色。</p>
     */
    @Operation(summary = "按角色导入用户名单（JSON）")
    @PostMapping("/import-json")
    public Map<String, Object> importJson(
            @RequestParam(value = "role", defaultValue = ROLE_STUDENT) String role,
            @RequestBody Map<String, Object> requestData) {
        String roleName = resolveRoleName(role);
        boolean isTeacher = ROLE_TEACHER.equals(roleName);

        Map<String, Object> result = new HashMap<>();
        int successCount = 0;
        int failCount = 0;
        List<String> failMessages = new ArrayList<>();

        try {
            List<Map<String, Object>> userMapList = (List<Map<String, Object>>) requestData.get("users");
            if (userMapList == null || userMapList.isEmpty()) {
                result.put("success", false);
                result.put("message", "导入失败：没有找到有效的用户数据");
                return result;
            }

            Set<String> excelIdSet = new HashSet<>(); // Excel内查重

            for (Map<String, Object> userMap : userMapList) {
                User user = new User();

                if (userMap.containsKey("用户名")) {
                    user.setUsername((String) userMap.get("用户名"));
                }
                if (userMap.containsKey("姓名")) {
                    user.setRealName((String) userMap.get("姓名"));
                }
                if (userMap.containsKey("学号")) {
                    user.setStudentTeacherId((String) userMap.get("学号"));
                }
                if (userMap.containsKey("邮箱")) {
                    String email = (String) userMap.get("邮箱");
                    if (StringUtils.hasText(email)) {
                        // 邮箱格式校验
                        if (!EMAIL_PATTERN.matcher(email).matches()) {
                            failCount++;
                            failMessages.add("【" + nameOf(userMap) + "】的邮箱格式不正确：" + email);
                            continue;
                        }
                        user.setEmail(email);
                    }
                }
                if (userMap.containsKey("手机号")) {
                    String phone = (String) userMap.get("手机号");
                    if (StringUtils.hasText(phone)) {
                        if (!phone.matches("^1[3-9]\\d{9}$")) {
                            failCount++;
                            failMessages.add("【" + nameOf(userMap) + "】的手机号格式不符合国内要求：" + phone);
                            continue;
                        }
                        if (userService.getByPhone(phone) != null) {
                            failCount++;
                            failMessages.add("【" + nameOf(userMap) + "】的手机号已存在：" + phone);
                            continue;
                        }
                        user.setPhone(phone);
                    }
                }
                if (userMap.containsKey("系别")) {
                    Object deptNameObj = userMap.get("系别");
                    if (deptNameObj != null) {
                        String deptName = String.valueOf(deptNameObj);
                        if (!deptName.trim().isEmpty()) {
                            try {
                                // 系别名称是数字时直接按ID处理
                                user.setDepartmentId(Long.parseLong(deptName));
                            } catch (NumberFormatException e) {
                                Department department = departmentService.getByDepartmentName(deptName);
                                if (department != null) {
                                    user.setDepartmentId(department.getId());
                                } else {
                                    failCount++;
                                    failMessages.add("未找到系别名称对应的系别: " + deptName + "，请检查系别名称是否正确");
                                    continue;
                                }
                            }
                        }
                    }
                }

                // 密码：未提供则使用默认密码
                String rawPassword = (String) userMap.get("密码");
                user.setPassword(PasswordUtil.encode(
                        StringUtils.hasText(rawPassword) ? rawPassword : DEFAULT_PASSWORD));

                // 必填项校验：学生要求学号+姓名都填；教师编号或姓名至少一项，编号留空自动生成
                boolean hasNumber = StringUtils.hasText(user.getStudentTeacherId());
                boolean hasName = StringUtils.hasText(user.getRealName());
                if (isTeacher) {
                    if (!hasNumber && !hasName) {
                        failCount++;
                        failMessages.add("教师编号或姓名为空，这些是必填项");
                        continue;
                    }
                    if (!hasNumber) {
                        String timestamp = String.valueOf(System.currentTimeMillis());
                        user.setStudentTeacherId("T" + timestamp.substring(timestamp.length() - 7));
                    }
                } else {
                    if (!hasNumber || !hasName) {
                        failCount++;
                        failMessages.add("学号或姓名为空，这些是必填项");
                        continue;
                    }
                }

                // Excel内查重 + 学号(工号)查重
                if (excelIdSet.contains(user.getStudentTeacherId())) {
                    failCount++;
                    failMessages.add("导入数据中存在重复" + (isTeacher ? "教师编号" : "学号") + "：" + user.getStudentTeacherId());
                    continue;
                }
                excelIdSet.add(user.getStudentTeacherId());
                if (userService.existsByStudentTeacherId(user.getStudentTeacherId())) {
                    failCount++;
                    failMessages.add((isTeacher ? "教师编号" : "学号") + "已存在：" + user.getStudentTeacherId());
                    continue;
                }

                // 用户名：未提供则使用编号；并查重
                if (!StringUtils.hasText(user.getUsername())) {
                    user.setUsername(user.getStudentTeacherId());
                }
                if (userService.getByUsername(user.getUsername()) != null) {
                    failCount++;
                    failMessages.add("用户名已存在：" + user.getUsername());
                    continue;
                }

                user.setInterestTags("[]");
                userService.save(user);
                bindRole(user.getId(), roleName);
                successCount++;
            }

            result.put("success", true);
            result.put("successCount", successCount);
            result.put("failCount", failCount);
            result.put("failMessages", failMessages);
        } catch (Exception e) {
            log.error("导入用户名单异常({})", roleName, e);
            result.put("success", false);
            result.put("message", "导入失败：" + e.getMessage());
            result.put("errorType", e.getClass().getSimpleName());
            if (e instanceof ClassCastException) {
                result.put("message", "导入失败：数据格式不正确，请检查Excel模板是否匹配");
            } else if (e instanceof NullPointerException) {
                result.put("message", "导入失败：必填字段缺失，请确保学号和姓名等必填字段已填写");
            }
        }

        return result;
    }

    // ==================== 内部辅助 ====================

    /** 角色参数 -> 数据库角色名 */
    private String resolveRoleName(String role) {
        return ROLE_TEACHER.equalsIgnoreCase(role) ? ROLE_TEACHER : ROLE_STUDENT;
    }

    /** 查询具有指定角色的全部用户ID */
    private List<Long> userIdsByRole(String roleName) {
        Role role = roleService.getOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleName, roleName));
        if (role == null) {
            return List.of();
        }
        return userRoleService.list(new LambdaQueryWrapper<UserRole>()
                        .eq(UserRole::getRoleId, role.getId()))
                .stream()
                .map(UserRole::getUserId)
                .toList();
    }

    /** 为用户绑定角色 */
    private void bindRole(Long userId, String roleName) {
        Role role = roleService.getOne(new LambdaQueryWrapper<Role>()
                .eq(Role::getRoleName, roleName));
        if (role == null) {
            log.warn("角色[{}]不存在，用户[{}]未绑定角色", roleName, userId);
            return;
        }
        UserRole userRole = new UserRole();
        userRole.setUserId(userId);
        userRole.setRoleId(role.getId());
        userRoleService.save(userRole);
    }

    /** 从导入行数据中取姓名（用于错误提示） */
    private String nameOf(Map<String, Object> userMap) {
        return userMap.containsKey("姓名") ? (String) userMap.get("姓名") : "未知";
    }
}
