# 更新日志（Changelog）

**知讲 TalkWise** — 大学讲座智能平台（Spring Boot 3 + Vue 3 + LangChain4j Agent）

> 格式约定：每次提交后在顶部追加一条，按「新特性 / 变更 / 修复」分类说明。

---

## 2026-12-25 · 分类管理从只读视图升级为完整的增删改

**新特性**
- 后端 `LectureCategoryController`（`/lecture/category`）新增管理员接口（均带 `@SaCheckRole("admin")`）：`POST /create` 新增分类、`PUT /update` 更新分类、`DELETE /{id}` 删除分类；并新增 `GET /lecture-counts` 按分类统计讲座数量（替代原先前端拉取 500 条讲座自行计数、超出即不准的做法）。原有 `GET /list` 保持不变，教师端等仍可读取。
- 分类层级与表结构保持一致（最多 3 级：学科大类 / 研究方向 / 主题）：新增时级别由上级分类推导；移动分类时禁止挂到自己或自己的下级（防环），整棵子树的级别同步平移，移动后超过 3 级则拒绝。
- 分类名称全局唯一并自动去除首尾空白（教师端的分类下拉是平铺列表，重名无法区分）。
- 删除为逻辑删除；分类下仍有子分类、或仍被讲座引用时拒绝删除。
- 新增错误码 1301–1305：分类不存在 / 名称重复 / 上级分类不存在 / 存在子分类不可删除 / 被讲座使用不可删除。

**变更**
- 管理端「分类管理」页（`views/admin/AdminCategory.vue`）：「+ 新增分类」按钮启用并移除只读提示；表格按分类编号平铺展示（不做层级缩进），讲座数量为直接挂载在该分类下的讲座数，并移除没有数据支撑的「排序权重」列；新增/编辑弹窗可维护分类名称与上级分类，并实时提示分类级别；操作列新增「删除」（存在下级分类或仍有讲座时置灰并说明原因；二次确认框按钮为中文）。
- `api/category.js` 新增 `getLectureCounts`、`createCategory`、`updateCategory`、`deleteCategory`。

**影响**
- ⚠️ 后端需重启生效；数据库无结构变更。
- 已通过 API 实测：教师 token 调用新增接口返回 403、未登录访问统计接口返回 401；新增一级/二级/三级分类，四级、重名、空名称、上级不存在均被拒绝；重命名、移动到自身或自身下级被拒、子树整体下移超过 3 级被拒且数据不变、移到一级（清空 `parent_id`）与挂到其他上级后子树级别同步；存在子分类或被讲座引用时删除被拒，其余可正常删除。测试数据已清理。

---

## 2026-12-24 · 下线权限设置功能（不影响用户管理）

**变更**
- 删除前端权限设置页与菜单：`views/role/RoleManagement.vue`、`api/permission.js`、`api/role.js`、路由 `/admin/permission`、AdminLayout「更多」中的「权限设置」入口。
- 删除后端权限/角色管理接口：`PermissionController`、`RoleController`、`PermissionService(+Impl)`、`PermissionMapper`、`RolePermissionMapper`、`Permission` 与 `RolePermission` 实体；`RoleService` 中仅角色管理接口使用的 `assignUserRoles`/`removeUserRoles` 一并移除。
- `StpInterfaceImpl` 权限码数据源改为恒返回空列表：应用鉴权仅使用 `@SaCheckRole`（全项目无 `@SaCheckPermission`），Sa-Token 拦截器与角色链路不受影响。
- 保留 `RoleService`、`UserRoleService`、`Role`、`UserRole`：登录鉴权（getRoleList）、用户管理的「设为老师」、注册、AI 助手角色判断等链路仍依赖。

**验证**
- ⚠️ 后端已重启；`/permission/list`、`/role/list` 返回 404（接口已下线），统一用户管理列表、导入学生、「设为老师」（学号S→工号T+教师角色）实测正常，测试数据已清理。

**数据库**
- `permission`、`role_permission` 两表自此无任何代码引用（可保留备查或 DROP）；`interaction`、`interest_tag`、`user_interest_tag` 三表本就无业务读写（详见同名分析）。

---

## 2026-12-24 · 用户管理与讲师管理合并为统一「用户管理」

**新特性**
- 管理端新增统一「用户管理」页（`/admin/user`，`views/admin/UserAdmin.vue`）：页内「学生用户 / 教师用户」双 Tab 切换，搜索（关键字+系别）、新增教师、名单导入（`ExcelImporter` 按角色提交）、三种名单导出（当前页/全部/选中）、模板下载、编辑（共用弹窗）、删除全部共用一套逻辑；按角色区分操作（学生：「设为老师」；教师：「重置密码」）与列标签（学号 / 教师编号）。
- 后端三个重复 Controller 合并为一个 `UserAdminController`（`/admin-user`，类级 `@SaCheckRole("admin")`）：`list`/`all`（`role` 参数区分角色，关键字搜用户名/姓名/学号工号）、`add`（工号留空按角色前缀 T/S 自动生成）、`update`（不更新密码）、`delete`（逻辑删除用户+移除角色关联）、`reset-password/{id}`、`set-teacher/{id}`（学号S前缀转T、角色切换）、`import-json?role=`（统一导入：手机号校验查重、学号工号查重、用户名查重、系别名称/ID 解析、默认密码123456、按角色绑定角色）。
- 删除旧接口与旧代码：`StudentController`、`StudentUserController`、`TeacherController`（`/student/list|update|delete|setTeacher|all|import|export|import-json`、`/teacher/list|add|update|delete|resetPassword|all|export|import|import-json`）整体下线，其中 `/student/export`、`/teacher/export`、`/student/import`、`/teacher/import` 为前端从未调用的死接口（前端导出走 SheetJS 客户端生成、导入走 import-json）。
- 新增 `api/userAdmin.js` 统一 API 层；`AdminDashboard.vue` 的学生/教师人数统计改用 `fetchUserPage`（原调用传 `current` 参数后端按 `page` 解析，顺带修正）。

