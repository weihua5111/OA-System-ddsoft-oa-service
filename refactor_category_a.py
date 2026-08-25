#!/usr/bin/env python3
"""
Category A 模块 DDD 四件套改造脚本
处理 7 个已按 DDD 分包的轻量模块: tool/topic/dynamic/configuration/portal/search/formtabledocument
"""

import os
import shutil
import sys

BASE = os.path.dirname(os.path.abspath(__file__))

# 模块配置: name, nested(是否嵌套), description, has_domain
MODULES = [
    {"name": "tool",              "nested": True,  "desc": "系统工具",   "has_domain": True},
    {"name": "topic",             "nested": False, "desc": "话题专题",   "has_domain": True},
    {"name": "dynamic",           "nested": True,  "desc": "动态表单",   "has_domain": True},
    {"name": "configuration",     "nested": True,  "desc": "系统配置",   "has_domain": True},
    {"name": "portal",             "nested": True,  "desc": "门户扩展",   "has_domain": True},
    {"name": "search",             "nested": True,  "desc": "全局搜索",   "has_domain": True},
    {"name": "formtabledocument",  "nested": True,  "desc": "在线表格文档", "has_domain": False},
]

# ===== pom.xml 模板 =====

POM_HEADER = """<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0"
         xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
         xsi:schemaLocation="http://maven.apache.org/POM/4.0.0 http://maven.apache.org/xsd/maven-4.0.0.xsd">
    <modelVersion>4.0.0</modelVersion>

    <parent>
        <groupId>org.flowengine</groupId>
        <artifactId>flowengine-vue-plus</artifactId>
        <version>6.0.0</version>
        <relativePath>../pom.xml</relativePath>
    </parent>
"""

POM_FOOTER = """</project>
"""

DOMAIN_POM_TEMPLATE = POM_HEADER + """    <artifactId>{artifact_id}</artifactId>
    <description>FlowEngine {desc}领域模块</description>

    <dependencies>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>flowengine-domain</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>flowengine-common-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>ruoyi-common-core</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot4-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <configuration>
                    <proc>full</proc>
                    <annotationProcessorPaths combine.children="override">
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>${{lombok.version}}</version>
                        </path>
                    </annotationProcessorPaths>
                </configuration>
            </plugin>
        </plugins>
    </build>
""" + POM_FOOTER

INFRA_POM_TEMPLATE = POM_HEADER + """    <artifactId>{artifact_id}</artifactId>
    <description>FlowEngine {desc}基础设施模块</description>

    <dependencies>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>{name}-domain</artifactId>
            <version>6.0.0</version>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>flowengine-common-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>ruoyi-common-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>ruoyi-common-mybatis</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>ruoyi-common-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>com.baomidou</groupId>
            <artifactId>mybatis-plus-spring-boot4-starter</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-data-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
        </dependency>
        <dependency>
            <groupId>com.fasterxml.jackson.datatype</groupId>
            <artifactId>jackson-datatype-jsr310</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <configuration>
                    <proc>full</proc>
                    <annotationProcessorPaths combine.children="override">
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>${{lombok.version}}</version>
                        </path>
                    </annotationProcessorPaths>
                </configuration>
            </plugin>
        </plugins>
    </build>
""" + POM_FOOTER

