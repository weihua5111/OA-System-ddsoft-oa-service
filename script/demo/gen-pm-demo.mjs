/**
 * 20261127-chenweihua：PM 演示数据生成器。
 * 生成 script/demo/pm_rich_demo.sql：清空 PM 业务数据后重建 24 个项目及全链路演示数据
 * （组合/阶段/成员/干系人/里程碑/迭代/任务/依赖/工时/风险/问题/变更/预算/成本/基线/文档/通知/活动/日快照）。
 * 只保留类型配置、规则、工作日历、费率等配置表；项目与业务数据全部重建。
 * 用法：node script/demo/gen-pm-demo.mjs && docker exec -i oa-postgres psql -U postgres -d postgres < script/demo/pm_rich_demo.sql
 */
import { writeFileSync } from 'node:fs';

const OUT = new URL('./pm_rich_demo.sql', import.meta.url);
const TODAY = new Date();
TODAY.setHours(0, 0, 0, 0);

/* ---------------- 基础工具 ---------------- */
let seed = 20261127;
function rnd() {
  seed = (seed * 1664525 + 1013904223) >>> 0;
  return seed / 4294967296;
}
const pick = arr => arr[Math.floor(rnd() * arr.length)];
const int = (min, max) => min + Math.floor(rnd() * (max - min + 1));
const round = n => Math.round(n);
const day = offset => {
  const d = new Date(TODAY);
  d.setDate(d.getDate() + offset);
  return d;
};
/** 本地日期格式化：toISOString 走 UTC，东八区零点会回退到前一天 */
const ds = d => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
const dt = (d, h = 9, m = 0) => `${ds(d)} ${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}:00`;
const addMinutes = (base, minutes) => new Date(base.getTime() + minutes * 60000);
const q = s => `'${String(s).replace(/'/g, "''")}'`;
const n = v => (v === null || v === undefined || Number.isNaN(v) ? 'NULL' : String(v));
const money = v => Number(v).toFixed(2);

let seq = 820000000000000000n;
const nid = () => String(++seq);

/* ---------------- 用户 ---------------- */
const U = {
  admin: { id: '1', name: '管理员', dept: '信息技术部' },
  zhang: { id: '3', name: '张三', dept: '研发中心' },
  li: { id: '4', name: '李四', dept: '市场部' },
  wang: { id: '2054014278260736002', name: '王五', dept: '项目管理办公室' },
  qa: { id: '2124125530114437121', name: '测试会签员', dept: '质量保障部' },
  zhao: { id: '2118591613613506562', name: '赵六', dept: '研发中心' },
  qian: { id: '2118591616172032002', name: '钱七', dept: '业务运营部' },
  sun: { id: '2123163440755191809', name: '孙八', dept: '基础设施部' },
  zhou: { id: '2123847571503804417', name: '周九', dept: '财务部' }
};
const PEOPLE = [U.admin, U.zhang, U.li, U.wang, U.qa, U.zhao, U.qian, U.sun, U.zhou];

/* ---------------- 组合 ---------------- */
const programs = [
  { id: nid(), code: 'PRO-2026-01', name: '数字化转型项目集', parent: null, owner: U.admin, desc: '2026 年度集团数字化建设总盘：平台、数据、财务与协同办公。' },
  { id: nid(), code: 'PRO-2026-02', name: '客户增长与品牌项目集', parent: null, owner: U.li, desc: '官网、品牌活动、客户峰会与体验设计，支撑市场获客与品牌升级。' },
  { id: nid(), code: 'PRO-2026-03', name: '基础设施与安全项目集', parent: null, owner: U.admin, desc: '信创迁移、等保合规、容灾与园区智能化。' },
  { id: nid(), code: 'PRO-2026-04', name: '企业运营提效项目集', parent: null, owner: U.wang, desc: '人事、采购、档案等职能域流程数字化。' },
  { id: nid(), code: 'PRO-2026-05', name: '平台研发子项目集', parent: 'P1', owner: U.zhang, desc: '数字化底座中的平台研发子域。' }
];
const PROG = { P1: programs[0], P2: programs[1], P3: programs[2], P4: programs[3], P5: programs[4] };
programs[4].parent = programs[0].id;

/* ---------------- 任务模板 ---------------- */
const TASK_POOL = {
  RD: [
    ['需求调研与访谈', '业务蓝图梳理', '需求规格说明书评审', '技术方案选型与验证'],
    ['系统架构设计', '数据库模型设计', '接口契约与联调协议', '安全与权限方案设计'],
    ['核心模块开发', '用户中心与权限改造', '工作流引擎对接', '消息与通知服务', '性能压测与调优'],
    ['系统集成测试', '安全渗透测试', '用户验收测试（UAT）', '缺陷回归与上线检查'],
    ['生产环境部署', '数据迁移与校验', '灰度发布与监控', '项目复盘与知识沉淀']
  ],
  EN: [
    ['现场勘察与测绘', '施工图设计', '工程量清单编制', '施工许可与报建'],
    ['供应商资格预审', '招标文件编制', '开标评标与定标', '合同签订与交底'],
    ['土建与装饰施工', '机电安装工程', '弱电与网络布线', '消防与安防系统'],
    ['分项工程验收', '消防专项验收', '竣工联合验收', '竣工资料移交'],
    ['物业与运维培训', '设备台账建立', '保修期服务启动', '项目结算与复盘']
  ],
  MK: [
    ['市场洞察与竞品分析', '活动主题与创意策划', '预算与排期确认', '渠道组合规划'],
    ['主视觉与物料设计', '宣传视频拍摄制作', '活动落地页搭建', '媒体通稿与内容撰写'],
    ['媒体资源采购', '社媒平台投放', 'KOL 合作执行', '线下活动执行与物料'],
    ['数据监测看板搭建', '线索质量分析', '投放 ROI 复盘', '经验沉淀与模板'],
    ['项目结算', '媒体关系维护', '素材资产归档', '结项复盘']
  ],
  PD: [
    ['用户访谈与场景研究', '竞品体验分析', '设计趋势研究', '体验目标与指标定义'],
    ['信息架构梳理', '交互原型设计', '视觉风格探索', '组件库搭建'],
    ['高保真视觉稿交付', '设计走查与标注', '前端还原验收', '设计资产整理'],
    ['可用性测试', '体验问题修复', '无障碍检查', '设计验收'],
    ['设计系统维护', '组件文档编写', '案例沉淀', '结项复盘']
  ],
  GE: [
    ['立项申请与审批', '范围与目标确认', '预算编制', '干系人对齐'],
    ['实施方案制定', '供应商比价', '资源协调与排期', '风险排查'],
    ['工作推进与协调', '过程质量检查', '阶段成果确认', '问题闭环'],
    ['成果验收', '资料归档', '费用结算', '满意度回访'],
    ['复盘总结', '经验入库', '后续计划', '结项']
  ]
};

const SUBTASKS = {
  RD: ['编写设计文档', '代码评审', '单元测试补充', '联调问题修复', '环境准备'],
  EN: ['材料进场验收', '施工日志整理', '隐蔽工程验收', '安全交底', '现场协调'],
  MK: ['素材延展设计', '投放数据核对', '渠道对接沟通', '文案审核', '现场执行'],
  PD: ['竞品截图整理', '交互说明补充', '设计评审', '标注切图', '体验走查'],
  GE: ['资料收集', '会议纪要', '费用核对', '供应商沟通', '成果归档']
};

const STAGE_NAMES = {
  RD: ['需求与规划', '方案设计', '开发实施', '测试验收', '上线与收尾'],
  EN: ['勘察与设计', '采购与招标', '施工实施', '验收交付', '运维移交'],
  MK: ['策略与策划', '内容生产', '投放与执行', '数据与复盘', '项目收尾'],
  PD: ['研究与策略', '方案设计', '设计交付', '体验验证', '资产沉淀'],
  GE: ['立项准备', '方案制定', '实施推进', '成果验收', '复盘归档']
};

const STAGE_WEIGHTS = [0.12, 0.16, 0.38, 0.2, 0.14];

