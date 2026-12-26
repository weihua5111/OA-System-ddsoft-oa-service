# -*- coding: utf-8 -*-
"""
20261225-chenweihua：W26 标准库种子生成器（可重复执行，幂等）。

输入：南方电网公司内控管理手册（2021年版）.xlsx.txt（两个 Sheet：内控管理手册 / 风险地图）
输出：
  1) script/ddl/postgresql/migrations/V20270211_04__audit_w2_std_seed.sql（ON CONFLICT DO NOTHING）
  2) docs/audit/contracts/demo-w26-std.json（演示子集，与 SQL 种子同源同 id）

口径：
  - 空单元格按合并单元格继承上一行（业务领域 / 一级业务 / 二级业务 / 风险一~三级）；
  - '/' 视为空；业务事项优先取「业务事项」列，空则回退「原内控手册业务事项」；
  - 业务树与风险树节点 id 由编码确定性 md5 生成，重复执行结果一致；
  - 不编造参考数据中不存在的条目；实际条数以脚本 stdout 统计为准。
"""
import hashlib
import io
import json
import os
import re
import sys

ROOT = r'D:\dev\ddsoft-oa-service'
SRC = r'C:\Users\45113\AppData\Local\DoubaoWork\User Data\Profile 2\.doubaowork\agent_mode\workspace\.sessions\38461882100843522\agents\m_0cwrH05CWMx\refs_extract\南方电网公司内控管理手册（2021年版）.xlsx.txt'
SEED_SQL = os.path.join(ROOT, r'script\ddl\postgresql\migrations\V20270211_04__audit_w2_std_seed.sql')
DEMO_JSON = os.path.join(ROOT, r'docs\audit\contracts\demo-w26-std.json')

TENANT = '000000'
OPERATOR = 'system'


def norm(v):
    return (v or '').strip()


def blank(v):
    v = norm(v)
    return '' if v in ('/', '－', '-') else v


def clean_name(v):
    v = blank(v)
    v = re.sub(r'^\d+\.', '', v)
    return v.strip()


def hid(code):
    return hashlib.md5(code.encode('utf-8')).hexdigest()


def sha256(text):
    return hashlib.sha256(text.encode('utf-8')).hexdigest()


def sql_str(v):
    if v is None:
        return 'NULL'
    v = str(v).replace("'", "''").replace('\r', ' ').strip()
    if not v:
        return 'NULL'
    return "'" + v + "'"


def sql_int(v):
    return 'NULL' if v is None else str(int(v))


# ---------- 解析 ----------
def load_lines():
    with io.open(SRC, encoding='utf-8-sig') as f:
        return f.read().splitlines()


def split_row(line, col_count):
    parts = [p.strip() for p in line.split('|')]
    if len(parts) < col_count:
        parts += [''] * (col_count - len(parts))
    return parts[:col_count]


def parse_handbook(lines):
    h = next(i for i, l in enumerate(lines) if l.startswith('序号 |'))
    rows = []
    for l in lines[h + 1:]:
        if l.startswith('====='):
            break
        if not l.strip():
            continue
        rows.append(split_row(l, 14))
    # 列：0 序号 1 业务领域 2 一级业务 3 重要制度 4 二级业务 5 一般制度 6 业务事项
    #     7 原内控手册业务事项 8 制度规定 9 内部控制指引 10 合规义务 11 对应风险分类 12 隐藏部分 13 内控合规要求
    items = []
    domain = l1 = l2 = ''
    for r in rows:
        d1 = blank(r[1])
        if not d1:
            r[1] = domain
        else:
            domain = d1
        d2 = blank(r[2])
        if not d2:
            r[2] = l1
        else:
            l1 = d2
        d4 = blank(r[4])
        if not d4:
            r[4] = l2
        else:
            l2 = d4
        item_name = blank(r[6]) or blank(r[7])
        items.append({
            'seq': r[0], 'domain': clean_name(r[1]), 'l1': clean_name(r[2]),
            'l2': clean_name(r[4]), 'item': item_name.strip(),
            'policy': blank(r[8]), 'ic': blank(r[9]), 'compl': blank(r[10]),
            'risk11': blank(r[11]), 'risk12': blank(r[12]), 'req': blank(r[13]),
        })
    return items