**变更**
- 路由：`/admin/student-user`、`/admin/teacher-user` 保留为重定向（教师跳转携带 `?role=teacher` 直达教师 Tab），`AdminLayout` 顶栏与通用布局管理端菜单合并为单项「用户管理」。
- 旧文件删除：`StudentUser.vue`、`TeacherUser.vue`、`api/studentUser.js`、`api/teacherUser.js`。
- 统一导入在学生分支补充了用户名查重（原学生导入未校验用户名重复），导入接口返回结构保持裸 Map 以兼容 `ExcelImporter`。

**影响**
- ⚠️ 后端需重启生效（已重启）；数据库无结构变更。
- 已通过 API 实测：按角色列表/关键字搜索、教师 token 访问 403、新增教师（自动工号）、重置密码后默认密码可登录、更新、按角色导入、设为老师（学号S→工号T+用户名同步+角色切换）、删除，测试数据已清理。

---

## 2026-12-24 · 驳回改为标记状态：教师可「审核申请」重新提交，不删除讲座

**变更**
- 管理员「驳回」不再取消删除讲座：`audit_status` 新增取值 `3=已驳回`（实体常量 `AUDIT_REJECTED`、schema/migration 注释同步更新并已执行），`auditLecture(pass=false)` 改为将讲座标记为「已驳回」，原讲座数据保留（`cancel` 不再被驳回流程调用）。
- 新增接口 `PUT /lecture/audit/resubmit/{id}`（`resubmitAudit`，仅讲座组织者或管理员，`requireOwnedLecture` 校验归属）：只有「已驳回」且未结束/未取消的讲座可重新提交，提交后回到「待审核(1)」重新进入管理员审核列表。
- 教师端「我的讲座」：状态列新增「已驳回」红色标签；操作列对已驳回讲座新增「审核申请」按钮（二次确认后重新提交）；编辑对话框对已驳回讲座显示红色提示，引导使用「审核申请」。
- 管理员端「讲座审核与发布」：状态列新增「已驳回」，筛选下拉新增「已驳回」选项；工作台与审核页驳回确认文案改为「讲座将标记为已驳回，教师可修改后重新提交审核」。
- 已驳回讲座不可发布（`canPublish` 仅放行审核状态 2/历史 0），「审核申请」按钮仅在 `auditStatus=3 且 status=1` 时显示。

**影响**
- ⚠️ 后端需重启生效；数据库仅需更新字段注释（已执行）。
- 完整闭环演示：创建 → 待审核 → 驳回（保留讲座）→ 教师「审核申请」→ 待审核 → 通过 → 草稿 → 发布。

---

## 2026-12-24 · 讲座审核流上线：教师创建即待审核，管理员通过后转草稿

**新特性**
- 讲座新增审核维度：`lecture` 表新增 `audit_status` 字段（0=无需审核(历史数据,视为已通过) 1=待审核 2=审核通过），实体、schema.sql 同步更新；存量库迁移脚本见 `src/main/resources/db/migration_20261224_add_audit_status.sql`（已在本机库执行：新增字段并将 21 场已发布讲座标记为审核通过）。
- 审核状态机：教师创建讲座（含 AI 助手确认创建）默认进入「待审核」（`audit_status=1`）；管理员「通过」后变为「审核通过(未发布/草稿)」，由教师自行发布；管理员「驳回」则取消并删除讲座（沿用原 `cancel` 逻辑，`reason="管理员驳回"`）。
- 新增接口 `PUT /lecture/audit/{id}?pass=&reason=`（`@SaCheckRole("admin")` 仅管理员可调），驳回原因由 `LectureController` 透传。
- 发布门槛：`updatePublishStatus` / `updatePublishStatusByOwner` 在发布(0→1)时校验审核状态，待审核讲座报「讲座待审核，审核通过后才能发布」；「开始讲座」(`updateStatus`→2) 同步拦截待审核讲座，杜绝经状态接口自动置为已发布绕过审核。

**变更**
- `LectureServiceImpl.update()` 改为字段白名单更新（标题/摘要/内容/宣传图/主讲人/分类/地点/时间/时长/容量），发布状态、审核状态、组织者、报名数不再受请求体影响，堵住编辑接口绕过审核直接发布的漏洞。
- 管理员端「讲座审核与发布」页与工作台「待审核」统计/列表改按 `audit_status=1` 判定（原先以"未发布"冒充待审核）；状态列区分「待审核 / 已发布 / 已通过(未发布) / 未发布 / 已结束」，「未发布」筛选排除待审核。
- 教师端「我的讲座」状态列新增「待审核」标签；「发布」按钮仅对审核通过(或历史数据)的草稿显示；编辑对话框的「发布状态」开关替换为审核状态提示（发布/下架统一走列表按钮），编辑已结束讲座强制已发布的前端逻辑随白名单更新失效移除。

**影响**
- ⚠️ 后端需重启生效；数据库需执行迁移脚本（已执行）。
- 待审核讲座对学生端不可见（学生端仅展示 `publish_status=1`），AI 助手「发布讲座」意图在待审核期间会被拦截并提示原因。

---

## 2026-12-23 · 签到失败原因可见化，补齐按讲座重置签到与签到率

