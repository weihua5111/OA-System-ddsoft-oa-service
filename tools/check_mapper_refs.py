"""校验所有 MyBatis 映射 XML 引用的 Java 类型是否真实存在。

用途：P1-a 搬迁实体/映射后，XML 里的 namespace、resultMap type 仍指向旧包名，
      compile 阶段不解析 XML，只有启动时 MyBatis 才报 parse 失败——本脚本把这类问题提前抓出来。

检查项：每份 */resources/mapper/**/*.xml 的
  1) <mapper namespace="FQN"> 是否存在同名 .java
  2) type="org.xxx" / resultType="org.xxx" / parameterType="org.xxx" 是否存在同名 .java
退出码：0 全部存在；1 存在缺失引用。
"""
import os
import re
import sys

ROOTS = [r"D:\dev\oa-service"]
SKIP = ("\\target\\", "\\node_modules\\", "\\.git\\")

NSP_RE = re.compile(r'<mapper\s+namespace="([^"]+)"')
TYPE_RE = re.compile(r'(?:type|resultType|parameterType|javaType)="(org\.[A-Za-z0-9_.$]+)"')


def java_index(root):
    """建立 全限定类名 -> 定义文件 的索引（按 src/main/java 相对路径推导，精确到包名）。"""
    index = {}
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if not any(s in os.path.join(base, d) + os.sep for s in SKIP)]
        for f in files:
            if not f.endswith(".java"):
                continue
            full = os.path.join(base, f)
            rel = os.path.relpath(full, root).replace("\\", "/")
            idx = rel.find("/src/main/java/")
            if idx < 0:
                continue
            fqn = rel[idx + len("/src/main/java/"):-len(".java")].replace("/", ".")
            index[fqn] = full
    return index


def walk_xml(root):
    for base, dirs, files in os.walk(root):
        dirs[:] = [d for d in dirs if not any(s in os.path.join(base, d) + os.sep for s in SKIP)]
        if "mapper" not in base.lower():
            continue
        for f in files:
            if f.endswith(".xml"):
                yield os.path.join(base, f)


def main():
    problems = []
    checked = 0
    for root in ROOTS:
        index = java_index(root)
        for xml in walk_xml(root):
            checked += 1
            try:
                text = open(xml, encoding="utf-8", errors="ignore").read()
            except OSError:
                continue
            nsp = NSP_RE.search(text)
            if nsp and nsp.group(1) not in index:
                problems.append((xml, "namespace", nsp.group(1)))
            for m in TYPE_RE.finditer(text):
                fqn = m.group(1)
                # 内部类（A$B）按外部类判定存在性
                if fqn.split("$")[0] not in index:
                    problems.append((xml, "type", fqn))

    print(f"扫描 mapper XML {checked} 个")
    if not problems:
        print("OK：所有 namespace / type 引用都能找到对应 Java 类")
        return 0
    for xml, kind, fqn in problems:
        print(f"[缺失] {xml} :: {kind}={fqn}")
    print(f"共 {len(problems)} 处缺失引用")
    return 1


if __name__ == "__main__":
    sys.exit(main())
