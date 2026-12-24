<template>
  <div class="teacher-apply-list">
    <div class="container">
      <div class="page-head">
        <h1>学生预约与签到管理</h1>
      </div>

      <div class="select-box">
        <select v-model="selectedId" class="lecture-select">
          <option v-for="lecture in lectures" :key="lecture.id" :value="lecture.id">
            {{ lecture.title }}（{{ formatFull(lecture.lectureTime) }}）
          </option>
        </select>
        <button class="btn-export" :disabled="!selectedId" @click="handleExport">
          导出名单
        </button>
        <button
          class="btn-outline reset-btn"
          :disabled="!selectedId || loading"
          @click="handleResetCheckin"
        >
          重置签到
        </button>
        <span v-if="selectedId" class="checkin-stats">
          预约 {{ registrations.length }} 人 · 已签到 {{ signedCount }} 人 · 签到率
          {{ checkinRate }}%
        </span>
      </div>

      <div class="table-wrap">
        <table>
          <thead>
            <tr>
              <th>序号</th>
              <th>姓名</th>
              <th>学号</th>
              <th>班级</th>
              <th>预约时间</th>
              <th>签到状态</th>
              <th>操作</th>
            </tr>
          </thead>
          <tbody>
            <tr v-for="(reg, index) in registrations" :key="reg.id">
              <td>{{ index + 1 }}</td>
              <td>{{ reg.realName || '-' }}</td>
              <td>{{ reg.studentTeacherId || '-' }}</td>
              <td>{{ reg.departmentName || '-' }}</td>
              <td>{{ formatFull(reg.registerTime) }}</td>
              <td>
                <span v-if="reg.checkinStatus === 1" class="signed">已签到</span>
                <span v-else class="no-sign">未签到</span>
              </td>
              <td>
                <button
                  v-if="reg.checkinStatus === 1"
                  class="btn-outline"
                  @click="handleCheckin(reg, false)"
                >
                  取消签到
                </button>
                <button v-else class="btn-sign" @click="handleCheckin(reg, true)">
                  标记签到
                </button>
              </td>
            </tr>
          </tbody>
        </table>
        <p v-if="!loading && registrations.length === 0" class="empty-tip">
          该讲座暂无预约学生
        </p>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref, computed, watch } from "vue";
import { useRoute } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { useUserStore } from "../../stores/user";
import { getLecturePage } from "../../api/lecture";
import {
  getLectureRegistrations,
  checkinRegistration,
  cancelCheckin,
  resetCheckin,
  exportRegistrationList,
} from "../../api/registration";

const route = useRoute();
const userStore = useUserStore();

const lectures = ref([]);
const selectedId = ref(null);
const registrations = ref([]);
const loading = ref(false);

// 加载我的讲座（下拉选项）
async function loadLectures() {
  try {
    const response = await getLecturePage({
      current: 1,
      size: 100,
      organizerId: userStore.userInfo?.id,
    });
    if (response.code === 200) {
      lectures.value = response.data.records || [];
      const queryId = route.query.lectureId;
      if (queryId && lectures.value.some((l) => String(l.id) === String(queryId))) {
        selectedId.value = Number(queryId);
      } else if (lectures.value.length > 0) {
        selectedId.value = lectures.value[0].id;
      }
    }
  } catch (error) {
    console.error("加载讲座失败:", error);
    ElMessage.error("加载讲座失败");
  }
}

// 加载选中讲座的预约名单
async function loadRegistrations(lectureId) {
  if (!lectureId) {
    registrations.value = [];
    return;
  }
  loading.value = true;
  try {
    const res = await getLectureRegistrations(lectureId);
    if (res.code === 200) {
      registrations.value = (res.data || []).filter((reg) => reg.status === 1);
    }
  } catch (error) {
    console.error("加载预约名单失败:", error);
    ElMessage.error("加载预约名单失败");
  } finally {
    loading.value = false;
  }
}

watch(selectedId, (val) => loadRegistrations(val));

// 签到统计（本地计算）
const signedCount = computed(
  () => registrations.value.filter((r) => r.checkinStatus === 1).length,
);
const checkinRate = computed(() => {
  const total = registrations.value.length;
  return total === 0 ? 0 : Math.round((signedCount.value / total) * 100);
});

// 按讲座整体重置签到状态
async function handleResetCheckin() {
  if (!selectedId.value) return;
  try {
    await ElMessageBox.confirm(
      "确定要重置该讲座所有学生的签到状态吗？该操作会将已签到记录全部清空。",
      "重置签到",
      { confirmButtonText: "确定重置", cancelButtonText: "取消", type: "warning" },
    );
  } catch {
    return; // 用户取消
  }
  try {
    const res = await resetCheckin(selectedId.value);
    if (res.code === 200) {
      ElMessage.success("已重置该讲座的签到状态");
      await loadRegistrations(selectedId.value);
    } else {
      ElMessage.error(res.message || "重置失败");
    }
  } catch (error) {
    // 失败原因已由 request.js 响应拦截器统一弹出（如「只有讲座组织者或管理员才能重置签到状态」），此处不再重复提示
    console.error("重置签到失败:", error);
  }
}

