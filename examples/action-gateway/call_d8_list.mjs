// SPDX-License-Identifier: GPL-3.0-only
/**
 * Action Gateway 最小调用示例（只读）。
 *
 * 用法：DDSOFT_BASE_URL=http://localhost:8083 DDSOFT_TOKEN="<Authorization>" \
 *       node examples/action-gateway/call_d8_list.mjs
 * 令牌由前端登录后获取，禁止写入源码或仓库配置。
 */
const baseUrl = (process.env.DDSOFT_BASE_URL || 'http://localhost:8083').replace(/\/$/, '');
const token = process.env.DDSOFT_TOKEN;
if (!token) {
  console.error('缺少环境变量 DDSOFT_TOKEN');
  process.exit(2);
}

const res = await fetch(`${baseUrl}/d8/content/list?contentType=NEWS`, {
  headers: { Authorization: token },
});
const json = await res.json();
if (res.status !== 200 || json.code !== 200) {
  console.error(`调用失败: http=${res.status} code=${json.code} msg=${json.msg || ''}`);
  process.exit(1);
}
console.log(` success: ${Array.isArray(json.data) ? json.data.length : 0} 条内容治理记录`);
