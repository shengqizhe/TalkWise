<template>
  <div class="adm-user-page">
    <div class="adm-title-row">
      <h1 class="adm-page-h1">用户管理</h1>
    </div>

    <!-- 角色切换：学生 / 教师 -->
    <el-tabs v-model="activeRole" class="role-tabs" @tab-change="handleRoleChange">
      <el-tab-pane label="学生用户" name="student" />
      <el-tab-pane label="教师用户" name="teacher" />
    </el-tabs>

    <!-- 搜索与操作 -->
    <div class="adm-search-row">
      <el-input
          v-model="query.keyword"
          class="keyword-input"
          clearable
          :placeholder="`请输入${idLabel}、姓名或用户名搜索`"
          @keyup.enter="handleSearch"
      />
      <el-select
          v-model="query.departmentId"
          class="dept-select"
          clearable
          placeholder="选择系别"
          @change="handleSearch"
      >
        <el-option
            v-for="dept in departmentList"
            :key="dept.id"
            :label="dept.departmentName"
            :value="dept.id"
        />
      </el-select>
      <button class="adm-btn" @click="handleSearch">搜索</button>
      <button class="adm-btn" @click="handleReset">重置</button>
      <button v-if="activeRole === 'teacher'" class="adm-btn adm-btn-primary" @click="openAddDialog">新增教师</button>
      <button class="adm-btn adm-btn-primary" @click="importDialogVisible = true">导入名单</button>
      <el-dropdown @command="handleExportCommand">
        <button class="adm-btn">导出名单</button>
        <template #dropdown>
          <el-dropdown-menu>
            <el-dropdown-item command="current">导出当前页面</el-dropdown-item>
            <el-dropdown-item command="all">导出全部{{ roleLabel }}</el-dropdown-item>
            <el-dropdown-item command="selected">导出选中{{ roleLabel }}</el-dropdown-item>
          </el-dropdown-menu>
        </template>
      </el-dropdown>
      <button class="adm-btn" @click="handleDownloadTemplate">下载模板</button>
    </div>

    <!-- 用户表格 -->
    <el-table
        ref="userTableRef"
        v-loading="loading"
        :data="userList"
        @selection-change="handleSelectionChange"
    >
      <el-table-column type="selection" width="55"/>
      <el-table-column prop="username" label="用户名" />
      <el-table-column prop="realName" label="姓名" />
      <el-table-column prop="studentTeacherId" :label="idLabel" />
      <el-table-column prop="email" label="邮箱" />
      <el-table-column prop="phone" label="电话" />
      <el-table-column label="系别" width="120">
        <template #default="scope">
          <span>{{ getDepartmentName(scope.row.departmentId) }}</span>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="260">
        <template #default="scope">
          <button class="adm-btn" @click="openEditDialog(scope.row)">编辑</button>
          <button v-if="activeRole === 'teacher'" class="adm-btn" @click="handleResetPassword(scope.row)">重置密码</button>
          <button v-else class="adm-btn" @click="setAsTeacher(scope.row)">设为老师</button>
          <button class="adm-btn adm-btn-red" @click="handleDelete(scope.row)">删除</button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页 -->
    <el-pagination
        :current-page="query.page"
        :page-size="query.size"
        :total="total"
        background
        layout="prev, pager, next, jumper"
        style="margin-top: 20px; text-align: right"
        @current-change="handleCurrentChange"
    />

    <!-- 编辑弹窗（学生/教师共用）：仅允许修改邮箱/电话/系别 -->
    <el-dialog :title="`编辑${roleLabel}`" v-model="editDialogVisible" width="500px">
      <el-form :model="editForm" :rules="editRules" ref="editFormRef" label-width="80px">
        <el-form-item label="姓名">
          <el-text size="small" type="info">{{ editForm.realName || '-' }}（不可修改）</el-text>
        </el-form-item>
        <el-form-item :label="idLabel">
          <el-text size="small" type="info">{{ editForm.studentTeacherId || '-' }}（不可修改）</el-text>
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="editForm.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="电话" prop="phone">
          <el-input v-model="editForm.phone" placeholder="请输入11位手机号" maxlength="11" />
        </el-form-item>
        <el-form-item label="系别" prop="departmentId">
          <el-select v-model="editForm.departmentId" clearable placeholder="请选择系别">
            <el-option
                v-for="dept in departmentList"
                :key="dept.id"
                :label="dept.departmentName"
                :value="dept.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="editDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitEdit">保存</el-button>
      </template>
    </el-dialog>

    <!-- 新增教师弹窗 -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="500px">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="80px">
        <el-form-item label="用户名" prop="username">
          <el-input v-model="form.username" placeholder="请输入用户名" />
        </el-form-item>
        <el-form-item label="姓名" prop="realName">
          <el-input v-model="form.realName" placeholder="请输入姓名" />
        </el-form-item>
        <el-form-item label="邮箱" prop="email">
          <el-input v-model="form.email" placeholder="请输入邮箱" />
        </el-form-item>
        <el-form-item label="电话" prop="phone">
          <el-input v-model="form.phone" placeholder="请输入电话" />
        </el-form-item>
        <el-form-item label="密码" prop="password">
          <el-input
            v-model="form.password"
            placeholder="请输入密码，留空则使用默认密码123456"
            type="password"
          />
        </el-form-item>
        <el-form-item label="工号" prop="studentTeacherId">
          <el-input
            v-model="form.studentTeacherId"
            placeholder="请输入工号，留空将自动生成"
          />
        </el-form-item>
        <el-form-item label="系别" prop="departmentId">
          <el-select v-model="form.departmentId" placeholder="请选择系别" clearable>
            <el-option
              v-for="dept in departmentList"
              :key="dept.id"
              :label="dept.departmentName"
              :value="dept.id"
            />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>

    <!-- 导入名单弹窗 -->
    <el-dialog
        v-model="importDialogVisible"
        :title="`导入${roleLabel}名单`"
        width="650px"
    >
      <ExcelImporter
          :import-url="importUserUrl(activeRole)"
          @import-success="handleImportSuccess"
          @import-error="handleImportError"
          @import-possible-success="handleImportPossibleSuccess"
      />
      <template #footer>
        <el-button @click="importDialogVisible = false">关闭</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import {computed, onMounted, reactive, ref} from "vue";
