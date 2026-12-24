// SPDX-License-Identifier: GPL-3.0-only
/**
 * DDSOFT OA Action Gateway TypeScript SDK 示例（D1-03-01 / E-DOC）。
 * 面向插件 / 数字员工：带 request_key 幂等、风险分级确认卡，不绕过 HITL 闸门。
 * 仅使用浏览器/Node 原生 fetch，可直接复制集成。
 */

export interface ActionInvokeResult {
  status: 'SUCCESS' | 'PENDING_CONFIRMATION' | 'DRY_RUN' | 'FAILED';
  action?: string;
  risk?: 'L0' | 'L1' | 'L2' | 'L3' | 'L4';
  hitlId?: number;
  confirmCode?: string;
  idempotentReplay?: boolean;
  confirmCard?: Record<string, unknown>;
  result?: Record<string, unknown>;
  code?: string;
  message?: string;
}

export class ActionGatewayClient {
  constructor(private readonly baseUrl: string, private readonly token: string) {}

  private async request<T>(path: string, init: RequestInit = {}): Promise<T> {
    const resp = await fetch(`${this.baseUrl.replace(/\/$/, '')}${path}`, {
      ...init,
      headers: {
        Authorization: `Bearer ${this.token}`,
        'Content-Type': 'application/json; charset=UTF-8',
        ...(init.headers || {}),
      },
    });
    const data = await resp.json();
    if (!resp.ok) throw new Error(`Action Gateway HTTP ${resp.status}: ${JSON.stringify(data)}`);
    return data as T;
  }

  /** 发现能力目录：agent=true 只返回允许智能体调用且非 L4 的能力。 */
  discover(agent = true, risk?: string): Promise<{ total: number; actions: unknown[] }> {
    const q = new URLSearchParams({ agentAllowed: String(agent) });
    if (risk) q.set('risk', risk);
    return this.request(`/action/manifest?${q}`);
  }

  /** 无副作用预演：返回校验结果与影响预览。 */
  dryRun(action: string, args: Record<string, unknown>): Promise<ActionInvokeResult> {
    return this.request('/action/invoke', {
      method: 'POST',
      body: JSON.stringify({
        action,
        args,
        requestKey: `dryrun-${crypto.randomUUID()}`,
        dryRun: true,
        caller: 'agent',
      }),
    });
  }

  /**
   * 调用 Action：每次业务提交生成新的 request_key；重试同一笔业务必须复用同一 request_key。
   * 返回 PENDING_CONFIRMATION 时展示 confirmCard，由人确认后带 confirmCode 再提交。
   */
  invoke(
    action: string,
    args: Record<string, unknown>,
    options: { agent?: boolean; requestKey?: string; confirmCode?: string } = {},
  ): Promise<ActionInvokeResult> {
    return this.request('/action/invoke', {
      method: 'POST',
      body: JSON.stringify({
        action,
        args,
        requestKey: options.requestKey || crypto.randomUUID(),
        agent: options.agent ?? true,
        caller: options.agent === false ? 'classic' : 'agent',
        ...(options.confirmCode ? { confirmCode: options.confirmCode } : {}),
      }),
    });
  }

  /** 人工审批 / 双人复核推进。 */
  confirm(hitlId: number, decision: 'APPROVE' | 'REJECT' | 'ESCALATE', approverId?: number, dualReview = false) {
    return this.request(`/action/hitl/${hitlId}/confirm`, {
      method: 'POST',
      body: JSON.stringify({ decision, dualReview, ...(approverId ? { approverId } : {}) }),
    });
  }
}

// 演示用法
const client = new ActionGatewayClient('https://<host>', '<bearer-token>');
const preview = await client.dryRun('collab.task.create', { title: '季度复盘' });
const outcome = await client.invoke('collab.task.create', { title: '季度复盘' }, { agent: false });
if (outcome.status === 'PENDING_CONFIRMATION') {
  // 展示 outcome.confirmCard，用户确认后：
  // await client.invoke('collab.task.create', { title: '季度复盘' },
  //   { agent: false, requestKey: '<same-key>', confirmCode: outcome.confirmCode });
}
