// 审计回归：验证 SQL 注入已封堵 + 分页生效 + 权限注解生效（超管仍可访问）。
const BASE = 'http://127.0.0.1:8083';
const login = await (await fetch(BASE + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json', clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e' }, body: JSON.stringify({ tenantId: '000000', username: 'admin', password: 'admin123', clientId: 'e5cd7e4891bf95d1d19206ce24a7b32e', grantType: 'password' }) })).json();
const H = { clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e', Authorization: 'Bearer ' + login.data.access_token };
let pass = 0, fail = 0;
const ok = (n, c, x = '') => { c ? pass++ : fail++; console.log(`  ${c ? 'PASS' : 'FAIL'}  ${n} ${x}`); };

// 1. 注入列名被白名单忽略（不再 500，正常返回）
const inj = await (await fetch(BASE + '/exam/question/list?' + encodeURIComponent('id) OR (1=1') + '=x', { headers: H })).json();
ok('注入列名被忽略（不再触发SQL错误）', inj.code === 200 && Array.isArray(inj.data?.rows), 'code=' + inj.code);

// 2. 正常过滤仍生效
const norm = await (await fetch(BASE + '/exam/question/list?status=approved&pageSize=5', { headers: H })).json();
ok('正常过滤+分页生效', norm.code === 200 && norm.data?.rows?.length <= 5 && Number(norm.data?.total) > 0, 'rows=' + norm.data?.rows?.length + ' total=' + norm.data?.total);

// 3. 分页参数不污染过滤（pageNum/pageSize 被剥离）
const pg = await (await fetch(BASE + '/exam/question/list?pageNum=1&pageSize=3', { headers: H })).json();
ok('分页参数剥离', pg.code === 200 && pg.data?.rows?.length <= 3, 'rows=' + pg.data?.rows?.length);

// 4. 超管权限注解下仍可访问（权限点已登记）
const ana = await (await fetch(BASE + '/exam/exam/list?pageSize=1', { headers: H })).json();
ok('超管访问考试列表', ana.code === 200, 'code=' + ana.code);

console.log(`\n==== 审计回归：${pass} 通过 / ${fail} 失败 ====`);
process.exit(fail ? 1 : 0);