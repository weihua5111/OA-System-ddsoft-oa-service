/**
 * FlowEngine OA —— D3 流程域 5000 并发容量压测脚本（k6）
 *
 * 对应：AI-NATIVE 4.0 规范 §13.1 并发能力（5000 并发）与 WORKFLOW-AI-NATIVE-4.0-PLAN.md P2-4 D-08。
 * 说明：本机开发实例（单节点 dev 配置）无法达成 5000 并发；本脚本用于可控压测环境执行并落盘，
 *       未在压测环境真实执行前，D-08 的 5000 并发项如实保留 FAIL（见 spec/adr/ADR-010-*.md）。
 *
 * 【前置条件】
 *   1) 压测机安装 k6：https://grafana.com/docs/k6/latest/set-up/install-k6/
 *   2) 准备压测账号文件 accounts.csv（每行：用户名,密码,租户ID），建议 >=100 个账号，
 *      账号数应不少于并发 VU 数，避免同一账号并发登录互踢。
 *   3) 目标环境为可控压测环境（推荐 4C+ / 多节点 / 独立 PostgreSQL，按容量方案调优）。
 *   4) 确认目标实例上 D3 读接口可访问（GET /d3/workflow-model/list 等需登录态）。
 *
 * 【运行示例】
 *   # 冒烟（验证账号/脚本/接口连通）
 *   k6 run -e BASE_URL=http://target:8083 -e CLIENT_ID=<clientId> -e MODE=smoke \
 *          -e ACCOUNTS_FILE=./accounts.csv scripts/ai-native/k6-d3-workflow-5000.js
 *   # 阶梯爬坡 100→500→2000→5000 VU，找容量拐点
 *   k6 run -e BASE_URL=http://target:8083 -e CLIENT_ID=<clientId> -e MODE=ramp \
 *          -e ACCOUNTS_FILE=./accounts.csv scripts/ai-native/k6-d3-workflow-5000.js
 *   # 5000 并发稳态 30 分钟（验收档）
 *   k6 run -e BASE_URL=http://target:8083 -e CLIENT_ID=<clientId> -e MODE=steady5000 \
 *          -e ACCOUNTS_FILE=./accounts.csv scripts/ai-native/k6-d3-workflow-5000.js
 *
 * 【场景与接口】
 *   - D3-01-01 GET /d3/workflow-model/list
 *   - D3-01-02 GET /d3/workflow-instance/list
 *   - D3-01-03 GET /d3/wf-ai-orch/list
 *   - D3-01-04 POST /action/invoke（workflow.todo.list，只读 Action；与单机 perf 的读路径一致）
 *   权重为 D3 域内经验配比；上线前应按 Nginx access log Top 接口与真实占比通过 WEIGHTS 覆盖。
 *   注意：POST /action/invoke 会经过网关调用单/审计链路（读动作同样产生调用记录），
 *   5000 并发稳态下写入量较大；如只想压纯读控制器，可把 actionReadWeight 设为 0。
 *
 * 【阈值】
 *   §13.1 简单查询 API：P95 <= 300ms、P99 <= 1000ms；HTTP/业务错误率 <= 0.1%。
 *   脚本只负责压测与判定，不修改服务端状态；真实写事务压测由 live_d3_http_perf_tasks.py
 *   以唯一前缀执行并在结束后清理（不在本 k6 脚本中执行写库）。
 */

import http from 'k6/http';
import { check, sleep, fail } from 'k6';
import { Rate, Trend, Counter } from 'k6/metrics';
import { SharedArray } from 'k6/data';
import papaparse from 'https://jslib.k6.io/papaparse/5.1.1/index.js';

const BASE_URL = __ENV.BASE_URL || 'http://127.0.0.1:8083';
const CLIENT_ID = __ENV.CLIENT_ID || '';
const GRANT_TYPE = __ENV.GRANT_TYPE || 'password';
const MODE = __ENV.MODE || 'smoke';
const ACCOUNTS_FILE = __ENV.ACCOUNTS_FILE || './accounts.csv';
const ACTION_READ_WEIGHT = __ENV.ACTION_READ_WEIGHT !== undefined ? Number(__ENV.ACTION_READ_WEIGHT) : 40;
const SLEEP_MIN = __ENV.SLEEP_MIN !== undefined ? Number(__ENV.SLEEP_MIN) : 6;
const SLEEP_MAX = __ENV.SLEEP_MAX !== undefined ? Number(__ENV.SLEEP_MAX) : 12;

const accounts = new SharedArray('accounts', function () {
  try {
    return papaparse.parse(open(ACCOUNTS_FILE), { header: false, skipEmptyLines: true }).data
      .map((row) => ({
        username: String(row[0] || '').trim(),
        password: String(row[1] || '').trim(),
        tenantId: String(row[2] || '000000').trim(),
      }))
      .filter((a) => a.username && a.password);
  } catch (e) {
    fail(`缺少压测账号文件 ${ACCOUNTS_FILE}（格式：用户名,密码,租户ID，每行一个）`);
  }
});
if (!accounts.length) {
  fail(`账号文件 ${ACCOUNTS_FILE} 为空`);
}

