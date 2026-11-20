#!/usr/bin/env bash
# 20261014-chenweihua · 《20261013-Web数据库管理开发任务明细清单》验收总表 A1–A20 接口层复验
#
# 覆盖：A2 A3 A4 A6 A7 A8 A9 A10 A11 A15 A16 A19（+ 清理）
# 不覆盖（按用户要求或需界面）：
#   A1  查 10 万行表不 OOM —— 万行级实测，用户明确跳过
#   A13 万行结果表格 fps —— 需浏览器 + 万行，跳过
#   A20 导出 10 万行不 OOM —— 万行级实测，跳过
#   A12 CodeMirror 生效 —— 需界面确认
#   A5  已单独复验通过（20261014，见清单第十二轮记录）
#
# 🔴 所有 curl 必须带 --noproxy '*'：本机设了 http_proxy=127.0.0.1:54058，
#    不绕过时代理会把「后端没起」渲染成 502，看起来像后端在报错。
#
# 🔴 本脚本会创建并删除一张临时表 zz_wb_verify_tmp（非 fe_frm_ 前缀，不受动态表守卫限制），
#    用于验 A4/A6/A7/A8/A9/A10/A11/A19。结束时无论成败都会尝试删除。
#    禁止把 TMP 改成真实业务表名。
#
# 用法：bash script/verify-web-a-table.sh（在仓库根执行，各平台通用）
set -u

BASE=http://localhost:8083
# 跨平台：优先 PSQL_BIN，其次 PATH 里的 psql，最后回落 Windows 默认安装位（Git Bash 下用 /d/ 前缀）
PSQL="${PSQL_BIN:-psql}"
if ! command -v "$PSQL" >/dev/null 2>&1 && [ ! -x "$PSQL" ]; then
  PSQL='/d/Program Files/PostgreSQL/18/bin/psql.exe'
fi
export PGPASSWORD=1258zaq
np() { curl -s --noproxy '*' "$@"; }
CONN=2109975688404418561
TMP=zz_wb_verify_tmp

say()  { echo; echo "===== $1 ====="; }
ok()   { echo "  ✅ $1"; }
bad()  { echo "  ❌ $1"; }
# 判据辅助：响应里是否含某子串
has()  { case "$1" in *"$2"*) return 0;; *) return 1;; esac; }

cleanup() {
  say "0.9 兜底清理临时表（无论前面成败）"
  np -m 20 -X DELETE "$BASE/database/object/table/$TMP?connectionId=$CONN&confirm=true" -H "Authorization: Bearer ${TOKEN:-}" >/dev/null 2>&1
  echo "  已尝试删除 $TMP"
}
trap cleanup EXIT

say "0. 后端存活 + 登录"
code=$(np -m 10 -o /dev/null -w '%{http_code}' "$BASE/")
[ "$code" = "200" ] || { echo "后端未就绪 health=$code；权威判据 netstat -ano | grep LISTENING | grep :8083"; exit 1; }
echo "health=200"
TOKEN=$(np -m 20 -X POST "$BASE/auth/login" -H 'Content-Type: application/json' \
  -d '{"username":"admin","password":"admin123","clientId":"e5cd7e4891bf95d1d19206ce24a7b32e","tenantId":"000000","grantType":"password"}' \
  | node -e "let d='';process.stdin.on('data',c=>d+=c).on('end',()=>{try{process.stdout.write(JSON.parse(d).data.access_token)}catch(e){}})")
[ -n "$TOKEN" ] || { echo "登录失败（必带 grantType）"; exit 1; }
echo "token_len=${#TOKEN}  connectionId=$CONN"

AUTH="Authorization: Bearer $TOKEN"
JSON="Content-Type: application/json"