**新特性**
- 讲座「恢复重新举办」流程补全：讲座从「已结束」恢复为「未开始」时，在原有「重置签到」基础上，将该讲座上一轮的有效报名归档为历史记录（`registration.status=3`，记录 cancel_time），讲座报名人数清零——教师端预约名单为空、学生需重新报名进入新一轮；学生端「讲座记录」页保留该讲座历史记录（拉取全部状态，显示「已结束」），讲座恢复并重新发布后显示「可再次报名」并提供「再次报名」按钮（`register()` 支持重新激活 status=2/3 的记录，激活时清空签到并更新报名时间）。
- 新增按讲座整体重置签到接口：`POST /registration/reset-checkin/{lectureId}`（`RegistrationService.resetCheckinByLecture`，仅讲座组织者/管理员），教师端「学生预约与签到管理」页新增「重置签到」按钮（带二次确认），重置后自动刷新名单。
- 教师代签规则放宽：学生本人签到仍仅限讲座「进行中」，教师/管理员代学生「标记签到」与「取消签到」在讲座「进行中」或「已结束」时均可操作（`RegistrationServiceImpl.checkin/cancelCheckin` 按操作人身份区分校验），便于讲座结束后补录/纠正现场签到；讲座「未开始」或「已取消」时仍拒绝。
- 「学生预约与签到管理」页工具栏新增签到统计：预约人数 / 已签到人数 / 签到率。
- 「已完结讲座归档」页新增「签到率」列（已签到/有效预约，无预约显示 -）。

**修复**
- 全局异常处理器 `GlobalExceptionHandler.handleApiException` 改为 `Result.failed(e.getResultCode(), e.getMessage())`：`ApiException` 的真实原因（如「讲座已结束，无法签到」）不再被吞掉统一显示成「操作失败」。
- 数据修复：讲座 6「大模型时代的提示工程实战」、讲座 7「强化学习从入门到前沿」开讲时间为未来（2027-01-20），状态却被置为已结束(3)导致无法签到，已恢复为未开始(1)。

**影响**
- ⚠️ 后端需重启生效（已重启验证：签到接口现返回真实原因，重置签到接口返回 200）。
- 历史遗留：Sa-Token 拦截器抛出的 `NotLoginException` 不走全局异常处理器，token 过期时自动轮询会每分钟产生一条 HTTP 500 日志，后续可在拦截器层统一处理。

---

## 2026-12-21 · 补齐报名名单导出，清理前端死 API

**新特性**
- 教师端「学生预约与签到管理」页新增「导出名单」按钮：`GET /registration/export?lectureId=`，EasyExcel 生成报名名单 Excel（学号/姓名/系别/邮箱/手机号/报名状态/签到状态/报名时间），文件名带讲座标题。
- 权限校验在 Service 层：仅讲座组织者或管理员可导出，其他人返回「导出失败：只有讲座组织者或管理员才能导出报名名单」。
- 新增 `dto/RegistrationExportDTO`（`@ExcelProperty` 列头）与 `RegistrationService.getRegistrationExportList`。

**变更**
- 删除前端两个从未被调用的死 API：`api/studentUser.js` 的 `exportStudentList`、`api/teacherUser.js` 的 `exportTeacherList`（实际名单导出走前端 SheetJS 生成，后端 `/student/export`、`/teacher/export` 接口保留但前端已无调用方）。
- `项目说明文档.md`「报名信息批量导出」描述由失实变为已实现。

**影响**
- ⚠️ 后端需重启生效。
- 管理员端名单导出仍为前端 SheetJS 生成，与后端 EasyExcel 两套并存（后者无前端调用方），后续可统一。

---

## 2026-12-21 · 删除 lecture.recommend_score 字段，直接操作数据库清理全部死表

**变更**
- 数据库（localhost:3306/university_lecture_management，JDBC 直连执行）：DROP 5 张死表（`agent_task`、`attendance`、`message`、`message_user`、`recommendation_log`）+ `ALTER TABLE lecture DROP COLUMN recommend_score`；删除后库中剩 16 张在用表。
- `Lecture` 实体删除 `recommendScore` 字段；`schema.sql` 删除该列定义；`data.sql` 两处讲座 INSERT 移除该列及对应值（§9 五条、§18 补充讲座全部行）。

**影响**
- ⚠️ 后端需重启：实体已变更，旧进程继续运行会因 SELECT 已删除列而报 SQL 错误。
- 论文领域模型中「推荐分数」属性需同步移除。

---

## 2026-12-21 · 删除未使用的推荐记录表（recommendation_log）

**变更**
- 推荐功能从未落地：无推荐接口/Service，无任何业务代码读写该表（`UserMapper.deleteRecommendationLogs` 为死代码，已删除）；AI 助手的讲座推荐是 `searchLectures` 实时查询，不落库。
- `schema.sql` 删除建表语句，「已有库升级语句」补充 `DROP TABLE`（注释形式）；`data.sql` 删除推荐记录种子数据（原 §17）；`项目说明文档.md` 移除「推荐算法：基于用户兴趣的智能推荐」的失实描述。

**影响**
- `lecture.recommend_score` 字段保留（属于讲座表列，未清理）；论文领域模型中「推荐记录」类需同步移除。
- 已有数据库需手动执行 `DROP TABLE IF EXISTS recommendation_log`。

---

## 2026-12-21 · 签到方式改为定位签到（100 米范围校验），删除二维码/人脸识别设计

**新特性**
- 本人签到时后端强制校验定位：前端通过浏览器 Geolocation API 获取坐标并随签到请求提交，后端以 Haversine 公式计算与讲座地点（`location` 表经纬度）的距离，超出 `checkin.max-distance-meters`（默认 100 米，环境变量 `CHECKIN_MAX_DISTANCE_METERS` 可覆盖）拒绝签到并提示当前距离。
- 教师端「标记签到」（代学生操作）不传坐标，跳过距离校验，老师不在现场也可代签。
- 新增 `util/GeoUtil`（Haversine 距离）与 `utils/geolocation.js`（浏览器定位封装，拒绝授权/定位失败/超时均给可读提示并中断签到）。
- 签到入口两处（「我的预约」列表 + 「讲座详情」页）均接入定位校验。

