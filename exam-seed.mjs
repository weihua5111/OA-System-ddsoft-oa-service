// 考试管理系统演示数据种子（灌入真实数据库，走真实 API + 真实业务流程）。
// 运行：node exam-seed.mjs （需后端 :8083 运行；会先清空考试表再灌入干净演示数据）
const BASE = 'http://127.0.0.1:8083';
let token = '';
const H = () => ({ 'Content-Type': 'application/json', clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e', Authorization: 'Bearer ' + token });
async function api(method, path, body) {
  const res = await fetch(BASE + path, { method, headers: H(), body: body ? JSON.stringify(body) : undefined });
  const j = await res.json().catch(() => ({}));
  if (j.code !== 200) throw new Error(`${method} ${path} -> ${j.code} ${j.msg}`);
  return j.data;
}
const rows = (d) => d?.rows ?? d ?? [];
const now = Date.now();
const iso = (t) => new Date(t).toISOString();
const MIN = 60000, HOUR = 3600000, DAY = 86400000;

async function main() {
  const login = await (await fetch(BASE + '/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json', clientid: 'e5cd7e4891bf95d1d19206ce24a7b32e' }, body: JSON.stringify({ tenantId: '000000', username: 'admin', password: 'admin123', clientId: 'e5cd7e4891bf95d1d19206ce24a7b32e', grantType: 'password' }) })).json();
  token = login.data.access_token;
  console.log('登录成功');

  // ===== 设置 =====
  await api('POST', '/exam/settings', {
    defaultDuration: 60, defaultSwitchLimit: 3, multipleStrategy: 'partial', blankMatch: 'ignoreCase',
    roleMatrix: {
      admin: ['dashboard','questions','papers','exams','candidates','monitor','grading','scores','analytics','certificates','settings','logs','my-exams','my-scores','my-certs'],
      author: ['dashboard','questions','papers'], proctor: ['dashboard','exams','monitor'], grader: ['dashboard','grading','scores'], candidate: ['my-exams','my-scores','my-certs']
    }
  });

  // ===== 证书模板 =====
  const t1 = await api('POST', '/exam/certTemplate', { name: '安全生产考核合格证', title: '安全生产考核合格证书', body: '兹证明 {name} 同志已通过《{exam}》，考核成绩 {score} 分，具备上岗安全资质，特发此证。', issuer: '公司安全生产委员会' });
  const t2 = await api('POST', '/exam/certTemplate', { name: '培训结业证书', title: '培训结业证书', body: '兹证明 {name} 已完成《{exam}》全部课程并通过考核（成绩 {score} 分），准予结业。发证日期：{date}。', issuer: '公司人力资源部' });

  // ===== 分类 =====
  const cat = {};
  const mkCat = async (name, parentId = '') => { const c = await api('POST', '/exam/category', { name, parentId }); cat[name] = c.id; return c.id; };
  await mkCat('安全生产'); await mkCat('消防安全', cat['安全生产']); await mkCat('电气安全', cat['安全生产']);
  await mkCat('规章制度'); await mkCat('企业文化'); await mkCat('产品知识'); await mkCat('信息安全'); await mkCat('数据安全', cat['信息安全']);

  // ===== 题目 =====
  const Q = [];
  const mkQ = async (type, categoryName, difficulty, stem, opts = {}) => {
    const options = (type === 'single' || type === 'multiple') ? (opts.options || ['选项甲','选项乙','选项丙','选项丁']).map((text, i) => ({ key: 'ABCD'[i], text })) : [];
    const q = await api('POST', '/exam/question', {
      type, categoryId: cat[categoryName], difficulty, stem, options,
      answer: opts.answer || (type === 'judge' ? ['true'] : type === 'single' ? ['A'] : []),
      referenceAnswer: opts.referenceAnswer || '', analysis: opts.analysis || '', score: opts.score || 4,
      tags: opts.tags || [], status: 'approved', children: opts.children || []
    });
    Q.push(q); return q;
  };
  // 单选 12
  await mkQ('single','消防安全',1,'发生火灾时，以下哪种逃生方式是正确的？',{options:['乘坐电梯快速下楼','用湿毛巾捂住口鼻低姿沿疏散通道撤离','返回工位取个人物品','躲进密闭储藏室等待'],answer:['B'],tags:['消防','应急'],analysis:'火灾时电梯可能断电困人，低姿撤离减少吸入烟气。'});
  await mkQ('single','消防安全',2,'灭火器压力表指针处于哪个区域表示压力正常？',{options:['红色区域','黄色区域','绿色区域','黑色区域'],answer:['C'],tags:['消防']});
  await mkQ('single','电气安全',2,'发现电线绝缘层破损冒火花，首先应当？',{options:['用手将电线拨开','立即切断电源并报告','用水浇灭','继续使用观察'],answer:['B'],tags:['电气','应急']});
  await mkQ('single','安全生产',1,'进入生产车间必须佩戴的防护用品是？',{options:['安全帽与防护鞋','墨镜','蓝牙耳机','休闲手套'],answer:['A'],tags:['劳保']});
  await mkQ('single','安全生产',3,'有限空间作业前必须执行的程序是？',{options:['直接进入作业','先通风、再检测、后作业','边作业边通风','只需口头报备'],answer:['B'],tags:['有限空间']});
  await mkQ('single','电气安全',3,'设备检修时防止误送电的关键措施是？',{options:['挂「禁止合闸」牌并上锁','口头通知同事','快速完成检修','断开照明电源'],answer:['A'],tags:['电气']});
  await mkQ('single','消防安全',4,'下列关于疏散通道说法正确的是？',{options:['可临时堆放货物','保持畅通严禁占用','夜间可以上锁','宽度不足可缩减'],answer:['B'],tags:['消防']});
  await mkQ('single','安全生产',5,'可燃气体报警器持续报警，正确的处置顺序是？',{options:['先查找泄漏点再停机','立即停机断料、疏散人员、通风检测、查明原因','关闭报警器继续生产','等待班长指示'],answer:['B'],tags:['应急','危化']});
  await mkQ('single','规章制度',1,'员工请假 3 天（含）以上须由谁审批？',{options:['直属主管','部门负责人','人力资源部','总经理'],answer:['B'],tags:['考勤']});
  await mkQ('single','企业文化',1,'公司核心价值观中排在首位的是？',{options:['客户第一','利润第一','规模第一','速度第一'],answer:['A'],tags:['价值观']});
  await mkQ('single','产品知识',2,'旗舰产品 X1 的标准质保期是？',{options:['6 个月','12 个月','24 个月','36 个月'],answer:['C'],tags:['产品']});
  await mkQ('single','数据安全',3,'收到自称 IT 部门的邮件要求点击链接重置密码，应当？',{options:['立即点击修改','通过官方渠道核实后再操作','转发给同事确认','回复邮件询问'],answer:['B'],tags:['钓鱼']});
  // 多选 6
  await mkQ('multiple','安全生产',2,'下列属于「三违」行为的有？',{options:['违章指挥','违章作业','违反劳动纪律','违反着装品牌要求'],answer:['A','B','C'],tags:['三违']});
  await mkQ('multiple','消防安全',3,'动火作业现场必须配备的有？',{options:['灭火器材','监火人','动火作业票','音响设备'],answer:['A','B','C'],tags:['消防']});
  await mkQ('multiple','电气安全',4,'临时用电作业正确的做法包括？',{options:['办理临时用电作业票','使用带漏电保护的配电装置','电缆架空或穿管保护','一个插排串接多个插排'],answer:['A','B','C'],tags:['电气']});
  await mkQ('multiple','安全生产',3,'事故报告应当包含的内容有？',{options:['事故发生时间地点','简要经过与伤亡情况','已采取的应急措施','责任人家庭情况'],answer:['A','B','C'],tags:['事故']});
  await mkQ('multiple','数据安全',3,'下列属于敏感数据的有？',{options:['客户身份证号','未公开财务报表','员工薪酬明细','公司公开宣传册'],answer:['A','B','C'],tags:['数据安全']});
  await mkQ('multiple','规章制度',2,'下列符合差旅报销规定的有？',{options:['事前审批','凭合规发票报销','超标准部分自行承担','替他人代报发票'],answer:['A','B','C'],tags:['财务']});
  // 判断 10
  await mkQ('judge','消防安全',1,'消防安全出口可以在夜间上锁以防盗。',{answer:['false'],tags:['消防'],score:2});
  await mkQ('judge','安全生产',1,'安全帽出现裂纹但只要不影响佩戴就可继续使用。',{answer:['false'],tags:['劳保'],score:2});
  await mkQ('judge','电气安全',2,'非电工人员不得擅自接拉临时电线。',{answer:['true'],tags:['电气'],score:2});
  await mkQ('judge','安全生产',2,'班前会可以省略，直接开始作业。',{answer:['false'],tags:['班组'],score:2});
  await mkQ('judge','消防安全',3,'油类火灾可以用水直接扑救。',{answer:['false'],tags:['消防'],score:2});
  await mkQ('judge','安全生产',3,'高处作业（2 米及以上）必须系挂安全带。',{answer:['true'],tags:['高处作业'],score:2});
  await mkQ('judge','电气安全',4,'漏电保护器跳闸后可强行反复合闸试送电。',{answer:['false'],tags:['电气'],score:2});
  await mkQ('judge','安全生产',4,'发生事故后应先抢救设备再抢救人员。',{answer:['false'],tags:['应急'],score:2});
  await mkQ('judge','规章制度',1,'员工可以在工作时间从事与岗位无关的兼职。',{answer:['false'],tags:['纪律'],score:2});
  await mkQ('judge','信息安全',2,'办公电脑可以安装来历不明的破解软件。',{answer:['false'],tags:['安全意识'],score:2});
  // 填空 6
  await mkQ('blank','安全生产',2,'我国安全生产方针是「安全第一、预防为主、____」。',{answer:['综合治理'],tags:['方针']});
  await mkQ('blank','消防安全',2,'火警报警电话是____。',{answer:['119'],tags:['消防']});
  await mkQ('blank','安全生产',3,'「四不放过」指事故原因未查清不放过、责任人员未处理不放过、整改措施未落实不放过、____未受到教育不放过。',{answer:['有关人员|相关人员'],tags:['事故']});
  await mkQ('blank','电气安全',3,'我国规定的安全电压额定值等级有 42V、36V、24V、12V 和____V。',{answer:['6'],tags:['电气']});
  await mkQ('blank','企业文化',1,'公司成立于____年。',{answer:['2008'],tags:['司史']});
  await mkQ('blank','产品知识',2,'产品 X1 的额定功率是____W。',{answer:['1200'],tags:['产品']});
  // 简答 3
  const essay1 = await mkQ('essay','安全生产',4,'简述有限空间作业的主要风险及管控措施（不少于 3 条）。',{referenceAnswer:'风险：中毒窒息、燃爆、淹溺、坍塌。管控：作业审批；先通风再检测后作业；专人监护；佩戴防护用品；应急装备现场备用。',score:20,tags:['有限空间','简答']});
  await mkQ('essay','企业文化',2,'谈谈你对「客户第一」价值观的理解，并结合岗位举一个实例。',{referenceAnswer:'理解准确（8 分）+ 实例贴切（12 分）。',score:20,tags:['价值观','简答']});
  const essay3 = await mkQ('essay','数据安全',4,'某同事通过个人网盘传输客户资料图方便，请指出风险并给出合规做法。',{referenceAnswer:'风险：数据泄露、不可审计、违反数据安全制度。合规：使用公司批准的加密传输渠道、最小授权、留痕审批。',score:20,tags:['数据安全','简答']});
  // 材料题 2（含子题）
  const mat1 = await mkQ('material','安全生产',4,'【材料】某班组在储罐区动火作业，未办作业票，监火人离岗，焊机接地线搭接工艺管线，火花引燃地沟油气致 1 人轻伤。',{score:14,tags:['事故分析'],children:[
    { id:'m1c1', type:'single', categoryId:cat['安全生产'], difficulty:3, stem:'本起事故的直接原因是？', options:['火花引燃地沟油气','未办理作业票','监火人离岗','接地线搭接错误'].map((t,i)=>({key:'ABCD'[i],text:t})), answer:['A'], score:4, tags:[], status:'approved', referenceAnswer:'', analysis:'', children:[] },
    { id:'m1c2', type:'judge', categoryId:cat['安全生产'], difficulty:3, stem:'监火人作业期间可以临时离岗处理其他事务。', options:[], answer:['false'], score:2, tags:[], status:'approved', referenceAnswer:'', analysis:'', children:[] },
    { id:'m1c3', type:'essay', categoryId:cat['安全生产'], difficulty:4, stem:'列出本案例至少 3 项违章行为并给出整改措施。', options:[], answer:[], score:8, tags:[], status:'approved', referenceAnswer:'违章：无票作业、监火人离岗、接地线错误、地沟未封堵检测。整改：作业票制度、监火人职责、接地规范、动火前清理检测。', analysis:'', children:[] }
  ]});
  await mkQ('material','数据安全',3,'【材料】某员工收到「系统升级」短信，点击链接输入 OA 账号密码，随后账号异地登录，客户清单被下载。',{score:12,tags:['钓鱼'],children:[
    { id:'m2c1', type:'single', categoryId:cat['数据安全'], difficulty:2, stem:'该攻击手段属于？', options:['钓鱼攻击','DDoS 攻击','勒索软件','物理入侵'].map((t,i)=>({key:'ABCD'[i],text:t})), answer:['A'], score:4, tags:[], status:'approved', referenceAnswer:'', analysis:'', children:[] },
    { id:'m2c2', type:'single', categoryId:cat['数据安全'], difficulty:3, stem:'发现账号异常后第一时间应当？', options:['修改密码并报告安全部门','删除短信了事','继续观察','告诉同事帮忙登录看看'].map((t,i)=>({key:'ABCD'[i],text:t})), answer:['A'], score:4, tags:[], status:'approved', referenceAnswer:'', analysis:'', children:[] },
    { id:'m2c3', type:'judge', categoryId:cat['数据安全'], difficulty:2, stem:'为便于记忆，多个系统可以使用同一密码。', options:[], answer:['false'], score:4, tags:[], status:'approved', referenceAnswer:'', analysis:'', children:[] }
  ]});
  console.log('题目创建完成:', Q.length);

  // ===== 试卷 =====
  const singleIds = Q.filter(q=>q.type==='single').map(q=>q.id);
  const multipleIds = Q.filter(q=>q.type==='multiple').map(q=>q.id);
  const judgeIds = Q.filter(q=>q.type==='judge').map(q=>q.id);
  const blankIds = Q.filter(q=>q.type==='blank').map(q=>q.id);
  const p1 = await api('POST','/exam/paper',{ name:'安全生产上岗考核卷（A 卷）', mode:'fixed', description:'覆盖消防/电气/作业许可/应急处置，含 1 道简答。', totalScore:100, passScore:60, shuffleQuestions:false, shuffleOptions:false, sections:[
    {id:'p1s1',title:'一、单选题（每题 4 分）',questionType:'single',scoreEach:4,questionIds:singleIds.slice(0,8)},
    {id:'p1s2',title:'二、多选题（每题 4 分）',questionType:'multiple',scoreEach:4,questionIds:multipleIds.slice(0,4)},
    {id:'p1s3',title:'三、判断题（每题 2 分）',questionType:'judge',scoreEach:2,questionIds:judgeIds.slice(0,8)},
    {id:'p1s4',title:'四、填空题（每题 4 分）',questionType:'blank',scoreEach:4,questionIds:blankIds.slice(0,4)},
    {id:'p1s5',title:'五、简答题（20 分）',questionType:'essay',scoreEach:20,questionIds:[essay1.id]}
  ]});
  const p2 = await api('POST','/exam/paper',{ name:'规章制度随机测验卷', mode:'random', description:'一人一卷：单选 10 + 多选 5 + 判断 10。', totalScore:60, passScore:36, shuffleQuestions:true, shuffleOptions:true, sections:[
    {id:'p2s1',title:'一、单选题（每题 3 分）',questionType:'single',scoreEach:3,questionIds:[],rule:{categoryId:'',count:10,difficultyMix:[2,2,1]}},
    {id:'p2s2',title:'二、多选题（每题 4 分）',questionType:'multiple',scoreEach:4,questionIds:[],rule:{categoryId:'',count:5,difficultyMix:[2,2,1]}},
    {id:'p2s3',title:'三、判断题（每题 1 分）',questionType:'judge',scoreEach:1,questionIds:[],rule:{categoryId:'',count:10,difficultyMix:[2,2,1]}}
  ]});
  const p3 = await api('POST','/exam/paper',{ name:'信息安全综合测评卷', mode:'mixed', description:'固定简答 1 题 + 随机客观题。', totalScore:100, passScore:60, shuffleQuestions:false, shuffleOptions:true, sections:[
    {id:'p3s1',title:'一、简答题（20 分）',questionType:'essay',scoreEach:20,questionIds:[essay3.id]},
    {id:'p3s2',title:'二、单选题（每题 5 分）',questionType:'single',scoreEach:5,questionIds:[],rule:{categoryId:'',count:8,difficultyMix:[2,2,1]}},
    {id:'p3s3',title:'三、判断题（每题 2 分）',questionType:'judge',scoreEach:2,questionIds:[],rule:{categoryId:'',count:5,difficultyMix:[1,1,1]}},
    {id:'p3s4',title:'四、填空题（每题 6 分）',questionType:'blank',scoreEach:6,questionIds:[],rule:{categoryId:'',count:5,difficultyMix:[1,1,1]}}
  ]});
  console.log('试卷创建完成: 3');

  // ===== 考生 =====
  const candData = [
    ['张伟','EMP001','生产部',['班组长']],['李娜','EMP002','生产部',[]],['王强','EMP003','生产部',['新员工']],
    ['刘洋','EMP004','研发部',[]],['陈静','EMP005','研发部',['新员工']],['杨帆','EMP006','研发部',[]],
    ['赵敏','EMP007','市场部',[]],['孙磊','EMP008','市场部',['班组长']],['周婷','EMP009','财务部',[]],
    ['吴刚','EMP010','财务部',[]],['郑爽','EMP011','人事部',['新员工']],['冯远','EMP012','人事部',[]]
  ];
  const candidates = [];
  for (const [name, empNo, dept, tags] of candData) {
    candidates.push(await api('POST','/exam/candidate',{ name, empNo, dept, email:`${empNo.toLowerCase()}@example.com`, tags, status:'active' }));
  }
  console.log('考生创建完成:', candidates.length);

  const antiCheat = { switchLimit:3, forceSubmit:true, disableCopy:true, monitorFullscreen:true, shuffleQuestions:false, shuffleOptions:false };
  const mkExam = (name, paperId, kind, start, end, extra={}) => api('POST','/exam/exam',{
    name, paperId, kind, description:extra.description||'', startTime:iso(start), endTime:iso(end),
    duration:extra.duration||60, lateMinutes:extra.lateMinutes??30, maxAttempts:extra.maxAttempts||1,
    passScore:extra.passScore||60, publishMode:extra.publishMode||'manual', certTemplateId:extra.certTemplateId||'',
    antiCheat:extra.antiCheat||antiCheat, scope:extra.scope||{type:'all',depts:[],candidateIds:[]}, status:'draft'
  });

  // ===== e3 信息安全测评（已结束）：跑 10 人真实流程 → 成绩/证书/统计 =====
  const e3 = await mkExam('信息安全意识季度测评', p3.id, 'formal', now-HOUR, now+HOUR, {duration:45, lateMinutes:120, certTemplateId:t2.id, description:'全员信息安全测评，成绩已公布，及格自动颁发证书。'});
  await api('POST',`/exam/exam/${e3.id}/publish`);
  const e3rels = rows(await api('GET',`/exam/examCandidate/list?examId=${e3.id}&pageSize=100`));
  const skills = [0.92,0.85,0.55,0.78,0.62,0.88,0.48,0.70,0.81,0.58];
  for (let i=0;i<Math.min(10,e3rels.length);i++) {
    const rel = e3rels[i];
    const sess = await api('POST','/exam/session/enter',{ examId:e3.id, candidateId:rel.candidateId });
    const skill = skills[i];
    for (const q of sess.questions) {
      let ans;
      const hit = ((i*7 + q.id.charCodeAt(q.id.length-1)) % 10) / 10 < skill;
      if (q.type==='essay') ans=['结合岗位实际，从制度要求、风险识别、应急处置三方面作答：严格作业审批，作业前风险辨识与检测，现场监护与应急准备。'];
      else if (q.type==='blank') ans=q.answer.map(a=>hit?a.split('|')[0]:'不知道');
      else if (q.type==='material') { for (const c of q.children) { await api('POST',`/exam/session/${sess.id}/answer`,{questionId:c.id, answer: c.type==='essay'?['违章：无票作业、监火人离岗、接地线错误。整改：作业票制度、监火人职责、接地规范。']: (hit?c.answer:[c.answer[0]==='A'?'B':'A'])}); } continue; }
      else ans = hit ? q.answer : [q.answer[0]==='A'?'B':'A'];
      await api('POST',`/exam/session/${sess.id}/answer`,{questionId:q.id, answer:ans});
    }
    await api('POST',`/exam/session/${sess.id}/submit`,{forced:false});
  }
  // 批改 e3 主观题
  const e3tasks = rows(await api('GET',`/exam/gradingTask/list?examId=${e3.id}&pageSize=200`));
  for (const t of e3tasks) { await api('POST',`/exam/gradingTask/${t.id}/grade`,{score: Math.round(Number(t.maxScore)*0.8), comment:'要点覆盖较全，结合岗位实例。', review:true}); }
  await api('POST','/exam/score/publish',{ examId:e3.id });
  await api('POST',`/exam/exam/${e3.id}/transition`,{to:'ongoing'});
  await api('POST',`/exam/exam/${e3.id}/transition`,{to:'ended'});
  await api('POST',`/exam/exam/${e3.id}/transition`,{to:'archived'});
  console.log('e3 已结束并归档，成绩/证书已生成');

  // ===== e1 安全生产考核（进行中）：2 人正考 + 2 人已交 =====
  const e1 = await mkExam('2026 第四季度安全生产上岗考核', p1.id, 'formal', now-10*MIN, now+2*HOUR, {duration:60, lateMinutes:30, certTemplateId:t1.id, description:'生产全员上岗资质考核，含主观简答。'});
  await api('POST',`/exam/exam/${e1.id}/publish`);
  const e1rels = rows(await api('GET',`/exam/examCandidate/list?examId=${e1.id}&pageSize=100`));
  // 前 2 人入场并答部分题（正考中，供监考）
  for (let i=0;i<2;i++) {
    const sess = await api('POST','/exam/session/enter',{ examId:e1.id, candidateId:e1rels[i].candidateId });
    for (const q of sess.questions.slice(0,6)) { if (q.type!=='material') await api('POST',`/exam/session/${sess.id}/answer`,{questionId:q.id,answer:q.answer}); }
    if (i===1) await api('POST',`/exam/session/${sess.id}/violation`,{type:'switch_screen'});
  }
  // 第 3、4 人完整作答并交卷（供阅卷）
  for (let i=2;i<4;i++) {
    const sess = await api('POST','/exam/session/enter',{ examId:e1.id, candidateId:e1rels[i].candidateId });
    for (const q of sess.questions) {
      if (q.type==='essay') await api('POST',`/exam/session/${sess.id}/answer`,{questionId:q.id,answer:['有限空间风险：中毒窒息、燃爆、淹溺。管控：审批、通风检测、专人监护。']});
      else if (q.type==='material') { for (const c of q.children) await api('POST',`/exam/session/${sess.id}/answer`,{questionId:c.id,answer:c.type==='essay'?['违章与整改要点作答']:c.answer}); }
      else if (q.type==='blank') await api('POST',`/exam/session/${sess.id}/answer`,{questionId:q.id,answer:q.answer.map(a=>a.split('|')[0])});
      else await api('POST',`/exam/session/${sess.id}/answer`,{questionId:q.id,answer:q.answer});
    }
    await api('POST',`/exam/session/${sess.id}/submit`,{forced:false});
  }
  console.log('e1 进行中：2 人正考 + 2 人已交');

  // ===== e2 新员工测验（已发布未来）/ e4 练习（草稿）/ e5 补考（归档）=====
  await mkExam('新员工企业文化入职测验', p2.id, 'mock', now+2*DAY, now+2*DAY+4*HOUR, {duration:30, maxAttempts:2, passScore:36, publishMode:'auto', antiCheat:{...antiCheat,switchLimit:5,shuffleQuestions:true,shuffleOptions:true}, description:'随机抽题一人一卷，交卷自动出分。'});
  const e2 = rows(await api('GET','/exam/exam/list?pageSize=100')).find(e=>e.name==='新员工企业文化入职测验');
  await api('POST',`/exam/exam/${e2.id}/publish`);
  await mkExam('产品知识随堂练习（11 月）', p2.id, 'practice', now+5*DAY, now+5*DAY+2*HOUR, {duration:20, maxAttempts:3, passScore:36, publishMode:'auto', scope:{type:'dept',depts:['市场部'],candidateIds:[]}, antiCheat:{...antiCheat,switchLimit:0,forceSubmit:false}, description:'市场部产品知识练习。'});
  const e5 = await mkExam('规章制度补考（10 月）', p2.id, 'formal', now-20*DAY, now-20*DAY+2*HOUR, {duration:30, passScore:36, scope:{type:'candidates',depts:[],candidateIds:[candidates[2].id,candidates[4].id,candidates[10].id]}, description:'10 月未及格人员补考。'});
  await api('POST',`/exam/exam/${e5.id}/publish`);
  await api('POST',`/exam/exam/${e5.id}/transition`,{to:'ongoing'});
  await api('POST',`/exam/exam/${e5.id}/transition`,{to:'ended'});
  await api('POST',`/exam/exam/${e5.id}/transition`,{to:'archived'});
  console.log('e2 已发布 / e4 草稿 / e5 归档 完成');

  // ===== 汇总 =====
  const summary = {};
  for (const r of ['category','question','paper','exam','candidate','examCandidate','session','gradingTask','score','certificate','certTemplate','auditLog']) {
    const d = await api('GET',`/exam/${r}/list?pageSize=1`);
    summary[r] = d.total;
  }
  console.log('\n==== 演示数据灌入完成 ====');
  console.log(JSON.stringify(summary, null, 2));
}
main().catch(e => { console.error('种子失败:', e.message); process.exit(1); });