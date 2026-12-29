# -*- coding: utf-8 -*-
"""G 包：只读统计修复后 workflow.todo.list 对 admin(user_id=1) 的命中数与 instId 回填率。

强制 default_transaction_read_only=on，仅 SELECT，不写库。
"""
import json
import psycopg2

DSN = "host=127.0.0.1 port=5432 dbname=postgres user=postgres password=1258zaq connect_timeout=5"

conn = psycopg2.connect(DSN, options="-c default_transaction_read_only=on")
conn.autocommit = True
cur = conn.cursor()


def q(sql, params=None):
    cur.execute(sql, params or ())
    return cur.fetchall()


UID = "1"
BASE = """
FROM fe_wf_task t
WHERE t.status IN (0, 1)
  AND COALESCE(t.del_flag, 0) = 0
  AND t.tenant_id IN (0)
"""

# 1) 旧口径：assignee='1'
old = q(f"SELECT count(*) {BASE} AND t.assignee = %s", (UID,))[0][0]

# 2) 桥表口径（仅 EXISTS）
bridge_only = q(f"""
SELECT count(*) {BASE}
AND EXISTS (SELECT 1 FROM fe_wf_step_sign_user s
            WHERE s.task_id = t.task_id AND s.user_id = %s
              AND s.tenant_id IN ('0','000000') AND COALESCE(s.del_flag,0)=0)
""", (UID,))[0][0]

# 3) 新并集
union = q(f"""
SELECT count(*) {BASE}
AND (t.assignee = %s OR EXISTS (SELECT 1 FROM fe_wf_step_sign_user s
            WHERE s.task_id = t.task_id AND s.user_id = %s
              AND s.tenant_id IN ('0','000000') AND COALESCE(s.del_flag,0)=0))
""", (UID, UID))[0][0]

# 4) 并集结果中 instId 可解析性：指针 / 桥 / 候选 / 未关联
rows = q(f"""
SELECT t.task_id, t.proc_inst_id, t.process_instance_id,
  (SELECT i.inst_id FROM fe_wf_inst_info i
     WHERE i.taskid = t.task_id AND i.tenant_id IN (0)
       AND COALESCE(i.del_flag,0)=0 LIMIT 1) AS pointer_inst,
  (SELECT s.inst_id FROM fe_wf_step_sign_user s
     WHERE s.task_id = t.task_id AND s.user_id = %s
       AND s.tenant_id IN ('0','000000') AND COALESCE(s.del_flag,0)=0
     LIMIT 1) AS bridge_inst
{BASE}
AND (t.assignee = %s OR EXISTS (SELECT 1 FROM fe_wf_step_sign_user s
            WHERE s.task_id = t.task_id AND s.user_id = %s
              AND s.tenant_id IN ('0','000000') AND COALESCE(s.del_flag,0)=0))
ORDER BY t.create_time DESC
""", (UID, UID, UID))

pointer_hit = sum(1 for r in rows if r[3])
bridge_hit = sum(1 for r in rows if not r[3] and r[4])
candidate_hit = 0
unresolved = 0
for r in rows:
    task_id, proc_inst, proc_pi, pointer_inst, bridge_inst = r
    if pointer_inst or bridge_inst:
        continue
    # 候选数字号直接查 inst_info（真实库多为孤儿）
    found = False
    for cand in (proc_inst, proc_pi):
        if cand:
            hit = q("SELECT 1 FROM fe_wf_inst_info WHERE inst_id=%s LIMIT 1", (str(cand),))
            if hit:
                found = True
                break
    if found:
        candidate_hit += 1
    else:
        unresolved += 1

# 5) 全量在途任务与桥表规模旁证
total_open = q("""SELECT count(*) FROM fe_wf_task
                  WHERE status IN (0,1) AND COALESCE(del_flag,0)=0 AND tenant_id IN (0)""")[0][0]
sign_rows = q("SELECT count(*) FROM fe_wf_step_sign_user")[0][0]
assignee_nonnull = q("SELECT count(*) FROM fe_wf_task WHERE assignee IS NOT NULL")[0][0]

print(json.dumps({
    "admin_uid": UID,
    "old_assignee_only": old,
    "bridge_exists_only": bridge_only,
    "new_union_total": union,
    "union_rows_fetched": len(rows),
    "inst_resolve": {
        "pointer": pointer_hit,
        "bridge_fallback": bridge_hit,
        "candidate_fallback": candidate_hit,
        "unresolved_null": unresolved,
    },
    "context": {
        "open_tasks_tenant0": total_open,
        "sign_user_rows": sign_rows,
        "tasks_assignee_nonnull_all": assignee_nonnull,
    },
}, ensure_ascii=False, indent=2))

cur.close()
conn.close()