def parse_risk_map(lines):
    h = next(i for i, l in enumerate(lines) if l.startswith('一级风险 |'))
    rows = []
    for l in lines[h + 1:]:
        if not l.strip():
            continue
        rows.append(split_row(l, 8))
    # 列：0 一级风险 1 二级风险 2 三级风险 3 四级风险 4 风险来源 5 业务领域 6 一级业务 7 二级业务
    nodes = []
    l1 = l2 = l3 = ''
    for r in rows:
        d0 = blank(r[0])
        if not d0:
            r[0] = l1
        else:
            l1 = d0
        d1 = blank(r[1])
        if not d1:
            r[1] = l2
        else:
            l2 = d1
        d2 = blank(r[2])
        if not d2:
            r[2] = l3
        else:
            l3 = d2
        nodes.append({
            'l1': clean_name(r[0]), 'l2': clean_name(r[1]), 'l3': clean_name(r[2]),
            'leaf': clean_name(r[3]), 'source_raw': blank(r[4]),
            'biz_domain': clean_name(r[5]), 'biz_l1': clean_name(r[6]), 'biz_l2': clean_name(r[7]),
        })
    return nodes


# ---------- 业务领域树 ----------
class BizTree:
    def __init__(self):
        self.nodes = []
        self.by_code = {}
        self._counters = {}

    def _next_code(self, parent_code, level):
        key = (parent_code, level)
        self._counters[key] = self._counters.get(key, 0) + 1
        idx = self._counters[key]
        if level == 1:
            return 'BD-%02d' % idx
        return '%s-%02d' % (parent_code, idx)

    def get_or_create(self, level, parent_code, name):
        name = name.strip()
        if not name:
            return None
        for n in self.nodes:
            if n['parentCode'] == parent_code and n['name'] == name and n['level'] == level:
                return n
        code = self._next_code(parent_code or '0', level)
        node = {
            'id': hid(code), 'code': code, 'name': name, 'level': level,
            'parentCode': parent_code, 'parentId': '0', 'path': '', 'sort': 0,
            'domainOwnerId': None, 'domainOwnerName': None, 'status': 'ENABLE', 'remark': None,
        }
        self.nodes.append(node)
        self.by_code[code] = node
        return node

    def finalize(self):
        for n in self.nodes:
            parent = self.by_code.get(n['parentCode']) if n['parentCode'] else None
            n['parentId'] = parent['id'] if parent else '0'
            n['path'] = (parent['path'] + '/' + n['id']) if parent else '/' + n['id']
        # sort 按兄弟顺序
        counters = {}
        for n in self.nodes:
            key = n['parentId']
            counters[key] = counters.get(key, 0) + 1
            n['sort'] = counters[key]

    def find_by_norm(self, level, parent_code, name):
        if not name:
            return None
        for n in self.nodes:
            if n['level'] == level and n['parentCode'] == parent_code and n['name'] == name:
                return n
        return None


def build_biz_tree(items):
    tree = BizTree()
    enriched = []
    for it in items:
        d = tree.get_or_create(1, '0', it['domain'])
        a = tree.get_or_create(2, d['code'], it['l1']) if a_ok(it['l1']) else None
        b_parent = a['code'] if a else d['code']
        b = tree.get_or_create(3, b_parent, it['l2']) if b_ok(it['l2'], a) else None
        leaf_parent = b['code'] if b else (a['code'] if a else d['code'])
        leaf_name = it['item'] or ('业务事项-' + it['seq'])
        leaf = tree.get_or_create(4, leaf_parent, leaf_name)
        it['_biz_node_id'] = leaf['id']
        it['_biz_path'] = ' / '.join(x for x in [d['name'], a['name'] if a else '', b['name'] if b else '', leaf['name']] if x)
        it['_biz_leaf_name'] = leaf['name']
        enriched.append(it)
    tree.finalize()
    return tree, enriched


def a_ok(name):
    return bool(name)


def b_ok(name, parent_a):
    return bool(name) and parent_a is not None


# ---------- 风险地图树 ----------
SOURCE_MAP = [
    ('DEFECT', ('缺陷',)),
    ('DIVISION', ('分工方案',)),
    ('HANDBOOK', ('内控手册',)),
    ('RISK_LIST', ('清单', '信息表', '风险矩阵')),
    ('POLICY', ('制度',)),
]


def source_type(raw):
    if not raw:
        return 'OTHER'
    for code, keys in SOURCE_MAP:
        if any(k in raw for k in keys):
            return code
    return 'UNIT_SUPPLEMENT'


