# syntax=docker/dockerfile:1
# ============================================================
# OA 后端（flowengine-server）容器镜像 —— 多阶段构建
#
# 【怎么用】（必须在仓库根目录 D:\dev\oa-service 下执行）
#   docker build -t flowengine-server:latest .
#
# 【为什么用多阶段】
#   构建阶段需要 JDK 25 + Maven，运行阶段只需要 JRE 25。
#   分成两个阶段后：最终镜像里只有 JRE 和一个 jar，
#   不带 Maven、不带源码、不带依赖缓存，体积比单阶段小一半以上。
#
# 【为什么用 JDK 25】根 pom.xml 里 <java.version>25</java.version>，
#   用低版本 JDK 编译会直接报 "invalid target release: 25"。
#
# 【依赖下载加速】
#   docker/maven-settings.xml 只含公开镜像源（阿里云），不含任何账号密码。
#   配合 --mount=type=cache，第二次构建不会再重复下载依赖。
# ============================================================


# ------------------------------------------------------------
# 阶段 1：编译打包
# ------------------------------------------------------------
FROM maven:3.9-eclipse-temurin-25 AS builder

WORKDIR /build

# 国内镜像源（公开，无凭据）。放在依赖安装之前，便于单独缓存这一层。
COPY docker/maven-settings.xml /root/.m2/settings.xml

# 【本地种子仓库】
#   io.github.webtransport4j:webtransport4j:0.1.0-SNAPSHOT 是 IM 模块的硬依赖，
#   但它是 SNAPSHOT 版本 —— Maven Central、阿里云、华为云都没有，
#   只能在开发机上 `git clone https://github.com/webtransport4j/webtransport4j && mvn install` 之后
#   从本地仓库取。容器里没有那个本地仓库，直接构建会报：
#     Could not find artifact io.github.webtransport4j:webtransport4j:jar:0.1.0-SNAPSHOT
#   所以把它的 jar + pom 随仓库一起提交（放在标准 Maven 仓库目录结构下），
#   构建时先塞进 ~/.m2/repository，让构建可复现、不依赖开发机状态。
#   整个目录只有 320KB。
COPY docker/local-repo /opt/maven-seed

# 源码。.dockerignore 已排除 .git / .codegraph / kkfileview / **/target 等大目录。
COPY . .

# --mount=type=cache：把 ~/.m2/repository 挂成构建缓存目录，
#   依赖下载一次就留在缓存里，后续构建只重新编译变化的模块。
#
# -pl flowengine-server -am：只构建 flowengine-server 及其依赖的上游模块，
#   跳过与本次无关的模块（省一大截时间）。
#
# -Dmaven.test.skip=true：跳过测试代码的编译与执行。
#   打包镜像不需要跑单测，CI 里应该单独跑。
RUN --mount=type=cache,target=/root/.m2/repository \
    mkdir -p /root/.m2/repository \
    && cp -a /opt/maven-seed/. /root/.m2/repository/ \
    && mvn -B -pl flowengine-server -am package -Dmaven.test.skip=true \
    && ls -lh flowengine-server/target/flowengine-server.jar


# ------------------------------------------------------------
# 阶段 2：运行时镜像
# ------------------------------------------------------------
FROM eclipse-temurin:25-jre

LABEL maintainer="FlowEngine" \
      app="flowengine-server" \
      java.version="25"

ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    # 安全加固（20261113 审计 P0-03）：容器默认激活 prod profile。
    # 不设此项时应用以 dev 启动，会带上随源码分发的默认密钥/宽松策略，
    # 使 application-prod.yml 的 fail-closed 加固全部失效。部署仍可用环境变量覆盖。
    SPRING_PROFILES_ACTIVE=prod \
    # 应用端口：与 application.yml 的 server.port 一致，不要随意改。
    # 改成别的端口时，DS 的回调地址也要跟着改，否则保存会失败。
    SERVER_PORT=8083 \
    # snail-job 客户端端口：配置里写的是 2${server.port}，即 28083。
    SNAIL_PORT=28083 \
    # 堆参数。20261214 容量治理：2G → 4G，按 docs/20261204-5000并发容量设计与实施方案.md §4.5。
    # 依据：10000 条 WS 会话（20~30KB/条）+ 应用常驻约 1.5G，2G 堆会频繁 GC；
    # 容器按 8C16G 规划，4G 堆 + native 约 2G + 页缓存 2G。
    # 前提：容器内存 >= 8G。oa-entrypoint.sh 仅在 JAVA_OPTS 未显式设置 -Xmx 时才按
    # cgroup 60% 推导；这里显式设置后推导逻辑只提示、不覆盖。
    # 若容器内存不足 8G，请用 -e JAVA_OPTS="..." 整体覆盖（不要只调 -Xmx 留下 4G 的 -Xms）。
    # 20261129 P0-3：hs_err_pid28212.log 记录过 native malloc 失败（C2 CompilerThread0
    # 触发、堆约 8.5GB），所以元空间/线程栈仍需显式限死，并保留 NMT 使 native 可观测。
    # GC 选 G1：4G 堆 + p95 200ms 目标下 G1 足够，ZGC 在这里只增加内存占用。
    JAVA_OPTS="-Xms4g -Xmx4g -XX:MaxMetaspaceSize=768m -Xss1m -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:G1HeapRegionSize=8m -XX:InitiatingHeapOccupancyPercent=35 -XX:+ParallelRefProcEnabled -XX:NativeMemoryTracking=summary -XX:+HeapDumpOnOutOfMemoryError -XX:HeapDumpPath=/flowengine/server/logs/"