**变更**
- 项目说明文档：签到系统描述由「二维码签到、人脸识别签到」改为「定位签到（100 米范围校验）」；数据库设计移除 attendance 表条目，签到信息说明指向 registration 表签到字段。
- 删除从未被业务代码使用的 `attendance` 独立签到表（含二维码/人脸识别字段）：schema.sql 建表语句、data.sql 种子数据、UserMapper 死方法 `deleteAttendances`；「已有库升级语句」补充 `DROP TABLE IF EXISTS attendance`。`attendance:view/create` 权限码保留（对应现签到功能）。

**影响**
- 学生签到必须允许浏览器定位（HTTPS 或 localhost 下 Geolocation 才可用）；未传坐标的本人签到请求会被拒绝。
- 论文领域模型中「签到表/二维码/人脸识别」相关内容需同步改为定位签到方案。

---

## 2026-12-21 · 讲座详情页补齐学生签到入口

**新特性**
- 学生端「讲座详情」页新增签到按钮：已报名且讲座进行中时显示（绿色「签到」），签到成功后变为「已签到」禁用态；后端校验链与「我的预约」页签到完全一致（已确认报名 + 进行中 + 未重复签到，记录签到时间）。
- 此前签到入口只在「我的预约」列表页，学生从列表点进详情后无处签到，本次补齐。
- 实现：`StudentLectureDetail.vue` 从报名列表中定位当前用户记录（registrationId），复用 `checkinRegistration` API 与后端 `POST /registration/checkin`，前端无需新接口。

**验证**
- 前端 `npm run build` 通过；后端无改动。

---

## 2026-12-21 · 彻底删除未使用的消息表（message / message_user）

**变更**
- 领域模型中的「消息」「消息用户」两张表从未被业务代码使用（无实体/Mapper/Service/Controller；`UserMapper.deleteMessageUser`、`updateMessageSenderId` 为从未调用的死代码），实际通知链路为 WebSocket + 邮件直发，落库设计未落地。
- `schema.sql`：删除两表建表语句，「已有库升级语句」补充 `DROP TABLE`（注释形式，按需执行）。
- `data.sql`：删除消息/消息用户种子数据（原 §14/§15）与 `message:view`、`message:send` 权限码及全部 `role_permission` 关联（15/16）。
- `UserMapper.java`：删除两个死方法。

**影响**
- 新装环境不再创建这两张表；已有库需手动执行 DROP 语句（不执行也不影响功能）。
- 论文领域模型中的「消息」「消息用户」类及「推送至」关系需同步移除，权限表描述中删除 message:* 两项。

---

## 2026-12-21 · schema.sql 补删 agent_task 建表语句

**修复**
- 任务中心下线时 CHANGELOG 记录「`agent_task` 表已在 schema.sql 移除」，但建表语句（342-366 行）实际残留；本次补删，并在「已有库升级语句」块补充 `DROP TABLE IF EXISTS agent_task`（注释形式，按需执行）。

---

## 2026-12-17 · 规划文档同步：移除已下线功能

**变更**
- `docs/agent-改造方案.md`：移除「主动任务」相关规划残留——模块结构中的 `agent/task` 包、数据设计中的 `agent_task` 表（标题改为「新增 3 张表」）、接口设计中的 `POST /api/agent/tasks` 与 `WS /ws/agent` 主动任务推送、技术选型中的主动任务结果推送；阶段表 C 更新为「评价分析对话内同步执行」，阶段 G 标记为「❌ 已移除（随任务中心/数据报表下线，后续规划不再包含）」。
- `docs/tool-routing.md`：删除主动任务执行器分派与 `agent/task` 代码位置两条引用；当前工具数由 14 更正为 13（`getAnalysisTaskStatus` 已随任务中心删除）。

**影响**
- 后续规划收敛为：H（agent_session / agent_message / agent_trace 落库与可观测）+ I（可选：SSE 流式、RAG 学校画像知识库）；通用主动任务能力不再回归。

---

## 2026-12-17 · 移除管理员端「任务中心」与「数据报表」功能

**变更**
- 移除管理员端「任务中心」：删除 `TaskCenter.vue`、`api/agentTask.js`、路由与菜单入口；后端删除 `AgentTaskController`、`AgentTaskService(Impl)`、`AgentTaskMapper`、`AgentTask` 实体、`AgentTaskCreateRequest` 及整个 `agent.task` 包（Scheduler/Runner/Executor 等）；数据库删除 `agent_task` 表（`schema.sql` 同步移除）。
- 移除管理员端「数据报表」：删除 `AdminReport.vue`、路由与菜单入口（该页面仅复用公共接口，无专属后端与数据表）。
- AI 助手「评价分析」改为对话内同步执行：删除"大数据量转后台任务"分支与 `getAnalysisTaskStatus` 工具，`AgentProperties` 与 `application.yml` 移除 `async-threshold-batches` 配置；分批（Map-Reduce）分析逻辑保留。

**影响**
- 管理员导航「数据报表」「任务中心」两项消失；`/admin/tasks`、`/admin/report` 路由失效。
- `agent_task` 表及其中历史任务数据被删除，不可恢复。
- AI 助手评价分析不再产生后台任务与完成通知，统一在对话内直接返回报告。

---

## 2026-12-17 · 移除头像下拉菜单中的「个人信息」入口