APP_POM_TEMPLATE = POM_HEADER + """    <artifactId>{artifact_id}</artifactId>
    <description>FlowEngine {desc}应用模块</description>

    <dependencies>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>{name}-domain</artifactId>
            <version>6.0.0</version>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>{name}-infrastructure</artifactId>
            <version>6.0.0</version>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>flowengine-common-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>flowengine-common-redis</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>ruoyi-common-core</artifactId>
        </dependency>
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>ruoyi-common-satoken</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-web</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework.boot</groupId>
            <artifactId>spring-boot-starter-validation</artifactId>
        </dependency>
        <dependency>
            <groupId>org.springframework</groupId>
            <artifactId>spring-context</artifactId>
        </dependency>
        <dependency>
            <groupId>org.projectlombok</groupId>
            <artifactId>lombok</artifactId>
        </dependency>
        <dependency>
            <groupId>com.fasterxml.jackson.datatype</groupId>
            <artifactId>jackson-datatype-jsr310</artifactId>
        </dependency>
        <dependency>
            <groupId>io.github.linpeilie</groupId>
            <artifactId>mapstruct-plus-spring-boot-starter</artifactId>
        </dependency>
    </dependencies>

    <build>
        <plugins>
            <plugin>
                <groupId>org.apache.maven.plugins</groupId>
                <artifactId>maven-compiler-plugin</artifactId>
                <configuration>
                    <proc>full</proc>
                    <annotationProcessorPaths combine.children="override">
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok</artifactId>
                            <version>${{lombok.version}}</version>
                        </path>
                        <path>
                            <groupId>org.projectlombok</groupId>
                            <artifactId>lombok-mapstruct-binding</artifactId>
                            <version>${{lombok-mapstruct-binding.version}}</version>
                        </path>
                        <path>
                            <groupId>io.github.linpeilie</groupId>
                            <artifactId>mapstruct-plus-processor</artifactId>
                            <version>${{mapstruct-plus.version}}</version>
                        </path>
                    </annotationProcessorPaths>
                </configuration>
            </plugin>
        </plugins>
    </build>
""" + POM_FOOTER

AGGREGATE_POM_TEMPLATE = POM_HEADER + """    <artifactId>{artifact_id}</artifactId>
    <packaging>pom</packaging>
    <name>{artifact_id}</name>
    <description>FlowEngine {desc}（聚合子模块）</description>

    <modules>
        <module>../{name}-domain</module>
        <module>../{name}-infrastructure</module>
        <module>../{name}-application</module>
        <module>../{name}-api</module>
    </modules>
""" + POM_FOOTER


def move_tree(src, dst):
    """Move a directory tree, creating parent dirs as needed."""
    if not os.path.exists(src):
        return False
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.move(src, dst)
    return True


