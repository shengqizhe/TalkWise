<template>
  <div class="student-registrations">
    <div class="container">
      <div class="page-title">
        <h1>讲座记录</h1>
      </div>

      <div class="record-layout">
        <!-- 左侧筛选导航 -->
        <aside class="filter-side">
          <button
            v-for="tab in filterTabs"
            :key="tab.key"
            class="filter-item"
            :class="{ active: activeFilter === tab.key }"
            @click="activeFilter = tab.key"
          >
            <span>{{ tab.label }}</span>
            <span class="filter-count">{{ tab.count }}</span>
          </button>
        </aside>

        <!-- 右侧记录列表 -->
        <div class="record-content">
          <div v-if="filteredBookings.length" class="booking-grid">
            <div v-for="booking in filteredBookings" :key="booking.lectureId" class="booking-card">
              <div class="card-head">
                <router-link :to="`/student/lectures/${booking.lectureId}`" class="card-title">
                  {{ booking.lectureTitle }}
                </router-link>
                <span class="status-dot" :style="{ color: dotColor(booking.status) }">●</span>
              </div>
              <p>主讲人：{{ booking.speaker }}</p>
              <p>时间：{{ formatTime(booking.startTime) }}</p>
              <p>地点：{{ booking.location || '未设置' }}</p>
              <div class="card-bottom">
                <div class="bottom-left">
                  <button class="btn-status" @click="viewDetail(booking)">
                    {{ recordLabel(booking) }}
                  </button>
                  <span v-if="booking.checkinStatus === 1" class="checkin-badge">✓ 已签到</span>
                </div>
                <div class="bottom-right">
                  <button
                    v-if="canReregister(booking)"
                    class="btn-primary-sm"
                    @click="handleReregister(booking)"
                  >
                    再次报名
                  </button>
                  <button v-if="canCheckin(booking)" class="btn-primary-sm" @click="handleCheckin(booking)">
                    签到
                  </button>
                  <button v-if="canEvaluate(booking)" class="btn-primary-sm" @click="openEvaluate(booking)">
                    {{ booking.evaluation ? '修改评价' : '评价' }}
                  </button>
                  <button v-if="canCancel(booking)" class="btn-cancel" @click="handleCancel(booking)">取消预约</button>
                </div>
              </div>
            </div>
          </div>

          <p v-else class="empty-tip">{{ emptyTip }}</p>
        </div>
      </div>
    </div>

    <!-- 评价对话框 -->
    <el-dialog v-model="evaluateVisible" title="评价讲座" width="480px">
      <p class="eval-lecture">《{{ evalForm.lectureTitle }}》</p>
      <div class="eval-row">
        <label>评分</label>
        <el-rate v-model="evalForm.score" />
        <span class="rate-text">{{ rateTexts[evalForm.score - 1] || "未评分" }}</span>
      </div>
      <div class="eval-row eval-content-row">
        <label>评价内容</label>
        <el-input
          v-model="evalForm.content"
          type="textarea"
          :rows="4"
          maxlength="500"
          show-word-limit
          placeholder="说说你的感受与建议（可选）"
        />
      </div>
      <template #footer>
        <el-button @click="evaluateVisible = false">取消</el-button>
        <el-button type="primary" :loading="evalSubmitting" @click="submitEvaluate">提交评价</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from "vue";
import { useRouter } from "vue-router";
import { ElMessage, ElMessageBox } from "element-plus";
import { useUserStore } from "../../stores/user";
import {
  getUserRegistrations,
  registerLecture,
  cancelRegistration,
  checkinRegistration,
  cancelCheckin,
} from "../../api/registration";
import { getCurrentCoords } from "../../utils/geolocation";
import {
  getEvaluationsByUserId,
  createEvaluation,
  updateEvaluation,
} from "../../api/evaluation";

const router = useRouter();
const userStore = useUserStore();
const bookings = ref([]);

// 左侧筛选：all 全部 / upcoming 未开始 / ended 已结束
const activeFilter = ref("all");

// 讲座状态：1:未开始 2:进行中 3:已结束 4:已取消
function statusText(lectureStatus) {
  return { 1: "未开始", 2: "进行中", 3: "已结束", 4: "已取消" }[lectureStatus] || "未开始";
}

