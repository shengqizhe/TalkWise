<template>
  <div class="adm-category">
    <div class="adm-title-row">
      <h1 class="adm-page-h1">讲座分类管理</h1>
    </div>

    <div class="adm-search-row">
      <button class="adm-btn adm-btn-primary" @click="openAddDialog">
        + 新增分类
      </button>
    </div>

    <div v-loading="loading" class="adm-table-block">
      <table class="adm-table">
        <thead>
          <tr>
            <th>分类编号</th>
            <th>分类名称</th>
            <th>讲座数量</th>
            <th>操作</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="cat in rows" :key="cat.id">
            <td>{{ cat.id }}</td>
            <td>{{ cat.categoryName }}</td>
            <td>{{ cat.lectureCount }}</td>
            <td>
              <div class="row-actions">
                <button class="adm-btn" @click="openEditDialog(cat)">编辑</button>
                <button
                  class="adm-btn adm-btn-red"
                  :disabled="!canDelete(cat)"
                  :title="deleteBlockReason(cat)"
                  @click="handleDelete(cat)"
                >
                  删除
                </button>
              </div>
            </td>
          </tr>
        </tbody>
      </table>
      <p v-if="!loading && rows.length === 0" class="adm-empty">暂无分类数据</p>
    </div>

    <!-- 新增/编辑分类弹窗 -->
    <el-dialog :title="dialogTitle" v-model="dialogVisible" width="520px" :close-on-click-modal="false">
      <el-form :model="form" :rules="rules" ref="formRef" label-width="90px">
        <el-form-item label="分类名称" prop="categoryName">
          <el-input v-model="form.categoryName" placeholder="请输入分类名称" maxlength="100" />
        </el-form-item>
        <el-form-item label="上级分类" prop="parentId">
          <el-select v-model="form.parentId" placeholder="不选则为一级分类" clearable style="width: 100%">
            <el-option
              v-for="option in parentOptions"
              :key="option.id"
              :label="option.label"
              :value="option.id"
              :disabled="option.level >= MAX_LEVEL"
            />
          </el-select>
        </el-form-item>
        <el-form-item label="分类级别">
          <span>{{ levelPreview }}</span>
        </el-form-item>
        <el-form-item>
          <span class="form-hint">分类最多 {{ MAX_LEVEL }} 级：学科大类 → 研究方向 → 主题</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="handleSubmit">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, nextTick, onMounted, reactive, ref } from "vue";
import { ElMessage, ElMessageBox } from "element-plus";
import {
  createCategory,
  deleteCategory,
  getAllCategories,
  getLectureCounts,
  updateCategory,
} from "../../api/category";

/** 分类最大级别：1学科大类 / 2研究方向 / 3主题（与后端一致） */
const MAX_LEVEL = 3;
const LEVEL_NAMES = ["一级（学科大类）", "二级（研究方向）", "三级（主题）"];

const loading = ref(false);
const categories = ref([]);
// 各分类直接挂载的讲座数量：{ 分类ID: 数量 }
const lectureCounts = ref({});

// 分类列表按编号排列（平铺展示，不按层级缩进）
const sortedCategories = computed(() => [...categories.value].sort((a, b) => a.id - b.id));

// 表格行：讲座数量为直接挂载在该分类下的讲座数
const rows = computed(() =>
  sortedCategories.value.map((cat) => ({
    ...cat,
    lectureCount: lectureCounts.value[cat.id] || 0,
    hasChildren: categories.value.some((item) => item.parentId === cat.id),
  })),
);

// ============ 删除 ============
// 存在下级分类或仍有讲座时不可删除（后端同样会校验）
function deleteBlockReason(cat) {
  if (cat.hasChildren) return "存在下级分类，无法删除";
  if (lectureCounts.value[cat.id] > 0) return "该分类下仍有讲座，无法删除";
  return "";
}

const canDelete = (cat) => !deleteBlockReason(cat);

