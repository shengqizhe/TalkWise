# LLM Wiki 知识库方案

> 状态：方案待确认，未开始编码。
> 项目：知讲 TalkWise（Spring Boot 3.1.5 + Vue 3 + MySQL + LangChain4j 单 Agent）
> 关联文档：`docs/agent-改造方案.md`（阶段 I 曾规划 RAG）、`docs/容量规划-会话交接.md`（§4 已论证 RAG 边界）

---

## 1. 目标与范围

### 目标

引入 LLM Wiki 模式的知识库能力：**管理员上传 PDF/Word 文档 → LLM 编译为结构化 wiki 条目 → Agent 在对话中引用条目作答**。

### 本轮范围（用户已确认）

| 决策点 | 结论 |
|---|---|
| 知识来源 | 管理员上传 PDF 或 Word 文档 |
| 沉淀触发 | 管理员在后台手动触发编译，预览并确认后入库 |
| 交付方式 | 先出本方案文档，确认后再编码 |

### 非目标

1. 不引入向量库、不引入 embedding（见 §3.3，这是本方案相对 RAG 的核心优势）。
2. 不改动现有 14 个 Agent 工具的既有行为。
3. 不改动容量评估主流程 `CapacityEstimationService` 的现有逻辑。
4. 不做多租户知识隔离（当前系统只有 `school_name` 单维度）。

---

## 2. 术语对齐（需用户确认）

**必须坦白：LLM Wiki 的一手权威定义我未能取得。**

尝试与结果：`llmwiki.app`、`github.com/nashsu/llm_wiki` 均连接超时；Bing 中文检索结果被过滤，返回的都是通用 LLM 科普，无一条命中；本机 `agent-reach` CLI 与 `mcporter` 未安装。

我手上的二手信息（多来源摘要，**未经一手核实**）：LLM Wiki 指一种由 LLM 维护、持续积累的知识库方法论，多个来源称其源自 Karpathy 的 LLM Wiki pattern。可确认的核心思想是「让 LLM 把原始材料**编译成结构化条目**，知识持久沉淀，而非每次查询从头检索」；有文章将其与 RAG 定位为互补——「LLM Wiki 解决知识质量，RAG 解决精准召回」。

本方案据此提炼出**三条可落地的设计原则**，请确认是否符合你对 LLM Wiki 的理解：

1. **编译而非切片**：不做固定长度 chunk + 向量化，而是让 LLM 读懂全文后产出带标题、摘要、正文的结构化条目。
2. **沉淀而非重查**：编译结果落库长期保存，后续对话直接复用，不重复调用 LLM 读原文。
3. **条目可维护**：条目是独立可增删改的实体，而非一份不可分割的大文本。

> **若你有 Karpathy 原文或指定实现仓库，请提供给，我按其原始定义校准设计。**

---

## 3. 现状核查（全部经代码实测）

### 3.1 可直接复用的基础设施

| 能力 | 位置 | 说明 |
|---|---|---|
| LLM 单步生成（无工具） | `AgentLlmClient.java:91` `generateText(prompt)` | 编译条目可直接用，无需新写客户端 |
| 长文本分批 + Map-Reduce | `EvaluationAnalysisService.java:68` `packBatches` / `:116` `reduceTree` | 大文档分批编译的现成范式 |
| 异步任务框架 | `AgentTaskExecutorRegistry.java:15-19` + `AgentTaskExecutor` 接口 | 编译耗时较长时可注册新任务类型，复用轮询调度、退避重试、卡死回收 |
| 工具注册机制 | `@AgentTool` / `@AgentParam`（`AgentTool.java:19-40`） | 新增工具 = 加注解方法，无需改注册逻辑 |
| 实体/Mapper 范式 | `SchoolProfile.java`（`@TableName` + `@TableId`）、`SchoolProfileMapper.java:7-9` | 注解 SQL，本仓库**无 XML mapper** |
| 管理端维护页先例 | `SchoolProfileManagement.vue` + `schoolProfile.js` + `SchoolProfileController.java:16` | 页面骨架可直接照搬 |
| 文件上传先例 | `FileUploadController.java`、`FileUploadUtil.java`、`FileUploadConfig.java` | 上传链路已有，需扩类型 |

### 3.2 硬约束（必须先解决）