// 历史报名（status=3，讲座恢复重新举办时归档）的展示规则：
// 讲座已结束 → 显示「已结束」；讲座恢复并重新发布（未开始 + 已发布）→ 显示「可再次报名」
function recordLabel(booking) {
  if (booking.status === 3) {
    return canReregister(booking) ? "可再次报名" : "已结束";
  }
  return statusText(booking.lectureStatus);
}

// 是否为历史报名记录
function isHistory(booking) {
  return booking.status === 3;
}

// 历史记录可再次报名：讲座已恢复为未开始且已重新发布
function canReregister(booking) {
  return isHistory(booking) && booking.lectureStatus === 1 && booking.publishStatus === 1;
}

// 再次报名（重新激活历史报名记录）
async function handleReregister(booking) {
  try {
    const res = await registerLecture(userStore.userInfo.id, booking.lectureId);
    if (res.code === 200) {
      ElMessage.success("报名成功");
      booking.status = 1;
      booking.registerTime = new Date().toISOString();
    } else {
      ElMessage.error(res.message || "报名失败");
    }
  } catch (error) {
    // 失败原因已由 request.js 响应拦截器统一弹出
    console.error("再次报名失败:", error);
  }
}

// 是否已结束（已结束才归入"已结束"筛选，其余归入"未开始"）
function isEnded(booking) {
  return booking.lectureStatus === 3;
}

const filteredBookings = computed(() => {
  if (activeFilter.value === "ended") {
    return bookings.value.filter(isEnded);
  }
  if (activeFilter.value === "upcoming") {
    return bookings.value.filter((b) => !isEnded(b));
  }
  return bookings.value;
});

const filterTabs = computed(() => [
  { key: "all", label: "全部", count: bookings.value.length },
  {
    key: "upcoming",
    label: "未开始",
    count: bookings.value.filter((b) => !isEnded(b)).length,
  },
  {
    key: "ended",
    label: "已结束",
    count: bookings.value.filter(isEnded).length,
  },
]);

const emptyTip = computed(() => {
  if (!bookings.value.length) return "还没有预约任何讲座，去讲座列表看看吧";
  if (activeFilter.value === "upcoming") return "暂无未开始的讲座记录";
  if (activeFilter.value === "ended") return "暂无已结束的讲座记录";
  return "暂无讲座记录";
});

// 评分文案（始终显示，与星级联动）
const rateTexts = ["很差", "较差", "一般", "不错", "很棒"];

// 评价对话框
const evaluateVisible = ref(false);
const evalSubmitting = ref(false);
const evalForm = reactive({
  id: null,
  lectureId: null,
  lectureTitle: "",
  score: 5,
  content: "",
});

// 加载讲座记录（附带：我的评价记录，用于判断"评价/修改评价"）
async function loadBookings() {
  if (!userStore.userInfo?.id) return;
  try {
    const [regRes, evalRes] = await Promise.all([
      // 不传 status 拉取全部报名记录：status=1 已报名 + status=3 历史报名（讲座恢复重新举办时归档）
      getUserRegistrations(userStore.userInfo.id),
      getEvaluationsByUserId(userStore.userInfo.id).catch(() => ({ data: [] })),
    ]);
    const evalMap = {};
    (evalRes.data || []).forEach((ev) => {
      evalMap[ev.lectureId] = ev;
    });
    // 学生主动取消的记录（status=2）不展示，保持原有行为；历史报名（status=3）作为讲座历史记录展示
    bookings.value = (regRes.data || [])
      .filter((item) => item.status !== 2)
      .map((item) => ({
        ...item,
        evaluation: evalMap[item.lectureId] || null,
      }));
  } catch (error) {
    console.error("加载讲座记录失败:", error);
    ElMessage.error("加载讲座记录失败");
  }
}

// 状态圆点颜色：已报名绿 / 已取消、历史报名灰（后端 status：1已报名 2已取消 3历史报名）
function dotColor(status) {
  return status === 1 ? "#52c41a" : "#999";
}

// 查看讲座详情
function viewDetail(booking) {
  router.push(`/student/lectures/${booking.lectureId}`);
}

// 可签到：已确认报名、未签到，且讲座进行中（与后端校验一致）
function canCheckin(booking) {
  return (
    booking.status === 1 &&
    booking.checkinStatus !== 1 &&
    booking.lectureStatus === 2
  );
}

