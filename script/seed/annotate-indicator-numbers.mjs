// 20261115-chenweihua 一次性工具：给 B3 领域模型的装箱数值字段（Double/Integer）
// 批量补 @JsonSerialize(using = IndNumberSerializer.class)，摘出全局 Number→String 口径。
// 只加注解与缺失 import，不改字段类型、不动转换器，null 语义保持不变。
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

// 领域模型目录按「本脚本位置 → 仓库根」推导，不再写死本机盘符
const dir = fileURLToPath(new URL('../../flowengine-indicator-domain/src/main/java/org/flowengine/indicator/domain/model', import.meta.url));
const files = [
  'IndUnitIngest.java', 'IndScene.java', 'IndHomeSummary.java', 'IndRuleTemplate.java',
  'IndDeptStat.java', 'IndRealtimeItem.java', 'IndQualitySummary.java', 'IndOpsIngestRow.java',
  'IndQualityIssue.java', 'IndSupervision.java', 'IndTargetRow.java', 'IndTargetScenario.java',
  'IndTodoItem.java', 'IndAlertRule.java', 'IndAlertResult.java', 'IndAssessRow.java', 'IndAlertMeta.java'
];
const ANN = '@JsonSerialize(using = IndNumberSerializer.class)';
const IMP_SER = 'import org.flowengine.indicator.domain.support.IndNumberSerializer;';
const IMP_ANN = 'import tools.jackson.databind.annotation.JsonSerialize;';

function addImport(lines, imp, eol) {
  if (lines.some(l => l.trim() === imp)) return 0;
  let first = lines.findIndex(l => l.startsWith('import '));
  if (first === -1) {
    const pkg = lines.findIndex(l => l.startsWith('package '));
    lines.splice(pkg + 1, 0, '', imp);
    return 1;
  }
  let pos = first;
  while (pos < lines.length && lines[pos].startsWith('import ') && lines[pos] < imp) pos++;
  lines.splice(pos, 0, imp);
  return 1;
}

let total = 0;
for (const f of files) {
  const p = path.join(dir, f);
  const raw = fs.readFileSync(p, 'utf8');
  const eol = raw.includes('\r\n') ? '\r\n' : '\n';
  const lines = raw.split(/\r?\n/);
  const out = [];
  let added = 0;
  for (const line of lines) {
    const m = /^(\s*)private (Double|Integer) \w+;\s*$/.exec(line);
    if (m) {
      let j = out.length - 1;
      while (j >= 0 && out[j].trim() === '') j--;
      const prev = j >= 0 ? out[j].trim() : '';
      if (!prev.startsWith('@JsonSerialize')) {
        out.push(m[1] + ANN);
        added++;
      }
    }
    out.push(line);
  }
  const impAdded = addImport(out, IMP_SER, eol) + addImport(out, IMP_ANN, eol);
  if (added > 0 || impAdded > 0) {
    fs.writeFileSync(p, out.join(eol), 'utf8');
  }
  console.log(`${f}: +${added} annotations, +${impAdded} imports`);
  total += added;
}
console.log(`TOTAL annotations added: ${total}`);