# ---------------------------------------------------------------- A3 标识符
say "A3 非法标识符被拒（含注入串）"
r=$(np -m 20 -X POST "$BASE/database/object/table/create?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"tableName":"zz_x; DROP TABLE sys_user; --","schemaName":"public","columns":[{"columnName":"id","dataType":"bigint"}]}')
echo "  注入串表名 → $(echo "$r" | head -c 220)"
if has "$r" '"code":200'; then bad "注入串表名竟被接受"; else ok "非法标识符被拒"; fi

r=$(np -m 20 -X POST "$BASE/database/object/table/create?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"tableName":"zz_reserved_word","schemaName":"public","columns":[{"columnName":"select","dataType":"bigint"}]}')
echo "  保留字列名 → $(echo "$r" | head -c 220)"
if has "$r" '"code":200'; then bad "PG 保留字列名竟被接受"; else ok "保留字被拒"; fi

# ---------------------------------------------------------------- A4 建表
say "A4-1 建表（12 接口中的 create）+ 验证类型白名单"
r=$(np -m 30 -X POST "$BASE/database/object/table/create?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d "{\"tableName\":\"$TMP\",\"tableComment\":\"A表复验临时表\",\"schemaName\":\"public\",\"columns\":[
       {\"columnName\":\"id\",\"dataType\":\"bigint\",\"nullable\":false,\"primaryKey\":true},
       {\"columnName\":\"t\",\"dataType\":\"varchar\",\"length\":50,\"nullable\":true},
       {\"columnName\":\"j\",\"dataType\":\"jsonb\",\"nullable\":true}]}")
echo "  $(echo "$r" | head -c 300)"
has "$r" '"code":200' && ok "建表成功" || bad "建表失败（若为类型白名单问题，看下面信息）"

r=$(np -m 20 -X POST "$BASE/database/object/table/create?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"tableName":"zz_type_probe","schemaName":"public","columns":[{"columnName":"c","dataType":"bigint); DROP TABLE x; --"}]}')
echo "  非法类型串 → $(echo "$r" | head -c 220)"
has "$r" '"code":200' && bad "非法类型竟被接受" || ok "非法类型被拒（类型白名单生效）"

# ---------------------------------------------------------------- A4 其余接口存在性
# 🔴 全部瞄准「不存在的对象」：这些探测只为证明路由存在，
#    故意用不存在的表/列触发业务校验失败。若对着 $TMP 发，
#    rename 会真把表改名、add-column 会真加列、alter-column 会真改类型 —— 后续步骤全废。
say "A4-2 其余 11 个表对象接口可达性（用不存在的对象触发，只判是否 404）"
probe() { # name method url [body]
  local n="$1" m="$2" u="$3" b="${4:-}"
  local r
  if [ -n "$b" ]; then r=$(np -m 20 -X "$m" "$BASE$u" -H "$AUTH" -H "$JSON" -d "$b")
  else r=$(np -m 20 -X "$m" "$BASE$u" -H "$AUTH"); fi
  if has "$r" 'Not Found' || has "$r" '404'; then
    bad "$n 路由不存在"
  else
    ok "$n 路由存在（返回 $(echo "$r" | head -c 90)…）"
  fi
}
probe "alter-table"  PUT    "/database/object/table/zz_no_such_tbl?connectionId=$CONN" '{"tableName":"zz_no_such_tbl","columns":[]}'
probe "truncate"     POST   "/database/object/table/$TMP/truncate?connectionId=$CONN"
probe "rename"       PUT    "/database/object/table/zz_no_such_tbl/rename?connectionId=$CONN" '{"newName":"zz_nope"}'
probe "add-column"   POST   "/database/object/table/zz_no_such_tbl/columns?connectionId=$CONN" '{"columnName":"c9","dataType":"bigint"}'
probe "alter-column" PUT    "/database/object/column/$TMP/zz_no_such_col?connectionId=$CONN" '{"columnName":"zz_no_such_col","dataType":"varchar","length":80}'
probe "create-index" POST   "/database/object/index?connectionId=$CONN" '{"indexName":"zz_idx_nope","tableName":"zz_no_such_tbl","columns":["a"]}'
probe "drop-index"   DELETE "/database/object/index/$TMP/zz_no_such_idx?connectionId=$CONN"
probe "create-fk"    POST   "/database/object/foreignkey?connectionId=$CONN" '{"constraintName":"zz_fk_nope","tableName":"zz_no_such_tbl","columns":["a"],"refTable":"zz_no_such_tbl2","refColumns":["b"]}'
probe "drop-fk"      DELETE "/database/object/foreignkey/$TMP/zz_no_such_fk?connectionId=$CONN"
probe "drop-table"   DELETE "/database/object/table/zz_no_such_tbl?connectionId=$CONN&confirm=true"
probe "preview-ddl"  GET    "/database/object/table/preview?connectionId=$CONN&tableName=$TMP&schema=public"

# ---------------------------------------------------------------- A6 类型变更
say "A6 JSONB ↔ 非 JSONB 类型变更必须被禁"
r=$(np -m 20 -X PUT "$BASE/database/object/column/$TMP/j?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"columnName":"j","dataType":"varchar","length":50}')
echo "  jsonb→varchar → $(echo "$r" | head -c 260)"
has "$r" '"code":200' && bad "JSONB→非 JSONB 竟被允许" || ok "JSONB→非 JSONB 被禁"

r=$(np -m 20 -X PUT "$BASE/database/object/column/$TMP/t?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"columnName":"t","dataType":"jsonb"}')
echo "  varchar→jsonb → $(echo "$r" | head -c 260)"
has "$r" '"code":200' && bad "非 JSONB→JSONB 竟被允许" || ok "非 JSONB→JSONB 被禁"

# ---------------------------------------------------------------- A19 confirm
say "A19 危险操作后端强制 confirm（不传 confirm / confirm=false 必须被拒）"
r=$(np -m 20 -X DELETE "$BASE/database/object/table/$TMP?connectionId=$CONN" -H "$AUTH")
echo "  删表不传 confirm → $(echo "$r" | head -c 260)"
if has "$r" '"code":200'; then bad "删表未传 confirm 竟成功（且表已被删！）"; else ok "删表被拒"; fi

r=$(np -m 20 -X POST "$BASE/database/object/table/$TMP/truncate?connectionId=$CONN&confirm=false" -H "$AUTH")
echo "  truncate confirm=false → $(echo "$r" | head -c 260)"
has "$r" '"code":200' && bad "truncate confirm=false 竟成功" || ok "truncate 被拒"

# ---------------------------------------------------------------- A7 行更新
say "A7 行更新返回更新后整行"
r=$(np -m 20 -X POST "$BASE/database/data/table/$TMP/insert?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"row":{"id":1,"t":"before","j":{"k":1}}}')
echo "  insert → $(echo "$r" | head -c 260)"
r=$(np -m 20 -X POST "$BASE/database/data/table/$TMP/update?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"pkColumns":{"id":1},"row":{"t":"after"}}')
echo "  update → $(echo "$r" | head -c 320)"
# 🔴 20261014：断言不能写死 '"id":1' —— PG bigint 经 Jackson 序列化后是**字符串** "1"，
#    原写法必然假红（曾被误判为「未返回完整行」）。这里同时接受数字与字符串两种形态。
if has "$r" '"t":"after"' && { has "$r" '"id":1' || has "$r" '"id":"1"'; }; then
  ok "返回了更新后的整行（含 id 与改后的 t）"
else bad "未返回完整行"; fi

# ---------------------------------------------------------------- A8 预览=执行
say "A8 预览 SQL 与执行 SQL 一致（同一构建方法产物）"
PV=$(np -m 20 -X POST "$BASE/database/data/table/$TMP/preview?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"pkColumns":{"id":1},"row":{"t":"preview_probe"}}')
echo "  预览 → $(echo "$PV" | head -c 300)"
PREV_SQL=$(echo "$PV" | node -e "let d='';process.stdin.on('data',c=>d+=c).on('end',()=>{try{process.stdout.write((JSON.parse(d).data||{}).sql||'')}catch(e){}})")
echo "  预览 SQL = $PREV_SQL"
# 真执行一次同样的更新，再从审计表取实际执行的 sql_text
np -m 20 -X POST "$BASE/database/data/table/$TMP/update?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"pkColumns":{"id":1},"row":{"t":"preview_probe"}}' >/dev/null
EXEC_SQL=$("$PSQL" -h localhost -U postgres -d postgres -t -A -c "SELECT sql_text FROM db_data_audit_log WHERE table_name='$TMP' AND operation='UPDATE' ORDER BY id DESC LIMIT 1;")
echo "  实际执行 SQL = $EXEC_SQL"
if [ -n "$PREV_SQL" ] && [ "$PREV_SQL" = "$EXEC_SQL" ]; then ok "预览与执行完全一致（字符串相等）"; else bad "预览与执行不一致"; fi

# ---------------------------------------------------------------- A10 审计
say "A10 数据修改有前后值审计（SQL 实查）"
"$PSQL" -h localhost -U postgres -d postgres -t -A -F'|' -c \
  "SELECT operation, table_name, pk_values, before_value, after_value, operator FROM db_data_audit_log WHERE table_name='$TMP' ORDER BY id;"
n=$("$PSQL" -h localhost -U postgres -d postgres -t -A -c "SELECT count(*) FROM db_data_audit_log WHERE table_name='$TMP' AND before_value IS NOT NULL AND after_value IS NOT NULL;")
[ "$n" -gt 0 ] && ok "查到 $n 条含前后值的审计记录" || bad "没有含前后值的审计记录"

# ---------------------------------------------------------------- A9 批量回滚
say "A9 批量保存事务回滚（故障注入：第 2 行引用不存在的列）"
before=$("$PSQL" -h localhost -U postgres -d postgres -t -A -c "SELECT t FROM $TMP WHERE id=1;")
echo "  注入前 t = $before"
r=$(np -m 30 -X POST "$BASE/database/data/table/$TMP/batch-update?connectionId=$CONN" -H "$AUTH" -H "$JSON" \
  -d '{"updates":[{"pkColumns":{"id":1},"row":{"t":"batch_should_rollback"}},{"pkColumns":{"id":1},"row":{"nonexistent_col":"x"}}]}')
echo "  批量响应 → $(echo "$r" | head -c 300)"
after=$("$PSQL" -h localhost -U postgres -d postgres -t -A -c "SELECT t FROM $TMP WHERE id=1;")
echo "  注入后 t = $after"
if [ "$before" = "$after" ]; then ok "整批回滚（第 1 行未被写入，值仍为 $after）"; else bad "未回滚！第 1 行已被改成 $after"; fi

# ---------------------------------------------------------------- A11 PG DDL
say "A11 PG 表能生成 DDL（不再返回 null）"
r=$(np -m 20 -G "$BASE/database/sql/tables/$TMP/DDL" -H "$AUTH" --data-urlencode "connectionId=$CONN")
echo "  $(echo "$r" | head -c 500)"
if has "$r" 'CREATE TABLE'; then ok "返回了真实 DDL"; else bad "DDL 为空或报错"; fi

# ---------------------------------------------------------------- A15 A16 SQL 校验
say "A15 字符串里的分号不误判 / A16 注释不再被拒（只读查询）"
# 🔴 /database/sql/query 是 POST + @RequestParam，参数必须放在 URL 查询串里。
#    用 -G 会变成 GET ⇒ 405 Request method 'GET' is not supported（脚本自身的问题，不是产品问题）。
r=$(np -m 20 -X POST "$BASE/database/sql/query?connectionId=$CONN&maxRows=10&sql=$(node -e "process.stdout.write(encodeURIComponent(\"SELECT ';' AS s, 'a;b' AS s2, 1 AS n\"))")" -H "$AUTH")
echo "  含分号字符串字面量 → $(echo "$r" | head -c 260)"
has "$r" '"code":200' && ok "字符串内分号未误判" || bad "被误判为多语句"

r=$(np -m 20 -X POST "$BASE/database/sql/query?connectionId=$CONN&maxRows=10&sql=$(node -e "process.stdout.write(encodeURIComponent('SELECT 1 AS n /* ; DROP TABLE zz_nope; */'))")" -H "$AUTH")
echo "  含注释 → $(echo "$r" | head -c 260)"
has "$r" '"code":200' && ok "注释未被拒" || bad "注释仍被拒"

# ---------------------------------------------------------------- A2 truncated
say "A2 结果超限返回 truncated=true（硬上限 50000 行）"
r=$(np -m 60 -X POST "$BASE/database/sql/query/paged" -H "$AUTH" -H "$JSON" \
  -d "{\"connectionId\":$CONN,\"sql\":\"SELECT a.id FROM fe_frm_fd_6_v1 a, fe_frm_fd_6_v1 b LIMIT 60000\",\"pageNum\":1,\"pageSize\":2}")
echo "  $(echo "$r" | head -c 400)"
if has "$r" '"truncated":true'; then ok "truncated=true"; else bad "未见 truncated=true（确认 SQL 是否真产生 >50000 行）"; fi

say "完成（临时表将由 trap 兜底删除）"