/* ---------------- 项目清单 ---------------- */
const specs = [
  { key: 'OA', code: 'RD-2026-0001', name: '智能 OA 平台升级', type: 'RD', status: 'active', priority: 'P1', health: 'yellow', progress: 32, start: -26, end: 34, mgr: U.admin, sponsor: U.wang, budget: 500000, program: PROG.P1, desc: '对现有 OA 平台进行流程引擎、消息中心与移动端整体升级，支撑 8000+ 员工在线协同。', objectives: '12 月底上线新版平台，核心流程平均审批时长下降 30%，用户满意度 ≥ 90%。', scope: '流程引擎升级、统一消息中心、移动端适配、历史数据迁移。' },
  { key: 'IDM', code: 'RD-2026-0002', name: '统一身份与权限中台', type: 'RD', status: 'active', priority: 'P0', health: 'green', progress: 46, start: -40, end: 50, mgr: U.zhang, sponsor: U.admin, budget: 680000, program: PROG.P5, desc: '建设统一身份认证、组织权限与单点登录能力，替代各业务系统重复账号体系。', objectives: '完成 12 个存量系统接入，账号开通时效从 2 天缩短到 10 分钟。', scope: 'SSO、组织架构同步、RBAC 权限模型、审计日志。' },
  { key: 'MOB', code: 'RD-2026-0003', name: '移动办公 App 2.0', type: 'RD', status: 'active', priority: 'P1', health: 'green', progress: 63, start: -58, end: 22, mgr: U.admin, sponsor: U.li, budget: 420000, program: PROG.P1, desc: '重构移动办公 App，统一待办、审批、通讯录与消息能力，提升移动办公体验。', objectives: '月活提升至 65%，冷启动时间降低到 1.5 秒以内。', scope: '首页工作台、审批中心、IM 集成、性能优化。' },
  { key: 'CDP', code: 'RD-2026-0004', name: '客户数据平台建设', type: 'RD', status: 'active', priority: 'P0', health: 'red', progress: 34, start: -34, end: 60, mgr: U.wang, sponsor: U.li, budget: 760000, program: PROG.P1, desc: '打通 CRM、营销与交易数据，构建统一客户 360 视图和标签体系。', objectives: '客户标签覆盖率 ≥ 85%，营销转化提升 15%。', scope: '数据接入、OneID、标签工厂、人群圈选。' },
  { key: 'CON', code: 'RD-2026-0005', name: '合同全生命周期管理', type: 'RD', status: 'active', priority: 'P1', health: 'green', progress: 72, start: -72, end: 15, mgr: U.zhang, sponsor: U.admin, budget: 380000, program: PROG.P5, desc: '覆盖合同起草、评审、签署、履约与归档的全生命周期管理。', objectives: '合同平均审批周期缩短 40%，到期提醒覆盖率 100%。', scope: '合同模板、在线评审、电子签章、履约提醒。' },
  { key: 'DOC', code: 'RD-2026-0006', name: '智能公文写作助手', type: 'RD', status: 'pending_review', priority: 'P2', health: 'green', progress: 0, start: 10, end: 100, mgr: U.zhang, sponsor: U.wang, budget: 260000, program: PROG.P5, desc: '基于大模型的公文起草、润色与格式校验助手，降低重复写作成本。', objectives: '常用公文起草时间缩短 50%，格式错误率低于 1%。', scope: '写作助手、模板库、格式校验、知识库检索。' },
  { key: 'DATA', code: 'RD-2026-0007', name: '数据资产目录与治理', type: 'RD', status: 'approved', priority: 'P1', health: 'green', progress: 0, start: 8, end: 120, mgr: U.admin, sponsor: U.wang, budget: 540000, program: PROG.P1, desc: '建设企业数据资产目录、数据标准与质量稽核能力。', objectives: '核心数据资产 100% 登记，数据质量问题下降 50%。', scope: '资产目录、血缘分析、质量规则、数据服务。' },
  { key: 'FIN', code: 'EN-2026-0001', name: '财务共享中心建设', type: 'EN', status: 'active', priority: 'P1', health: 'yellow', progress: 55, start: -66, end: 30, mgr: U.wang, sponsor: U.admin, budget: 920000, program: PROG.P4, desc: '建设集团财务共享中心，统一报销、应付与核算流程。', objectives: '单据处理效率提升 35%，月结周期缩短 2 天。', scope: '共享中心场地、影像系统、费用报销、银企直联。' },
  { key: 'WEB', code: 'MK-2026-0001', name: '集团门户官网改版', type: 'MK', status: 'active', priority: 'P2', health: 'green', progress: 68, start: -46, end: 18, mgr: U.li, sponsor: U.li, budget: 180000, program: PROG.P2, desc: '重构集团官网，统一品牌视觉并强化产品与案例展示。', objectives: '官网访问转化率提升 20%，移动端评分 ≥ 90。', scope: '品牌官网、产品页、案例中心、内容管理。' },
  { key: 'CAM', code: 'MK-2026-0002', name: 'Q4 品牌增长 Campaign', type: 'MK', status: 'active', priority: 'P1', health: 'yellow', progress: 76, start: -18, end: 25, mgr: U.li, sponsor: U.li, budget: 320000, program: PROG.P2, desc: '围绕年末大促开展整合营销传播，覆盖社媒、KOL 与线下活动。', objectives: '品牌曝光 500 万次，有效线索 2000 条。', scope: '主题创意、内容生产、媒体投放、数据复盘。' },
  { key: 'SUM', code: 'MK-2026-0003', name: '华东区域客户峰会', type: 'MK', status: 'draft', priority: 'P2', health: 'green', progress: 0, start: 20, end: 60, mgr: U.li, sponsor: U.li, budget: 150000, program: PROG.P2, desc: '面向华东区域重点客户的年度峰会，促进客户交流与商机转化。', objectives: '到场客户 120 家，现场商机 40 条。', scope: '会务策划、嘉宾邀请、现场执行、传播。' },
  { key: 'DSG', code: 'PD-2026-0001', name: '产品设计系统 2.0', type: 'PD', status: 'reviewing', priority: 'P1', health: 'green', progress: 0, start: 5, end: 95, mgr: U.zhang, sponsor: U.li, budget: 220000, program: PROG.P2, desc: '升级产品设计系统，统一设计语言、组件与协作流程。', objectives: '设计交付效率提升 30%，组件复用率 ≥ 70%。', scope: '设计令牌、组件库、设计协作流程、文档站。' },
  { key: 'UX', code: 'PD-2026-0002', name: '移动端体验升级', type: 'PD', status: 'active', priority: 'P2', health: 'green', progress: 60, start: -36, end: 20, mgr: U.zhang, sponsor: U.admin, budget: 160000, program: PROG.P2, desc: '对移动端核心链路进行体验诊断与改版设计。', objectives: '任务完成率提升 12%，体验问题闭环率 ≥ 95%。', scope: '体验诊断、改版设计、可用性测试、走查。' },
  { key: 'HR', code: 'EN-2026-0002', name: '人事自助服务大厅', type: 'EN', status: 'active', priority: 'P2', health: 'green', progress: 82, start: -84, end: 10, mgr: U.wang, sponsor: U.admin, budget: 260000, program: PROG.P4, desc: '建设员工自助人事服务大厅，覆盖证明开具、信息变更与政策咨询。', objectives: 'HR 事务性咨询量下降 40%，员工满意度 ≥ 88%。', scope: '自助服务终端、在线证明、政策问答、工单。' },
  { key: 'VIS', code: 'EN-2026-0003', name: '园区访客与门禁一体化', type: 'EN', status: 'active', priority: 'P1', health: 'red', progress: 36, start: -30, end: 45, mgr: U.wang, sponsor: U.admin, budget: 430000, program: PROG.P3, desc: '打通访客预约、门禁、梯控与停车系统，提升园区安全与通行效率。', objectives: '访客平均登记时间缩短到 1 分钟，安全事件可追溯率 100%。', scope: '访客预约、门禁联动、梯控、停车、安防平台。' },
  { key: 'XC', code: 'RD-2026-0008', name: '信创环境适配与迁移', type: 'RD', status: 'approved', priority: 'P0', health: 'green', progress: 0, start: 6, end: 150, mgr: U.admin, sponsor: U.admin, budget: 880000, program: PROG.P3, desc: '完成核心系统在信创软硬件环境下的适配、迁移与性能验证。', objectives: '核心系统 100% 完成信创适配，性能衰减 ≤ 10%。', scope: '操作系统、数据库、中间件适配、迁移演练。' },
  { key: 'SEC', code: 'GE-2026-0001', name: '等保三级合规整改', type: 'GE', status: 'active', priority: 'P0', health: 'yellow', progress: 48, start: -44, end: 28, mgr: U.admin, sponsor: U.admin, budget: 300000, program: PROG.P3, desc: '依据等保 2.0 三级要求完成差距整改、测评与备案。', objectives: '顺利通过等保三级测评，问题整改率 100%。', scope: '安全制度、技术加固、日志审计、应急演练。' },
  { key: 'DR', code: 'GE-2026-0002', name: '数据中心容灾演练', type: 'GE', status: 'pending_review', priority: 'P2', health: 'green', progress: 0, start: 12, end: 70, mgr: U.admin, sponsor: U.admin, budget: 200000, program: PROG.P3, desc: '组织年度数据中心容灾切换演练并完善应急预案。', objectives: '核心系统 RTO ≤ 30 分钟，演练问题闭环率 100%。', scope: '演练方案、切换执行、应急恢复、复盘。' },
  { key: 'SUP', code: 'RD-2026-0009', name: '供应商协同平台', type: 'RD', status: 'archived', priority: 'P2', health: 'green', progress: 100, start: -180, end: -20, mgr: U.zhang, sponsor: U.wang, budget: 340000, program: PROG.P4, desc: '面向供应商的询价、订单、对账与协同门户。', objectives: '采购协同线上化率 95%，对账周期缩短 50%。', scope: '供应商门户、询价比价、订单协同、对账结算。' },
  { key: 'ARC', code: 'EN-2026-0004', name: '档案数字化一期', type: 'EN', status: 'archived', priority: 'P2', health: 'green', progress: 100, start: -210, end: -30, mgr: U.wang, sponsor: U.admin, budget: 280000, program: PROG.P4, desc: '完成历史纸质档案扫描、著录与电子归档。', objectives: '一期 30 万页档案完成数字化，检索响应 < 2 秒。', scope: '扫描加工、著录质检、归档系统、借阅流程。' },
  { key: 'AI', code: 'RD-2026-0010', name: '智能客服机器人', type: 'RD', status: 'draft', priority: 'P2', health: 'green', progress: 0, start: 25, end: 115, mgr: U.zhang, sponsor: U.li, budget: 310000, program: PROG.P2, desc: '建设面向内部员工与外部的智能客服机器人。', objectives: '常见问题自助解决率 ≥ 70%。', scope: '知识库、对话引擎、渠道接入、质检。' },
  { key: 'PLAN', code: 'GE-2026-0003', name: '2027 年度数字化规划', type: 'GE', status: 'rejected', priority: 'P3', health: 'green', progress: 0, start: 30, end: 90, mgr: U.wang, sponsor: U.admin, budget: 50000, program: PROG.P1, desc: '编制 2027 年度数字化建设规划与预算。', objectives: '形成可执行的年度规划与项目清单。', scope: '现状评估、蓝图规划、预算编制。', reviewNote: '预算口径需与财务重新对齐后再提交。' },
  { key: 'MES', code: 'RD-2026-0011', name: '制造执行系统对接', type: 'RD', status: 'cancelled', priority: 'P2', health: 'green', progress: 0, start: -10, end: 80, mgr: U.zhang, sponsor: U.wang, budget: 450000, program: PROG.P1, desc: '与制造执行系统打通订单、库存与质量数据。', objectives: '生产数据同步时延 < 5 分钟。', scope: '接口对接、数据同步、异常告警。' },
  { key: 'SHOP', code: 'EN-2026-0005', name: '门店数字化试点', type: 'EN', status: 'active', priority: 'P2', health: 'green', progress: 42, start: -22, end: 48, mgr: U.li, sponsor: U.li, budget: 230000, program: PROG.P2, desc: '在 5 家旗舰门店试点数字化导购、客流分析与智能补货。', objectives: '试点门店转化率提升 8%，缺货率下降 15%。', scope: '门店终端、客流分析、智能补货、导购工具。' }
];

