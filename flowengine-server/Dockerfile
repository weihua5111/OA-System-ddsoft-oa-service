# ============================================================
# OA 后端（flowengine-server）容器镜像 —— 单阶段「快速通道」
#
# 【什么时候用这个】
#   已经在宿主机上打好包了（IDEA 里 Package，或命令行 mvnw package），
#   只想把现成的 jar 封成镜像，不想让 Docker 再跑一遍 Maven。
#   这是本文件与仓库根目录 Dockerfile 的唯一区别。
#
# 【怎么用】
#   cd D:\dev\oa-service
#   .\mvnw.cmd -pl flowengine-server -am package -DskipTests
#   docker build -f flowengine-server\Dockerfile -t flowengine-server:latest flowengine-server
#
# 【历史说明】
#   20261025-chenweihua 重写：原文件用的是 JDK 17 镜像（bellsoft/liberica-openjdk-rocky:17.0.16），
#   而项目要求 Java 25；并且 ADD 的是 ./target/flowengine-admin.jar，
#   但 flowengine-server/pom.xml 的 finalName 是 ${project.artifactId}，
#   实际产物叫 flowengine-server.jar，名字对不上必然构建失败。
#   端口也从 8080 改成 8083，与 application.yml 的 server.port 对齐。
#
# 【主方案】没有本机 JDK/Maven、或者想要「一条命令出包」时，
#   请用仓库根目录的 Dockerfile（多阶段构建）。
# ============================================================
FROM eclipse-temurin:25-jre

LABEL maintainer="FlowEngine" \
      app="flowengine-server" \
      java.version="25"

ENV TZ=Asia/Shanghai \
    LANG=C.UTF-8 \
    LC_ALL=C.UTF-8 \
    SERVER_PORT=8083 \
    SNAIL_PORT=28083 \
    JAVA_OPTS="-Xms512m -Xmx2048m -XX:MaxMetaspaceSize=512m"

RUN mkdir -p /flowengine/server/logs /flowengine/server/temp /opt/flowengine/uploads \
    && useradd -r -u 10001 -g root -d /flowengine/server -s /sbin/nologin oa \
    && chown -R oa:root /flowengine /opt/flowengine

WORKDIR /flowengine/server

# jar 名来自 flowengine-server/pom.xml 的 <finalName>${project.artifactId}</finalName>
COPY --chown=oa:root target/flowengine-server.jar /flowengine/server/app.jar

USER oa

EXPOSE 8083 28083

HEALTHCHECK --interval=30s --timeout=5s --start-period=180s --retries=5 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/${SERVER_PORT}' || exit 1

SHELL ["/bin/bash", "-c"]

ENTRYPOINT java -Djava.security.egd=file:/dev/./urandom \
           -Dserver.port=${SERVER_PORT} \
           -Dsnail-job.port=${SNAIL_PORT} \
           -Dfile.encoding=UTF-8 \
           -Duser.timezone=Asia/Shanghai \
           -XX:+HeapDumpOnOutOfMemoryError \
           ${JAVA_OPTS} \
           -jar /flowengine/server/app.jar