# 【中文字体 —— 2026-12-04 起必需】
#   仓库不再内置 simhei.ttf（中易黑体是商业字体，不可再分发），容器基础镜像
#   eclipse-temurin:25-jre 也不带任何 CJK 字体，缺字体会导致 Flowable 画的流程图
#   中文 label 全部变成方块。这里装 fontconfig + Noto Sans CJK（OFL-1.1，可随镜像分发），
#   ChineseFontRegistrar 会自动在系统字体族里发现 "Noto Sans CJK SC"。
#   若想进一步瘦身：删掉这一层，改用 -v 挂载自备字体并配置
#   flowengine.workflow.diagram.font-path=/opt/fonts/xxx.otf。
#   --no-install-recommends + 清 apt 缓存：只保留运行所需字体，不残留包索引。
RUN apt-get update \
    && apt-get install -y --no-install-recommends fontconfig fonts-noto-cjk \
    && fc-cache -f \
    && rm -rf /var/lib/apt/lists/*

# 目录规划：
#   /flowengine/server      应用工作目录（jar + 日志 + temp）
#   /opt/flowengine/uploads 文件存储根目录，与 FileStorageUtils 的 Linux 默认值一致
#     （配置解析优先级：file.upload.path > FLOWENGINE_FILE_ROOT > 按 OS 取默认值）
#     挂成命名卷后，容器重建不会丢文件。
RUN mkdir -p /flowengine/server/logs /flowengine/server/temp /opt/flowengine/uploads \
    && useradd -r -u 10001 -g root -d /flowengine/server -s /sbin/nologin oa \
    && chown -R oa:root /flowengine /opt/flowengine

WORKDIR /flowengine/server

COPY --from=builder --chown=oa:root /build/flowengine-server/target/flowengine-server.jar /flowengine/server/app.jar

# 【Flyway 迁移脚本 —— 这一行不能省】
# application.yml 里的 spring.flyway.locations 只有一项：
#     filesystem:script/ddl/postgresql/migrations
# 它是「相对工作目录」的路径，而本镜像 WORKDIR=/flowengine/server，所以脚本必须
# 真实存在于 /flowengine/server/script/ddl/postgresql/migrations。
#
# 【漏掉这行会怎样】文件系统位置找不到时 Flyway 只打一条
#     ERROR o.f.c.i.s.f.FileSystemScanner - Skipping filesystem location: ... (not found)
# 然后继续跑，于是「本地解析到的迁移数 = 0」，而库里已应用 100+ 条，
# validate-on-migrate 直接判定
#     Validate failed: Detected applied migration not resolved locally: <版本号>
# 表现为启动失败（flywayInitializer 建不出来 → auditJdbcTemplate 依赖链整片 UnsatisfiedDependency），
# 启动要 100 多秒才失败，日志里那条 FileSystemScanner ERROR 才是真正线索。
#
# 【为什么不在 Maven 阶段把 .sql 打进 jar】那些脚本不属于任何模块的 resources，
# 要么加 maven-resources-plugin 自定义 execution（IDEA 自带编译不执行插件 goal，
# 本地跑就解析不到），要么用 <resources> 覆盖父 pom 的 application*.yml 占位符过滤，
# 两者都会引入新问题。脚本留在原目录、按 WORKDIR 相对路径放好，是唯一不动其它逻辑的做法。
#
# 【为什么从 builder 阶段拷】阶段 1 的 `COPY . .` 已把整个仓库带进 /build，
# .dockerignore 明确保留了 script 目录（0.86MB）。只拷这一个子目录，
# 不把 docs/、其他 script 子目录带进运行镜像。
# 权限沿用上面 jar 的 --chown=oa:root，与 USER oa 之前的目录归属保持一致。
COPY --from=builder --chown=oa:root /build/script/ddl/postgresql/migrations /flowengine/server/script/ddl/postgresql/migrations

# 【启动脚本】负责把 bind mount 进来的宿主 jar / 迁移脚本先复制到容器本地磁盘
# 再启动 JVM（Windows 宿主目录在 Linux VM 里是 9p，236MB fat jar 的类加载随机读
# 实测比本地慢 72 倍，是冷启动慢的第一主因；细节见脚本头部注释）。
# --chmod=755：构建上下文来自 Windows 目录，文件的可执行位不可靠，显式指定；
# 脚本本身不需要写权限，保持 root 所有、所有人可读可执行即可（执行者是 USER oa）。
COPY --chmod=755 docker/oa-entrypoint.sh /usr/local/bin/oa-entrypoint.sh

USER oa

EXPOSE 8083 28083

# 健康检查：只探测端口是否在监听，不依赖业务接口是否需要登录。
# 用 bash 的 /dev/tcp（Ubuntu 的 sh 是 dash，不支持 /dev/tcp，所以显式调 bash）。
HEALTHCHECK --interval=30s --timeout=5s --start-period=180s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/${SERVER_PORT}' || exit 1

SHELL ["/bin/bash", "-c"]

# 启动命令的全部 flag（-Duser.timezone 让 JVM 用东八区、不依赖容器里有没有 tzdata；
# -XX:+HeapDumpOnOutOfMemoryError 让 OOM 时把堆转储到工作目录，便于事后分析；
# 等等）原样搬进了 docker/oa-entrypoint.sh，一个字节都没改；
# 搬的原因是启动前需要多做一步「把宿主 bind mount 的 jar 物化到容器本地磁盘」，
# 直接写在 ENTRYPOINT 里会变成一条又长又难读的 shell 串。
# 【为什么用 exec 形式】exec 形式让 PID 1 = 脚本自身，脚本内再 `exec java` 顶掉自己，
# 于是 PID 1 仍是 java —— 与改造前的 shell 形式（bash -c 的最后一条命令会直接 exec）
# 等效，docker stop 的 SIGTERM 依然直达 JVM，不会多一层 shell 吞信号。
ENTRYPOINT ["/usr/local/bin/oa-entrypoint.sh"]