/* ---------------- 风险 / 问题 / 变更素材 ---------------- */
const RISK_POOL = [
  ['接口联调依赖第三方排期，存在延期风险', 'schedule', 4, 4, 'mitigate'],
  ['核心开发人员被其他项目占用，资源不足', 'resource', 3, 4, 'mitigate'],
  ['需求范围持续扩张，影响交付节奏', 'scope', 4, 3, 'avoid'],
  ['数据迁移存在历史数据质量隐患', 'quality', 3, 5, 'mitigate'],
  ['供应商交付能力未达预期', 'vendor', 3, 4, 'transfer'],
  ['信创环境兼容性验证不充分', 'technology', 3, 4, 'mitigate'],
  ['安全测评整改项可能影响上线窗口', 'compliance', 3, 5, 'mitigate'],
  ['关键用户参与度不足导致验收延期', 'stakeholder', 3, 3, 'accept'],
  ['高峰期系统性能可能不达 SLA', 'technology', 3, 5, 'mitigate'],
  ['预算审批延迟影响采购启动', 'cost', 2, 4, 'accept'],
  ['外部媒体环境变化影响投放效果', 'market', 3, 3, 'mitigate'],
  ['施工窗口受天气与园区管制影响', 'schedule', 3, 3, 'accept']
];
const ISSUE_POOL = [
  ['生产环境偶发登录超时', 'general', 'P1'],
  ['移动端附件预览兼容性问题', 'nonconformity', 'P2'],
  ['历史数据迁移后部分字段为空', 'nonconformity', 'P1'],
  ['第三方接口返回码未按约定处理', 'general', 'P2'],
  ['高峰期报表查询响应超过 5 秒', 'general', 'P1'],
  ['用户反馈审批流程节点显示异常', 'general', 'P2'],
  ['安全扫描发现中危漏洞待修复', 'nonconformity', 'P0'],
  ['供应商交付物缺少验收记录', 'nonconformity', 'P2'],
  ['浏览器兼容性在旧版本下样式错乱', 'general', 'P3'],
  ['会议室预订与门禁系统数据不同步', 'general', 'P2']
];
const CHANGE_POOL = [
  ['新增移动端审批催办能力', '客户', '业务方要求增加审批催办与超时提醒，避免流程卡滞。', '提升审批时效', 6, 32000],
  ['调整数据保留周期为 5 年', '法规', '监管要求审计数据保留周期由 3 年延长至 5 年。', '满足合规要求', 4, 18000],
  ['替换第三方电子签章服务商', '技术', '原服务商接口稳定性不达标，切换至备选服务商。', '降低集成风险', 8, 45000],
  ['增加多语言支持（英文）', '客户', '海外业务团队需要使用英文界面。', '支撑海外业务', 10, 60000],
  ['上线时间提前一周', '内部', '集团年度会议需要提前演示系统能力。', '配合集团活动', -7, 0],
  ['优化报表导出性能', '内部', '财务月结导出耗时过长，要求优化。', '提升使用体验', 3, 12000],
  ['调整预算科目结构', '内部', '财务要求按新科目口径归集成本。', '统一核算口径', 0, 0]
];

/* ---------------- 生成项目全链路 ---------------- */
const projects = [];
const stages = [];
const members = [];
const stakeholders = [];
const milestones = [];
const iterations = [];
const tasks = [];
const taskDeps = [];
const taskUsers = [];
const worklogs = [];
const risks = [];
const issues = [];
const changes = [];
const budgets = [];
const costs = [];
const baselines = [];
const baselineItems = [];
const docDirs = [];
const documents = [];
const docVersions = [];
const tags = [];
const comments = [];
const attachments = [];
const notifications = [];
const activities = [];
const snapshots = [];

function typeIdOf(type) {
  return { RD: '810000000000000001', EN: '810000000000000002', MK: '810000000000000003', PD: '810000000000000004', GE: '810000000000000005' }[type];
}

