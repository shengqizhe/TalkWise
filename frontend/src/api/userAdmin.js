// 用户管理相关API（管理员，学生/教师统一接口）
import request from "../utils/request";

// 角色常量：学生 / 教师
export const ROLE_STUDENT = "student";
export const ROLE_TEACHER = "teacher";

// 按角色分页查询用户列表（支持关键字搜索）
export function fetchUserPage(role, params) {
  return request({
    url: "/admin-user/list",
    method: "get",
    params: { role, ...params },
  });
}

// 按角色查询全部用户列表（不分页，用于导出）
export function fetchAllUsers(role, params) {
  return request({
    url: "/admin-user/all",
    method: "get",
    params: { role, ...params },
  });
}

// 新增用户（教师：工号留空自动生成）
export function addUser(role, data) {
  return request({
    url: "/admin-user/add",
    method: "post",
    params: { role },
    data,
  });
}

// 编辑用户
export function updateUser(data) {
  return request({
    url: "/admin-user/update",
    method: "put",
    data,
  });
}

// 删除用户
export function deleteUser(id) {
  return request({
    url: `/admin-user/${id}`,
    method: "delete",
  });
}

// 重置密码为默认密码123456
export function resetUserPassword(id) {
  return request({
    url: `/admin-user/reset-password/${id}`,
    method: "post",
  });
}

// 将学生设为教师
export function setUserAsTeacher(id) {
  return request({
    url: `/admin-user/set-teacher/${id}`,
    method: "post",
  });
}

// 名单导入地址（按角色）
export function importUserUrl(role) {
  return `/admin-user/import-json?role=${role}`;
}
