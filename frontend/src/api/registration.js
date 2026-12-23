import request from "../utils/request";

// 报名讲座
export function registerLecture(userId, lectureId) {
  return request({
    url: "/registration/register",
    method: "post",
    params: {
      userId,
      lectureId,
    },
  });
}

// 取消报名
export function cancelRegistration(userId, lectureId) {
  return request({
    url: "/registration/cancel",
    method: "post",
    params: {
      userId,
      lectureId,
    },
  });
}

// 检查是否已报名
export function checkRegistration(userId, lectureId) {
  return request({
    url: "/registration/check",
    method: "get",
    params: {
      userId,
      lectureId,
    },
  });
}

// 获取讲座报名列表
export function getLectureRegistrations(lectureId) {
  return request({
    url: `/registration/lecture/${lectureId}`,
    method: "get",
  });
}

// 获取用户报名列表
export function getUserRegistrations(userId, status) {
  return request({
    url: `/registration/user/${userId}`,
    method: "get",
    params: status !== undefined ? { status } : {},
  });
}

// 签到（本人签到必须传定位坐标，后端校验与讲座地点距离 ≤100m；教师代标记可不传）
export function checkinRegistration(registrationId, latitude, longitude) {
  return request({
    url: "/registration/checkin",
    method: "post",
    params: {
      registrationId,
      latitude,
      longitude,
    },
  });
}

// 取消签到
export function cancelCheckin(registrationId) {
  return request({
    url: "/registration/cancel-checkin",
    method: "post",
    params: {
      registrationId,
    },
  });
}

// 按讲座整体重置签到状态（仅讲座组织者/管理员）
export function resetCheckin(lectureId) {
  return request({
    url: `/registration/reset-checkin/${lectureId}`,
    method: "post",
  });
}

// 导出讲座报名名单（返回 Blob 文件流；仅讲座组织者/管理员）
export function exportRegistrationList(lectureId) {
  return request({
    url: "/registration/export",
    method: "get",
    params: { lectureId },
    responseType: "blob",
  });
}