function buildProject(spec, index) {
  const id = nid();
  const start = day(spec.start);
  const end = day(spec.end);
  const archived = spec.status === 'archived';
  const active = spec.status === 'active';
  const type = spec.type;
  const others = PEOPLE.filter(p => p.id !== spec.mgr.id);
  // 不同项目错开成员组合，保证 9 人都进入负载视图
  const team = [spec.mgr, ...Array.from({ length: 4 }, (_, k) => others[(index * 3 + k) % others.length])];
  const adminInTeam = team.some(u => u.id === U.admin.id);
  if (!adminInTeam) team.push(U.admin);
  const other = PEOPLE.filter(p => !team.some(t => t.id === p.id));
  if (other.length) team.push(other[0]);

  /* 阶段 */
  const stageRows = [];
  let offset = 0;
  const totalDays = Math.max(20, Math.round((end - start) / 86400000));
  let curStage = active ? Math.min(4, Math.floor((spec.progress / 100) * 5)) : archived ? 4 : 0;
  STAGE_WEIGHTS.forEach((w, i) => {
    const st = new Date(start.getTime() + offset * 86400000);
    const days = Math.max(3, Math.round(totalDays * w));
    const en = new Date(st.getTime() + days * 86400000);
    offset += days;
    const status = archived || i < curStage ? 'passed' : i === curStage ? 'active' : 'pending';
    stageRows.push({
      id: nid(), name: STAGE_NAMES[type][i], sort: i + 1, start: st, end: en,
      actualStart: archived || i <= curStage ? st : null,
      actualEnd: archived || i < curStage ? en : null,
      status,
      gateResult: archived || i < curStage ? 'go' : null,
      gateBy: archived || i < curStage ? spec.mgr.name : null,
      gateAt: archived || i < curStage ? dt(en, 17) : null,
      checklist: [
        { item: '阶段目标与交付物确认', done: archived || i <= curStage },
        { item: '关键干系人签署', done: archived || i < curStage },
        { item: '风险与问题复盘', done: archived || i < curStage },
        { item: '下一阶段资源就绪', done: archived || i < curStage }
      ]
    });
  });

  /* 成员 */
  team.forEach((u, i) => {
    members.push({
      id: nid(), projectId: id, user: u,
      role: i === 0 ? 'owner' : u.id === U.admin.id ? 'admin' : i === team.length - 1 ? 'guest' : 'member',
      allocation: i === 0 ? 80 : int(40, 100)
    });
  });

  /* 干系人 */
  const stakeRows = [
    { name: `${spec.name}项目发起人`, dept: '管理层', role: '项目发起人', influence: 5, interest: 5, strategy: '密切管理', expectation: '按期达成业务目标，控制预算' },
    { name: '业务部门关键用户', dept: spec.type === 'MK' ? '市场部' : '业务运营部', role: '关键用户', influence: 4, interest: 5, strategy: '重点沟通', expectation: '功能贴合业务场景，上线培训到位' },
    { name: '信息技术部架构组', dept: '信息技术部', role: '技术评审', influence: 4, interest: 4, strategy: '定期汇报', expectation: '架构合规、安全可控' },
    { name: '财务预算专员', dept: '财务部', role: '预算监督', influence: 3, interest: 3, strategy: '保持告知', expectation: '预算执行透明，成本可追溯' }
  ];
  stakeRows.slice(0, spec.budget > 400000 ? 4 : 3).forEach(s => {
    stakeholders.push({ id: nid(), projectId: id, ...s, userId: null });
  });

  /* 迭代：所有项目都排三个周期，未启动项目按计划日期排布 */
  const iters = [];
  {
    const sprint = type === 'RD' || type === 'PD';
    const names = sprint ? ['Sprint 12', 'Sprint 13', 'Sprint 14'] : ['迭代 1', '迭代 2', '迭代 3'];
    const goals = sprint
      ? ['完成核心模块详细设计与基础框架', '完成核心开发并通过集成测试', '性能优化与上线准备']
      : ['完成需求确认与方案设计', '完成主体交付与联调', '验收准备与项目收尾'];
    const started = active || archived;
    const anchor = started ? day(-12) : start;
    const firstStart = started ? addDays(anchor, -27) : anchor;
    names.forEach((name, k) => {
      const st = addDays(firstStart, k * 15);
      iters.push({
        id: nid(), name, goal: goals[k], start: st, end: addDays(st, 13),
        status: started ? ['closed', 'active', 'planning'][k] : 'planning',
        points: [48, 42, 38][k], hours: [640, 560, 520][k]
      });
    });
    iters.forEach(it => iterations.push({ id: it.id, projectId: id, ...it }));
  }

  /* 任务 */
  const projectTasks = [];
  const typePool = TASK_POOL[type];
  let taskNo = 0;
  const rank = i => 'a' + String(i + 1).padStart(3, '0');
  // 任务在项目团队内轮转：避免全部压给少数几人导致负载失真
  const assigneeFor = i => team[i % team.length];

  const stageTaskCounts = type === 'RD' ? [4, 4, 5, 4, 4] : [4, 4, 4, 4, 4];
  stageRows.forEach((st, si) => {
    const titles = typePool[si];
    titles.slice(0, stageTaskCounts[si]).forEach((title, ti) => {
      taskNo += 1;
      const isDone = archived || si < curStage;
      let status = 'todo';
      let progress = 0;
      let statusCategory = 'todo';
      if (isDone) {
        status = 'done'; progress = 100; statusCategory = 'done';
      } else if (si === curStage) {
        if (ti === 0) { status = 'done'; progress = 100; statusCategory = 'done'; }
        else if (ti === 1) { status = type === 'RD' || type === 'PD' ? 'review' : 'doing'; progress = type === 'RD' || type === 'PD' ? 85 : 65; statusCategory = 'doing'; }
        else if (ti === 2) { status = 'doing'; progress = 45; statusCategory = 'doing'; }
      }
      const taskStart = new Date(st.start.getTime() + Math.round(((st.end - st.start) / 86400000) * (ti / Math.max(1, titles.length)) * 86400000));
      const taskEnd = new Date(taskStart.getTime() + Math.max(2, Math.round(((st.end - st.start) / 86400000) / Math.max(1, titles.length) - 1) * 86400000));
      const task = {
        id: nid(), projectId: id, taskNo, code: `${spec.key}-${taskNo}`, title,
        itemType: type === 'RD' ? (si <= 1 ? 'requirement' : si === 3 && ti % 2 === 1 ? 'bug' : 'task') : 'task',
        parentId: null, path: null, level: 1, sort: taskNo, rank: rank(taskNo),
        status, statusCategory, priority: ti === 0 ? 'P0' : ti === 1 ? 'P1' : pick(['P1', 'P1', 'P2']),
        assignee: assigneeFor(taskNo), creator: spec.mgr,
        plannedStart: taskStart, plannedEnd: taskEnd,
        actualStart: status !== 'todo' ? taskStart : null,
        actualEnd: isDone ? taskEnd : null,
        est: Math.round((type === 'EN' ? int(16, 64) : type === 'MK' ? int(8, 32) : int(8, 40)) / 8) * 8,
        points: type === 'RD' || type === 'PD' ? pick([2, 3, 5, 8, 13]) : 0,
        progress,
        si, ti,
        iterationId: null,
        desc: `${title}：明确交付标准、责任人及完成时间，过程记录归档到项目文档库。`
      };
      task.consumed = Math.round(task.est * progress / 100);
      task.remaining = Math.max(0, task.est - task.consumed);
      // 阶段与迭代一一对应，保证每个迭代都有任务（燃尽/速度图不出现空迭代）
      if (iters.length) {
        if (si <= 1) {
          task.iterationId = iters[0].id;
        } else if (si === 2) {
          task.iterationId = isDone ? iters[0].id : iters[1].id;
        } else {
          task.iterationId = isDone ? iters[1].id : iters[2].id;
        }
      }
      projectTasks.push(task);
      if (ti % 2 === 1) {
        const subCount = int(1, 2);
        for (let k = 0; k < subCount; k++) {
          taskNo += 1;
          const subTitle = SUBTASKS[type][(ti + k) % SUBTASKS[type].length];
          const subStatus = isDone ? 'done' : status === 'todo' ? 'todo' : k === 0 ? 'doing' : 'todo';
          const subProgress = subStatus === 'done' ? 100 : subStatus === 'doing' ? int(20, 70) : 0;
          const subStart = addDays(taskStart, k);
          const subEnd = addDays(subStart, Math.max(1, int(2, 6)));
          const sub = {
            id: nid(), projectId: id, taskNo, code: `${spec.key}-${taskNo}`, title: `${title} · ${subTitle}`,
            itemType: 'task', parentId: task.id, path: null, level: 2, sort: taskNo, rank: rank(taskNo),
            status: subStatus, statusCategory: subStatus, priority: task.priority,
            assignee: assigneeFor(taskNo + k), creator: task.assignee,
            plannedStart: subStart, plannedEnd: subEnd,
            actualStart: subStatus !== 'todo' ? subStart : null,
            actualEnd: subStatus === 'done' ? subEnd : null,
            est: int(2, 12), points: type === 'RD' || type === 'PD' ? pick([1, 2, 3]) : 0,
            progress: subProgress, si, ti: ti + k, iterationId: task.iterationId, parent: task,
            desc: `${subTitle}（${title} 子任务）`
          };
          sub.consumed = Math.round(sub.est * subProgress / 100);
          sub.remaining = Math.max(0, sub.est - sub.consumed);
          projectTasks.push(sub);
        }
      }
    });
  });

  // 活跃迭代任务推进：留一部分待办、一部分进行中，燃尽曲线才会真实下降
  const sprintIter = iters.find(it => it.status === 'active');
  if (active && sprintIter) {
    projectTasks.forEach((t, idx) => {
      if (t.iterationId !== sprintIter.id || t.status !== 'todo' || idx % 2) return;
      t.status = 'doing';
      t.statusCategory = 'doing';
      t.progress = int(25, 65);
      t.actualStart = t.plannedStart;
      t.consumed = Math.round((t.est * t.progress) / 100);
      t.remaining = Math.max(0, t.est - t.consumed);
    });
  }

  // 父子 path
  projectTasks.forEach(t => {
    if (t.parentId) {
      t.path = `/${t.parentId}/${t.id}/`;
    } else {
      t.path = `/${t.id}/`;
    }
  });

  // 逾期/今日到期：让看板与今日关注有真实可处理项
  if (active && projectTasks.length) {
    const candidates = projectTasks.filter(t => t.statusCategory !== 'done');
    const overdueCount = spec.health === 'red' ? 3 : spec.health === 'yellow' ? 2 : 1;
    for (let i = 0; i < overdueCount && i < candidates.length; i++) {
      const t = candidates[i * 2 % candidates.length];
      if (!t) continue;
      const d = day(-int(2, 6));
      t.plannedStart = addDays(d, -4);
      t.plannedEnd = d;
      // 逾期任务已消耗大部分工时，只留少量收尾工作量，避免负载被无故放大
      t.est = int(2, 10) * 4;
      t.progress = int(60, 85);
      if (t.status === 'done') { t.status = 'doing'; t.statusCategory = 'doing'; }
      t.consumed = Math.round((t.est * t.progress) / 100);
      t.remaining = Math.max(2, t.est - t.consumed);
    }
    const adminCandidates = candidates.filter(t => t.assignee.id === U.admin.id);
    const todayTask = adminCandidates[0] || candidates[0];
    if (todayTask) {
      todayTask.plannedStart = day(-3);
      todayTask.plannedEnd = TODAY;
      todayTask.est = 8;
      if (todayTask.status === 'todo') { todayTask.status = 'doing'; todayTask.statusCategory = 'doing'; todayTask.progress = 30; }
      todayTask.consumed = Math.round((todayTask.est * todayTask.progress) / 100);
      todayTask.remaining = Math.max(2, todayTask.est - todayTask.consumed);
    }
  }

  // 依赖：同阶段前后任务 FS
  if (projectTasks.length > 4) {
    for (let i = 0; i < 3; i++) {
      const pred = projectTasks.filter(t => t.level === 1)[i * 3];
      const succ = projectTasks.filter(t => t.level === 1)[i * 3 + 2];
      if (pred && succ && pred.id !== succ.id) {
        taskDeps.push({ id: nid(), projectId: id, pred: pred.id, succ: succ.id, type: 'FS', lag: i === 1 ? 2 : 0 });
      }
    }
    projectTasks.slice(0, 5).forEach((t, i) => {
      if (i % 2 === 0) taskUsers.push({ id: nid(), taskId: t.id, user: team[(i + 1) % team.length], kind: i === 0 ? 'watcher' : 'collaborator' });
    });
  }

  // 项目进度：按估时加权
  const level1 = projectTasks.filter(t => t.level === 1);
  const weighted = level1.length ? level1.reduce((s, t) => s + t.est * t.progress, 0) / level1.reduce((s, t) => s + t.est, 0) : spec.progress;
  const progress = archived ? 100 : Math.max(0, Math.min(99, round(weighted)));
  const currentStage = stageRows.find(s => s.status === 'active') || stageRows[stageRows.length - 1];

  // 里程碑
  const msNames = {
    RD: ['需求冻结', '架构评审通过', '开发完成', 'UAT 通过', '正式上线'],
    EN: ['设计定稿', '合同签订', '主体完工', '竣工验收', '运维移交'],
    MK: ['方案定稿', '物料上线', '活动启动', '复盘完成', '项目结算'],
    PD: ['体验目标确认', '设计定稿', '组件交付', '可用性验收', '资产归档'],
    GE: ['方案批准', '实施启动', '阶段验收', '成果验收', '项目关闭']
  };
  {
    msNames[type].forEach((name, i) => {
      const d = addDays(start, Math.round(totalDays * STAGE_WEIGHTS.slice(0, i + 1).reduce((a, b) => a + b, 0)));
      const passed = archived || i < curStage;
      const slip = !passed && d < TODAY && (spec.health !== 'green' || i <= curStage);
      milestones.push({
        id: nid(), projectId: id, name, planned: slip ? addDays(d, -10) : d,
        actual: passed ? addDays(d, -int(0, 3)) : null,
        owner: spec.mgr, acceptor: U.wang,
        status: passed ? 'accepted' : 'pending', taskId: null,
        deliverable: `${name}交付物与验收记录`
      });
    });
  }

  // 风险
  {
    const riskCount = spec.health === 'red' ? 6 : spec.health === 'yellow' ? 4 : 3;
    for (let i = 0; i < riskCount; i++) {
      const r = RISK_POOL[(index + i) % RISK_POOL.length];
      let [desc, category, p, im, strategy] = r;
      if (i === 0 && spec.health === 'red') { p = 5; im = 5; }
      const score = p * im;
      const level = score >= 15 ? 'red' : score >= 8 ? 'yellow' : 'green';
      const status = level === 'red' && i === 0 ? 'occurred' : i === riskCount - 1 ? 'closed' : 'open';
      risks.push({
        id: nid(), projectId: id, code: `R-${String(i + 1).padStart(3, '0')}`, desc, category,
        p, im, score, level, strategy, owner: team[i % team.length],
        trigger: '关键节点未按计划达成或外部依赖延期',
        responseTaskId: level === 'red' ? (level1[i]?.id || null) : null,
        status, createdAt: addDays(start, 5 + i * 4)
      });
    }
  }

  // 问题
  {
    const issueCount = spec.health === 'red' ? 4 : 2 + (index % 2);
    for (let i = 0; i < issueCount; i++) {
      const [title, itype, priority] = ISSUE_POOL[(index * 2 + i) % ISSUE_POOL.length];
      const status = i === 0 ? 'open' : i === 1 ? 'in_progress' : i === 2 ? 'resolved' : 'closed';
      issues.push({
        id: nid(), projectId: id, code: `I-${String(i + 1).padStart(3, '0')}`, title,
        type: itype, priority, reporter: team[(i + 2) % team.length], owner: team[i % team.length],
        target: addDays(TODAY, 3 + i * 4), status,
        desc: `${title}，影响范围：${spec.name}相关模块，需按优先级闭环。`
      });
    }
  }

  // 变更
  {
    const changeCount = spec.budget > 400000 ? 3 : 2;
    for (let i = 0; i < changeCount; i++) {
      const [title, source, reason, impactScope, impactDays, impactCost] = CHANGE_POOL[(index + i) % CHANGE_POOL.length];
      const status = i === 0 ? 'pending' : i === 1 ? 'approved' : 'rejected';
      changes.push({
        id: nid(), projectId: id, code: `C-${String(i + 1).padStart(3, '0')}`, title, source, reason,
        desc: `${title}：${reason}`, impactScope, impactDays, impactCost,
        impactResource: '需追加 1 名开发与 0.5 名测试投入',
        impactRisk: '可能影响当前迭代交付节奏',
        status, decided: status === 'pending' ? null : U.wang,
        decidedAt: status === 'pending' ? null : addDays(TODAY, -int(2, 10)),
        note: status === 'approved' ? '同意变更，同步更新基线' : status === 'rejected' ? '本期不变更，纳入后续版本评估' : null,
        createdAt: addDays(TODAY, -int(5, 20))
      });
    }
  }

  // 预算 / 成本
  {
    const spendFactor = Math.max(progress / 100, archived ? 1 : 0.05);
    const subjects = [
      ['labor', '人力成本', 0.48],
      ['outsource', '外包实施', 0.24],
      ['material', '软硬件采购', 0.16],
      ['travel', '差旅与会议', 0.06],
      ['other', '其他费用', 0.06]
    ];
    subjects.forEach(([subject, name, ratio]) => {
      budgets.push({
        id: nid(), projectId: id, subject, name,
        planned: Math.round(spec.budget * ratio), committed: Math.round(spec.budget * ratio * spendFactor * (0.6 + rnd() * 0.3)),
        stageId: currentStage.id, remark: ''
      });
    });
    const costCount = active || archived ? 6 : 5;
    // 成本按进度归集约 1.0 倍挣值，CPI 落在 0.92~1.08，避免演示里出现 CPI 5+ 的失真数据
    const costWeights = [['labor', 0.28], ['labor', 0.24], ['outsource', 0.18], ['material', 0.15], ['travel', 0.08], ['other', 0.07]];
    for (let i = 0; i < costCount; i++) {
      const [subject, weight] = costWeights[i % 6];
      const amount = Math.round(spec.budget * weight * spendFactor * (0.92 + rnd() * 0.16));
      costs.push({
        id: nid(), projectId: id, date: addDays(TODAY, -int(3, 45)), subject, amount,
        remark: subject === 'labor' ? '阶段性人力成本归集' : subject === 'outsource' ? '外包服务费付款' : '采购与差旅报销',
        source: 'manual'
      });
    }
  }

  // 文档
  {
    const dirs = [
      { name: '项目管理', sort: 1 },
      { name: '设计与方案', sort: 2 },
      { name: '交付物', sort: 3 }
    ].map(d => {
      const row = { id: nid(), projectId: id, parentId: null, ...d };
      docDirs.push(row);
      return row;
    });
    const docs = [
      ['项目章程', 'general', dirs[0], 'accepted'],
      ['WBS 与项目计划', 'general', dirs[0], 'accepted'],
      ['需求规格说明书', 'deliverable', dirs[1], 'accepted'],
      ['系统架构设计', 'deliverable', dirs[1], active ? 'pending' : 'accepted'],
      ['测试方案与报告', 'deliverable', dirs[2], active ? 'pending' : 'accepted'],
      ['用户操作手册', 'deliverable', dirs[2], 'pending']
    ];
    docs.forEach(([name, dtype, dir, accept], i) => {
      const docId = nid();
      const ver = i < 2 ? 2 : 1;
      documents.push({
        id: docId, projectId: id, dirId: dir.id, name: `${name}.docx`, currentVersion: ver,
        docType: dtype, accept, uploader: team[i % team.length], createdAt: addDays(start, 3 + i * 5)
      });
      for (let v = 1; v <= ver; v++) {
        docVersions.push({
          id: nid(), documentId: docId, versionNo: v, fileName: `${name}-v${v}.docx`,
          size: int(200, 2400) * 1024, uploader: team[(i + v) % team.length],
          remark: v === 1 ? '初稿' : '按评审意见修订', createdAt: addDays(start, 3 + i * 5 + (v - 1) * 3)
        });
      }
    });
  }

  // 基线 / 基线项（每个项目一份，未启动项目为规划基线）
  {
    const baseId = nid();
    const approved = active || archived;
    baselines.push({
      id: baseId, projectId: id, versionNo: 1,
      name: approved ? '初始基线（立项批准）' : '规划基线（立项评审）',
      frozenBy: U.wang, frozenAt: approved ? addDays(start, 2) : addDays(TODAY, -3),
      remark: approved ? '立项批准后的范围、进度与工时基线' : '立项评审通过的范围、进度与工时基线'
    });
    // 基线必须快照全部任务：EV/PV 按任务估时摊布，漏项会让 PV 偏小、SPI 虚高
    projectTasks.forEach(t => {
      baselineItems.push({
        id: nid(), baselineId: baseId, projectId: id, objectType: 'task', objectId: t.id,
        plannedStart: t.plannedStart, plannedEnd: t.plannedEnd,
        durationDays: Math.max(1, Math.round((t.plannedEnd - t.plannedStart) / 86400000)),
        hours: t.est
      });
    });
  }

  // 标签
  const tagPool = type === 'RD'
    ? [['核心系统', '#2F6BFF'], ['年度重点', '#D64545'], ['技术攻坚', '#7A4FD1']]
    : type === 'MK'
      ? [['品牌', '#D64545'], ['增长', '#2FA36B'], ['客户体验', '#2F6BFF']]
      : [['合规', '#D64545'], ['提效', '#2FA36B'], ['基础设施', '#7A4FD1']];
  tagPool.forEach(([name, color], i) => tags.push({ id: nid(), projectId: id, name, color, createdAt: addDays(start, i) }));

  // 工时
  {
    const startedTasks = projectTasks.filter(t => t.statusCategory !== 'todo');
    const eligible = startedTasks.length ? startedTasks : projectTasks;
    const logCount = active ? int(10, 16) : 7;
    for (let i = 0; i < logCount; i++) {
      const t = eligible[(i * 3 + index) % Math.max(1, eligible.length)];
      if (!t) continue;
      const u = team[(i + 1) % Math.min(team.length, 4)];
      const status = i % 7 === 0 ? 'submitted' : i % 9 === 0 ? 'rejected' : i % 11 === 0 ? 'draft' : 'approved';
      const logDate = addDays(TODAY, -int(0, 24));
      worklogs.push({
        id: nid(), projectId: id, taskId: t.id, user: u, date: logDate,
        hours: int(4, 8), type: pick(['dev', 'dev', 'test', 'meeting', 'other']),
        remark: `${t.title}：推进与问题处理`,
        status, approver: status === 'submitted' ? U.admin : status === 'approved' ? spec.mgr : null,
        approvedAt: status === 'approved' ? addDays(logDate, 1) : null,
        rejectReason: status === 'rejected' ? '工时描述不够具体，请补充工作内容' : null,
        createdAt: logDate
      });
    }
  }

  // 评论 / 附件
  {
    const cs = [
      { content: '当前方案与业务预期一致，建议补充异常场景的处理说明。', user: U.li },
      { content: '已按意见补充，等待下一次评审确认。', user: spec.mgr }
    ];
    const target = level1[1] || level1[0];
    if (target) {
      cs.forEach((c, i) => comments.push({
        id: nid(), projectId: id, targetType: 'task', targetId: target.id, content: c.content,
        parentId: null, creator: c.user, createdAt: addDays(TODAY, -2 + i)
      }));
    }
    attachments.push({
      id: nid(), projectId: id, targetType: 'task', targetId: target?.id || level1[0]?.id,
      fileName: `${spec.key}-需求确认单.pdf`, size: int(120, 900) * 1024, uploader: spec.mgr,
      createdAt: addDays(TODAY, -3)
    });
    if (documents.length) {
      const doc = documents[documents.length - 1];
      attachments.push({
        id: nid(), projectId: id, targetType: 'document', targetId: doc.id,
        fileName: `${spec.key}-会议纪要.docx`, size: int(60, 400) * 1024, uploader: U.wang,
        createdAt: addDays(TODAY, -1)
      });
    }
  }

  // 活动
  {
    const acts = [
      ['task', projectTasks[1]?.id, 'create', '创建任务'],
      ['task', projectTasks[2]?.id, 'transition', '任务流转'],
      ['risk', risks[0]?.id, 'create', '登记风险'],
      ['worklog', worklogs[0]?.id, 'update', '审批工时'],
      ['change', changes[0]?.id, 'create', '提交变更'],
      ['milestone', milestones[0]?.id, 'update', '更新里程碑']
    ];
    acts.forEach(([type, targetId, action, text], i) => {
      if (!targetId) return;
      activities.push({
        id: nid(), projectId: id, targetType: type, targetId, action,
        diffs: JSON.stringify([{ field: 'status', before: null, after: action === 'transition' ? 'doing' : 'created' }]),
        operator: i % 2 === 0 ? spec.mgr : U.admin,
        createdAt: addDays(TODAY, -int(0, 18)), text
      });
    });
  }

  // 通知（发给 admin，形成待办中心）
  if (index % 2 === 0) {
    const t = level1.find(x => x.assignee.id === U.admin.id) || level1[0];
    const r = risks[0];
    const c = changes[0];
    notifications.push({
      id: nid(), user: U.admin, projectId: id, event: 'task_assigned', title: '任务指派',
      content: `「${t?.title || spec.name}」已指派给你，计划 ${ds(t?.plannedEnd || TODAY)} 完成。`,
      targetType: 'task', targetId: t?.id, read: false, at: addHours(-int(2, 30))
    });
    if (r) notifications.push({
      id: nid(), user: U.admin, projectId: id, event: 'risk_alert', title: '高分风险预警',
      content: `项目「${spec.name}」出现${r.level === 'red' ? '红色' : '黄色'}风险：${r.desc.slice(0, 40)}`,
      targetType: 'risk', targetId: r.id, read: index % 4 === 0, at: addHours(-int(4, 60))
    });
    if (c) notifications.push({
      id: nid(), user: U.admin, projectId: id, event: 'change_submit', title: '变更请求待决议',
      content: `「${spec.name}」提交变更：${c.title}`,
      targetType: 'change', targetId: c.id, read: false, at: addHours(-int(1, 48))
    });
  }
  if (index % 3 === 0) {
    notifications.push({
      id: nid(), user: U.admin, projectId: id, event: 'worklog_submit', title: '工时待审批',
      content: `项目「${spec.name}」有新的工时提交待审批。`,
      targetType: 'worklog', targetId: worklogs.find(w => w.status === 'submitted')?.id,
      read: false, at: addHours(-int(1, 20))
    });
  }

  // 日快照（燃尽/CFD/EVM）
  {
    const days = active ? 35 : archived ? 25 : 14;
    // 剩余/总量只计叶子（与后端 fillTaskMetrics 口径一致，避免父子重复）
    const parentIds = new Set(projectTasks.filter(t => t.parentId != null).map(t => t.parentId));
    const leafTasks = projectTasks.filter(t => !parentIds.has(t.id));
    const totalHours = leafTasks.reduce((s, t) => s + t.est, 0);
    const totalPoints = leafTasks.reduce((s, t) => s + (t.points || 0), 0);
    for (let i = days - 1; i >= 0; i--) {
      const snapDate = day(-i);
      if (snapDate > TODAY) continue;
      const ratio = 1 - i / days;
      const remaining = archived ? 0 : Math.max(0, totalHours * (1 - (progress / 100) * ratio) + Math.sin(i) * totalHours * 0.02);
      const doneCount = round(projectTasks.length * (progress / 100) * ratio);
      const doingCount = Math.min(projectTasks.length - doneCount, Math.max(0, round(projectTasks.length * 0.18)));
      snapshots.push({
        id: nid(), projectId: id, date: snapDate,
        // 项目级口径固定 0（报表/组合/EVM 均按 iteration_id=0 读取），迭代燃尽另起行
        iterationId: 0,
        remainingHours: round(remaining), totalHours,
        remainingPoints: round(totalPoints * (1 - (progress / 100) * ratio)), totalPoints,
        counts: { todo: Math.max(0, projectTasks.length - doneCount - doingCount), doing: doingCount, done: doneCount, closed: 0 },
        pv: round(totalHours * ratio), ev: round(totalHours * (progress / 100) * ratio), ac: round(totalHours * (progress / 100) * ratio * 0.94),
        progress: round(progress * ratio), health: spec.health
      });
    }
    // active 迭代燃尽快照：按 iterationId 维度，从迭代容量线性收敛到当前剩余
    const activeIter = iters.find(it => it.status === 'active');
    if (active && activeIter) {
      const itTasks = projectTasks.filter(t => t.iterationId === activeIter.id);
      if (itTasks.length) {
        const itTotalHours = itTasks.reduce((s, t) => s + t.est, 0);
        const itTotalPoints = itTasks.reduce((s, t) => s + (t.points || 0), 0);
        const itRemainHours = itTasks.reduce((s, t) => s + t.remaining, 0);
        const itRemainPoints = itTasks.reduce((s, t) => s + (t.points || 0) * (1 - t.progress / 100), 0);
        for (let i = 13; i >= 0; i--) {
          const snapDate = day(-i);
          if (snapDate > TODAY) continue;
          // r：距今日的比例；越早剩余越多，今日收敛到当前剩余
          const r = 1 - i / 13;
          snapshots.push({
            id: nid(), projectId: id, date: snapDate,
            iterationId: activeIter.id,
            remainingHours: round(itRemainHours + (itTotalHours - itRemainHours) * (1 - r)),
            totalHours: itTotalHours,
            remainingPoints: round(itRemainPoints + (itTotalPoints - itRemainPoints) * (1 - r)),
            totalPoints: itTotalPoints,
            counts: { todo: 0, doing: 0, done: 0, closed: 0 },
            pv: itTotalHours, ev: round(itTotalHours * (1 - itRemainHours / Math.max(1, itTotalHours)) * r), ac: round(itTotalHours * (1 - itRemainHours / Math.max(1, itTotalHours)) * r * 0.94),
            progress: round((1 - itRemainHours / Math.max(1, itTotalHours)) * 100 * r), health: spec.health
          });
        }
      }
    }
  }

  projects.push({
    id, spec, start, end, progress, currentStage, archived, active,
    taskSeq: taskNo, stageRows, iters,
    riskSeq: risks.filter(r => r.projectId === id).length,
    issueSeq: issues.filter(x => x.projectId === id).length,
    changeSeq: changes.filter(c => c.projectId === id).length
  });
  projectTasks.forEach(t => tasks.push(t));
}

