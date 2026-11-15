// 后台态全量验证：模拟前端各页面数据加载 + 考生视角，确认演示数据可支撑全部页面。
const BASE = 'http://127.0.0.1:8083';
const login = await (await fetch(BASE + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json', clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e' }, body: JSON.stringify({ tenantId: '000000', username: 'admin', password: 'admin123', clientId: 'e5cd7e4891bf95d1d19206ce24a7b32e', grantType: 'password' }) })).json();
const H = { clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e', Authorization: 'Bearer ' + login.data.access_token };
const api = async (p) => (await fetch(BASE + p, { headers: H })).json();
const rows = (d) => d?.data?.rows ?? d?.data ?? [];
let pass = 0, fail = 0;
const ok = (n, c, x = '') => { c ? pass++ : fail++; console.log(`  ${c ? 'PASS' : 'FAIL'}  ${n} ${x}`); };

// 前端 reloadExamData 加载的全部资源
const res = {};
for (const r of ['question','category','paper','exam','candidate','examCandidate','session','gradingTask','score','certificate','certTemplate','auditLog']) {
  res[r] = rows(await api(`/exam/${r}/list?pageSize=1000`));
}
console.log('== 各页面数据就绪 ==');
ok('题库页：分类+题目', res.category.length === 8 && res.question.length === 39, `cat=${res.category.length} q=${res.question.length}`);
ok('题库六题型齐全', ['single','multiple','judge','blank','essay','material'].every(t => res.question.some(q => q.type === t)));
ok('试卷页：3 卷（固定/随机/混合）', res.paper.length === 3 && ['fixed','random','mixed'].every(m => res.paper.some(p => p.mode === m)));
ok('考试页：5 考试多状态', res.exam.length === 5 && ['ongoing','published','draft','archived'].every(s => res.exam.some(e => e.status === s)));
ok('考生页：12 考生', res.candidate.length === 12);
ok('监考页：进行中考试+正考会话', res.exam.some(e => e.status === 'ongoing') && res.session.some(s => s.status === 'ongoing'));
ok('阅卷页：主观题任务', res.gradingTask.length > 0, `tasks=${res.gradingTask.length}`);
ok('成绩页：已公布成绩', res.score.some(s => s.status === 'published' || s.status === 'adjusted'), `scores=${res.score.length}`);
ok('证书页：证书+模板', res.certificate.length > 0 && res.certTemplate.length === 2, `certs=${res.certificate.length}`);
ok('日志页：审计日志', res.auditLog.length > 0, `logs=${res.auditLog.length}`);

console.log('== 考生视角（首个考生张伟）==');
const cand = res.candidate[0];
const myRels = res.examCandidate.filter(ec => ec.candidateId === cand.id);
const myScores = res.score.filter(s => s.candidateId === cand.id);
const myCerts = res.certificate.filter(c => c.candidateId === cand.id);
ok('我的考试：有参考记录', myRels.length > 0, `rels=${myRels.length}`);
ok('我的成绩：有成绩', myScores.length > 0, `scores=${myScores.length}`);
ok('我的证书：有证书', myCerts.length > 0, `certs=${myCerts.length}`);

console.log('== 统计/详情数据 ==');
const endedExam = res.exam.find(e => e.status === 'archived' && res.score.some(s => s.examId === e.id));
const ana = await api(`/exam/analytics/${endedExam.id}`);
ok('统计分析：概览+分布', ana.code === 200 && Number(ana.data?.summary?.count) > 0 && Array.isArray(ana.data?.buckets), `count=${ana.data?.summary?.count}`);
ok('证书验真：编号合法', myCerts.every(c => /^CERT-/.test(c.certNo)));

console.log(`\n==== 后台态全量验证：${pass} 通过 / ${fail} 失败 ====`);
process.exit(fail ? 1 : 0);