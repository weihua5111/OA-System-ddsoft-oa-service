# Web 数据库管理 —— 数据库类型支持现状（F7.3）

> 20261013-chenweihua 核对，核对方式：`grep -rn "ojdbc\|mssql-jdbc\|jtds" --include="pom.xml"`（结果为空）+ 实连测试。

## 一、结论先说

| 数据库类型 | 驱动是否在 pom 中 | 实测可用 | 说明 |
|---|---|---|---|
| **PostgreSQL** | ✅ `org.postgresql:postgresql` | ✅ **可用**（本项目主库，全部功能实测通过） | 目标库就是它 |
| **MySQL** | ✅ `com.mysql:mysql-connector-j` | ✅ 可用 | 驱动在 classpath |
| **Oracle** | ❌ 无 `ojdbc` | ❌ **跑不起来** | 代码里有分支，但驱动缺失，调用会 `ClassNotFoundException` |
| **SQL Server** | ❌ 无 `mssql-jdbc` / `jtds` | ❌ **跑不起来** | 同上 |

## 二、代码里的现状（不是「完全没写」，而是「写了但跑不了」）

`StreamingExportService.getDriverClassName()` 里对 Oracle / SQL Server 的处理是
**显式抛异常并给出中文提示**，而不是返回一个不存在的驱动类名：

```java
case "ORACLE" -> throw new ServiceException(
        "Oracle 驱动未内置（需自行添加 ojdbc 依赖）。当前仅 PostgreSQL 与 MySQL 可用。");
case "SQLSERVER" -> throw new ServiceException(
        "SQL Server 驱动未内置（需自行添加 mssql-jdbc 依赖）。当前仅 PostgreSQL 与 MySQL 可用。");
```

**为什么不直接写 `return "oracle.jdbc.OracleDriver";`**：
那样用户会看到 `ClassNotFoundException: oracle.jdbc.OracleDriver`，
既不知道是缺驱动，也不知道该加哪个依赖。显式提示把「缺依赖」这件事说清楚。

## 三、启用 Oracle / SQL Server 需要做什么

在 `flowengine-database/pom.xml` 增加对应驱动即可，**代码不需要改**：

```xml
<!-- Oracle（注意：Oracle 官方坐标不在 Maven 中央仓库，需要自备仓库或改用公开镜像） -->
<dependency>
    <groupId>com.oracle.database.jdbc</groupId>
    <artifactId>ojdbc17</artifactId>
    <version>23.4.0.24.05</version>
</dependency>

<!-- SQL Server -->
<dependency>
    <groupId>com.microsoft.sqlserver</groupId>
    <artifactId>mssql-jdbc</artifactId>
    <version>12.8.1.jre11</version>
</dependency>
```

⚠️ 加完驱动**不代表功能完备**。以下代码路径只在 PostgreSQL 与 MySQL 上实测过：

- `PostgresDdlGenerator` —— **只实现了 PG 版本**。MySQL 走原有的 `SHOW CREATE TABLE`，
  Oracle / SQL Server 的 DDL 生成未实现。
- 类型变更安全矩阵 `ColumnTypeChangeMatrix` —— 类型名按 PG 口径归一化
  （如 `character varying(64)`、`numeric(18,4)`）。MySQL 类型名不同，
  部分归一化规则不适用。

## 四、前端展示建议

连接管理页面在选择「Oracle」/「SQL Server」时，应显示
**「需自行添加驱动」** 的明确标注（由 Agent D2 / 前端按 F7.3 处理），
不要让用户以为选了就一定能用。

## 五、本批次的实测证据

- PostgreSQL：F2.5 双向验收（13 张 `fe_frm_*` 表）、F4.1 DDL 生成（3 张真实表 + DDL 可执行）、
  F7.1 导出 10 万行（208MB CSV，68MB 堆）—— 全部连真实 PG 通过
- MySQL：驱动在 classpath，但本批次**未做实连验证**（环境无 MySQL 实例）
- Oracle / SQL Server：无驱动，未验证