// 签到（需浏览器定位，距讲座地点超过 100 米无法签到）
async function handleCheckin(booking) {
  let coords;
  try {
    coords = await getCurrentCoords();
  } catch (error) {
    ElMessage.warning(error.message || "定位失败，无法签到");
    return;
  }
  try {
    const res = await checkinRegistration(
      booking.id,
      coords.latitude,
      coords.longitude
    );
    if (res.code === 200) {
      ElMessage.success("签到成功");
      booking.checkinStatus = 1;
    } else {
      ElMessage.error(res.message || "签到失败");
    }
  } catch (error) {
    console.error("签到失败:", error);
    ElMessage.error(error.response?.data?.message || "签到失败，请稍后重试");
  }
}

// 可评价：已报名（status=1）且讲座已结束（lectureStatus = 3）
function canEvaluate(booking) {
  return booking.status === 1 && booking.lectureStatus === 3;
}

// 可取消：仅未开始的讲座（且当前是有效报名，历史记录不能取消）
function canCancel(booking) {
  return booking.status === 1 && booking.lectureStatus === 1;
}

// 打开评价对话框
function openEvaluate(booking) {
  evalForm.id = booking.evaluation?.id || null;
  evalForm.lectureId = booking.lectureId;
  evalForm.lectureTitle = booking.lectureTitle;
  // 分数钳制到 1~5（历史/种子数据可能存在 0~10 制的越界分数）
  const rawScore = Number(booking.evaluation?.score) || 0;
  evalForm.score = rawScore ? Math.min(5, Math.max(1, Math.round(rawScore))) : 5;
  evalForm.content = booking.evaluation?.content || "";
  evaluateVisible.value = true;
}

// 提交评价（新建或修改）
async function submitEvaluate() {
  if (!evalForm.score) {
    ElMessage.warning("请先选择评分");
    return;
  }
  evalSubmitting.value = true;
  try {
    const payload = {
      id: evalForm.id,
      lectureId: evalForm.lectureId,
      userId: userStore.userInfo?.id,
      score: evalForm.score,
      content: evalForm.content,
    };
    const res = evalForm.id ? await updateEvaluation(payload) : await createEvaluation(payload);
    if (res.code === 200) {
      ElMessage.success(evalForm.id ? "评价已更新" : "评价成功，感谢反馈");
      evaluateVisible.value = false;
      loadBookings();
    } else {
      ElMessage.error(res.message || "评价提交失败");
    }
  } catch (error) {
    console.error("评价提交失败:", error);
    ElMessage.error("评价提交失败");
  } finally {
    evalSubmitting.value = false;
  }
}

// 取消预约
async function handleCancel(booking) {
  try {
    await ElMessageBox.confirm(
      `确定要取消《${booking.lectureTitle}》的预约吗？取消后如需参加请重新预约。`,
      "取消预约",
      { type: "warning" },
    );
  } catch {
    return;
  }
  try {
    const response = await cancelRegistration(userStore.userInfo.id, booking.lectureId);
    if (response.code === 200) {
      ElMessage.success("已取消预约");
      bookings.value = bookings.value.filter((b) => b.lectureId !== booking.lectureId);
    } else {
      ElMessage.error(response.message || "取消失败");
    }
  } catch (error) {
    console.error("取消预约失败:", error);
    ElMessage.error("取消预约失败");
  }
}

// 短时间格式：06月15日 19:30
function formatTime(dateString) {
  if (!dateString) return "时间待定";
  const date = new Date(dateString);
  return date
    .toLocaleString("zh-CN", {
      month: "2-digit",
      day: "2-digit",
      hour: "2-digit",
      minute: "2-digit",
      hour12: false,
    })
    .replace(/\//g, "月")
    .replace(",", "日 ");
}

onMounted(loadBookings);
</script>

<style scoped>
/* ============ 黑白极简风格（与全局一致） ============ */

.student-registrations {
  font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
  line-height: 1.6;
  color: #333;
}

.container {
  max-width: 1200px;
  margin: 0 auto;
  padding: 60px 20px;
}

.page-title {
  margin-bottom: 40px;
}

.page-title h1 {
  font-size: 36px;
  font-weight: 800;
  line-height: 1.2;
  color: #333;
}

/* 左右布局：左侧筛选导航 + 右侧记录列表 */
.record-layout {
  display: flex;
  gap: 40px;
  align-items: flex-start;
}

.filter-side {
  width: 180px;
  flex-shrink: 0;
  display: flex;
  flex-direction: column;
  gap: 6px;
  position: sticky;
  top: 100px;
}

.filter-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 12px 16px;
  border: none;
  background: transparent;
  border-radius: 10px;
  font-size: 15px;
  color: #666;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
  text-align: left;
}