**变更**
- 学生/教师顶栏（`layout/index.vue`）与管理员控制台（`AdminLayout.vue`）的头像下拉菜单移除「个人信息」项，仅保留「修改密码」「退出登录」。
- 连带清理下拉项背后的个人信息弹窗及其脚本（头像上传、资料编辑表单等死代码）。
- 学生/教师的资料编辑不受影响：顶部导航「个人中心」（`/student/profile`、`/teacher/profile`）页面保留。

---

## 2026-12-17 · 禁止学生自助注册，账号仅由管理员导入添加

**变更**
- 删除前端「用户注册」页：移除 `Register.vue`、`/register` 路由、登录页「没有账号？去注册」入口及 `api/user.js` 中的 `register()`。
- 删除后端两个自助注册接口：`AuthController` 的 `POST /auth/register` 与 `UserController` 的 `POST /user/register`，连带移除 `RegisterDTO`、`AuthService/AuthService.register`、`UserService/UserServiceImpl.register` 及 `SaTokenConfig` 中 `/auth/register` 的鉴权白名单。
- 学生账号唯一入口为管理员端「用户管理 → 导入学生名单」（Excel 导入，默认密码 123456，自动绑定学生角色）。
- 讲座预约接口 `/registration/register`（报名讲座）与本功能无关，保留不变。

**影响**
- 访问 `/register` 路由失效；直接调用 `/api/auth/register`、`/api/user/register` 未登录将被拦截，无法再自助创建账号。

---

## 2026-12-17 · 修复 WebSocket 连接失败（端口硬编码错误）

**修复**
- 前端 `utils/websocket.js` 中 SockJS 连接地址原为 `http://localhost:8080/api/ws`（旧端口硬编码），而后端实际运行于 1234 端口，导致连接重试 5 次后弹出「WebSocket连接失败，请刷新页面重试」。
- 改为相对路径 `/api/ws`，与 REST 请求一样走 Vite 代理；`vite.config.js` 的 `/api` 代理补充 `ws: true` 以支持 WebSocket 升级请求。

---

## 2026-12-17 · 合并「讲座审核」与「发布管理」为一个页面

**变更**
- 「讲座审核」页升级为「讲座审核与发布」：待审核讲座支持通过/驳回，已发布讲座支持下架，未发布讲座（未结束且未过期）支持立即发布——原「发布管理」的全部能力并入。
- 删除 `AdminPublish.vue`、路由 `/admin/publish` 与「更多」菜单中的「发布管理」入口。
- AI 助手中管理员点击讲座卡片的跳转目标由 `/admin/publish` 改为 `/admin/audit`。

---

## 2026-09-13 · README 与实现对齐：AI 入口、docs 清单、mvnw 与 IDEA 环境变量

**变更**
- README 修正 AI 助手入口描述：`AgentDrawer` 已在 `d88679b` 中从悬浮球改为顶栏常驻 `✨ AI 助手` 按钮 + 右侧抽屉，此前"悬浮球""右下角 🤖 悬浮球"共 4 处表述已同步更新（含架构图与组件目录说明）。
- README 补充 `docs/` 实际文件清单：新增 `tool-routing.md`、`容量规划-会话交接.md`。
- README 修正对话轮数表述：`最多 8 轮` 实为可配置项 `agent.max-turns`（默认 8），改为准确措辞。
- README 修正已失效的 `mvnw` 表述：`mvnw` / `mvnw.cmd` 与 `.mvn` wrapper 已在 `9a47805` 移除，启动命令改用系统 `mvn`。
- README 新增「IDEA 中启动（EnvFile 插件）」小节：说明 `Could not resolve placeholder 'MAIL_USERNAME'` 的成因（Spring Boot 不读取 `.env`）与 EnvFile 配置步骤。

**修复**
- 修正文档与代码不一致导致的误导：按原 README 找不到悬浮球入口，照 `./mvnw` 操作则直接失败。

---

## 2026-09-13 · 确认动作四类化、教室推荐、任务调度与容量明细

**新特性**
- 讲座确认动作从「仅创建」扩展为**创建 / 修改 / 取消 / 发布**四类：新增 `prepareLectureUpdate`、`prepareLectureCancel`、`prepareLecturePublish` 工具，确认接口按 `type` 分派到对应业务方法。
- 新增 `recommendRoom` 教室推荐工具：按时间区间排除冲突教室，容量贴合优先排序，容量不足的教室也列出并标注。
- 新增 `report_generation` 报表生成与 `reminder_notification` 提醒推送两个任务执行器。
- 主动任务支持 `idempotencyKey` 幂等去重与 `priority` 优先级。

**变更**
- 新增 `lecture.duration_minutes` 字段（默认 120 分钟），讲座自动结束判定与教室冲突检测改用它。
- 任务派发改为 DB 轮询调度器：按 `priority DESC, created_time ASC` 经 CAS 抢占执行，失败按 `retryCount < maxRetries` 退避重排，超限置 FAILED。
- 新增卡死任务回收：`RUNNING` 超过阈值视为中断，有额度重排、无额度判失败。
- 容量估算结果新增完整明细：历史样本数、三个口径各自的样本数/均值/采用与舍弃原因、教室容量范围、是否使用画像与教师资料、建议区间。
- 修正 `clampRound`：不再把结果强制抬高到最大教室容量的三分之一（该规则只用于统计口径筛选）。
- 教师资料查询改为列表取首条，避免重名教师导致 `TooManyResultsException` 被吞成「LLM 不可用」。

