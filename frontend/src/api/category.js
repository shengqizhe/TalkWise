import request from "../utils/request";

// 获取所有讲座分类
export function getAllCategories() {
  return request({
    url: "/lecture/category/list",
    method: "get",
  });
}

// 统计各分类下的讲座数量（管理员）
export function getLectureCounts() {
  return request({
    url: "/lecture/category/lecture-counts",
    method: "get",
  });
}

// 新增讲座分类（管理员）
export function createCategory(data) {
  return request({
    url: "/lecture/category/create",
    method: "post",
    data,
  });
}

// 更新讲座分类（管理员）
export function updateCategory(data) {
  return request({
    url: "/lecture/category/update",
    method: "put",
    data,
  });
}

// 删除讲座分类（管理员）
export function deleteCategory(id) {
  return request({
    url: `/lecture/category/${id}`,
    method: "delete",
  });
}