| # | 约束 | 证据 | 影响 |
|---|---|---|---|
| C1 | **上传仅允许图片** | `FileUploadUtil.java:20` `ALLOWED_EXTENSIONS = {".jpg",".jpeg",".png",".gif"}`；`saveFile` 内部也会校验（`:56-58`） | 需新增文档专用上传通道，不能复用图片通道 |
| C2 | **无 PDF 解析库** | pom.xml 全无 `pdfbox` / `itext` / `tika` | PDF 支持必须新增依赖 |
| C3 | **POI 不含 .doc 支持** | 仅有 `poi` + `poi-ooxml` 5.4.1（pom.xml:127-136），无 `poi-scratchpad` | `.docx` 可用 `XWPFDocument`；`.doc` 需额外依赖 |
| C4 | **上传体积上限 10MB** | `application.yml:45` `max-file-size: 10MB` | 大文档需调参或提示用户 |
| C5 | **上传路径写在源码目录** | `application.yml:56` `${user.dir}/src/main/resources/static/uploads/` | 打包为 jar 后该路径不在 classpath，`user.dir` 取决于启动目录——现有图片上传已带此隐患，wiki 文档不应继承 |
| C6 | **工具结果按字符截断** | `AgentEngine.java:251-255`，阈值 `application.yml:109` 默认 2000 | 条目注入 Agent 时必须控制长度，否则被截断 |
| C7 | **前端无 Markdown 渲染** | `AgentChatPanel.vue:5` 仅 `{{ msg.content }}` + `pre-wrap`，无 `v-html`、无 md 库；卡片仅"讲座"与"待确认动作"两种硬编码形态 | wiki 引用结果只能走纯文本，或需扩展卡片形态 |
| C8 | **SYSTEM 提示词是静态常量** | `AgentEngine.java:53-68` `private static final` | 无法把 wiki 摘要动态注入系统提示，只能走工具 |

### 3.3 关键判断：LLM Wiki 不依赖 embedding

这是本方案相对 RAG 的决定性优势：

- `docs/容量规划-会话交接.md` §4.3 已指出硬约束——**DeepSeek API 不提供 embedding 接口**，上 RAG 必须额外选型（硅基流动 BGE-M3 / 通义 / Ollama 本地模型）并引入向量存储。
- LLM Wiki 靠 **LLM 编译 + 结构化文本 + 关键词/目录检索**，**完全不需要 embedding**。
- 因此本项目上 LLM Wiki 的依赖成本远低于 RAG，且不引入新的外部服务。

---

## 4. 数据模型设计

### 4.1 新增两张表