// 签到 / 取消签到
async function handleCheckin(reg, doCheckin) {
  const action = doCheckin ? checkinRegistration : cancelCheckin;
  const successMsg = doCheckin ? "签到成功" : "已取消签到";
  try {
    const res = await action(reg.id);
    if (res.code === 200) {
      ElMessage.success(successMsg);
      reg.checkinStatus = doCheckin ? 1 : 0;
    } else {
      ElMessage.error(res.message || "操作失败");
    }
  } catch (error) {
    // 失败原因已由 request.js 响应拦截器统一弹出（如「讲座还未开始，无法代学生签到」），此处不再重复提示
    console.error("签到操作失败:", error);
  }
}

// 导出当前讲座的报名名单（后端 EasyExcel 生成）
async function handleExport() {
  if (!selectedId.value) {
    ElMessage.warning("请先选择讲座");
    return;
  }
  try {
    const blob = await exportRegistrationList(selectedId.value);
    // 业务失败时（权限不足、讲座不存在等）后端返回 HTTP 200 + text/plain 错误文本，
    // 不能当成 Excel 下载，需读出内容弹错误提示
    if (blob && blob.type && blob.type.includes("text/plain")) {
      const text = await blob.text();
      ElMessage.error(text.replace(/^导出失败：?/, "") || "导出失败，请稍后重试");
      return;
    }
    const lecture = lectures.value.find((l) => l.id === selectedId.value);
    const url = URL.createObjectURL(
      new Blob([blob], { type: "application/vnd.ms-excel" })
    );
    const a = document.createElement("a");
    a.href = url;
    a.download = `报名名单-${lecture ? lecture.title : selectedId.value}.xlsx`;
    a.click();
    URL.revokeObjectURL(url);
    ElMessage.success("导出成功");
  } catch (error) {
    console.error("导出报名名单失败:", error);
    ElMessage.error(
      error.response?.data?.message || "导出失败，请稍后重试"
    );
  }
}

function formatFull(dateString) {
  if (!dateString) return "时间待定";
  const date = new Date(dateString);
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())} ${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

onMounted(loadLectures);
</script>

<style scoped>
/* ============ 黑白极简风格（与学生端统一） ============ */

.teacher-apply-list {
  font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
  line-height: 1.6;
  color: #333;
}

.container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 40px 20px;
}

.page-head h1 {
  font-size: 36px;
  font-weight: 800;
  margin-bottom: 24px;
  color: #333;
}

.select-box {
  margin-bottom: 20px;
  display: flex;
  align-items: center;
  gap: 12px;
}

.btn-export {
  padding: 10px 18px;
  border-radius: 10px;
  border: 1px solid #000;
  background: #000;
  color: #fff;
  font-size: 14px;
  font-family: inherit;
  cursor: pointer;
  transition: all 0.2s ease;
}

.btn-export:hover:not(:disabled) {
  background: #333;
  border-color: #333;
}

.btn-export:disabled {
  opacity: 0.4;
  cursor: not-allowed;
}

.reset-btn {
  padding: 10px 18px;
}

.checkin-stats {
  margin-left: auto;
  font-size: 14px;
  color: #666;
}

.lecture-select {
  padding: 10px 14px;
  min-width: 320px;
  border-radius: 10px;
  border: 1px solid #ddd;
  font-size: 15px;
  font-family: inherit;
  background: #fff;
  color: #333;
  outline: none;
}

.lecture-select:focus {
  border-color: #000;
}

.table-wrap {
  background: #fff;
  border-radius: 16px;
  border: 1px solid #f0f0f0;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.02);
  overflow: hidden;
}

table {
  width: 100%;
  border-collapse: collapse;
}

th,
td {
  padding: 16px 20px;
  text-align: left;
  border-bottom: 1px solid #f0f0f0;
  font-size: 14px;
  color: #444;
}

th {
  background: #fafafa;
  color: #666;
  font-weight: 500;
}

tbody tr:last-child td {
  border-bottom: none;
}

.signed {
  color: #00b42a;
  font-weight: 500;
}

.no-sign {
  color: #999;
}

.btn-sign {
  padding: 6px 14px;
  background: #000;
  color: #fff;
  border: none;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: background 0.2s;
}

.btn-sign:hover {
  background: #333;
}

.btn-outline {
  padding: 6px 14px;
  border: 1px solid #e0e0e0;
  color: #666;
  background: #fff;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}

.btn-outline:hover {
  border-color: #ff4d4f;
  color: #ff4d4f;
}

.empty-tip {
  text-align: center;
  color: #999;
  font-size: 15px;
  padding: 60px 0;
}
</style>
