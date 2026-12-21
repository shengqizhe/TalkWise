/**
 * 浏览器定位工具（定位签到用）
 */

/**
 * 获取当前经纬度坐标（浏览器 Geolocation API）
 * @returns {Promise<{latitude: number, longitude: number}>}
 * @throws {Error} 定位失败时抛出可读的错误信息
 */
export function getCurrentCoords() {
  return new Promise((resolve, reject) => {
    if (!navigator.geolocation) {
      reject(new Error("当前浏览器不支持定位，无法签到"));
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        resolve({
          latitude: pos.coords.latitude,
          longitude: pos.coords.longitude,
        });
      },
      (err) => {
        const messages = {
          1: "定位被拒绝，请在浏览器设置中允许定位后重试",
          2: "无法获取位置信息，请检查设备定位服务是否开启",
          3: "获取定位超时，请重试",
        };
        reject(new Error(messages[err.code] || "定位失败，无法签到"));
      },
      { enableHighAccuracy: true, timeout: 10000, maximumAge: 30000 }
    );
  });
}
