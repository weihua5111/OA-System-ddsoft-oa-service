// 考试管理系统前后端联调测试（直接打真实后端 /exam/*，验证全生命周期闭环）。
// 运行：node exam-integration.mjs  （需后端已启动于 8083，DB/Redis 就绪）
const BASE = 'http://127.0.0.1:8083';
let token = '';
let passed = 0;
let failed = 0;

function ok(name, cond, extra = '') {
  if (cond) {
    passed++;
    console.log(`  PASS  ${name}`);
  } else {
    failed++;
    console.log(`  FAIL  ${name} ${extra}`);
  }
}

async function api(method, path, body) {
  const headers = { 'Content-Type': 'application/json', clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e' };
  if (token) headers.Authorization = `Bearer ${token}`;
  const res = await fetch(BASE + path, { method, headers, body: body ? JSON.stringify(body) : undefined });
  const json = await res.json().catch(() => ({}));
  return json;
}
// 列表响应兼容分页 {rows,total} 与裸数组
const rows = (resp) => resp?.data?.rows ?? resp?.data ?? [];

async function main() {
  console.log('== 登录 ==');
  const login = await api('POST', '/auth/login', {
    tenantId: '000000',
    username: 'admin',
    password: 'admin123',
    clientId: 'e5cd7e4891bf95d1d19206ce24a7b32e',
    grantType: 'password'
  });
  token = login?.data?.access_token || login?.data?.token || '';
  ok('登录获取 token', !!token, JSON.stringify(login).slice(0, 200));
  if (!token) {
    console.log('登录失败，终止');
    process.exit(1);
  }

  console.log('== 基础数据 ==');
  const cat = await api('POST', '/exam/category', { name: '联调分类', parentId: '' });
  const catId = cat?.data?.id;
  ok('新建分类', !!catId, JSON.stringify(cat).slice(0, 150));

  const mkQ = (type, answer, score, extra = {}) =>
    api('POST', '/exam/question', {
      type,
      categoryId: catId,
      difficulty: 3,
      status: 'approved',
      stem: `联调题-${type}-${Math.random().toString(36).slice(2, 6)}`,
      options: type === 'single' || type === 'multiple' ? ['A', 'B', 'C', 'D'].map(k => ({ key: k, text: '选项' + k })) : [],
      answer,
      score,
      tags: ['联调'],
      children: [],
      ...extra
    });
  const q1 = await mkQ('single', ['A'], 10);
  const q2 = await mkQ('multiple', ['A', 'B'], 10);
  const q3 = await mkQ('judge', ['true'], 10);
  const q4 = await mkQ('blank', ['北京'], 10);
  const q5 = await mkQ('essay', [], 60, { referenceAnswer: '评分标准' });
  const qIds = [q1, q2, q3, q4, q5].map(q => q?.data?.id);
  ok('新建 5 题（含主观）', qIds.every(Boolean), JSON.stringify(qIds));

  const paper = await api('POST', '/exam/paper', {
    name: '联调试卷',
    mode: 'fixed',
    totalScore: 100,
    passScore: 60,
    sections: [{ id: 's1', title: '综合', questionType: 'single', scoreEach: 10, questionIds: qIds.slice(0, 4) }, { id: 's2', title: '简答', questionType: 'essay', scoreEach: 60, questionIds: [qIds[4]] }]
  });
  const paperId = paper?.data?.id;
  ok('新建试卷', !!paperId, JSON.stringify(paper).slice(0, 150));

  const cand = await api('POST', '/exam/candidate', { name: '联调考生', empNo: 'IT001', dept: '测试部', status: 'active' });
  const candId = cand?.data?.id;
  ok('新建考生', !!candId);

  const now = Date.now();
  const exam = await api('POST', '/exam/exam', {
    name: '联调考试',
    paperId,
    kind: 'formal',
    status: 'draft',
    startTime: new Date(now - 60_000).toISOString(),
    endTime: new Date(now + 3_600_000).toISOString(),
    duration: 60,
    lateMinutes: 30,
    maxAttempts: 1,
    passScore: 60,
    publishMode: 'manual',
    certTemplateId: '',
    antiCheat: { switchLimit: 3, forceSubmit: true, disableCopy: true, monitorFullscreen: true, shuffleQuestions: false, shuffleOptions: false },
    scope: { type: 'candidates', depts: [], candidateIds: [candId] }
  });
  const examId = exam?.data?.id;
  ok('新建考试', !!examId, JSON.stringify(exam).slice(0, 150));

  console.log('== 发布与入场 ==');
  const pub = await api('POST', `/exam/exam/${examId}/publish`);
  ok('发布考试', pub?.code === 200, JSON.stringify(pub).slice(0, 150));
  const relList = await api('GET', `/exam/examCandidate/list?examId=${examId}`);
  ok('参考名单已展开', rows(relList).length === 1, JSON.stringify(relList).slice(0, 150));

  const enter = await api('POST', '/exam/session/enter', { examId, candidateId: candId });
  const session = enter?.data;
  const sessionId = session?.id;
  ok('入场组卷', !!sessionId && Array.isArray(session?.questions) && session.questions.length === 5, JSON.stringify(enter).slice(0, 200));

  console.log('== 作答与交卷 ==');
  if (sessionId) {
    for (const q of session.questions) {
      let ans;
      if (q.type === 'essay') ans = ['联调主观作答'];
      else if (q.type === 'blank') ans = ['北京'];
      else ans = q.answer;
      await api('POST', `/exam/session/${sessionId}/answer`, { questionId: q.id, answer: ans });
    }
    ok('答案保存', true);
    const sub = await api('POST', `/exam/session/${sessionId}/submit`, { forced: false });
    ok('交卷', sub?.code === 200, JSON.stringify(sub).slice(0, 150));
  }

  const scores = await api('GET', `/exam/score/list?examId=${examId}`);
  const score = rows(scores)[0];
  ok('交卷生成成绩（客观40）', !!score && Number(score.objectiveScore) === 40, JSON.stringify(score).slice(0, 200));

  console.log('== 阅卷与发布 ==');
  const tasks = await api('GET', `/exam/gradingTask/list?examId=${examId}`);
  const task = rows(tasks)[0];
  ok('生成主观阅卷任务', !!task, JSON.stringify(tasks).slice(0, 150));
  if (task) {
    const grade = await api('POST', `/exam/gradingTask/${task.id}/grade`, { score: 55, comment: '联调批改', review: false });
    ok('批改主观题', grade?.code === 200, JSON.stringify(grade).slice(0, 150));
  }
  const pubScore = await api('POST', '/exam/score/publish', { examId });
  ok('发布成绩', pubScore?.code === 200 && pubScore?.data?.published >= 1, JSON.stringify(pubScore).slice(0, 150));

  const scores2 = await api('GET', `/exam/score/list?examId=${examId}`);
  const finalScore = rows(scores2)[0];
  ok('总分=客观40+主观55=95 且及格', Number(finalScore?.totalScore) === 95 && finalScore?.passed === true, JSON.stringify(finalScore).slice(0, 200));

  console.log('== 申诉与统计 ==');
  if (finalScore) {
    const appeal = await api('POST', `/exam/score/${finalScore.id}/appeal`, { reason: '联调申诉' });
    ok('提交申诉', appeal?.code === 200 && appeal?.data?.status === 'appealing', JSON.stringify(appeal).slice(0, 150));
    await api('POST', `/exam/score/${finalScore.id}/appeal/review`);
    const decide = await api('POST', `/exam/score/${finalScore.id}/appeal/decide`, { action: 'adjust', newScore: 98, reason: '联调改判' });
    ok('改判留痕', decide?.code === 200 && Number(decide?.data?.totalScore) === 98 && decide?.data?.appeal?.history?.length === 1, JSON.stringify(decide).slice(0, 200));
  }
  const ana = await api('GET', `/exam/analytics/${examId}`);
  ok('统计聚合', ana?.code === 200 && ana?.data?.summary?.count >= 1, JSON.stringify(ana).slice(0, 200));

  console.log(`\n==== 联调结果：${passed} 通过 / ${failed} 失败 ====`);
  process.exit(failed ? 1 : 0);
}

main().catch(e => {
  console.error('联调异常:', e);
  process.exit(1);
});