# -*- coding: utf-8 -*-
"""F 包：只读 DB 快照（严禁任何写操作）。

用法: py -3 f_db_snapshot.py <before|after|final> <out.json>
连接后强制 default_transaction_read_only=on，仅执行 SELECT / 元数据查询。
"""
import json
import sys
from datetime import datetime

import psycopg2

DSN = "host=127.0.0.1 port=5432 dbname=postgres user=postgres password=1258zaq connect_timeout=5"

COUNT_TABLES = [
    "fe_wf_inst_info",
    "fe_wf_task",
    "fe_wf_auto_approve_record",
    "fe_wf_auto_approve_policy",
    "fe_wf_post_action",
    # 旁证表（A 包 T-02 真实口径）
    "fe_wf_inst_step",
    "fe_wf_step_sign_user",
    "fe_wf_submit_snapshot",
]


def q(cur, sql, params=None):
    cur.execute(sql, params or ())
    cols = [d[0] for d in cur.description] if cur.description else []
    return [dict(zip(cols, row)) for row in cur.fetchall()]


def main():
    label = sys.argv[1] if len(sys.argv) > 1 else "snapshot"
    out_path = sys.argv[2] if len(sys.argv) > 2 else None
    conn = psycopg2.connect(DSN, options="-c default_transaction_read_only=on")
    conn.autocommit = True
    cur = conn.cursor()

    snap = {"label": label, "takenAt": datetime.now().astimezone().isoformat(timespec="seconds"),
            "readOnly": True, "note": None}

    snap["pgVersion"] = q(cur, "select version() as v")[0]["v"]
    snap["dbNow"] = q(cur, "select now() as t")[0]["t"].isoformat()

    # 1) 业务表行数（启动前后对比核心）
    counts = {}
    for t in COUNT_TABLES:
        try:
            counts[t] = q(cur, f"select count(*) as c from {t}")[0]["c"]
        except Exception as e:  # 表不存在等
            counts[t] = f"ERROR: {e}"
    snap["rowCounts"] = counts

    # 2) Flyway 历史（20270217 起）
    snap["flywayRecent"] = q(cur, """
        select installed_rank, version, description, type, script, success,
               installed_on::text as installed_on, installed_by
        from flyway_schema_history
        where version >= '20270217'
        order by installed_rank
    """)
    snap["flywayMaxVersion"] = q(cur, "select max(version) as v from flyway_schema_history")[0]["v"]

    # 3) V20270218_01 列核验
    snap["recordColumns"] = q(cur, """
        select column_name, data_type, character_maximum_length as len,
               is_nullable, column_default
        from information_schema.columns
        where table_schema='public' and table_name='fe_wf_auto_approve_record'
          and column_name in ('bypass_nonce','confirmed_by','status','created_by')
        order by column_name
    """)

    # 4) 新索引（pg_indexes）+ 三表全部索引留证
    snap["newIndexes"] = q(cur, """
        select schemaname, tablename, indexname, indexdef
        from pg_indexes
        where schemaname='public'
          and indexname in ('idx_wf_auto_approve_policy_tenant_enabled',
                            'idx_wf_post_action_tenant_update')
        order by indexname
    """)
    snap["allGovernanceIndexes"] = q(cur, """
        select tablename, indexname, indexdef
        from pg_indexes
        where schemaname='public'
          and tablename in ('fe_wf_auto_approve_record','fe_wf_auto_approve_policy','fe_wf_post_action')
        order by tablename, indexname
    """)

    # 5) 三表 COMMENT 与列注释数量
    snap["tableComments"] = q(cur, """
        select c.relname as table_name,
               obj_description(c.oid, 'pg_class') as comment
        from pg_class c join pg_namespace n on n.oid=c.relnamespace
        where n.nspname='public' and c.relname in
              ('fe_wf_auto_approve_record','fe_wf_auto_approve_policy','fe_wf_post_action')
        order by c.relname
    """)
    snap["columnCommentCounts"] = q(cur, """
        select c.relname as table_name, count(*) as commented_columns
        from pg_class c
        join pg_namespace n on n.oid=c.relnamespace
        join pg_attribute a on a.attrelid=c.oid and a.attnum>0 and not a.attisdropped
        where n.nspname='public'
          and c.relname in ('fe_wf_auto_approve_record','fe_wf_auto_approve_policy','fe_wf_post_action')
          and col_description(c.oid, a.attnum) is not null
        group by c.relname order by c.relname
    """)

    # 6) 真实待办/实例关联抽样（只读，供 E2E 选 id）
    snap["todoSample"] = q(cur, """
        select t.task_id, t.proc_inst_id, t.process_instance_id, t.status as task_status,
               t.assignee, t.tenant_id,
               i.inst_id, i.id as inst_pk, i.status as inst_status, i.taskid as inst_taskid,
               i.name as inst_name
        from fe_wf_task t
        left join fe_wf_inst_info i on i.taskid = t.task_id
        where t.del_flag='0' and t.status=0
        order by t.id desc limit 10
    """)

    cur.close()
    conn.close()

    text = json.dumps(snap, ensure_ascii=False, indent=2, default=str)
    if out_path:
        with open(out_path, "w", encoding="utf-8") as f:
            f.write(text)
    print(text)
    return 0


if __name__ == "__main__":
    sys.exit(main())
