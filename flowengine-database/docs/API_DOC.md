# FlowEngine 数据库管理模块 API 接口文档

## 模块概述

数据库管理模块（`flowengine-database`）提供完整的数据库连接管理和 SQL 执行功能，支持多种数据库（MySQL、PostgreSQL、Oracle、SQLServer）。

## 技术栈

- Spring Boot 4.0.5
- MyBatis-Plus 3.5.16
- Dynamic DataSource
- Sa-Token 认证鉴权

## 数据库表结构

### sys_database_connection - 数据库连接配置表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint | 连接ID |
| connection_name | varchar(100) | 连接名称 |
| connection_type | varchar(20) | 连接类型 |
| host | varchar(255) | 主机地址 |
| port | int | 端口号 |
| database_name | varchar(100) | 数据库名称 |
| schema | varchar(100) | Schema名称 |
| username | varchar(100) | 用户名 |
| password | varchar(500) | 密码(AES加密) |
| jdbc_url | varchar(500) | JDBC URL |
| charset | varchar(50) | 编码格式 |
| status | tinyint | 状态: 1-启用, 2-禁用 |
| is_default | tinyint | 是否默认: 0-否, 1-是 |
| del_flag | tinyint | 删除标志 |

### sys_sql_execute_log - SQL执行日志表

| 字段 | 类型 | 说明 |
|------|------|------|
| id | bigint | 日志ID |
| connection_id | bigint | 连接ID |
| sql_content | text | SQL语句 |
| sql_type | varchar(20) | SQL类型 |
| execute_time | bigint | 执行耗时(ms) |
| result_status | tinyint | 结果状态 |
| user_id | bigint | 用户ID |
| create_time | datetime | 创建时间 |

---

## 一、数据库连接管理 API

### 基础路径: `/database/conn`

#### 1. 获取连接分页列表
```
GET /database/conn/list
```

**请求参数:**
| 参数 | 类型 | 必填 | 说明 |
|------|------|------|------|
| keyword | string | 否 | 关键词搜索 |
| type | string | 否 | 数据库类型 |
| pageNum | int | 否 | 页码，默认1 |
| pageSize | int | 否 | 每页条数，默认10 |

**响应示例:**
```json
{
  "code": 200,
  "msg": "操作成功",
  "data": {
    "list": [
      {
        "id": "1",
        "name": "本地MySQL",
        "type": "MySQL",
        "host": "localhost",
        "port": 3306,
        "database": "ry_oa",
        "status": "connected"
      }
    ],
    "total": 10,
    "pageNum": 1,
    "pageSize": 10
  }
}
```

#### 2. 获取启用的连接列表
```
GET /database/conn/enabled
```

**响应示例:**
```json
{
  "code": 200,
  "data": [...]
}
```

#### 3. 获取连接详情
```
GET /database/conn/{id}
```

**权限:** `database:conn:query`

#### 4. 获取数据库信息
```
GET /database/conn/{id}/info
```

**权限:** `database:conn:query`

#### 5. 新增连接
```
POST /database/conn
```

**权限:** `database:conn:add`

**请求体:**
```json
{
  "connectionName": "测试数据库",
  "connectionType": "MySQL",
  "host": "localhost",
  "port": 3306,
  "databaseName": "testdb",
  "username": "root",
  "password": "123456",
  "description": "测试连接"
}
```

#### 6. 更新连接
```
PUT /database/conn/{id}
```

**权限:** `database:conn:edit`

#### 7. 删除连接
```
DELETE /database/conn/{id}
```

**权限:** `database:conn:remove`

#### 8. 批量删除连接
```
DELETE /database/conn/batch
```

**权限:** `database:conn:remove`

**请求体:** `["id1", "id2", "id3"]`

#### 9. 测试连接（通过ID）
```
PUT /database/conn/{id}/test
```

**权限:** `database:conn:edit`

