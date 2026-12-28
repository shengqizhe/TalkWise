import request from "../utils/request";

export function getLectureReport() {
  return request({ url: "/report/lecture", method: "get" });
}

export function exportLectureReport() {
  return request({ url: "/report/lecture/export", method: "get", responseType: "blob" });
}