.filter-item:hover {
  background: #f7f7f7;
  color: #333;
}

.filter-item.active {
  background: #000;
  color: #fff;
  font-weight: 600;
}

.filter-count {
  font-size: 13px;
  color: #999;
}

.filter-item.active .filter-count {
  color: rgba(255, 255, 255, 0.7);
}

.record-content {
  flex: 1;
  min-width: 0;
}

.booking-grid {
  display: grid;
  grid-template-columns: repeat(2, 1fr);
  gap: 30px;
}

.booking-card {
  background-color: #ffffff;
  border-radius: 16px;
  padding: 30px;
  display: flex;
  flex-direction: column;
  border: 1px solid #f0f0f0;
  box-shadow: 0 4px 12px rgba(0, 0, 0, 0.02);
  transition: transform 0.3s ease, box-shadow 0.3s ease;
}

.booking-card:hover {
  transform: translateY(-5px);
  box-shadow: 0 8px 24px rgba(0, 0, 0, 0.05);
}

.card-head {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  margin-bottom: 20px;
}

.card-title {
  font-size: 22px;
  font-weight: bold;
  color: #333;
  text-decoration: none;
  line-height: 1.4;
}

.status-dot {
  font-size: 12px;
  line-height: 1.4;
}

.booking-card p {
  font-size: 14px;
  color: #666;
  margin: 8px 0;
}

.card-bottom {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 10px;
  margin-top: 24px;
  padding-top: 20px;
  border-top: 1px solid #f9f9f9;
  flex-wrap: wrap;
}

.bottom-left,
.bottom-right {
  display: flex;
  align-items: center;
  gap: 8px;
  flex-wrap: wrap;
}

.btn-status {
  padding: 6px 16px;
  background: #f5f5f5;
  color: #333;
  border: none;
  border-radius: 8px;
  font-size: 13px;
  font-weight: 500;
  cursor: pointer;
  font-family: inherit;
}

.checkin-badge {
  font-size: 13px;
  color: #00b42a;
  font-weight: 500;
}

.btn-primary-sm {
  padding: 6px 18px;
  background: #000;
  color: #fff;
  border: none;
  border-radius: 8px;
  font-size: 13px;
  font-family: inherit;
  cursor: pointer;
  transition: background 0.2s;
}

.btn-primary-sm:hover {
  background: #333;
}

.btn-cancel {
  padding: 8px 20px;
  border: 1px solid #e0e0e0;
  color: #666;
  background: #fff;
  border-radius: 8px;
  font-size: 13px;
  cursor: pointer;
  font-family: inherit;
  transition: all 0.2s;
}

.btn-cancel:hover {
  border-color: #ff4d4f;
  color: #ff4d4f;
  background-color: #fffaf9;
}

.empty-tip {
  text-align: center;
  color: #999;
  font-size: 15px;
  padding: 60px 0;
}

/* 评价对话框 */
.eval-lecture {
  font-size: 15px;
  font-weight: 600;
  color: #333;
  margin-bottom: 18px;
}

.eval-row {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-bottom: 18px;
}

.eval-row > label {
  width: 70px;
  flex-shrink: 0;
  font-size: 14px;
  color: #333;
}

.rate-text {
  font-size: 13px;
  color: #ff9900;
  margin-left: 4px;
  white-space: nowrap;
}

.eval-content-row {
  align-items: flex-start;
}

.eval-content-row :deep(.el-textarea) {
  flex: 1;
}

@media (max-width: 768px) {
  .record-layout {
    flex-direction: column;
    gap: 20px;
  }

  .filter-side {
    width: 100%;
    flex-direction: row;
    position: static;
  }

  .filter-item {
    flex: 1;
    justify-content: center;
    gap: 8px;
  }

  .booking-grid {
    grid-template-columns: 1fr;
  }
}
</style>