#### 10. 测试新建连接
```
POST /database/conn/test
```

**权限:** `database:conn:add`

**请求体:**
```json
{
  "type": "mysql",
  "host": "localhost",
  "port": 3306,
  "database": "testdb",
  "username": "root",
  "password": "123456",
  "connectTimeout": 30
}
```

**响应示例:**
```json
{
  "success": true,
  "message": "连接成功",
  "responseTime": 156,
  "version": "8.0.30"
}
```

#### 11. 设为默认连接
```
PUT /database/conn/{id}/default
```

**权限:** `database:conn:edit`

#### 12. 更新连接状态
```
PUT /database/conn/{id}/status
```

**权限:** `database:conn:edit`

**请求参数:** `status` (1-启用, 2-禁用)

---

## 二、SQL执行器 API

### 基础路径: `/database/sql`

#### 1. 获取所有数据库
```
GET /database/sql/databases?connectionId={id}
```

**权限:** `database:sql:query`

#### 2. 获取所有Schema
```
GET /database/sql/schemas?connectionId={id}
```

**权限:** `database:sql:query`

#### 3. 获取所有表
```
GET /database/sql/tables?connectionId={id}&schema={schema}
```

**权限:** `database:sql:query`

#### 4. 获取表字段信息
```
GET /database/sql/tables/{tableName}/columns?connectionId={id}&schema={schema}
```

**权限:** `database:sql:query`

#### 5. 获取表索引
```
GET /database/sql/tables/{tableName}/indexes?connectionId={id}&schema={schema}
```

**权限:** `database:sql:query`

#### 6. 获取建表DDL
```
GET /database/sql/tables/{tableName}/DDL?connectionId={id}&schema={schema}
```

**权限:** `database:sql:query`

#### 7. 执行SQL
```
POST /database/sql/execute
```

**权限:** `database:sql:execute`

**请求体:**
```json
{
  "connectionId": 1,
  "sql": "SELECT * FROM sys_user LIMIT 10",
  "returnResult": true,
  "maxRows": 1000
}
```

**响应示例:**
```json
{
  "success": true,
  "code": 200,
  "message": "查询成功",
  "sqlType": "SELECT",
  "executeType": "QUERY",
  "executeTime": 125,
  "resultRows": 10,
  "columns": [
    {"name": "id", "type": "BIGINT", "nullable": false, "primaryKey": true},
    {"name": "username", "type": "VARCHAR", "nullable": false}
  ],
  "rows": [
    {"id": 1, "username": "admin"},
    {"id": 2, "username": "user1"}
  ]
}
```

#### 8. 执行查询（只读）
```
POST /database/sql/query?connectionId={id}&sql={sql}&maxRows={maxRows}
```

**权限:** `database:sql:query`

#### 9. 执行EXPLAIN
```
POST /database/sql/explain?connectionId={id}&sql={sql}
```

**权限:** `database:sql:execute`

#### 10. 格式化SQL
```
GET /database/sql/format?sql={sql}
```

**权限:** `database:sql:query`

#### 11. 获取SQL执行历史
```
GET /database/sql/history?connectionId={id}&limit={limit}
```

**权限:** `database:sql:query`

#### 12. 获取用户执行历史
```
GET /database/sql/history/user?limit={limit}
```

**权限:** `database:sql:query`

---

## 三、SQL日志 API

### 基础路径: `/database/log`

#### 1. 获取SQL执行历史
```
GET /database/log/history?connectionId={id}&limit={limit}
```

**权限:** `database:log:query`

#### 2. 获取失败的执行记录
```
GET /database/log/failed?limit={limit}
```

**权限:** `database:log:query`

#### 3. 获取用户执行历史
```
GET /database/log/user/{userId}?limit={limit}
```

**权限:** `database:log:query`

#### 4. 获取当前用户执行历史
```
GET /database/log/user/current?limit={limit}
```

**权限:** `database:log:query`

