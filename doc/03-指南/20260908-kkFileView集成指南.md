# kkFileView集成指南

## 概述

kkFileView文件预览服务已集成到OA系统中，支持多种文件格式的在线预览。

**当前支持的格式：**
- PDF文件
- 图片文件（jpg、jpeg、png、gif、bmp等）
- 压缩包（zip、rar、7z、tar等）
- 文本文件（txt、xml、json、md等）

**暂不支持的格式：**
- Office文件（doc、docx、xls、xlsx、ppt、pptx）- 需要配置LibreOffice
- CAD文件（dwg、dxf等）- 已禁用
- 视频文件（mp4、avi等）- 已禁用
- 邮件文件（eml、msg等）- 已禁用

## 部署说明

### 开发环境

#### 1. 构建kkFileView jar包（首次使用必须）

由于kkFileView依赖复杂（CAD私有依赖、JAI库、视频处理native库等），
已简化为只保留常用格式，不包含Office预览功能。

**首次使用必须先构建jar包：**

**Windows:**
```bash
cd D:\dev\oa-service
build-kkfileview.bat
```

**Linux/Mac:**
```bash
cd /path/to/oa-service
chmod +x build-kkfileview.sh
./build-kkfileview.sh
```

构建成功后，jar包会放在 `third-party/kkFileView-5.0.2.jar`

**注意：**
- jar包不入库（191MB太大），需要本地构建
- 已禁用CAD预览（需要私有依赖）
- 已禁用视频预览（需要大量native库）
- 已禁用JAI图像处理（需要手动下载jar包）
- Office预览需要配置LibreOffice路径，当前配置为仅警告不启动

#### 2. 启动服务

**推荐方式：使用统一启动脚本**

**Windows:**
```bash
cd D:\dev\oa-service
start-all.bat
```

**脚本功能：**
- 自动启动kkFileView服务
- 等待kkFileView完全启动
- 检查kkFileView服务状态
- 提示在IDE中启动OA项目

**手动方式：**

**启动kkFileView:**
```bash
cd D:\dev\oa-service
start-kkfileview.bat
```

**然后在IDE中启动OA项目**
- OA项目启动时会自动检查kkFileView连接状态
- 控制台会打印明确的连接成功/失败日志
- 连接成功：`✓ kkFileView服务连接成功，端口8012已监听`
- 连接失败：`✗ kkFileView服务连接失败，端口8012未监听`

#### 3. 停止服务

**推荐方式：使用统一停止脚本**

**Windows:**
```bash
cd D:\dev\oa-service
stop-all.bat
```

**手动方式：**

**停止kkFileView:**
```bash
cd D:\dev\oa-service
stop-kkfileview.bat
```

### 生产环境

#### 1. 准备kkFileView jar包

生产环境需要构建kkFileView jar包：

```bash
# 构建kkFileView
./build-kkfileview.sh

# 构建OA项目
mvn clean package
```

#### 2. 部署

部署时需要确保以下文件包含在部署包中：

- `third-party/kkFileView-5.0.2.jar` - kkFileView jar包（需本地构建）
- `start-kkfileview.bat` / `start-kkfileview.sh` - 启动脚本
- `stop-kkfileview.bat` / `stop-kkfileview.sh` - 停止脚本
- `start-all.bat` / `start-all.sh` - 统一启动脚本
- `stop-all.bat` / `stop-all.sh` - 统一停止脚本

#### 3. 启动

生产环境建议：
- 手动启动kkFileView：`./start-kkfileview.sh`
- 或配置为系统服务
- 然后启动OA项目

## 验证

### 1. 检查端口

kkFileView默认使用8012端口：

**Windows:**
```bash
netstat -ano | findstr ":8012"
```

**Linux/Mac:**
```bash
netstat -tuln | grep 8012
```

### 2. 访问服务

浏览器访问：`http://localhost:8012`

### 3. 测试预览

- 登录OA系统
- 进入文件管理
- 点击文件预览
- 验证支持的文件格式（PDF、图片、压缩包、文本等）

### 4. 检查OA启动日志

OA项目启动时会自动检查kkFileView连接，控制台会显示：

