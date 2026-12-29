# -*- coding: utf-8 -*-
"""R3 只读真库口径核对（全部 default_transaction_read_only=on，不写任何数据）。

对照口径：
  classic todo  = 经典 StepSignUserMapper.selectTodoByUserIdPage 等价 SQL
                  （签批桥 fe_wf_step_sign_user 驱动；deal_status=0；inst 排除 status in (0,3,9)
                    / hold_up_status=1 / del_flag=1 / delete_status=1；按 (inst_id, step_id, user_id) 去重）
  classic done  = deal_status=1 去重  UNION ALL  本人发起且尚未有本人已办行的实例
  initiated     = fe_wf_inst_info.starter = 用户 且未注销/未删除
  current(SQL)  = R3 前（G 版）按 fe_wf_task 驱动、t.status in (0,1) / (2,3) 的旧口径（仅用于「应有 N / 旧实际 M」对照）

用法: py -3 r3_db_counts.py
输出: evidence/.WORKFLOW-AI-NATIVE-ADVANCED/R3_db_counts.json
"""
import json
import time
from pathlib import Path

import psycopg2

EVID = Path(__file__).resolve().parents[1]
ACCOUNTS = [
    ("admin", 1, "000000"),
    ("陈小俊", 2126550245974179842, "000000"),
    ("testwf", 2124125530114437121, "000000"),
    ("test", 3, "000000"),
    ("test1", 4, "000000"),
    ("IMQA_20261227114500_p0u0", 1798343101894000, "000000"),
]

TODO_SQL = """
SELECT count(*) FROM (
  SELECT 1 FROM fe_wf_step_sign_user s
  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (0)
  WHERE s.user_id = %(uid)s AND s.deal_status = 0 AND (s.del_flag = 0 OR s.del_flag IS NULL)
    AND s.tenant_id IN ('0', '000000')
    AND (i.inst_id IS NULL OR (
         (i.status IS NULL OR i.status NOT IN (0, 3, 9))
         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL)
         AND (i.del_flag = 0 OR i.del_flag IS NULL)
         AND (i.delete_status = 0 OR i.delete_status IS NULL)))
  GROUP BY s.inst_id, s.step_id, s.user_id
) z
"""

DONE_DEALT_SQL = """
SELECT count(*) FROM (
  SELECT 1 FROM fe_wf_step_sign_user s
  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (0)
  WHERE s.user_id = %(uid)s AND s.deal_status = 1 AND (s.del_flag = 0 OR s.del_flag IS NULL)
    AND s.tenant_id IN ('0', '000000')
    AND (i.inst_id IS NULL OR i.delete_status = 0 OR i.delete_status IS NULL)
  GROUP BY s.inst_id, s.step_id, s.user_id
) z
"""

DONE_INITIATED_SQL = """
SELECT count(*) FROM fe_wf_inst_info i
WHERE i.starter = %(uid)s AND i.tenant_id IN (0)
  AND COALESCE(i.del_flag, 0) = 0 AND COALESCE(i.delete_status, 0) = 0
  AND NOT EXISTS (
    SELECT 1 FROM fe_wf_step_sign_user s
    WHERE s.inst_id = i.inst_id AND s.user_id = %(uid)s AND s.deal_status = 1
      AND (s.del_flag = 0 OR s.del_flag IS NULL)
      AND s.tenant_id IN ('0', '000000'))
"""

INITIATED_SQL = """
SELECT count(*) FROM fe_wf_inst_info
WHERE starter = %(uid)s AND tenant_id IN (0)
  AND COALESCE(del_flag, 0) = 0 AND COALESCE(delete_status, 0) = 0
"""

# R3 前（G 版）旧 SQL 口径：fe_wf_task 驱动 + status 过滤（仅用于对照「旧实际 M」）
OLD_TODO_SQL = """
SELECT count(*) FROM fe_wf_task t
WHERE t.tenant_id IN (0) AND (t.del_flag = 0 OR t.del_flag IS NULL)
  AND t.status IN (0, 1)
  AND (t.assignee = %(uid)s OR EXISTS (
       SELECT 1 FROM fe_wf_step_sign_user s WHERE s.task_id = t.task_id AND s.user_id = %(uid)s
         AND s.tenant_id IN ('0', '000000') AND (s.del_flag = 0 OR s.del_flag IS NULL)))
"""

OLD_DONE_SQL = """
SELECT count(*) FROM fe_wf_task t
WHERE t.tenant_id IN (0) AND (t.del_flag = 0 OR t.del_flag IS NULL)
  AND t.status IN (2, 3)
  AND (t.assignee = %(uid)s OR EXISTS (
       SELECT 1 FROM fe_wf_step_sign_user s WHERE s.task_id = t.task_id AND s.user_id = %(uid)s
         AND s.tenant_id IN ('0', '000000') AND (s.del_flag = 0 OR s.del_flag IS NULL)))
"""