import {useRoute} from "vue-router";
import {ElMessage, ElMessageBox} from "element-plus";
import {
  addUser,
  deleteUser,
  fetchAllUsers,
  fetchUserPage,
  importUserUrl,
  resetUserPassword,
  setUserAsTeacher,
  updateUser
} from "../../api/userAdmin.js";
import ExcelImporter from "../../components/ExcelImporter.vue";
import {fetchAllDepartments} from "../../api/department.js";
import {utils, writeFile} from "xlsx";

const route = useRoute();

// ============ 角色切换 ============
const activeRole = ref(route.query.role === "teacher" ? "teacher" : "student");
const roleLabel = computed(() => (activeRole.value === "teacher" ? "教师" : "学生"));
const idLabel = computed(() => (activeRole.value === "teacher" ? "教师编号" : "学号"));

// 用户列表数据
const userList = ref([]);
const total = ref(0);
const loading = ref(false);
const departmentList = ref([]);
const selectedUsers = ref([]);
const userTableRef = ref(null);
const query = reactive({
  keyword: "",
  departmentId: null,
  page: 1,
  size: 10,
});

// 切换角色：重置查询并重新加载
function handleRoleChange() {
  query.keyword = "";
  query.departmentId = null;
  query.page = 1;
  selectedUsers.value = [];
  getUserList();
}

// ============ 基础数据 ============
const getDepartmentList = async () => {
  try {
    const res = await fetchAllDepartments();
    departmentList.value = res.data;
  } catch (error) {
    console.error("获取系别列表失败:", error);
  }
};

const getDepartmentName = (departmentId) => {
  if (!departmentId) return "-";
  const dept = departmentList.value.find((item) => item.id === departmentId);
  return dept ? dept.departmentName : "-";
};

// ============ 列表 ============
const getUserList = async () => {
  loading.value = true;
  try {
    const res = await fetchUserPage(activeRole.value, query);
    userList.value = res.data.records;
    total.value = res.data.total;
  } finally {
    loading.value = false;
  }
};

