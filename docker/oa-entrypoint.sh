#!/usr/bin/env bash
# ============================================================
# OA 后端（flowengine-server）容器启动入口
#
# 【这个脚本干什么】
#   1) 「物化」：把通过 bind mount 挂进来的宿主 jar / Flyway 迁移脚本，
#      先复制成容器本地文件系统上的文件，再启动 JVM；
#   2) 按容器内存上限推导安全堆大小，并启动 JVM（含 native 内存追踪与 GC 日志）。
#
# 【许可强制标识 · LICENSE 第 2 条】
#   应用启动成功时会向 stdout 打印「技术支持」信息块，它是许可条件的一部分。
#   改动本脚本或容器日志配置时，不得加入重定向、`grep -v`、只留首屏之类的过滤，
#   也不得把 stdout 丢弃到 /dev/null；确需移除该标识的，须先取得书面授权。
#
# 【为什么要物化 —— 冷启动慢的第一主因】
#   开发环境用 bind mount 把 D:\dev\oa-service 里本地打包的 jar 挂进容器，
#   好处是「改了 Java 代码只需本地重新打包 + 重启容器」，不用重跑整个 docker build。
#   但 Windows 宿主目录在 Docker Desktop 的 Linux VM 里是 9p/drvfs 网络文件系统，
#   JVM 启动要做的偏偏是**海量小粒度随机读**（打开 fat jar、逐个读取
#   BOOT-INF/lib 里几百个嵌套 jar 的 class）。
#   同一份 236MB 的 jar 实测（本机 Docker Desktop，overlayfs）：
#       9p（宿主 bind mount）  bs=8k 读全量：4.87s / 48MB/s
#       overlay（镜像内本地）  bs=8k 读全量：0.067s / 3.5GB/s   —— 差 72 倍
#   随机读的差距比这更大，因为它按「每次 open/read 一个网络往返」放大。
#   历次启动日志里，「容器起来」到「打出第一行 JVM 日志」的间隔在 3.1s ~ 64s 之间
#   大幅抖动（VM page cache 一冷就奔着 60s 去），这段时间应用一行代码都还没执行，
#   全部耗在读 jar 上。
#   物化的代价只是一次顺序整文件复制（实测 jar 1.25s + 迁移脚本 1s ≈ 2.3s，一次性），
#   换来的后续类加载全部走 VM 本地 ext4/overlay + page cache，收益远大于成本。
#   Flyway 那 120 个迁移脚本同理：validate/checksum 会把目录里每个文件都读一遍，
#   每个文件一次 9p 往返，合计也是秒级到十秒级的固定开销。
#
# 【为什么不干脆去掉 bind mount】
#   那就回到「每次改代码都重新 docker build」——构建阶段要跑 Maven 编译整个多模块工程，
#   比现在这套慢得多。物化保留了免重建的开发闭环，同时把 I/O 惩罚砍掉。
#
# 【为什么生产不受影响】
#   OA_JAR_SRC / OA_MIGRATIONS_SRC 只有 compose 的开发配置里才会设置。
#   不设这两个变量时，stage_to_local 直接返回，容器跑的就是镜像内置的
#   /flowengine/server/app.jar（本来就是 VM 本地），行为与改造前逐字节一致。
#
# 【怎么用】
#   不要单独执行，由镜像的 ENTRYPOINT 调用；改这里等于改启动命令，
#   改完需要重新构建镜像才生效（脚本本身在镜像里）。
# ============================================================
set -euo pipefail

APP_DIR=/flowengine/server
MIGRATIONS_DIR="${APP_DIR}/script/ddl/postgresql/migrations"