```sql
-- WIKI 原始文档表：记录管理员上传的源文件
CREATE TABLE IF NOT EXISTS `wiki_document` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '文档ID',
    `school_name` VARCHAR(200) DEFAULT NULL COMMENT '所属学校名称',
    `file_name` VARCHAR(255) NOT NULL COMMENT '原始文件名',
    `stored_path` VARCHAR(500) NOT NULL COMMENT '服务器存储路径',
    `file_type` VARCHAR(20) NOT NULL COMMENT '文件类型(PDF/DOCX)',
    `file_size` BIGINT NOT NULL DEFAULT 0 COMMENT '文件字节数',
    `status` VARCHAR(20) NOT NULL DEFAULT 'UPLOADED' COMMENT '状态(UPLOADED/COMPILING/COMPILED/FAILED)',
    `error_msg` VARCHAR(500) DEFAULT NULL COMMENT '编译失败原因',
    `entry_count` INT NOT NULL DEFAULT 0 COMMENT '已编译条目数',
    `uploader_id` BIGINT DEFAULT NULL COMMENT '上传管理员ID',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_wiki_document_status` (`status`),
    KEY `idx_wiki_document_school` (`school_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='WIKI原始文档表';

-- WIKI 条目表：LLM 编译产出的结构化知识条目
CREATE TABLE IF NOT EXISTS `wiki_entry` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '条目ID',
    `document_id` BIGINT NOT NULL COMMENT '来源文档ID',
    `title` VARCHAR(200) NOT NULL COMMENT '条目标题',
    `summary` VARCHAR(500) DEFAULT NULL COMMENT '一句话摘要(用于目录检索)',
    `content` TEXT NOT NULL COMMENT '条目正文',
    `tags` VARCHAR(300) DEFAULT NULL COMMENT '标签,逗号分隔',
    `sort_order` INT NOT NULL DEFAULT 0 COMMENT '同文档内排序',
    `enabled` TINYINT NOT NULL DEFAULT 1 COMMENT '是否启用(0否1是)',
    `created_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    KEY `idx_wiki_entry_document` (`document_id`),
    KEY `idx_wiki_entry_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='WIKI知识条目表';
```

### 4.2 设计说明

**为什么分两张表**：源文档与编译条目是 1:N。管理员可能因 prompt 调整而重新编译，用 `document_id` 关联可整体替换条目而不丢源文件记录。`status` + `entry_count` 让后台能看到每个文档的编译状态。

**为什么条目要 `enabled`**：LLM 可能产出错误或过时条目，管理员需要能单独停用而不删（保留可追溯性）。

**`summary` 的作用**：这是 LLM Wiki「不靠向量」的关键——条目**摘要列表**构成轻量目录，Agent 先看目录再取正文（详见 §6.2 两阶段检索）。

**升级 SQL 位置**：按项目规范追加到 `src/main/resources/db/schema.sql:371` 起的升级块，格式 `-- 2026-09-17：LLM Wiki 知识库（已有库请按需执行）`，语句保持注释状态（与 `schema.sql:374-396` 现有风格一致）。

---

## 5. 处理流程设计

### 5.1 全流程

```
管理员上传 PDF/DOCX
   ↓ [新增] 文档上传接口（类型校验：pdf/docx）
wiki_document 落库，status=UPLOADED
   ↓ [新增] 文本抽取（PDFBox / POI XWPF）
纯文本（超长则按 §5.3 分批）
   ↓ [新增] LLM 编译（AgentLlmClient.generateText）
结构化条目 JSON 数组
   ↓ [新增] 解析校验 → 预览接口返回给前端
管理员在后台预览、编辑、确认
   ↓ [新增] 确认入库
wiki_entry 落库，status=COMPILED
   ↓ [新增] Agent 工具 searchWiki
对话中被引用，返回纯文本给前端
```

### 5.2 编译 prompt 设计

要求 LLM 输出严格 JSON 数组，每条含 `title` / `summary` / `content` / `tags`：

```
你是知识库编译助手。请把下面这段文档内容编译为若干条独立、自洽的知识条目。

要求：
1. 只输出一个 JSON 数组，不要 Markdown 代码块，不要任何解释文字。
2. 每条格式：{"title":"条目标题","summary":"一句话摘要","content":"条目正文","tags":["标签"]}
3. 一条只讲一个主题；内容重复的合并，不要把一段话拆成多条。
4. 只依据原文，不得补充原文没有的信息；原文信息不足时宁少勿滥。
5. 条目标题不超过 30 字，摘要不超过 60 字。

文档内容：
<正文>
```

约束 3、4 对应两处已知风险：LLM 倾向把长文过度碎片化，以及倾向编造补充内容。

### 5.3 分批策略（复用现有先例）

参照 `EvaluationAnalysisService.packBatches`（`EvaluationAnalysisService.java:68-88`）的预算式分批：按 `batch-max-tokens` 与 `batch-max-items` 切分，批间独立编译后合并条目，避免单次 prompt 超上下文。

配置项建议追加到 `application.yml` 的 `agent.*` 段，并在 `AgentProperties` 新增嵌套静态内部类（范式见 `AgentProperties.java:61` 起的 `Analysis` 类）：

```yaml
agent:
  wiki:
    batch-max-tokens: 3000        # 每批正文 token 预算
    batch-max-items: 1            # 单文档批数上限(超限拒绝而非无限分批)
    max-entry-content-chars: 800  # 单条目正文上限(呼应 C6 工具结果截断)
    compile-enabled: true         # 关闭后仅解析不调 LLM(便于本地调试)
```

`max-entry-content-chars` 默认 800 是刻意设计：必须显著小于 `max-tool-result-chars`（2000），否则多条条目一起返回时会被 `AgentEngine.java:253` 截断成残句。

### 5.4 文件存储（解决 C5）

**不沿用** `${user.dir}/src/main/resources/static/uploads/`（`application.yml:56`）。理由：该路径指向源码目录，打包为 jar 部署后不可靠，且 wiki 文档**不需要**通过静态资源 URL 被浏览器直接访问（不是图片）。

建议新增独立外部路径：

```yaml
file:
  upload:
    path: ${user.dir}/src/main/resources/static/uploads/   # 保持现状不动
    wiki: ${WIKI_UPLOAD_PATH:${user.dir}/uploads/wiki/}     # 新增：外部目录，可用环境变量覆盖
```

并按 `FileUploadConfig.java` 的 `@PostConstruct` 范式在启动时创建目录。

### 5.5 依赖新增（解决 C2/C3）

| 需求 | 依赖 | 说明 |
|---|---|---|
| PDF 解析 | `org.apache.pdfbox:pdfbox:3.0.x` | 纯 Java，无外部服务，仅取文本（`PDFTextStripper`） |
| `.docx` 解析 | 已有 `poi-ooxml` 5.4.1 | `XWPFDocument` 直接可用，**无需新增** |
| `.doc`（老格式） | `poi-scratchpad:5.4.1` | 可选。建议**本轮不支持 `.doc`**，在上传校验处明确拒绝并提示"请另存为 .docx" |

**PDFBox 版本与 JDK 17 的实际兼容性我未实测**，编码前需先跑通一个最小解析样例验证。

---

## 6. Agent 接入设计

### 6.1 新增工具（1 个）

```java
@AgentTool(
    name = "searchWiki",
    domain = "knowledge",
    description = "查询学校知识库，获取学校介绍、培养方案、规章制度等文档中的知识。"
                + "适用：用户询问学校政策、办学定位、专业设置等需要依据正式文档回答的问题。"
                + "不适用：查询讲座信息请用 searchLectures；查询统计数据请用 queryStatistics。"
)
public String searchWiki(
    @AgentParam(name = "keyword", description = "要查询的主题关键词") String keyword
) { ... }
```

- 域 `knowledge` 需在 `ToolRouter.java:27-36` 的 `DOMAIN_KEYWORDS` 注册关键词（如"学校介绍/培养方案/制度/政策/规定/知识库"），并评估是否加入 `BASE_DOMAINS`（`ToolRouter.java:39`）。
  > 注：`ToolRouter.java:58` 是朴素 `String.contains` 匹配，关键词选取直接决定命中率，需按真实问法反复调。
- `roles` 留空（所有角色含游客可查）还是限 `{"admin","teacher","student"}`，**待你决定**（见 §9）。
- 工具内需二次角色校验（现有惯例，见 `CapacityTools.java:29`、`StatisticsTools.java:76`）。

### 6.2 两阶段检索（不靠向量的关键设计）

受 `max-tool-result-chars`（默认 2000）与前端纯文本渲染（C6/C7）双重约束，工具不能一次吐出全部条目。设计为两步：

1. **目录阶段**：按 `keyword` 对 `title` / `summary` / `tags` 做 `LIKE` 匹配（项目先例 `LectureMapper.java:42-49`），返回条目 ID + 标题 + 摘要的**紧凑列表**，形如：
   ```
   [1] 学校办学定位 — 以工科为主，重点发展软件工程与人工智能
   [2] 本科生培养方案总则 — 通识课与专业课学分构成
   ```
2. **取正文阶段**：LLM 从目录中选定 ID，再次调用工具（增加 `entryId` 参数）取该条 `content` 全文。

这要求 `searchWiki` 的 `keyword` 参数可选、并新增可选 `entryId` 参数，用一次方法覆盖两种调用模式。

若目录阶段 `LIKE` 零命中，工具应返回明确提示（"知识库中没有匹配内容"），避免 LLM 凭记忆编造——这与项目既有的"防幻觉"原则一致。

### 6.3 前端需要的最小改动

- `AgentChatPanel.vue:102-117` 的 `TOOL_LABELS` 增加 `searchWiki: '查询知识库'`。
- 引用结果走**纯文本**（`msg.content`）即可，不新增卡片形态。**若你希望像讲座卡片那样结构化展示 wiki 条目**，则需扩展 `AgentChatResponse`（`AgentChatResponse.java:9-21`）与前端卡片模板——这属于额外工作量，见 §9。

---

## 7. 管理端页面设计

新增页面 `frontend/src/views/admin/WikiManagement.vue`，路由 `meta: { roles: ["admin"] }`，菜单项建议加在"学校画像"之后（`AdminLayout.vue:159` 附近）。

页面结构（照搬 `SchoolProfileManagement.vue` 的骨架）：

| 区域 | 内容 |
|---|---|
| 顶部 | 上传按钮（限制 `.pdf,.docx`）+ 文档列表表格（文件名 / 状态 / 条目数 / 上传时间 / 操作） |
| 文档操作 | 「触发编译」「查看条目」「删除」 |
| 编译后 | 弹出预览对话框：条目列表，每条可编辑标题/摘要/正文、可删除、可停用；底部「确认入库」 |
| 条目管理 | 独立标签页，支持按文档筛选、启停用、编辑 |

**状态流转与按钮可用性**：`UPLOADED` → 可编译；`COMPILING` → 禁用操作并轮询/手动刷新；`COMPILED` → 可查看/重新编译；`FAILED` → 展示 `error_msg` 并可重试。

### 同步职责（协议要求）

- 新增 `frontend/src/api/wiki.js`。
- 新增 `WikiController`，路径 `/wiki`，管理接口加 `@SaCheckRole("admin")`（范式见 `SchoolProfileController.java:23`）。
- **同步更新 `README.md` 与 `CHANGELOG.md`**——项目约定见 `CHANGELOG.md:196`「功能或用法有变化时同步更新 README」。
- 更新 `src/main/resources/db/schema.sql` 升级块。

---

## 8. 实施步骤（确认后执行）

按依赖顺序，每步可独立验证：

| 步 | 内容 | 验证方式 |
|---|---|---|
| 1 | 加 PDFBox 依赖，写最小 PDF 文本抽取样例 | 本地跑通一个真实 PDF，打印文本 |
| 2 | `.docx` 抽取（POI XWPF）+ 文本清洗 | 同上，用真实 docx |
| 3 | 建表 DDL + 升级 SQL + 实体/Mapper/Service | 本地库执行升级 SQL，CRUD 通 |
| 4 | wiki 配置项 + `AgentProperties.Wiki` 内部类 | 启动无报错，配置可读 |
| 5 | 编译 prompt + 分批 + JSON 解析校验 | 用真实文档调 prompt，人工看条目质量 |
| 6 | 上传/编译/预览/确认入库接口 + `@SaCheckRole("admin")` | 用 Postman 或前端联调 |
| 7 | 管理端页面 + 菜单/路由 | 页面走完完整流程 |
| 8 | `searchWiki` 工具 + 域路由注册 | Agent 对话实测命中 |
| 9 | README / CHANGELOG / 方案文档状态更新 | 文档一致性 |

**风险最高的是第 5 步**（prompt 质量决定整个功能是否有价值），建议单独留出调优时间，不与其他步骤并行。

---

## 9. 待确认决策点

| # | 决策 | 我的建议 | 理由 |
|---|---|---|---|
| D1 | 是否支持老格式 `.doc` | **不支持**，校验处拒绝并提示另存为 `.docx` | 需额外引 `poi-scratchpad`，而 `.doc` 在高校场景占比已低 |
| D2 | `searchWiki` 的可见角色 | **全员（含游客）可查** | 学校介绍/制度类知识属公开信息；若含内部制度则需收紧 |
| D3 | 编译是否走异步任务 | **先同步**，超时再加异步 | 复用 `AgentTaskExecutor` 可异步，但引入新任务类型与前端进度展示，复杂度明显上升；`api/agent.js:9` 已有 60s 超时先例，可先同步试跑 |
| D4 | 是否新增 wiki 卡片渲染 | **先不做**，走纯文本 | 需改 `AgentChatResponse` DTO + 前端模板，且当前无 md 渲染能力 |
| D5 | 「LLM Wiki」定义是否与 §2 三条原则一致 | 需你确认或提供原文 | 我未能取得一手定义，这是方案的地基 |
| D6 | 是否替换容量评估的画像来源 | **不替换**，本期并行 | `CapacityEstimationService.java:49-52` 现有 `school_profile` 逻辑不动，降低回归风险 |
| D7 | 是否需要"重新编译单个文档"覆盖旧条目 | **需要** | prompt 调优必然要重编译；实现上按 `document_id` 先删后插 |

---

## 10. 诚实的局限声明

本方案中以下内容**未经实测**，编码阶段需先验证：

1. PDFBox 与本项目 JDK 17 / Spring Boot 3.1.5 的实际兼容性（§5.5）。
2. LLM 编译产出 JSON 的稳定性——DeepSeek 可能输出带 Markdown 代码块包裹的 JSON，需容错解析。`CapacityEstimationService.java:83` 已有 `parseJson` 先例可参考。
3. `ToolRouter` 关键词命中率：`String.contains` 对自然语言问法的召回效果，需用真实问法实测。
4. 单文档编译耗时是否触发前端超时（若超出，则 D3 需转为异步）。

本方案不宣称已完成 LLM Wiki 的权威对齐（见 §2），也不宣称上述设计优于 RAG——两者定位不同，本项目因**无 embedding 能力**而选择 LLM Wiki 路径，这是约束下的合理选择，而非普遍最优解。