const handleSearch = () => {
  query.page = 1;
  getUserList();
};

const handleReset = () => {
  query.keyword = "";
  query.departmentId = null;
  query.page = 1;
  getUserList();
};

const handleCurrentChange = (page) => {
  query.page = page;
  getUserList();
};

const handleSelectionChange = (selection) => {
  selectedUsers.value = selection;
};

// ============ 编辑 ============
const editDialogVisible = ref(false);
const editForm = ref({});
const editFormRef = ref(null);

// 编辑校验：邮箱/电话必填且格式合法，系别必选
const editRules = {
  email: [
    { required: true, message: "请输入邮箱", trigger: "blur" },
    { type: "email", message: "邮箱格式不正确", trigger: ["blur", "change"] },
  ],
  phone: [
    { required: true, message: "请输入电话", trigger: "blur" },
    { pattern: /^1[3-9]\d{9}$/, message: "手机号格式不正确，需为11位国内手机号", trigger: "blur" },
  ],
  departmentId: [{ required: true, message: "请选择系别", trigger: "change" }],
};

const openEditDialog = (row) => {
  // 只取可编辑字段，避免整行数据（含密码等）被透传
  editForm.value = {
    id: row.id,
    realName: row.realName,
    studentTeacherId: row.studentTeacherId,
    email: row.email,
    phone: row.phone,
    departmentId: row.departmentId,
  };
  editDialogVisible.value = true;
};

const submitEdit = async () => {
  editFormRef.value.validate(async (valid) => {
    if (!valid) return;
    try {
      await updateUser({
        id: editForm.value.id,
        email: editForm.value.email,
        phone: editForm.value.phone,
        departmentId: editForm.value.departmentId,
      });
      ElMessage.success("修改成功");
      editDialogVisible.value = false;
      getUserList();
    } catch (e) {
      ElMessage.error("修改失败");
    }
  });
};

// ============ 新增教师 ============
const dialogVisible = ref(false);
const dialogTitle = ref("新增教师");
const form = reactive({
  id: null,
  username: "",
  realName: "",
  email: "",
  phone: "",
  password: "",
  studentTeacherId: "",
  departmentId: null,
});
const formRef = ref(null);

const rules = {
  username: [{ required: true, message: "请输入用户名", trigger: "blur" }],
  realName: [{ required: true, message: "请输入姓名", trigger: "blur" }],
  email: [
    { required: true, message: "请输入邮箱", trigger: "blur" },
    { type: "email", message: "邮箱格式不正确", trigger: ["blur", "change"] },
  ],
  phone: [
    { required: true, message: "请输入电话", trigger: "blur" },
    { pattern: /^1[3-9]\d{9}$/, message: "手机号格式不正确，需为11位国内手机号", trigger: "blur" },
  ],
  password: [{ required: false, message: "请输入密码，留空则使用默认密码123456", trigger: "blur" }],
  studentTeacherId: [{ required: false, message: "请输入工号，留空将自动生成", trigger: "blur" }],
  departmentId: [{ required: false, message: "请选择系别", trigger: "change" }],
};

const openAddDialog = () => {
  dialogTitle.value = "新增教师";
  Object.assign(form, {
    id: null,
    username: "",
    realName: "",
    email: "",
    phone: "",
    password: "",
    studentTeacherId: "",
    departmentId: null,
  });
  dialogVisible.value = true;
};

const handleSubmit = () => {
  formRef.value.validate(async (valid) => {
    if (!valid) return;
    try {
      await addUser(activeRole.value, form);
      ElMessage.success("新增成功");
      dialogVisible.value = false;
      getUserList();
    } catch (e) {
      ElMessage.error("新增失败");
    }
  });
};

// ============ 删除 / 设为老师 / 重置密码 ============
const handleDelete = (row) => {
  ElMessageBox.confirm(
      `确定要删除${roleLabel.value}【${row.realName || row.username}】吗？`,
      "提示",
      {type: "warning"},
  ).then(async () => {
    await deleteUser(row.id);
    ElMessage.success("删除成功");
    await getUserList();
  });
};

