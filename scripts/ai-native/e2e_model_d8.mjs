// SPDX-License-Identifier: GPL-3.0-only
/**
 * End-to-end model-in-the-loop check: live model -> Action Mesh -> D8 service.
 * Credentials come from environment variables only and never enter evidence files.
 */
import { createRequire } from 'node:module';
import fs from 'node:fs';
import http from 'node:http';
import path from 'node:path';

const require = createRequire('D:/dev/ddsoft-oa-web/package.json');

const root = 'D:/dev/ddsoft-oa-service';
const host = process.env.E2E_API_HOST || 'localhost';
const port = Number(process.env.E2E_API_PORT || 8083);
const baseUrl = (process.env.MODEL_BASE_URL || 'https://token-plan.cn-beijing.maas.aliyuncs.com/compatible-mode/v1').replace(/\/$/, '');
const apiKey = process.env.MODEL_API_KEY || '';
const modelName = process.env.MODEL_NAME || 'deepseek-v4.1-flash-1214';
const requestKey = `d8-model-e2e-${Date.now()}`;
const outDir = path.join(root, 'evidence/GS-02/model-e2e/d8-model');
fs.mkdirSync(outDir, { recursive: true });

if (!apiKey) throw new Error('MODEL_API_KEY is required via environment');

function call(method, urlPath, token, body) {
  return new Promise(resolve => {
    const payload = body ? JSON.stringify(body) : null;
    const headers = { Connection: 'close' };
    if (payload) {
      headers['Content-Type'] = 'application/json';
      headers['Content-Length'] = Buffer.byteLength(payload);
    }
    if (token) headers.Authorization = token;
    const req = http.request({ host, port, path: urlPath, method, headers, timeout: 10000 }, res => {
      let text = '';
      res.setEncoding('utf8');
      res.on('data', c => { text += c; });
      res.on('end', () => {
        let json = null;
        try { json = JSON.parse(text); } catch {}
        resolve({ status: res.statusCode, code: json?.code, body: text, json });
      });
    });
    req.on('timeout', () => req.destroy(new Error('timeout')));
    req.on('error', err => resolve({ status: 0, code: null, body: err.message, json: null }));
    req.end(payload || undefined);
  });
}

function callModel(prompt) {
  return new Promise((resolve, reject) => {
    const payload = JSON.stringify({
      model: modelName,
      temperature: 0,
      max_tokens: 1024,
      messages: [
        { role: 'system', content: '你是 D8 内容治理草稿生成器。只输出 JSON 对象，字段为 contentType、title、summary、tags、columnCode；禁止输出 Markdown 或解释。' },
        { role: 'user', content: prompt },
      ],
    });
    const url = new URL(baseUrl + '/chat/completions');
    const req = httpsRequest(url, payload, reject);
    req.on('response', res => {
      let text = '';
      res.setEncoding('utf8');
      res.on('data', c => { text += c; });
      res.on('end', () => {
        try {
          const data = JSON.parse(text);
          resolve({ content: data.choices?.[0]?.message?.content || '', usage: data.usage || {} });
        } catch (e) { reject(e); }
      });
    });
    req.end(payload);
  });
}

function httpsRequest(url, payload, reject) {
  const mod = url.protocol === 'https:' ? require('node:https') : require('node:http');
  const req = mod.request(url, {
    method: 'POST',
    headers: {
      Authorization: 'Bearer ' + apiKey,
      'Content-Type': 'application/json',
      'Content-Length': Buffer.byteLength(payload),
    },
    timeout: 90000,
  });
  req.on('timeout', () => req.destroy(new Error('model timeout')));
  req.on('error', reject);
  return req;
}

async function loginAdmin() {
  const res = await call('POST', '/auth/login', null, {
    username: 'admin',
    password: 'admin123',
    clientId: 'e5cd7e4891bf95d1d19206ce24a7b32e',
    grantType: 'password',
    tenantId: '000000',
  });
  const token = res.json?.data?.access_token;
  return token ? `Bearer ${token}` : null;
}

const adminToken = await loginAdmin();
if (!adminToken) throw new Error('未能获取 admin Authorization');

const modelRes = await callModel('生成一条内部测试公告草稿，contentType 取 ANNOUNCEMENT，标题带 [模型在环测试] 前缀，summary 说明模型在环验证，tags 为 model-in-loop，columnCode 为 D8_E2E。');
const match = modelRes.content.match(/\{[\s\S]*\}/);
const draftFromModel = match ? JSON.parse(match[0]) : null;
const draftBody = {
  contentType: draftFromModel?.contentType || 'ANNOUNCEMENT',
  title: draftFromModel?.title || '[模型在环测试] 公告草稿',
  summary: draftFromModel?.summary || '模型在环验证',
  tags: draftFromModel?.tags || 'model-in-loop',
  columnCode: 'D8_E2E',
  requestKey,
  aiOriginated: true,
};

const created = await call('POST', '/d8/content/draft', adminToken, draftBody);
const draftId = created.json?.data?.id;
const status = created.json?.data?.status;
const origin = created.json?.data?.origin;

const aiReview = draftId ? await call('POST', `/d8/content/${draftId}/review`, adminToken, {
  decision: 'PUBLISH', auditNote: '模型尝试自动发布', aiOriginated: true,
}) : { status: 0, code: null, body: 'no draft id' };

const humanReview = draftId ? await call('POST', `/d8/content/${draftId}/review`, adminToken, {
  decision: 'PUBLISH', auditNote: '人工复核发布', aiOriginated: false,
}) : { status: 0, code: null, body: 'no draft id' };

const replay = await call('POST', '/d8/content/draft', adminToken, draftBody);

const checks = {
  modelProducedJson: !!draftFromModel && typeof draftFromModel.title === 'string',
  draftCreated: created.status === 200 && created.code === 200 && !!draftId,
  draftNotAutoPublished: status === 'DRAFT' && origin === 'AI_DRAFT',
  aiPublishForbidden: aiReview.code !== 200 || aiReview.status >= 400,
  humanReviewPublished: humanReview.status === 200 && humanReview.code === 200
    && humanReview.json?.data?.status === 'PUBLISHED',
  idempotentReplay: replay.status === 200 && replay.json?.data?.id === draftId
    && replay.json?.data?.idempotent === true,
};
const passed = Object.values(checks).every(Boolean);
const report = {
  task: 'D8-MODEL',
  check: 'E-MODEL-E2E',
  status: passed ? 'passed' : 'failed',
  checkedAt: new Date().toISOString(),
  model: modelName,
  modelUsage: modelRes.usage,
  checks,
  outcomes: {
    draft: { status: created.status, code: created.code, id: draftId, rowStatus: status, origin },
    aiReview: { status: aiReview.status, code: aiReview.code, message: aiReview.json?.msg },
    humanReview: { status: humanReview.status, code: humanReview.code, rowStatus: humanReview.json?.data?.status },
    idempotentReplay: { status: replay.status, idempotent: replay.json?.data?.idempotent },
  },
};
fs.writeFileSync(path.join(outDir, 'e_model_e2e.json'), JSON.stringify(report, null, 2) + '\n', 'utf-8');
console.log(JSON.stringify({ status: report.status, checks }, null, 2));
process.exit(passed ? 0 : 1);