# 把 src（宿主 bind mount 路径）复制到 dst（容器本地路径）。
# src 为空、src 与 dst 相同、或 src 不存在时什么都不做 ——
# 前两种是「纯镜像运行」的正常形态，第三种给个警告后回落到镜像内置内容：
# 缺文件多半只是忘了 mvn package，回落比让容器起不来更好排查。
stage_to_local() {
  local src="$1" dst="$2" label="$3"

  if [ -z "${src}" ] || [ "${src}" = "${dst}" ]; then
    return 0
  fi
  if [ ! -e "${src}" ]; then
    echo "[oa-entrypoint] WARN: ${label} 源 ${src} 不存在，改用镜像内置内容" >&2
    return 0
  fi

  local t0="${SECONDS}"
  if [ -d "${src}" ]; then
    mkdir -p "${dst}"
    # 【为什么先清空目标目录】dst 在镜像里本来就 COPY 了一份「构建时的快照」。
    #   只 cp 覆盖的话，本地改名/删掉的旧 V 脚本会残留在 dst 里，Flyway 同时看到
    #   新旧两份 ⇒ 版本号重复或校验和不匹配，表现是「莫名其妙 validate 失败」。
    #   清空后按宿主目录原样重建，保证容器里的迁移集与刚打出的 jar 严格同步。
    find "${dst}" -mindepth 1 -maxdepth 1 -exec rm -rf {} +
    cp -a "${src}/." "${dst}/"
  else
    mkdir -p "$(dirname "${dst}")"
    # 【为什么先 rm 再 cp，而不是 cp -f 覆盖】dst（镜像内置的那份 jar）位于下层
    #   只读镜像层，直接覆盖会触发 overlayfs 的 copy-up：内核先把整个 236MB 文件
    #   原样搬到可写层，再写入新内容。实测本机同一次复制：
    #       覆盖已有文件 3.57s   vs   先删再写 1.25s
    #   白多花 2.3s，而且先删也不存在「半新半旧」的中间态。
    rm -f "${dst}"
    cp "${src}" "${dst}"
  fi
  echo "[oa-entrypoint] ${label} 已物化 ${src} -> ${dst}（耗时 $((SECONDS - t0))s）"
}

# ---- 1) 物化：宿主 jar / 迁移脚本 → 容器本地磁盘 ----
stage_to_local "${OA_JAR_SRC:-}" "${APP_DIR}/app.jar" "app.jar"
stage_to_local "${OA_MIGRATIONS_SRC:-}" "${MIGRATIONS_DIR}" "Flyway 迁移脚本"

# ---- 1.5) 内存护栏（20261129 P0-3） ----
# hs_err_pid28212.log 记录过 native malloc 失败：当时未显式设置 -Xmx，
# 默认堆按机器内存取到约 8.5GB，heap + metaspace + 线程栈 + 直接内存
# 一起把 native heap 挤爆。这里按 cgroup 内存上限的 60% 推导安全堆；
# 调用方已显式设置 -Xmx 时只提示、不覆盖。
MEM_LIMIT_FILE=""
if [ -r /sys/fs/cgroup/memory.max ]; then
  MEM_LIMIT_FILE=/sys/fs/cgroup/memory.max
elif [ -r /sys/fs/cgroup/memory/memory.limit_in_bytes ]; then
  MEM_LIMIT_FILE=/sys/fs/cgroup/memory/memory.limit_in_bytes
fi
if [ -n "${MEM_LIMIT_FILE}" ]; then
  mem_limit="$(cat "${MEM_LIMIT_FILE}" 2>/dev/null || true)"
  case "${mem_limit}" in
    ""|max|9223372036854771712) mem_limit="" ;;
  esac
  if [ -n "${mem_limit}" ]; then
    safe_heap_mb="$(awk -v m="${mem_limit}" 'BEGIN { printf "%d", m * 60 / 100 / 1048576 }')"
    if [ "${safe_heap_mb}" -gt 256 ]; then
      case "${JAVA_OPTS}" in
        *-Xmx*)
          echo "[oa-entrypoint] JAVA_OPTS 已显式设置 -Xmx（按容器内存推导建议 ${safe_heap_mb}m）"
          ;;
        *)
          JAVA_OPTS="${JAVA_OPTS} -Xmx${safe_heap_mb}m"
          echo "[oa-entrypoint] 按容器内存上限自动设置 -Xmx${safe_heap_mb}m"
          ;;
      esac
    fi
  fi
fi

# ---- 2) 启动 JVM ----
# 【JAVA_OPTS 故意不加引号】它是「-Xms.. -Xmx.. -XX..」这样的多段字符串，
#   需要按空格拆成多个 argv；加引号会变成一个非法参数。调用方只传纯 flag，
#   不要在里面放带空格的值。
# 【exec 的意义】用 java 顶替当前 bash 进程，让 java 仍是 PID 1，
#   这样 docker stop 的 SIGTERM 直达 JVM，配合 server.shutdown=graceful 才能优雅退出。
exec java -Djava.security.egd=file:/dev/./urandom \
  -Dserver.port="${SERVER_PORT}" \
  -Dsnail-job.port="${SNAIL_PORT}" \
  -Dfile.encoding=UTF-8 \
  -Duser.timezone=Asia/Shanghai \
  -XX:+HeapDumpOnOutOfMemoryError \
  -XX:HeapDumpPath="${APP_DIR}/logs/" \
  -Xlog:gc*:file="${APP_DIR}/logs/gc.log:time,uptime,level,tags:filecount=5,filesize=20m" \
  ${JAVA_OPTS} \
  -jar "${APP_DIR}/app.jar"