const setAsTeacher = async (row) => {
  try {
    await ElMessageBox.confirm(
        `确定将学生【${row.realName || row.username}】设为教师吗？学号前缀将转换为教师编号。`,
        "设为老师",
        {type: "warning"},
    );
  } catch {
    return;
  }
  try {
    await setUserAsTeacher(row.id);
    ElMessage.success("已设为老师");
    getUserList();
  } catch (e) {
    ElMessage.error("操作失败");
  }
};

const handleResetPassword = (row) => {
  ElMessageBox.confirm(
      `确定要将教师【${row.realName || row.username}】的密码重置为123456吗？`,
      "提示",
      {type: "warning"},
  ).then(async () => {
    await resetUserPassword(row.id);
    ElMessage.success("密码重置成功");
  });
};

// ============ 导入 ============
const importDialogVisible = ref(false);

const handleImportSuccess = () => {
  importDialogVisible.value = false;
  getUserList();
};

const handleImportError = () => {
  // 错误信息已由 ExcelImporter 组件统一展示
};

const handleImportPossibleSuccess = () => {
  importDialogVisible.value = false;
  getUserList();
};

// ============ 导出 ============
const handleExportCommand = (command) => {
  switch (command) {
    case "current":
      handleExportCurrent();
      break;
    case "all":
      handleExportAll();
      break;
    case "selected":
      handleExportSelected();
      break;
  }
};

const handleExportCurrent = async () => {
  if (userList.value.length === 0) {
    ElMessage.warning("当前页面没有数据");
    return;
  }
  await exportUserData(userList.value, `当前页面${roleLabel.value}名单.xlsx`);
};

const handleExportAll = async () => {
  try {
    const res = await fetchAllUsers(activeRole.value, {
      keyword: query.keyword,
      departmentId: query.departmentId,
    });
    const data = res.data || [];
    if (data.length === 0) {
      ElMessage.warning(`没有${roleLabel.value}数据可导出`);
      return;
    }
    await exportUserData(data, `全部${roleLabel.value}名单.xlsx`);
  } catch (error) {
    console.error("导出全部失败:", error);
    ElMessage.error("导出失败，请联系管理员");
  }
};

const handleExportSelected = async () => {
  if (selectedUsers.value.length === 0) {
    ElMessage.warning(`请先选择要导出的${roleLabel.value}`);
    return;
  }
  await exportUserData(selectedUsers.value, `选中${roleLabel.value}名单.xlsx`);
};

const exportUserData = async (data, filename) => {
  const formattedData = data.map((item) => ({
    ...item,
    departmentName: getDepartmentName(item.departmentId),
  }));

  const columns = ["id", "username", "realName", "studentTeacherId", "email", "phone", "departmentName"];
  const exportData = [
    ["ID", "用户名", "姓名", idLabel.value, "邮箱", "手机号", "系别"],
    ...formattedData.map((item) => columns.map((col) => item[col] || "-")),
  ];

  const worksheet = utils.aoa_to_sheet(exportData);
  const workbook = utils.book_new();
  utils.book_append_sheet(workbook, worksheet, `${roleLabel.value}名单`);
  writeFile(workbook, filename);
  ElMessage.success(`导出成功，共导出 ${formattedData.length} 条记录`);
};

// 下载导入模板（按角色）
const handleDownloadTemplate = () => {
  const url = activeRole.value === "teacher" ? "/public/TeacherDownload.xlsx" : "/public/StudentDownload.xlsx";
  const link = document.createElement("a");
  link.href = url;
  link.download = `${roleLabel.value}导入模板.xlsx`;
  document.body.appendChild(link);
  link.click();
  document.body.removeChild(link);
};

// 页面加载时获取数据
onMounted(() => {
  getDepartmentList();
  getUserList();
});
</script>

<style scoped>
/* 管理端页面统一风格：标题行 + 搜索行 + 表格块（与 theme.css 的 adm-* 规范一致） */
.adm-user-page {
  font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
}

.role-tabs {
  margin-bottom: 4px;
}

/* 搜索行内控件：与按钮基线对齐、间距一致 */
.adm-search-row {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 10px;
}

.adm-search-row .keyword-input {
  width: 260px;
}

.adm-search-row .dept-select {
  width: 160px;
}
</style>