**修复**
- 取消确认草稿的 `_reason` 附加字段在回读时被剔除，避免依赖 ObjectMapper 的未知字段配置。
- 讲座修改/取消/发布走带归属校验与字段白名单的方法，禁止通过请求篡改 `organizerId`/`status`/`publishStatus`/`registeredCount`。
- `prepareLectureCreation` 等写工具补标 `ToolType.WRITE`，使其进入审计日志。

---

## 2026-09-13 · Agent 扩展：确认式创建与通用主动任务

- 删除旧 `/api/ai/*` Controller、Service、DTO 及前端 API，统一使用 `/api/agent/chat`。
- 新增讲座草稿确认动作：`prepareLectureCreation`、`/api/agent/actions/{id}/confirm`、`/api/agent/actions/{id}/reject`。
- 新增通用主动任务接口和执行器注册表，保留评价分析异步任务。

---

## 2026-09-13 · 阶段 D：容量规划基础能力

- 新增学校画像与可维护教室容量范围，地点增改删后自动重算最小/最大容量。
- 新增教师职称/简介字段，为讲师声望判断提供输入。
- 新增 `estimateCapacity` Agent 工具：有效报名历史统计结合内容热度、讲师声望、校本契合度三维定性判断，后端负责边界裁剪与 `round-to` 向上取整。
- 本轮只返回建议容量，不自动修改讲座容量、不推荐具体教室；RAG 作为后续可替换的学校画像数据源。

## 2026-09-11 · 后端与数据库补齐：签到 / 评价

**数据库**
- `registration` 表新增 `checkin_time`（签到时间）字段；`schema.sql` 追加「已有库升级语句」块（含 ALTER 语句）

**后端**
- 签到：`checkin` 写入签到时间；`cancelCheckin` 与按讲座重置签到同步清空签到时间（改用 UpdateWrapper 处理 null）
- **评价写接口补全业务校验**（此前为裸 CRUD，无任何校验）：
  - 创建：讲座必须**已结束**、必须**已确认报名**该讲座、**一人一评**（友好提示）、`userId 以登录态为准`（防伪造）、评分 1~5 校验、清理客户端不可指定字段
  - 更新：**仅本人**可改，且仅允许修改评分与内容
  - 删除：**仅本人**可删
  - 新增 `EvaluationService.createEvaluation / updateEvaluation / deleteEvaluation`，Controller 由裸 `save/updateById/removeById` 改走业务方法

**前端**
- 签到按钮显示条件与后端一致（讲座进行中才显示）；评价入口（上一提交）闭环打通：学生评价 → 教师查看/修改 → AI 评价分析

---

## 2026-09-11 · 补齐学生签到/评价入口（评价数据闭环）

**新特性**
- 学生端"我的预约"卡片补齐操作：**签到**（已确认且未签到时显示，签到后显示"✓ 已签到"徽标）；**评价 / 修改评价**（讲座结束后可评，评分 + 文字，支持修改，500 字上限）
- 评价对话框：评分（el-rate 五档带文案）+ 评价内容（可选）
- 教师端"历史记录"页新增"评价反馈"入口（带讲座预选直达 `?lectureId=`）；评价反馈页支持参数预选

**背景**
- UI 重构时这两个入口丢失（后端接口一直在），导致"学生无法签到/写评价 → 评价分析没有数据源"
- 本次补齐后闭环打通：学生签到/评价 → 教师查看评价 → AI 评价分析报告

---

## 2026-09-11 · 任务型 Agent：评价分析异步化（第二步）

**新特性**
- 新增 `agent_task` 表（状态/进度/结果/失败原因）+ `AgentTask` 实体与 Mapper——异步任务持久化
- 新增 `AgentTaskRunner`：大数据量分析转后台执行（复用通用异步线程池 `taskExecutor`），期间持续更新进度，完成后经现有 WebSocket 通道推送发起用户（前端铃铛自动接收，**前端零改动**）
- `analyzeEvaluations` 智能分流：批数 ≤ 阈值（默认 8）对话内同步返回报告；超过阈值创建后台任务并立即返回任务号
- 新增工具 `getAnalysisTaskStatus`：对话中查任务进度/结果（"分析进度怎么样"），不传 taskId 默认查最近一次
- 分析逻辑抽为 `EvaluationAnalysisService`（预处理/分批/Map/Reduce/报告），同步与异步共用，通过回调上报进度

**变更**
- 配置新增 `agent.analysis.async-threshold-batches`（默认 8，环境变量 `ANALYSIS_ASYNC_THRESHOLD` 可覆盖）

**验证方式**：给一场讲座造 200+ 条评价 → 对话"分析《X》的评价" → 收到任务号 → 问"分析进度" → 完成后收到通知并可在对话中取报告

---

## 2026-09-11 · 评价分析重构：分批 Map-Reduce（解决评论多/上下文长）

**变更**
- `analyzeEvaluations` 重构为「预处理 → 分批 Map → Reduce（含两级）」链路，**上下文与评论总数解耦**，上千条评价可处理：
  - 预处理：内容去重合并 + 短评过滤（仅计数不分析）
  - 分批：**token 预算为主约束（一级参数）+ 条数安全阀**，运行时按内容量动态装批（bin packing）
  - Map：每批提炼**结构化限长产物**（问题/亮点/建议），单批失败重试一次后跳过并计数
  - Reduce：跨批合并同类、按提及次数排序；输入超预算自动触发**两级 Reduce**（递归，上限 3 层）
- **情感分移除**（产品决策）：产出改为讲座级分析报告（问题清单/正面反馈/改进建议/整体评估），不再逐条落库，工具由 WRITE 降为 READ
- 参数全部配置化（支持环境变量覆盖）：`agent.analysis.batch-max-tokens`（3000，一级参数）/ `batch-max-items`（40，安全阀）/ `min-content-length`（5）/ `reduce-input-budget-tokens`（8000）