class RiskTree:
    def __init__(self):
        self.nodes = []
        self.by_code = {}
        self._counters = {}

    def _next_code(self, parent_code, level):
        key = (parent_code, level)
        self._counters[key] = self._counters.get(key, 0) + 1
        idx = self._counters[key]
        if level == 1:
            return 'RM1-%02d' % idx
        return '%s-%02d' % (parent_code, idx)

    def get_or_create(self, level, parent_code, name, payload):
        name = name.strip()
        if not name:
            return None
        for n in self.nodes:
            if n['parentCode'] == parent_code and n['name'] == name and n['level'] == level:
                return n
        code = self._next_code(parent_code or '0', level)
        node = {
            'id': hid(code), 'code': code, 'name': name, 'level': level,
            'parentCode': parent_code, 'parentId': '0', 'path': '', 'sort': 0,
            'sourceType': payload['sourceType'], 'sourceRaw': payload['sourceRaw'],
            'bizNodeId': None, 'description': payload['sourceRaw'], 'riskId': None,
            'status': 'ACTIVE', 'remark': None,
        }
        self.nodes.append(node)
        self.by_code[code] = node
        return node

    def finalize(self):
        for n in self.nodes:
            parent = self.by_code.get(n['parentCode']) if n['parentCode'] else None
            n['parentId'] = parent['id'] if parent else '0'
            n['path'] = (parent['path'] + '/' + n['id']) if parent else '/' + n['id']
        counters = {}
        for n in self.nodes:
            key = n['parentId']
            counters[key] = counters.get(key, 0) + 1
            n['sort'] = counters[key]


def build_risk_map(nodes, biz_tree):
    tree = RiskTree()
    for n in nodes:
        payload = {'sourceType': source_type(n['source_raw']), 'sourceRaw': n['source_raw']}
        l1 = tree.get_or_create(1, '0', n['l1'], payload)
        l2 = tree.get_or_create(2, l1['code'], n['l2'], payload) if n['l2'] else None
        l3 = tree.get_or_create(3, l2['code'] if l2 else l1['code'], n['l3'], payload) if n['l3'] else None
        leaf_parent = l3['code'] if l3 else (l2['code'] if l2 else l1['code'])
        leaf = tree.get_or_create(4, leaf_parent, n['leaf'], payload)
        # 业务落点回挂到业务树
        bd = biz_tree.find_by_norm(1, '0', n['biz_domain'])
        bl1 = biz_tree.find_by_norm(2, bd['code'], n['biz_l1']) if bd and n['biz_l1'] else None
        bl2 = biz_tree.find_by_norm(3, bl1['code'] if bl1 else bd['code'], n['biz_l2']) if (bd and n['biz_l2']) else None
        target = bl2 or bl1 or bd
        if leaf:
            leaf['bizNodeId'] = target['id'] if target else None
    tree.finalize()
    return tree