const ENDPOINTS = [
  { method: 'GET', path: '/d3/workflow-model/list', weight: 20, name: 'd3_workflow_model_list' },
  { method: 'GET', path: '/d3/workflow-instance/list', weight: 20, name: 'd3_workflow_instance_list' },
  { method: 'GET', path: '/d3/wf-ai-orch/list', weight: 20, name: 'd3_wf_ai_orch_list' },
  { method: 'POST', path: '/action/invoke', weight: Math.max(0, ACTION_READ_WEIGHT), name: 'workflow_todo_list_action' },
];
const TOTAL_WEIGHT = ENDPOINTS.reduce((sum, ep) => sum + ep.weight, 0);

const loginDuration = new Trend('d3_login_duration', true);
const loginFailed = new Rate('d3_login_failed');
const bizError = new Rate('d3_biz_error');
const totalRequests = new Counter('d3_requests_total');

const scenarios = {
  smoke: {
    executor: 'constant-vus',
    vus: 5,
    duration: '30s',
    exec: 'browse',
  },
  ramp: {
    executor: 'ramping-vus',
    startVUs: 100,
    stages: [
      { duration: '2m', target: 500 },
      { duration: '10m', target: 500 },
      { duration: '2m', target: 2000 },
      { duration: '10m', target: 2000 },
      { duration: '2m', target: 5000 },
      { duration: '10m', target: 5000 },
      { duration: '1m', target: 0 },
    ],
    exec: 'browse',
  },
  steady5000: {
    executor: 'constant-vus',
    vus: 5000,
    duration: '30m',
    exec: 'browse',
  },
};

const thresholds = MODE === 'smoke'
  ? { http_req_duration: ['p(95)<3000'], http_req_failed: ['rate<0.01'], d3_biz_error: ['rate<0.01'] }
  : {
      http_req_duration: ['p(95)<300', 'p(99)<1000'],
      http_req_failed: ['rate<0.001'],
      d3_biz_error: ['rate<0.001'],
      d3_login_failed: ['rate<0.01'],
    };

export const options = {
  scenarios: { [MODE]: scenarios[MODE] || scenarios.smoke },
  thresholds,
  noConnectionReuse: false,
  discardResponseBodies: false,
  summaryTrendStats: ['avg', 'min', 'med', 'p(90)', 'p(95)', 'p(99)', 'max'],
};

function pickEndpoint() {
  let r = Math.random() * TOTAL_WEIGHT;
  for (const ep of ENDPOINTS) {
    r -= ep.weight;
    if (r <= 0) return ep;
  }
  return ENDPOINTS[0];
}

function accountForVu() {
  return accounts[(__VU - 1) % accounts.length];
}

let vuToken = null;

function doLogin() {
  const acc = accountForVu();
  const payload = JSON.stringify({
    clientId: CLIENT_ID,
    grantType: GRANT_TYPE,
    tenantId: acc.tenantId,
    username: acc.username,
    password: acc.password,
    browser: 'k6',
    os: 'linux',
  });
  const res = http.post(`${BASE_URL}/auth/login`, payload, {
    headers: { 'Content-Type': 'application/json', clientid: CLIENT_ID },
    tags: { name: 'login' },
  });
  let token = null;
  try {
    const body = res.json();
    if (body && body.code === 200 && body.data) {
      token = body.data.access_token || body.data.accessToken || body.data.token;
    }
  } catch (e) {
    token = null;
  }
  loginDuration.add(res.timings.duration);
  const ok = res.status === 200 && !!token;
  loginFailed.add(!ok);
  if (!ok) {
    console.error(`d3 login failed status=${res.status} hasToken=${!!token}`);
  }
  return token;
}

function ensureToken() {
  if (!vuToken) vuToken = doLogin();
  return vuToken;
}

function authParams(token, extraBody) {
  return {
    headers: {
      Authorization: `Bearer ${token}`,
      'Content-Type': 'application/json',
      Accept: 'application/json',
      clientid: CLIENT_ID,
    },
    body: extraBody,
  };
}

export function browse() {
  const token = ensureToken();
  if (!token) {
    sleep(1);
    return;
  }
  const ep = pickEndpoint();
  let res;
  if (ep.method === 'GET') {
    res = http.get(`${BASE_URL}${ep.path}`, authParams(token), { tags: { name: ep.name } });
  } else {
    const payload = JSON.stringify({
      action: 'workflow.todo.list',
      args: { limit: 10 },
      requestKey: `k6-d3-${__VU}-${__ITER}-${Date.now()}`,
      caller: 'k6-d3-perf',
      agent: false,
    });
    res = http.post(`${BASE_URL}${ep.path}`, payload, { ...authParams(token), tags: { name: ep.name } });
  }
  totalRequests.add(1);
  const ok = check(res, {
    [`${ep.name} status 200`]: (r) => r.status === 200,
    [`${ep.name} business ok`]: (r) => {
      if (r.status !== 200) return false;
      try {
        const b = r.json();
        if (ep.method === 'POST') {
          const inner = b && b.data;
          return b && b.code === 200 && inner && inner.status === 'SUCCESS';
        }
        return b && b.code === 200;
      } catch (e) {
        return false;
      }
    },
  });
  bizError.add(!ok);
  if (res.status === 401) {
    vuToken = null;
  }
  sleep(SLEEP_MIN + Math.random() * Math.max(0, SLEEP_MAX - SLEEP_MIN));
}