def process_module(mod):
    name = mod["name"]
    nested = mod["nested"]
    desc = mod["desc"]
    has_domain = mod["has_domain"]
    print(f"\n{'='*60}")
    print(f"Processing: flowengine-{name} ({desc})")
    print(f"  nested={nested}, has_domain={has_domain}")
    print(f"{'='*60}")

    api_dir = f"flowengine-{name}-api"
    agg_dir = f"flowengine-{name}"

    # Step 1: If nested, move -api to root level
    if nested:
        old_api_path = os.path.join(agg_dir, api_dir)
        if os.path.exists(old_api_path):
            print(f"  [1] Moving {old_api_path} -> {api_dir}")
            shutil.move(old_api_path, api_dir)
        else:
            print(f"  [1] SKIP: {old_api_path} not found")

    # Step 2: Fix relativePath in api pom.xml
    api_pom = os.path.join(api_dir, "pom.xml")
    if os.path.exists(api_pom):
        with open(api_pom, 'r', encoding='utf-8') as f:
            content = f.read()
        if nested:
            content = content.replace('../../pom.xml', '../pom.xml')
            print(f"  [2] Fixed relativePath in {api_pom}")
        with open(api_pom, 'w', encoding='utf-8') as f:
            f.write(content)

    # Step 3: Create new module directories with pom.xml
    src_base = os.path.join(api_dir, "src", "main", "java", "org", "flowengine", name)

    for layer, template in [("domain", DOMAIN_POM_TEMPLATE),
                            ("infrastructure", INFRA_POM_TEMPLATE),
                            ("application", APP_POM_TEMPLATE)]:
        mod_dir = f"flowengine-{name}-{layer}"
        mod_artifact = f"flowengine-{name}-{layer}"

        # Create pom.xml
        pom_content = template.format(
            artifact_id=mod_artifact,
            name=name,
            desc=desc
        )
        pom_path = os.path.join(mod_dir, "pom.xml")
        os.makedirs(mod_dir, exist_ok=True)
        with open(pom_path, 'w', encoding='utf-8') as f:
            f.write(pom_content)
        print(f"  [3] Created {pom_path}")

        # Create source directory structure
        java_base = os.path.join(mod_dir, "src", "main", "java", "org", "flowengine", name)
        os.makedirs(java_base, exist_ok=True)
        # Create resources directory
        os.makedirs(os.path.join(mod_dir, "src", "main", "resources"), exist_ok=True)

    # Step 4: Move Java source files
    layer_moves = [
        ("domain", has_domain),
        ("infrastructure", True),
        ("application", True),
    ]

    for layer, should_move in layer_moves:
        if not should_move:
            continue
        src = os.path.join(src_base, layer)
        dst = os.path.join(f"flowengine-{name}-{layer}", "src", "main", "java", "org", "flowengine", name, layer)
        if os.path.exists(src):
            print(f"  [4] Moving {layer}/: {src} -> {dst}")
            shutil.move(src, dst)
        else:
            print(f"  [4] SKIP {layer}/: not found at {src}")

    # Step 5: Move resources (mapper XML, sql) to infrastructure
    infra_res = os.path.join(f"flowengine-{name}-infrastructure", "src", "main", "resources")

    # Move mapper/
    mapper_src = os.path.join(api_dir, "src", "main", "resources", "mapper")
    if os.path.exists(mapper_src):
        mapper_dst = os.path.join(infra_res, "mapper")
        print(f"  [5] Moving mapper/: {mapper_src} -> {mapper_dst}")
        shutil.move(mapper_src, mapper_dst)

    # Move sql/
    sql_src = os.path.join(api_dir, "src", "main", "resources", "sql")
    if os.path.exists(sql_src):
        sql_dst = os.path.join(infra_res, "sql")
        print(f"  [5] Moving sql/: {sql_src} -> {sql_dst}")
        shutil.move(sql_src, sql_dst)

    # Step 6: Update -api pom.xml to add new module dependencies
    if os.path.exists(api_pom):
        with open(api_pom, 'r', encoding='utf-8') as f:
            content = f.read()

        # Add dependencies on new modules (before </dependencies>)
        new_deps = ""
        for layer in ["domain", "infrastructure", "application"]:
            new_deps += f"""
        <!-- FlowEngine {name} {layer} -->
        <dependency>
            <groupId>org.flowengine</groupId>
            <artifactId>flowengine-{name}-{layer}</artifactId>
            <version>6.0.0</version>
        </dependency>
"""
        content = content.replace("</dependencies>", new_deps + "    </dependencies>")

        with open(api_pom, 'w', encoding='utf-8') as f:
            f.write(content)
        print(f"  [6] Updated {api_pom} with new module dependencies")

    # Step 7: Update aggregate pom.xml
    agg_pom = os.path.join(agg_dir, "pom.xml")
    agg_content = AGGREGATE_POM_TEMPLATE.format(
        artifact_id=f"flowengine-{name}",
        name=name,
        desc=desc
    )
    with open(agg_pom, 'w', encoding='utf-8') as f:
        f.write(agg_content)
    print(f"  [7] Updated aggregate pom: {agg_pom}")

    # Step 8: Remove empty source directories in api module
    # Clean up empty org/flowengine/{name} if all subdirs moved
    if os.path.exists(src_base):
        remaining = os.listdir(src_base)
        if not remaining:
            os.rmdir(src_base)
            print(f"  [8] Cleaned up empty directory: {src_base}")

    print(f"  DONE: {name}")


def main():
    os.chdir(BASE)
    for mod in MODULES:
        process_module(mod)
    print("\n\nAll Category A modules processed!")


if __name__ == "__main__":
    main()