**设计说明**（区分原理与假设）
- 原理性：上下文解耦、bin packing 装填、结构化 Map 产物（使 Reduce 可控）
- 假设性：上述数值为**标定值**，默认值待评测校准；换模型后应重新标定（token 估算器留有替换为模型 tokenizer 的接入点）

---

## 2026-09-11 · 评价情感分析选取策略改进（匿名盲评）

**变更**
- `analyzeEvaluations` 不再全量拼接评价，改为**选取评分两端各最多 10 条**（信息量最大的"最好 + 最差"评价）
- **双层去重**：按记录 id 去重（两端可能重叠）+ 按内容去重（忽略空白差异）
- **匿名盲评**：选取后打乱顺序，且 prompt 中**不提供学生原始评分、不暴露哪些来自高/低分端**——模型仅依据文字内容独立判断情感，避免分组标签与评分锚定偏差
- 返回文案说明选取口径（共 X 条 → 选取两端共 Y 条匿名分析），避免误解为全量分析

---

## 2026-09-11 · Tool Routing 对齐：候选集运行时校验 + 方法论文档

**修复**
- **候选集外工具调用运行时拒绝**：此前模型"幻觉"调用被路由裁剪掉的工具时，`dispatch` 仍能从全量注册表找到并执行（**绕过路由过滤**）；现在候选集在对话开始时固定并全程复用，`dispatch` 校验调用必须在候选集内，候选集外一律拒绝并记录日志

**文档**
- 新增 `docs/tool-routing.md`：分层 Tool Routing 方法论（工具卡片 → 确定性过滤 → 粗分类 → 检索 → 动态绑定精选）、与本项目实现的逐条对照、工具规模演进路径（15+/50+）、评测指标清单与兜底策略

---

## 2026-09-11 · 工具标签体系与调用前路由过滤

**新特性**
- **工具标签体系**：`@AgentTool` 新增 `domain`（域：lecture / registration / statistics / content / analysis / general）与 `roles`（角色限制）属性，7 个工具全部标注
  - 注（后续补充）：此后新增 `estimateCapacity` / `prepareLectureCreation` / `getAnalysisTaskStatus`，当前共 10 个工具，均已标注 domain 与 roles
- **调用前双层过滤（ToolRouter）**：
  1. 身份过滤——按当前用户角色裁剪（学生/游客上下文里不出现管理类工具）
  2. 意图过滤——按用户消息命中工具域，只下发相关域工具；lecture 基础域与 general 常驻；**未命中任何域则不裁剪**（安全兜底）
- **工具描述规范化**：每个工具按「做什么 / 什么时候用 / 什么时候不用（排他说明）/ 参数来源约束」四段式重写，降低相近工具混淆

**效果**
- 候选工具数下降（如教师问"分析评价"只下发相关 2-3 个工具），模型选择更准、token 更省
- 角色边界从"工具内校验"提前到"上下文不下发"，形成双重保障
- 路由日志可观测：`[Agent路由] 命中域 [...]，工具 7 → 3 个`

---

## 2026-09-11 · Agent 阶段 C：能力扩展

**新特性**
- **统计问答工具 `queryStatistics`**（教师/管理员）：自然语言映射预定义指标——总体概览（讲座数/报名数/本周新增/签到率）、分类热度排名、院系报名分布、报名排行；代码聚合数据、不生成 SQL；管理员统计全平台、教师仅自己的讲座
- **文案生成工具 `generatePromotion`**（教师）：单步 LLM 生成 150-250 字讲座宣传文案（亮点/适合人群/时间地点），替代模板拼接
- **评价情感分析工具 `analyzeEvaluations`**（教师，写操作）：逐条评价输出情感分（0-100）与改进建议，**落库 `evaluation` 空置字段** `sentiment_score` / `improvement_suggestion`，并汇总正面/中性/负面分布
- 角色判定助手 `AgentRoleHelper`：工具级数据范围控制（教师限本人讲座、学生禁用统计类工具）

**变更**
- 模型调用拆分为 `AgentLlmClient`（对话循环 + 单步文本生成），供功能点工具复用并避免循环依赖；`AgentEngine` 相应精简
- 悬浮球工具轨迹新增三个新工具的中文标签；README 功能清单同步更新
- 工程：`.mvn/wrapper` 移除后 `mvnw` 失效，构建改用全局 Maven（3.8.8 + JDK 17）

---

## 2026-09-11 · 敏感信息环境变量化（安全加固）

**安全**
- MySQL 密码 / 邮箱账号与授权码 / DeepSeek API Key 全部改为环境变量注入，`application.yml` 不再含任何明文凭据
- 启动前需设置：`MYSQL_PASSWORD`、`MAIL_USERNAME`、`MAIL_PASSWORD`、`OPENAI_API_KEY`（可用 `OPENAI_MODEL` / `OPENAI_BASE_URL` 覆盖模型与地址）

**文档**
- README 快速开始同步更新（环境变量设置说明与 Windows 示例）

---

## [未发布] Agent 阶段 D（计划中）

- 容量规划（统计 × 语义混合 + 教师确认）
- SSE 流式输出（逐字 + 工具状态实时展示）
- 会话/消息/trace 落库（替代内存会话）

---

## 2026-09-08 · 新增 README 项目文档

**文档**
- 新增 `README.md`：项目简介、三端与 Agent 功能清单、技术栈、架构概览、快速开始（含 JDK 17 环境提示）、项目结构、分支与提交约定
- 确立更新约定：**功能或用法有变化时同步更新 README**（与 CHANGELOG 同步维护）

---

## 2026-09-08 · 会话并发加固