function addDays(d, n) {
  const x = new Date(d);
  x.setDate(x.getDate() + n);
  return x;
}
function addHours(h) {
  return addMinutes(new Date(), h * 60);
}

/* 先生成项目，再补任务（上面的函数一次完成） */
specs.forEach((s, i) => buildProject(s, i));

/* ---------------- SQL 输出 ---------------- */
const out = [];
out.push('-- 20261127-chenweihua：PM 丰富演示数据（自动生成，勿手改）');
out.push('-- 生成器：script/demo/gen-pm-demo.mjs；清空 PM 业务表后重建；配置表（类型/规则/日历/费率）保留。');
out.push('BEGIN;');
out.push(`
DELETE FROM pm_recycle; DELETE FROM pm_daily_snapshot; DELETE FROM pm_activity; DELETE FROM pm_notification;
DELETE FROM pm_attachment; DELETE FROM pm_comment; DELETE FROM pm_doc_version; DELETE FROM pm_document; DELETE FROM pm_doc_dir;
DELETE FROM pm_baseline_item; DELETE FROM pm_baseline; DELETE FROM pm_change; DELETE FROM pm_issue; DELETE FROM pm_risk;
DELETE FROM pm_worklog; DELETE FROM pm_task_user; DELETE FROM pm_task_dep; DELETE FROM pm_task; DELETE FROM pm_milestone;
DELETE FROM pm_iteration; DELETE FROM pm_stage; DELETE FROM pm_stakeholder; DELETE FROM pm_member; DELETE FROM pm_tag;
DELETE FROM pm_view_config; DELETE FROM pm_cost_record; DELETE FROM pm_budget_item; DELETE FROM pm_leave;
DELETE FROM pm_capacity; DELETE FROM pm_program; DELETE FROM pm_project;
`);