#### 5. 统计连接执行次数
```
GET /database/log/count/{connectionId}?days={days}
```

**权限:** `database:log:query`

#### 6. 清理过期日志
```
DELETE /database/log/clean?connectionId={id}&days={days}
```

**权限:** `database:log:remove`

#### 7. 删除单条历史记录
```
DELETE /database/log/{id}
```

**权限:** `database:log:remove`

---

## 四、数据导出 API

### 基础路径: `/database/export`

#### 1. 导出为Excel
```
POST /database/export/excel
```

**权限:** `database:export:excel`

**请求体:**
```json
{
  "connectionId": 1,
  "sql": "SELECT * FROM sys_user",
  "fileName": "user_list.xlsx"
}
```

#### 2. 导出为CSV
```
POST /database/export/csv
```

**权限:** `database:export:csv`

**请求体:**
```json
{
  "connectionId": 1,
  "sql": "SELECT * FROM sys_user",
  "fileName": "user_list.csv"
}
```

---

## 五、权限配置

在 RuoYi 后台菜单管理中添加以下菜单和权限:

```
数据库管理 (database)
├── 数据库连接 (database:conn)
│   ├── 数据库连接管理 :database:conn:list
│   ├── 数据库连接查询 :database:conn:query
│   ├── 数据库连接新增 :database:conn:add
│   ├── 数据库连接编辑 :database:conn:edit
│   └── 数据库连接删除 :database:conn:remove
├── SQL执行器 (database:sql)
│   ├── SQL查询 :database:sql:query
│   └── SQL执行 :database:sql:execute
├── SQL日志 (database:log)
│   ├── 日志查询 :database:log:query
│   └── 日志删除 :database:log:remove
└── 数据导出 (database:export)
    ├── 导出Excel :database:export:excel
    └── 导出CSV :database:export:csv
```

---

## 六、前端集成

前端 API 服务定义位于: `ruoyi-plus-soybean-master/src/service/api/database.ts`

主要接口调用:

```typescript
import {
  fetchConnectionList,      // 获取连接列表
  fetchEnabledConnections,   // 获取启用连接
  fetchSaveConnection,      // 保存连接
  fetchDeleteConnection,    // 删除连接
  fetchTestConnectionById,  // 测试连接
  fetchTestNewConnection,   // 测试新建连接
  fetchExecuteSql,          // 执行SQL
  fetchTableList,          // 获取表列表
  fetchTableStructure,     // 获取表结构
  fetchUserSqlHistory,     // 用户历史
  fetchSqlLogHistory,      // SQL日志历史
  fetchClearSqlHistory,    // 清空历史
  fetchExportExcel,        // 导出Excel
  fetchExportCsv           // 导出CSV
} from '@/service/api/database';
```

---

## 七、配置说明

### 数据库驱动依赖

确保 `pom.xml` 包含以下依赖:

```xml
<!-- MySQL -->
<dependency>
    <groupId>com.mysql</groupId>
    <artifactId>mysql-connector-j</artifactId>
</dependency>

<!-- PostgreSQL -->
<dependency>
    <groupId>org.postgresql</groupId>
    <artifactId>postgresql</artifactId>
</dependency>

<!-- Oracle (可选) -->
<dependency>
    <groupId>com.oracle.database.jdbc</groupId>
    <artifactId>ojdbc8</artifactId>
</dependency>

<!-- SQLServer (可选) -->
<dependency>
    <groupId>com.microsoft.sqlserver</groupId>
    <artifactId>mssql-jdbc</artifactId>
</dependency>
```

### 安全说明

1. 数据库密码使用 AES 加密存储
2. 所有接口需要 Sa-Token 认证
3. 敏感操作需要对应权限
4. SQL 执行有黑名单校验
5. 建议仅允许超级管理员使用

---

## 版本信息

- 版本: 1.0.0
- 更新日期: 2026-04-20
- 作者: chenweihua