**连接成功：**
```
===========================================
KkFileViewStartupCheck.run() 已调用
kkfileview.enabled: true
kkfileview.server-url: http://localhost:8012
===========================================
✓ kkFileView服务连接成功，端口8012已监听
```

**连接失败：**
```
===========================================
KkFileViewStartupCheck.run() 已调用
kkfileview.enabled: true
kkfileview.server-url: http://localhost:8012
===========================================
✗ kkFileView服务连接失败，端口8012未监听
```

## 配置说明

### application.yml配置

```yaml
kkfileview:
  enabled: true              # 是否启用kkFileView
  auto-start: true           # 是否自动启动（当前未使用，改为手动启动）
  server-url: http://localhost:8012  # 服务地址
  cache-enabled: true        # 是否启用缓存
  cache-dir: /tmp/flowengine/kkfileview  # 缓存目录
```

### kkFileView源码配置

kkFileView的配置文件位于：`kkfileview/server/src/main/config/application.properties`

可以修改以下配置：
- `server.port` - 服务端口（默认8012）
- `office.preview.type` - Office预览模式
- `cache.enabled` - 是否启用缓存

### 启用Office预览（可选）

如需启用Office预览功能，需要：

1. 安装LibreOffice：https://www.libreoffice.org/
2. 修改`kkfileview/server/src/main/java/cn/keking/utils/LocalOfficeUtils.java`
3. 添加你的LibreOffice安装路径到扫描列表
4. 重新构建jar包

## 故障排查

### 1. 端口被占用

错误信息：`8012端口已被占用`

解决方法：
```bash
# Windows
stop-kkfileview.bat

# Linux/Mac
./stop-kkfileview.sh
```

### 2. jar包不存在

错误信息：`third-party/kkFileView-5.0.2.jar 不存在`

解决方法：
```bash
# Windows
build-kkfileview.bat

# Linux/Mac
./build-kkfileview.sh
```

### 3. 服务启动失败

1. 检查Java环境：`java -version`
2. 检查端口占用：`netstat -ano | findstr ":8012"`
3. 查看kkFileView启动日志（控制台输出）

### 4. OA启动时没有kkFileView连接日志

1. 检查`application.yml`中`kkfileview.enabled`是否为`true`
2. 检查`KkFileViewStartupCheck`是否被Spring扫描（包路径：`org.flowengine.config`）
3. 查看OA启动日志，确认组件是否加载

### 5. Office文件无法预览

当前配置下Office预览功能不可用，这是正常的。
- Office文件会降级为下载模式
- 如需启用Office预览，请参考"启用Office预览（可选）"章节

## 目录结构

```
oa-service/
├── third-party/              # 第三方依赖目录
│   └── kkFileView-5.0.2.jar（.gitignore忽略，需本地构建）
├── start-kkfileview.bat      # Windows启动脚本（根目录）
├── start-kkfileview.sh       # Unix启动脚本（根目录）
├── stop-kkfileview.bat       # Windows停止脚本（根目录）
├── stop-kkfileview.sh        # Unix停止脚本（根目录）
├── start-all.bat             # 统一启动脚本（根目录）
├── stop-all.bat              # 统一停止脚本（根目录）
├── build-kkfileview.bat      # Windows构建脚本（根目录）
├── build-kkfileview.sh       # Unix构建脚本（根目录）
└── kkfileview/               # kkFileView源码
    └── server/
        ├── src/main/java/cn/keking/service/OfficePluginManager.java
        │   # 修改：找不到Office时只警告不抛异常
        └── target/
            └── kkFileView-5.0.2.jar
```

## 修改记录

### 2026-09-08
- 简化kkFileView依赖，禁用CAD、视频、邮件等格式
- 脚本移到根目录，便于使用
- jar包不入库，需本地构建
- OA启动时自动检查kkFileView连接并打印日志
- 修复MonitorWebSocketLogMapper.deleteOldLogs返回类型问题
- 修改OfficePluginManager，找不到Office时只警告不抛异常

## 开发时间

2026-09-07 ~ 2026-09-08

## 作者

chenweihua