/* 容量与请假 */
const capRows = PEOPLE.map(u => ({ id: nid(), user: u, hours: u.id === U.qa.id ? 32 : 40 }));
capRows.forEach(c => out.push(
  `INSERT INTO pm_capacity (id,user_id,user_name,weekly_hours,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${c.id},${c.user.id},${q(c.user.name)},${c.hours},'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`
));
[U.zhang, U.li, U.wang].forEach((u, i) => {
  [3, 9, 16].slice(0, 1 + (i % 2)).forEach(off => {
    out.push(`INSERT INTO pm_leave (id,user_id,leave_date,hours,reason,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${nid()},${u.id},${q(ds(day(-off)))},8,${q(['年假', '事假', '调休'][i % 3])},'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
  });
});

/* 组合 */
programs.forEach(p => {
  out.push(`INSERT INTO pm_program (id,program_code,name,parent_id,owner_id,owner_name,description,status,sort_no,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${p.id},${q(p.code)},${q(p.name)},${p.parent ? p.parent : 'NULL'},${p.owner.id},${q(p.owner.name)},${q(p.desc)},'active',${programs.indexOf(p)},0,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});

/* 项目 */
projects.forEach(p => {
  const s = p.spec;
  out.push(`INSERT INTO pm_project (id,project_code,project_key,name,program_id,type_id,type_code,template_version,config_json,status,sponsor_id,sponsor_name,manager_id,manager_name,dept_id,visibility,priority,health,health_manual,health_reason,description,objectives,scope,business_case,planned_start,planned_end,actual_start,actual_end,forecast_end,progress,budget_total,current_stage_id,task_seq,risk_seq,issue_seq,change_seq,review_note,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (` +
    `${p.id},${q(s.code)},${q(s.key)},${q(s.name)},${s.program.id},${typeIdOf(s.type)},${q(s.type)},1,(SELECT config_json FROM pm_project_type WHERE id=${typeIdOf(s.type)}),` +
    `${q(s.status)},${s.sponsor.id},${q(s.sponsor.name)},${s.mgr.id},${q(s.mgr.name)},103,'public',${q(s.priority)},${q(s.health)},${q(s.health === 'green' ? '0' : '0')},` +
    `${q(healthReason(s))},${q(s.desc)},${q(s.objectives)},${q(s.scope)},${q(businessCase(s))},` +
    `${q(ds(p.start))},${q(ds(p.end))},${p.active || p.archived ? q(ds(p.start)) : 'NULL'},${p.archived ? q(ds(p.end)) : 'NULL'},${p.active && s.health !== 'green' ? q(ds(addDays(p.end, 12))) : 'NULL'},` +
    `${p.progress},${money(s.budget)},${p.currentStage ? p.currentStage.id : 'NULL'},${p.taskSeq},${p.riskSeq},${p.issueSeq},${p.changeSeq},${q(s.reviewNote || '')},0,'000000','admin',${q(dt(addDays(p.start, -14), 9))},'admin',CURRENT_TIMESTAMP,'0');`);
});

projects.forEach(p => {
  p.stageRows.forEach(st => {
    out.push(`INSERT INTO pm_stage (id,project_id,name,sort_no,planned_start,planned_end,actual_start,actual_end,gate_checklist_json,gate_result,gate_by,gate_at,status,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (` +
      `${st.id},${p.id},${q(st.name)},${st.sort},${q(ds(st.start))},${q(ds(st.end))},${st.actualStart ? q(ds(st.actualStart)) : 'NULL'},${st.actualEnd ? q(ds(st.actualEnd)) : 'NULL'},` +
      `${q(JSON.stringify(st.checklist))},${st.gateResult ? q(st.gateResult) : 'NULL'},${st.gateBy ? q(st.gateBy) : 'NULL'},${st.gateAt ? q(st.gateAt) : 'NULL'},${q(st.status)},0,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
  });
});

members.forEach(m => {
  out.push(`INSERT INTO pm_member (id,project_id,user_id,user_name,role_code,allocation,joined_at,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${m.id},${m.projectId},${m.user.id},${q(m.user.name)},${q(m.role)},${m.allocation},CURRENT_TIMESTAMP,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});

stakeholders.forEach(s => {
  out.push(`INSERT INTO pm_stakeholder (id,project_id,name,dept,role,influence,interest,strategy,expectation,user_id,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${s.id},${s.projectId},${q(s.name)},${q(s.dept)},${q(s.role)},${s.influence},${s.interest},${q(s.strategy)},${q(s.expectation)},NULL,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});

iterations.forEach(it => {
  out.push(`INSERT INTO pm_iteration (id,project_id,name,goal,start_date,end_date,capacity_points,capacity_hours,status,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${it.id},${it.projectId},${q(it.name)},${q(it.goal)},${q(ds(it.start))},${q(ds(it.end))},${it.points},${it.hours},${q(it.status)},0,'000000','admin',${q(dt(it.start, 9))},'admin',CURRENT_TIMESTAMP,'0');`);
});

tasks.forEach(t => {
  out.push(`INSERT INTO pm_task (id,project_id,task_no,task_code,title,item_type,parent_id,path,level,sort_no,rank,status,status_category,priority,assignee_id,assignee_name,creator_id,creator_name,planned_start,planned_end,baseline_start,baseline_end,actual_start,actual_end,estimated_hours,remaining_hours,consumed_hours,story_points,duration_days,progress,is_milestone,iteration_id,constraint_type,constraint_date,total_float,security_role,extra_json,tags,change_freeze,external_id,description,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (` +
    `${t.id},${t.projectId},${t.taskNo},${q(t.code)},${q(t.title)},${q(t.itemType)},${t.parentId ? t.parentId : 'NULL'},${q(t.path)},${t.level},${t.sort},${q(t.rank)},${q(t.status)},${q(t.statusCategory)},${q(t.priority)},` +
    `${t.assignee.id},${q(t.assignee.name)},${t.creator.id},${q(t.creator.name)},${q(ds(t.plannedStart))},${q(ds(t.plannedEnd))},${q(ds(t.plannedStart))},${q(ds(t.plannedEnd))},` +
    `${t.actualStart ? q(dt(t.actualStart, 9)) : 'NULL'},${t.actualEnd ? q(dt(t.actualEnd, 18)) : 'NULL'},${t.est},${t.remaining},${t.consumed},${t.points},${Math.max(1, Math.round((t.plannedEnd - t.plannedStart) / 86400000))},${t.progress},` +
    `${t.isMilestone ? q('1') : q('0')},${t.iterationId ? t.iterationId : 'NULL'},NULL,NULL,NULL,NULL,NULL,${q(t.tags || '')},NULL,NULL,${q(t.desc)},0,'000000','admin',${q(dt(addDays(t.plannedStart, -2), 10))},'admin',CURRENT_TIMESTAMP,'0');`);
});

taskDeps.forEach(d => {
  out.push(`INSERT INTO pm_task_dep (id,project_id,pred_id,succ_id,dep_type,lag_days,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${d.id},${d.projectId},${d.pred},${d.succ},${q(d.type)},${d.lag},'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});
taskUsers.forEach(t => {
  out.push(`INSERT INTO pm_task_user (id,task_id,user_id,user_name,kind,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${t.id},${t.taskId},${t.user.id},${q(t.user.name)},${q(t.kind)},'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});

milestones.forEach(m => {
  out.push(`INSERT INTO pm_milestone (id,project_id,name,planned_date,actual_date,owner_id,owner_name,deliverable,acceptor_id,acceptor_name,acceptance_status,task_id,description,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${m.id},${m.projectId},${q(m.name)},${q(ds(m.planned))},${m.actual ? q(ds(m.actual)) : 'NULL'},${m.owner.id},${q(m.owner.name)},${q(m.deliverable)},${m.acceptor.id},${q(m.acceptor.name)},${q(m.status)},NULL,${q(m.name + '交付与验收')},0,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});

worklogs.forEach(w => {
  out.push(`INSERT INTO pm_worklog (id,project_id,task_id,user_id,user_name,work_date,hours,work_type,remark,status,approver_id,approver_name,approved_at,reject_reason,red_flush_of,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${w.id},${w.projectId},${w.taskId},${w.user.id},${q(w.user.name)},${q(ds(w.date))},${w.hours},${q(w.type)},${q(w.remark)},${q(w.status)},${w.approver ? w.approver.id : 'NULL'},${w.approver ? q(w.approver.name) : 'NULL'},${w.approvedAt ? q(dt(w.approvedAt, 17)) : 'NULL'},${w.rejectReason ? q(w.rejectReason) : 'NULL'},NULL,0,'000000',${q(w.user.name === '管理员' ? 'admin' : w.user.id)},${q(dt(w.date, 19))},'admin',CURRENT_TIMESTAMP,'0');`);
});

risks.forEach(r => {
  out.push(`INSERT INTO pm_risk (id,project_id,risk_code,description,category,probability,impact,score,level,strategy,owner_id,owner_name,trigger_condition,response_task_id,status,issue_id,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${r.id},${r.projectId},${q(r.code)},${q(r.desc)},${q(r.category)},${r.p},${r.im},${r.score},${q(r.level)},${q(r.strategy)},${r.owner.id},${q(r.owner.name)},${q(r.trigger)},${r.responseTaskId ? r.responseTaskId : 'NULL'},${q(r.status)},NULL,0,'000000','admin',${q(dt(r.createdAt, 10))},'admin',CURRENT_TIMESTAMP,'0');`);
});

issues.forEach(i => {
  out.push(`INSERT INTO pm_issue (id,project_id,issue_code,title,description,issue_type,priority,reporter_id,reporter_name,owner_id,owner_name,target_date,escalation_path,status,risk_id,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${i.id},${i.projectId},${q(i.code)},${q(i.title)},${q(i.desc)},${q(i.type)},${q(i.priority)},${i.reporter.id},${q(i.reporter.name)},${i.owner.id},${q(i.owner.name)},${q(ds(i.target))},${q('项目经理 → 项目发起人')},${q(i.status)},NULL,0,'000000','admin',${q(dt(day(-int(4, 20)), 11))},'admin',CURRENT_TIMESTAMP,'0');`);
});

changes.forEach(c => {
  out.push(`INSERT INTO pm_change (id,project_id,change_code,title,source,description,reason,impact_scope,impact_days,impact_cost,impact_resource,impact_risk,status,decided_id,decided_name,decided_at,decision_note,implement_task_id,baseline_id,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${c.id},${c.projectId},${q(c.code)},${q(c.title)},${q(c.source)},${q(c.desc)},${q(c.reason)},${q(c.impactScope)},${c.impactDays},${money(c.impactCost)},${q(c.impactResource)},${q(c.impactRisk)},${q(c.status)},${c.decided ? c.decided.id : 'NULL'},${c.decided ? q(c.decided.name) : 'NULL'},${c.decidedAt ? q(dt(c.decidedAt, 16)) : 'NULL'},${c.note ? q(c.note) : 'NULL'},NULL,NULL,0,'000000','admin',${q(dt(c.createdAt, 10))},'admin',CURRENT_TIMESTAMP,'0');`);
});

budgets.forEach(b => {
  out.push(`INSERT INTO pm_budget_item (id,project_id,subject,stage_id,name,planned_amount,committed_amount,remark,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${b.id},${b.projectId},${q(b.subject)},${b.stageId ? b.stageId : 'NULL'},${q(b.name)},${money(b.planned)},${money(b.committed)},${q(b.remark)},0,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});
costs.forEach(c => {
  out.push(`INSERT INTO pm_cost_record (id,project_id,cost_date,subject,amount,voucher_oss_id,remark,source,source_id,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${c.id},${c.projectId},${q(ds(c.date))},${q(c.subject)},${money(c.amount)},NULL,${q(c.remark)},${q(c.source)},NULL,'000000','admin',${q(dt(c.date, 15))},'admin',CURRENT_TIMESTAMP,'0');`);
});

baselines.forEach(b => {
  out.push(`INSERT INTO pm_baseline (id,project_id,version_no,name,change_id,frozen_id,frozen_name,frozen_at,remark,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${b.id},${b.projectId},${b.versionNo},${q(b.name)},NULL,${b.frozenBy.id},${q(b.frozenBy.name)},${q(dt(b.frozenAt, 17))},${q(b.remark)},'000000','admin',${q(dt(b.frozenAt, 17))},'admin',CURRENT_TIMESTAMP,'0');`);
});
baselineItems.forEach(b => {
  out.push(`INSERT INTO pm_baseline_item (id,baseline_id,project_id,object_type,object_id,planned_start,planned_end,duration_days,estimated_hours,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${b.id},${b.baselineId},${b.projectId},${q(b.objectType)},${b.objectId},${q(ds(b.plannedStart))},${q(ds(b.plannedEnd))},${b.durationDays},${b.hours},'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});

docDirs.forEach(d => {
  out.push(`INSERT INTO pm_doc_dir (id,project_id,parent_id,name,sort_no,readonly_role,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${d.id},${d.projectId},NULL,${q(d.name)},${d.sort},NULL,'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});
documents.forEach(d => {
  out.push(`INSERT INTO pm_document (id,project_id,dir_id,name,current_version,oss_id,file_name,file_size,doc_type,task_id,milestone_id,acceptance_status,acceptor_id,uploader_id,uploader_name,version,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${d.id},${d.projectId},${d.dirId},${q(d.name)},${d.currentVersion},NULL,${q(d.name)},${int(120, 2400) * 1024},${q(d.docType)},NULL,NULL,${q(d.accept)},${U.wang.id},${d.uploader.id},${q(d.uploader.name)},0,'000000','admin',${q(dt(d.createdAt, 14))},'admin',CURRENT_TIMESTAMP,'0');`);
});
docVersions.forEach(v => {
  out.push(`INSERT INTO pm_doc_version (id,document_id,version_no,oss_id,file_name,file_size,uploader_id,uploader_name,remark,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${v.id},${v.documentId},${v.versionNo},NULL,${q(v.fileName)},${v.size},${v.uploader.id},${q(v.uploader.name)},${q(v.remark)},'000000','admin',${q(dt(v.createdAt, 15))},'admin',CURRENT_TIMESTAMP,'0');`);
});

tags.forEach(t => {
  out.push(`INSERT INTO pm_tag (id,project_id,name,color,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${t.id},${t.projectId},${q(t.name)},${q(t.color)},'000000','admin',CURRENT_TIMESTAMP,'admin',CURRENT_TIMESTAMP,'0');`);
});
comments.forEach(c => {
  out.push(`INSERT INTO pm_comment (id,project_id,target_type,target_id,content,mentions,parent_id,creator_id,creator_name,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${c.id},${c.projectId},${q(c.targetType)},${c.targetId},${q(c.content)},NULL,NULL,${c.creator.id},${q(c.creator.name)},'000000',${q(c.creator.name === '管理员' ? 'admin' : c.creator.id)},${q(dt(c.createdAt, 11))},'admin',CURRENT_TIMESTAMP,'0');`);
});
attachments.forEach(a => {
  out.push(`INSERT INTO pm_attachment (id,project_id,target_type,target_id,oss_id,file_name,file_size,uploader_id,uploader_name,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${a.id},${a.projectId},${q(a.targetType)},${a.targetId},NULL,${q(a.fileName)},${a.size},${a.uploader.id},${q(a.uploader.name)},'000000','admin',${q(dt(a.createdAt, 16))},'admin',CURRENT_TIMESTAMP,'0');`);
});

notifications.forEach(x => {
  out.push(`INSERT INTO pm_notification (id,user_id,project_id,event_type,title,content,target_type,target_id,is_read,tenant_id,create_by,create_time,update_by,update_time,del_flag) VALUES (${x.id},${x.user.id},${x.projectId},${q(x.event)},${q(x.title)},${q(x.content)},${q(x.targetType)},${x.targetId ? x.targetId : 'NULL'},${q(x.read ? '1' : '0')},'000000','system',${q(x.at.toISOString().slice(0, 19).replace('T', ' '))},'system',CURRENT_TIMESTAMP,'0');`);
});

activities.forEach(a => {
  out.push(`INSERT INTO pm_activity (id,project_id,target_type,target_id,action,field_diffs,operator_id,operator_name,tenant_id,create_time,create_by) VALUES (${a.id},${a.projectId},${q(a.targetType)},${a.targetId},${q(a.action)},${q(a.diffs)},${a.operator.id},${q(a.operator.name)},'000000',${q(dt(a.createdAt, int(9, 18)))},${q(a.operator.name === '管理员' ? 'admin' : a.operator.id)});`);
});

snapshots.forEach(s => {
  out.push(`INSERT INTO pm_daily_snapshot (id,project_id,snapshot_date,iteration_id,remaining_hours,total_hours,remaining_points,total_points,status_counts_json,pv,ev,ac,progress,health,tenant_id,create_by,create_time,update_by,update_time) VALUES (${s.id},${s.projectId},${q(ds(s.date))},${s.iterationId ? s.iterationId : 0},${s.remainingHours},${s.totalHours},${s.remainingPoints},${s.totalPoints},${q(JSON.stringify(s.counts))},${s.pv},${s.ev},${s.ac},${s.progress},${q(s.health)},'000000','system',${q(dt(s.date, 23))},'system',${q(dt(s.date, 23))});`);
});

out.push('COMMIT;');

/* 回收站演示批次：真实软删行 + pm_recycle 批次，恢复/清理链路可直接演示 */
function softDeleteBatch(targetType, table, row, name, deletedAt, extraTables = {}) {
  for (const [t, ids] of Object.entries(extraTables)) {
    if (ids && ids.length) out.push(`UPDATE ${t} SET del_flag='1' WHERE id IN (${ids.join(',')});`);
  }
  out.push(`UPDATE ${table} SET del_flag='1', update_time=CURRENT_TIMESTAMP WHERE id=${row.id};`);
  const cascade = { [table]: [row.id], ...extraTables };
  out.push(`INSERT INTO pm_recycle (id,project_id,target_type,target_id,target_name,cascade_json,deleted_by,deleted_name,deleted_at,tenant_id,create_by,create_time) VALUES (${nid()},${row.projectId},${q(targetType)},${row.id},${q(name)},${q(JSON.stringify(cascade))},${U.admin.id},'管理员',${q(dt(deletedAt, 16))},'000000','admin',CURRENT_TIMESTAMP);`);
}
const hasChild = new Set(tasks.filter(t => t.parentId).map(t => t.parentId));
out.push('BEGIN;');
const recycleTasks = tasks.filter(t => !t.parentId && !hasChild.has(t.id)).filter((_, i) => i === 9 || i === 33);
recycleTasks.forEach((t, i) => softDeleteBatch('task', 'pm_task', t, t.title, day(-(2 + i * 3))));
if (risks[1]) softDeleteBatch('risk', 'pm_risk', risks[1], risks[1].desc, day(-6));
if (documents[2]) {
  const doc = documents[2];
  const vers = docVersions.filter(v => v.documentId === doc.id).map(v => v.id);
  softDeleteBatch('document', 'pm_document', doc, doc.name, day(-9), { pm_doc_version: vers });
}
out.push('COMMIT;');

function healthReason(s) {
  if (s.health === 'red') return '进度与成本双预警：关键任务延期且外包成本超支';
  if (s.health === 'yellow') return '进度偏差预警：接口联调与需求评审较计划滞后';
  return '进度、成本与质量均在阈值内';
}
function businessCase(s) {
  return `预计带来${s.type === 'MK' ? '品牌曝光与线索增长' : s.type === 'EN' ? '运营效率与合规水平提升' : '流程效率提升与人力成本节约'}，投入产出比经立项评审通过。`;
}

writeFileSync(OUT, out.join('\n') + '\n', 'utf8');
console.log('projects', projects.length, 'tasks', tasks.length, 'worklogs', worklogs.length, 'risks', risks.length,
  'issues', issues.length, 'changes', changes.length, 'snapshots', snapshots.length, 'notifications', notifications.length);
console.log('sql bytes', Buffer.byteLength(out.join('\n')));