**加固**
- 同一用户对话请求**串行化**：`ReentrantLock`（每用户一把锁，30 秒等待上限），防止同一账号并发请求交错污染会话历史；超时返回"我还在处理上一条消息"提示
- 会话隔离边界明确：按 userId 隔离存储 + 请求级 ThreadLocal 身份（AgentContext）+ 每用户锁，三层保障学生/教师并发使用互不干扰

**文档**
- `docs/agent-改造方案.md`：阶段表更新为最新版（A/B/加固 已完成标记、C-F 规划）；简历表述更新（写操作直接执行、DeepSeek/LangChain4j）；约束清单修正重复条目

---

## 2026-09-08 · Agent 阶段 B：前端接入

**新特性**
- 悬浮球（FloatingAiBot）切换至 `/api/agent/chat`：纯对话式交互，报名/取消在对话中直接完成
- **工具调用轨迹展示**：回复下方以标签显示「🔧 查询讲座 / 报名讲座 / 取消报名」，直观呈现"AI 做了什么"
- 管理员控制台（AdminLayout）挂载 AI 助手入口（管理员可用自然语言查数据）
- 后端 `AgentChatResponse` 新增 `tools` 字段（工具名 + 参数摘要）；`AgentEngine` 返回结构化结果 `ChatResult{reply, tools}`

**变更**
- 前端新增 `api/agent.js`（超时放宽至 60s，适配多轮工具调用）；
- `StudentAi.vue` 同步切换新接口
- 旧 `/api/ai/*` 接口保留并行（验证通过后下线）

---

## 2026-09-08 · 写操作直接执行（`d056af3`）

**变更**
- `AgentEngine`：WRITE 工具从"拦截占位"改为**直接执行**；执行前记录审计日志（用户、工具、参数）
- 系统提示词更新：用户明确指令直接执行并如实回告、意图不明确先询问、禁止编造执行结果
- 登记为写操作安全底线：身份只取当前登录用户（防越权）、Service 层保底校验（防重复/容量/时间）、全程审计留痕

**新特性**
- 新增写工具 `registerLecture`（对话式报名）、`cancelRegistration`（对话式取消报名）
- 查询工具输出补充讲座 ID（写工具定位讲座所必需）

**文档**
- `docs/agent-改造方案.md` 同步 8 处：确认审批流 → 写操作直接执行（§5.3 及功能版图、场景轨迹、数据表、接口、前端、阶段表、约束清单）

---

## 2026-09-08 · 模型切换 DeepSeek（`d7d8b25`）

**变更**
- LLM 从通义千问（qwen-turbo @ DashScope）切换为 **DeepSeek（deepseek-v4-flash @ api.deepseek.com）**，OpenAI 兼容协议
- 配置支持 `OPENAI_API_KEY` / `OPENAI_MODEL` / `OPENAI_BASE_URL` 环境变量覆盖；Agent 引擎与旧 `/api/ai` 接口共用同一配置

---

## 2026-09-08 · Agent 阶段 A：最小闭环（`6f80c75`）

**新特性**
- 新增 `com.example.lecture.agent` 模块（11 个文件）：
  - `@AgentTool` / `@AgentParam` 注解 + `AgentToolRegistry`：启动扫描工具方法，模型参数 JSON 自动注入并反射执行——新增工具 = 加一个注解方法
  - `AgentEngine`：多轮对话循环（模型→工具执行→结果回填→再问模型，最多 8 轮），内存会话窗口（最近 20 条），工具结果超长自动截断
  - `AgentContext`：登录用户身份 ThreadLocal 透传，工具不接受模型传入的 userId（防越权）
  - `AgentProperties`：`agent.*` 配置映射
- 两个只读工具：`searchLectures`（查讲座）、`getMyRegistrations`（查我的报名）
- 新接口 `POST /api/agent/chat`：Sa-Token 取登录用户；游客可咨询讲座类问题

**变更**
- `pom.xml`：引入 LangChain4j 0.35.0（core + open-ai，不引 spring starter 以避免与 Spring Boot 3.1.5 耦合）
- `application.yml`：新增 `agent.*` 配置段
- `AiAssistantServiceImpl`：API key 从源码硬编码迁移至配置——**源码不再包含任何密钥**

---

## 2026-09-08 · 初始提交：UI 重构与品牌命名（`11cbb2a`）

**新特性**
- 全站黑白极简 UI 重构（对齐设计稿）：
  - 学生端：首页（Hero + 插图）、讲座列表（筛选 + 卡片网格）、我的预约、个人中心、讲座详情、AI 页
  - 教师端：工作台（统计 + 近期讲座）、我的讲座（表格管理 + 创建/编辑对话框）、预约名单（签到管理）、历史记录、个人中心、评价反馈
  - 管理员端：控制台布局（顶部导航 + 左侧栏）、仪表盘、审核队列、发布管理、分类管理、数据报表（CSV 导出）、权限设置、系统通知
  - 公共页：首页（Hero）、登录、注册、找回密码
- 全局主题：Element Plus 主色改黑 + 统一卡片/表格/按钮样式（`styles/theme.css`）
- 品牌命名：**知讲 TalkWise**（中英文名，登录页/顶栏/文档全站同步）
- 删除地图导航功能（页面、路由、入口）

**修复**
- `RoleManagement` 的 import 路径错误（`../api` → `../../api`，此前无法编译）
- 修改密码接口传参错误（改为传表单对象）

**文档**
- `docs/agent-改造方案.md`：Agent 化改造定稿（工具注册/对话循环/容量规划/数据设计/实施阶段）

**工程**
- `.gitignore` 补充前端 `node_modules` / `dist`
- 求职简历 PDF 已从全部 git 历史中移除（`git filter-branch` 重写 + 强推）