async function handleDelete(cat) {
  try {
    await ElMessageBox.confirm(`确定要删除分类【${cat.categoryName}】吗？`, "提示", {
      type: "warning",
      confirmButtonText: "确定",
      cancelButtonText: "取消",
    });
  } catch {
    return; // 用户取消
  }
  try {
    await deleteCategory(cat.id);
    ElMessage.success("删除分类成功");
    await loadData();
  } catch (error) {
    // 失败原因已由 request 拦截器统一提示
    console.error("删除分类失败:", error);
  }
}

// ============ 新增 / 编辑 ============
const dialogVisible = ref(false);
const editingId = ref(null);
const submitting = ref(false);
const formRef = ref(null);
const form = reactive({ categoryName: "", parentId: null });

const dialogTitle = computed(() => (editingId.value == null ? "新增分类" : "编辑分类"));

const rules = {
  categoryName: [
    { required: true, whitespace: true, message: "请输入分类名称", trigger: "blur" },
    { max: 100, message: "分类名称不能超过100个字符", trigger: "blur" },
  ],
};

// 可选的上级分类：编辑时排除自己及其下级（避免成环）；三级分类下不能再添加子分类
const parentOptions = computed(() =>
  sortedCategories.value
    .filter((cat) => !excludedParentIds.value.includes(cat.id))
    .map((cat) => ({ id: cat.id, level: cat.level, label: cat.categoryName })),
);

// 编辑时不可作为上级的分类：自己及其全部下级
const excludedParentIds = computed(() => {
  if (editingId.value == null) return [];
  const excluded = [editingId.value];
  // 从自己出发逐层向下收集下级分类
  for (let i = 0; i < excluded.length; i++) {
    sortedCategories.value.forEach((cat) => {
      if (cat.parentId === excluded[i] && !excluded.includes(cat.id)) {
        excluded.push(cat.id);
      }
    });
  }
  return excluded;
});

// 根据所选上级分类实时提示新分类将处于的级别
const levelPreview = computed(() => {
  const parent =
    form.parentId != null ? categories.value.find((cat) => cat.id === form.parentId) : null;
  const level = parent ? parent.level + 1 : 1;
  return LEVEL_NAMES[level - 1] || `${level}级`;
});

function openAddDialog() {
  editingId.value = null;
  Object.assign(form, { categoryName: "", parentId: null });
  showDialog();
}

function openEditDialog(cat) {
  editingId.value = cat.id;
  Object.assign(form, { categoryName: cat.categoryName, parentId: cat.parentId ?? null });
  showDialog();
}

function showDialog() {
  dialogVisible.value = true;
  // 等表单渲染完成后，清除上一次操作遗留的校验提示
  nextTick(() => formRef.value?.clearValidate());
}

function handleSubmit() {
  formRef.value.validate(async (valid) => {
    if (!valid) return;
    submitting.value = true;
    try {
      const data = { categoryName: form.categoryName.trim(), parentId: form.parentId || null };
      if (editingId.value == null) {
        await createCategory(data);
        ElMessage.success("新增分类成功");
      } else {
        await updateCategory({ id: editingId.value, ...data });
        ElMessage.success("修改分类成功");
      }
      dialogVisible.value = false;
      await loadData();
    } catch (error) {
      // 失败原因（如「分类名称重复」）已由 request 拦截器统一提示
      console.error("保存分类失败:", error);
    } finally {
      submitting.value = false;
    }
  });
}

// ============ 数据加载 ============
async function loadData() {
  loading.value = true;
  try {
    const [catResult, countResult] = await Promise.allSettled([
      getAllCategories(),
      getLectureCounts(),
    ]);
    if (catResult.status === "fulfilled" && catResult.value.code === 200) {
      categories.value = catResult.value.data || [];
    }
    if (countResult.status === "fulfilled" && countResult.value.code === 200) {
      lectureCounts.value = countResult.value.data || {};
    }
  } finally {
    loading.value = false;
  }
}

onMounted(loadData);
</script>

<style scoped>
.adm-category {
  font-family: "PingFang SC", "Microsoft YaHei", sans-serif;
}

.row-actions {
  display: flex;
  gap: 8px;
}

.form-hint {
  font-size: 12px;
  color: #999;
}
</style>