# ---------- SQL 生成 ----------
def gen_seed_sql(biz_tree, items, risk_tree, handbook_id):
    lines = []
    lines.append('-- 20261225-chenweihua：W26 标准库种子（内控手册 409 条 + 业务领域树 + 四级风险地图）')
    lines.append('-- 口径：与 gen_std_seed.py 同源；全部 INSERT 带 ON CONFLICT DO NOTHING，可重复执行；演示租户 000000。')
    lines.append('')

    # 业务领域树
    lines.append('-- 业务领域树（领域 › 一级业务 › 二级业务 › 业务事项）')
    for n in biz_tree.nodes:
        lines.append(
            'INSERT INTO audit_std_biz_domain (id, tenant_id, org_id, code, name, parent_id, path, level, sort, '
            'domain_owner_id, domain_owner_name, status, remark, created_by, updated_by) VALUES '
            "(%s, '%s', '0', %s, %s, %s, %s, %d, %d, %s, %s, %s, %s, '%s', '%s') ON CONFLICT DO NOTHING;"
            % (sql_str(n['id']), TENANT, sql_str(n['code']), sql_str(n['name']), sql_str(n['parentId']),
               sql_str(n['path']), n['level'], n['sort'], sql_str(n['domainOwnerId']),
               sql_str(n['domainOwnerName']), sql_str(n['status']), sql_str(n['remark']), OPERATOR, OPERATOR))

    # 风险地图
    lines.append('')
    lines.append('-- 四级风险地图（战略/市场/财务/安全生产/运营/法律 → 二级 → 三级 → 四级）')
    for n in risk_tree.nodes:
        lines.append(
            'INSERT INTO audit_std_risk_map (id, tenant_id, org_id, code, name, parent_id, path, level, source_type, '
            'source_raw, biz_node_id, description, risk_id, status, sort, remark, created_by, updated_by) VALUES '
            "(%s, '%s', '0', %s, %s, %s, %s, %d, %s, %s, %s, %s, %s, %s, %d, %s, '%s', '%s') ON CONFLICT DO NOTHING;"
            % (sql_str(n['id']), TENANT, sql_str(n['code']), sql_str(n['name']), sql_str(n['parentId']),
               sql_str(n['path']), n['level'], sql_str(n['sourceType']), sql_str(n['sourceRaw']),
               sql_str(n['bizNodeId']), sql_str(n['description']), sql_str(n['riskId']), sql_str(n['status']),
               n['sort'], sql_str(n['remark']), OPERATOR, OPERATOR))

    # 手册版本
    lines.append('')
    lines.append('-- 内控手册版本（2021 版，已发布）')
    snapshot = sha256('STD-HANDBOOK-2021-V1')
    lines.append(
        'INSERT INTO audit_std_handbook (id, tenant_id, org_id, year, version_no, title, status, published_at, '
        'signoff_json, snapshot_hash, remark, created_by, updated_by) VALUES '
        "(%s, '%s', '0', 2021, 1, %s, 'PUBLISHED', '2021-12-31 00:00:00', %s, %s, '南方电网公司内控管理手册（2021年版）基线导入', '%s', '%s') ON CONFLICT DO NOTHING;"
        % (sql_str(handbook_id), TENANT, sql_str('南方电网公司内控管理手册（2021年版）'),
           sql_str('{"signoff":"内控牵头部门审定发布"}'), sql_str(snapshot), OPERATOR, OPERATOR))

    # 手册条目
    lines.append('')
    lines.append('-- 内控手册条目（409 条）')
    for it in items:
        canon = '|'.join([it['seq'], it['_biz_leaf_name'], it['policy'], it['ic'], it['compl'],
                          it['risk11'], it['req']])
        h = sha256(canon)
        item_id = hid('STD-ITEM-' + it['seq'])
        lines.append(
            'INSERT INTO audit_std_handbook_item (id, tenant_id, org_id, handbook_id, serial_no, biz_node_id, '
            'biz_node_name, biz_path, level1_biz, level2_biz, biz_item_name, policy_rule_text, ic_guideline_text, '
            'compliance_text, risk_category_text, hidden_part_text, requirement_text, key_control_flag, '
            'source_type, status, snapshot_hash, sort, created_by, updated_by) VALUES '
            "(%s, '%s', '0', %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, %s, 0, 'STD_HANDBOOK', 'PUBLISHED', %s, %d, '%s', '%s') ON CONFLICT DO NOTHING;"
            % (sql_str(item_id), TENANT, sql_str(handbook_id), sql_str(it['seq']), sql_str(it['_biz_node_id']),
               sql_str(it['_biz_leaf_name']), sql_str(it['_biz_path']), sql_str(it['l1']), sql_str(it['l2']),
               sql_str(it['_biz_leaf_name']), sql_str(it['policy']), sql_str(it['ic']), sql_str(it['compl']),
               sql_str(it['risk11']), sql_str(it['risk12']), sql_str(it['req']), sql_str(h),
               int(it['seq']), OPERATOR, OPERATOR))

    with io.open(SEED_SQL, 'w', encoding='utf-8') as f:
        f.write('\n'.join(lines) + '\n')