TOP_TODO_SQL = """
SELECT s.user_id, count(*) AS todo_cnt FROM (
  SELECT s.user_id, s.inst_id, s.step_id,
         ROW_NUMBER() OVER (PARTITION BY s.inst_id, s.step_id, s.user_id ORDER BY s.id ASC) rn
  FROM fe_wf_step_sign_user s
  LEFT JOIN fe_wf_inst_info i ON i.inst_id = s.inst_id AND i.tenant_id IN (0)
  WHERE s.user_id IS NOT NULL AND s.user_id <> '' AND s.deal_status = 0
    AND (s.del_flag = 0 OR s.del_flag IS NULL) AND s.tenant_id IN ('0', '000000')
    AND (i.inst_id IS NULL OR (
         (i.status IS NULL OR i.status NOT IN (0, 3, 9))
         AND (i.hold_up_status = 0 OR i.hold_up_status IS NULL)
         AND (i.del_flag = 0 OR i.del_flag IS NULL)
         AND (i.delete_status = 0 OR i.delete_status IS NULL)))
) s WHERE s.rn = 1 GROUP BY s.user_id ORDER BY todo_cnt DESC, s.user_id ASC LIMIT 10
"""

SCALARS = {
    "taskAssigneeNonNull": "SELECT count(*) FROM fe_wf_task WHERE assignee IS NOT NULL AND assignee <> ''",
    "taskRows": "SELECT count(*) FROM fe_wf_task",
    "instRows": "SELECT count(*) FROM fe_wf_inst_info",
    "signRows": "SELECT count(*) FROM fe_wf_step_sign_user",
    "instStatusDist": "SELECT status::text, count(*) FROM fe_wf_inst_info GROUP BY status ORDER BY status",
    "signDealStatusDist": "SELECT deal_status::text, count(*) FROM fe_wf_step_sign_user GROUP BY deal_status ORDER BY deal_status",
    "signTenantForms": "SELECT tenant_id, count(*) FROM fe_wf_step_sign_user GROUP BY tenant_id ORDER BY count(*) DESC LIMIT 8",
    "instTenantForms": "SELECT tenant_id::text, count(*) FROM fe_wf_inst_info GROUP BY tenant_id ORDER BY count(*) DESC LIMIT 8",
    "lastLogins": "SELECT user_name, ipaddr, browser, os, msg, login_time::text FROM sys_logininfor ORDER BY login_time DESC LIMIT 6",
    "userIdColumnType": "SELECT table_name, column_name, data_type FROM information_schema.columns "
                        "WHERE (table_name, column_name) IN (('fe_wf_task','assignee'),('fe_wf_task','tenant_id'),"
                        "('fe_wf_step_sign_user','user_id'),('fe_wf_step_sign_user','tenant_id'),"
                        "('fe_wf_inst_info','starter'),('fe_wf_inst_info','tenant_id'),('fe_wf_inst_step','tenant_id'),"
                        "('fe_wf_opinion','tenant_id')) ORDER BY table_name, column_name",
}


def main():
    conn = psycopg2.connect(host="127.0.0.1", port=5432, dbname="postgres", user="postgres",
                            password="1258zaq", options="-c default_transaction_read_only=on")
    cur = conn.cursor()
    out = {"generatedAt": time.strftime("%Y-%m-%d %H:%M:%S"), "accounts": {}, "scalars": {}}
    for name, uid, tenant in ACCOUNTS:
        p = {"uid": str(uid)}
        row = {"name": name, "userId": str(uid), "tenantId": tenant}
        for key, sql in (("classicTodo", TODO_SQL), ("classicDoneDealt", DONE_DEALT_SQL),
                         ("classicDoneInitiated", DONE_INITIATED_SQL), ("initiated", INITIATED_SQL),
                         ("oldTodo", OLD_TODO_SQL), ("oldDone", OLD_DONE_SQL)):
            cur.execute(sql, p)
            row[key] = cur.fetchone()[0]
        row["classicDone"] = row["classicDoneDealt"] + row["classicDoneInitiated"]
        out["accounts"][name] = row
    for key, sql in SCALARS.items():
        cur.execute(sql)
        out["scalars"][key] = cur.fetchall()
    cur.execute(TOP_TODO_SQL)
    out["topTodoUsers"] = [{"userId": r[0], "todoCount": r[1]} for r in cur.fetchall()]
    cur.close()
    conn.close()
    (EVID / "R3_db_counts.json").write_text(json.dumps(out, ensure_ascii=False, indent=2, default=str),
                                           encoding="utf-8")
    print(json.dumps(out, ensure_ascii=False, indent=2, default=str))


if __name__ == "__main__":
    main()