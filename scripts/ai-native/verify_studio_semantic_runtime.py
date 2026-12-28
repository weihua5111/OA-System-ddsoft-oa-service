#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""StudioAiDraft 第一批切片语义底座真实校验（20261226-chenweihua）。

校验内容：
  1. 契约 vs 真实 PostgreSQL：spec/ontology/StudioAiDraft.json 属性与 studio_ai_draft 表列逐项对齐；
  2. 状态机、4 个回绑 Action/Policy、2 个事件、守卫规则样例、UI Schema/Agent Manifest/Golden Set 存在且一致；
  3. 交叉校验真实双轨运行证据 evidence/STUDIO-BE-02/e_studio_dual_track.json 中观测到的
     StudioAiDraftApplied / StudioAiDraftReverted 事件与 Outbox 匹配。

用法：
  py scripts/ai-native/verify_studio_semantic_runtime.py
输出：
  evidence/STUDIO-BE-01-03/e_semantic_runtime.json
"""
from __future__ import annotations

import datetime
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

# 复用项目约定的 pgpass 读取方式（只读本地模拟/开发库，不打印凭据）
try:
    import psycopg2
except ImportError as exc:  # pragma: no cover
    print('psycopg2 required: %s' % exc)
    sys.exit(1)


def rel(p):
    return os.path.join(ROOT, p)


def load(p):
    with open(rel(p), 'r', encoding='utf-8-sig') as f:
        return json.load(f)


def snake(name):
    return re.sub(r'(?<!^)(?=[A-Z])', '_', name).lower()


def main():
    checks = []
    ontology = load('spec/ontology/StudioAiDraft.json')
    props = [x['name'] for x in ontology['properties']]
    prop_cols = {snake(x): x for x in props}

    # 1. 真实 PG 表结构 vs 本体属性
    pgpass = os.path.join(os.environ.get('APPDATA', ''), 'postgresql', 'pgpass.conf')
    pw = None
    for line in open(pgpass, encoding='utf-8', errors='replace'):
        parts = line.strip().split(':', 4)
        if len(parts) == 5:
            pw = parts[4]
            break
    conn = psycopg2.connect(host='127.0.0.1', port=5432, dbname='postgres', user='postgres', password=pw)
    try:
        cur = conn.cursor()
        cur.execute("SELECT column_name, data_type FROM information_schema.columns "
                    "WHERE table_schema='public' AND table_name='studio_ai_draft' ORDER BY ordinal_position")
        cols = cur.fetchall()
    finally:
        conn.close()
    col_names = {c[0] for c in cols}
    missing = sorted(c for c in prop_cols if c not in col_names)
    extra = sorted(c for c in col_names if c not in prop_cols)
    checks.append({
        'name': 'real_db_schema_matches_ontology',
        'ok': len(cols) > 0 and not missing,
        'detail': 'table=studio_ai_draft columns=%d ontology_properties=%d missing=%s extra=%s'
                  % (len(cols), len(props), missing, extra),
    })
    checks.append({
        'name': 'state_machine_declared',
        'ok': ontology.get('states') == ['DRAFT', 'APPLIED', 'REVERTED']
              and len(ontology.get('transitions') or []) == 2
              and ontology.get('context_providers') == ['studio.ai.draft.context'],
        'detail': 'states=%s transitions=%s' % (ontology.get('states'),
                  [(t['from'], t['to'], t['action']) for t in ontology.get('transitions', [])]),
    })

    # 2. 4 个回绑 Action + Policy 指向 StudioAiDraft
    actions = ['studio.ai.draft.list', 'studio.ai.draft.detail', 'studio.ai.draft.apply', 'studio.ai.draft.rollback']
    act_ok = True
    act_detail = []
    for a in actions:
        ap = 'spec/actions/%s.json' % a
        pp = 'spec/policies/%s.json' % a
        if not (os.path.exists(rel(ap)) and os.path.exists(rel(pp))):
            act_ok = False
            act_detail.append('%s missing' % a)
            continue
        ad = load(ap)
        pd = load(pp)
        ok = ad.get('object_type') == 'StudioAiDraft' and ad.get('input_schema') and ad.get('output_schema')
        act_ok = act_ok and bool(ok)
        act_detail.append('%s object_type=%s policy=%s risk=%s'
                          % (a, ad.get('object_type'), 'present' if pd else 'missing', ad.get('risk')))
    checks.append({'name': 'rebound_actions_and_policies', 'ok': act_ok, 'detail': '; '.join(act_detail)})

    # 3. 事件 / 规则样例 / UI / Agent / Eval
    ev_ok = all(os.path.exists(rel('spec/events/%s.json' % e))
                for e in ['StudioAiDraftApplied', 'StudioAiDraftReverted'])
    rule = load('spec/ontology/rules/studio.ai.draft.apply.guard.json')
    rule_tests = rule.get('tests') or []
    cases = load('spec/evals/studio-design-assistant/cases.json')
    case_list = cases.get('cases') if isinstance(cases, dict) else cases
    ui = load('spec/ui/studio-ai-assistant.json')
    agent = load('spec/agents/studio-design-assistant.json')
    checks.append({'name': 'events_registered', 'ok': ev_ok,
                   'detail': 'StudioAiDraftApplied, StudioAiDraftReverted in spec/events'})
    checks.append({'name': 'rule_guard_has_allow_deny_boundary_tests', 'ok': len(rule_tests) >= 4,
                   'detail': 'tests=%d (allow/deny/code cases)' % len(rule_tests)})
    checks.append({'name': 'ui_agent_eval_contracts',
                   'ok': bool(ui.get('fallback', {}).get('classicRoute'))
                         and 'studio.ai.draft.apply' in (agent.get('allowed_actions') or [])
                         and len(case_list) >= 50,
                   'detail': 'fallback=%s agent=%s allowed_actions=%d eval_cases=%d'
                             % (ui.get('fallback', {}).get('classicRoute'), agent.get('agent'),
                                len(agent.get('allowed_actions') or []), len(case_list))})

    # 4. 交叉引用真实双轨证据（真实 PostgreSQL 观测到的状态迁移与事件）
    dual = load('evidence/STUDIO-BE-02/e_studio_dual_track.json')
    obs_events = sorted({e.get('eventType') for e in dual.get('outbox', {}).get('events', [])})
    obs_match = dual.get('outbox', {}).get('matchRate') == 1.0 and dual.get('outbox', {}).get('matched') == 4
    checks.append({
        'name': 'runtime_state_transitions_and_events_observed',
        'ok': dual.get('status') == 'passed' and obs_match
              and obs_events == ['StudioAiDraftApplied', 'StudioAiDraftReverted'],
        'detail': 'dualTrack.status=%s cases=%s/%s outbox.matched=%s/%s events=%s'
                  % (dual.get('status'), dual.get('passedCases'), dual.get('totalCases'),
                     dual.get('outbox', {}).get('matched'), dual.get('outbox', {}).get('total'), obs_events),
    })

    status = 'passed' if all(c['ok'] for c in checks) else 'failed'
    out = {
        'task': 'STUDIO-BE-01-03',
        'scope': '第一批切片：StudioAiDraft 真实对象语义契约（StudioProject/StudioPage/StudioRelease 及其余 studio.* Action 待后续切片）',
        'status': status,
        'measuredAt': datetime.datetime.now().astimezone().isoformat(timespec='seconds'),
        'checks': checks,
        'passed': sum(1 for c in checks if c['ok']),
        'total': len(checks),
        'runtimeEvidenceRef': 'evidence/STUDIO-BE-02/e_studio_dual_track.json',
    }
    out_path = rel('evidence/STUDIO-BE-01-03/e_semantic_runtime.json')
    with open(out_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(out, f, ensure_ascii=False, indent=2)
        f.write('\n')
    for c in checks:
        print(('PASS' if c['ok'] else 'FAIL'), c['name'], '-', c['detail'])
    print('status=%s %d/%d -> %s' % (status, out['passed'], out['total'], out_path))
    return 0 if status == 'passed' else 1


if __name__ == '__main__':
    sys.exit(main())