# ---------- 演示 JSON ----------
def gen_demo_json(biz_tree, items, risk_tree, handbook_id):
    # 业务领域树：保留 23 个一级领域 + 前 7 个一级领域下的全部子孙节点
    level1 = [n for n in biz_tree.nodes if n['level'] == 1]
    keep_level1 = {n['id'] for n in level1[:7]}
    biz_demo = []
    for n in biz_tree.nodes:
        if n['level'] == 1:
            biz_demo.append(n)
        else:
            ancestor = n
            while ancestor and ancestor['level'] > 1:
                ancestor = next((x for x in biz_tree.nodes if x['id'] == ancestor['parentId']), None)
            if ancestor and ancestor['id'] in keep_level1:
                biz_demo.append(n)

    # 手册条目：挑字段完整的前 30 条
    complete = [it for it in items if it['policy'] and it['ic'] and it['compl'] and it['risk11'] and it['req']]
    picked = complete[:30] if len(complete) >= 30 else items[:30]
    handbook_items = []
    for it in picked:
        canon = '|'.join([it['seq'], it['_biz_leaf_name'], it['policy'], it['ic'], it['compl'],
                          it['risk11'], it['req']])
        h = sha256(canon)
        handbook_items.append({
            'id': hid('STD-ITEM-' + it['seq']),
            'handbookId': handbook_id,
            'serialNo': it['seq'],
            'bizNodeId': it['_biz_node_id'],
            'bizNodeName': it['_biz_leaf_name'],
            'bizPath': it['_biz_path'],
            'level1Biz': it['l1'],
            'level2Biz': it['l2'],
            'bizItemName': it['_biz_leaf_name'],
            'policyRuleText': it['policy'],
            'icGuidelineText': it['ic'],
            'complianceText': it['compl'],
            'riskCategoryText': it['risk11'],
            'hiddenPartText': it['risk12'],
            'requirementText': it['req'],
            'keyControlFlag': 0,
            'sourceType': 'STD_HANDBOOK',
            'status': 'PUBLISHED',
            'snapshotHash': h,
            'sort': int(it['seq']),
        })

    # 风险地图：前 2 个一级分支下的全部节点（叶子 ≥ 40）
    keep_r1 = {n['id'] for n in risk_tree.nodes if n['level'] == 1}
    first_two = list(keep_r1)[:2]
    risk_demo = []
    for n in risk_tree.nodes:
        if n['level'] == 1:
            if n['id'] in first_two:
                risk_demo.append(n)
            continue
        ancestor = n
        while ancestor and ancestor['level'] > 1:
            ancestor = next((x for x in risk_tree.nodes if x['id'] == ancestor['parentId']), None)
        if ancestor and ancestor['id'] in first_two:
            risk_demo.append(n)

    demo = {
        'bizDomains': [{
            'id': n['id'], 'code': n['code'], 'name': n['name'], 'parentId': n['parentId'],
            'path': n['path'], 'level': n['level'], 'sort': n['sort'],
            'status': n['status'], 'domainOwnerId': n['domainOwnerId'],
            'domainOwnerName': n['domainOwnerName'], 'remark': n['remark'],
        } for n in biz_demo],
        'handbooks': [{
            'id': handbook_id, 'year': 2021, 'versionNo': 1,
            'title': '南方电网公司内控管理手册（2021年版）', 'status': 'PUBLISHED',
            'publishedAt': '2021-12-31 00:00:00',
            'signoffJson': '{"signoff":"内控牵头部门审定发布"}',
            'snapshotHash': sha256('STD-HANDBOOK-2021-V1'),
        }],
        'handbookItems': handbook_items,
        'riskMapNodes': [{
            'id': n['id'], 'code': n['code'], 'name': n['name'], 'parentId': n['parentId'],
            'path': n['path'], 'level': n['level'], 'sourceType': n['sourceType'],
            'sourceRaw': n['sourceRaw'], 'bizNodeId': n['bizNodeId'],
            'description': n['description'], 'riskId': n['riskId'],
            'status': n['status'], 'sort': n['sort'],
        } for n in risk_demo],
    }
    with io.open(DEMO_JSON, 'w', encoding='utf-8') as f:
        json.dump(demo, f, ensure_ascii=False, indent=2)


def main():
    lines = load_lines()
    items = parse_handbook(lines)
    risk_nodes = parse_risk_map(lines)
    biz_tree, enriched = build_biz_tree(items)
    risk_tree = build_risk_map(risk_nodes, biz_tree)
    handbook_id = hid('STD-HANDBOOK-2021-V1')
    gen_seed_sql(biz_tree, enriched, risk_tree, handbook_id)
    gen_demo_json(biz_tree, enriched, risk_tree, handbook_id)

    # 统计输出（验收记录用）
    biz_levels = {}
    for n in biz_tree.nodes:
        biz_levels[n['level']] = biz_levels.get(n['level'], 0) + 1
    risk_levels = {}
    for n in risk_tree.nodes:
        risk_levels[n['level']] = risk_levels.get(n['level'], 0) + 1
    print('handbook items:', len(enriched))
    print('biz domain nodes:', len(biz_tree.nodes), 'by level:', biz_levels)
    print('risk map nodes:', len(risk_tree.nodes), 'by level:', risk_levels)
    print('seed sql:', SEED_SQL)
    print('demo json:', DEMO_JSON)


if __name__ == '__main__':
    main()
