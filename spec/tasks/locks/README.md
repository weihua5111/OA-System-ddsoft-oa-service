# 任务锁（spec/tasks/locks）

来源：v5.2 §1.3 多 Agent 协作协议。

## 规则

- 每个进行中的任务持有一把锁：`spec/tasks/locks/<TASK-ID>.lock`。
- 同一任务同一时刻只能由一个 Agent 持有；需要接手时先释放再获取。
- 只改本任务范围；发现需要改其他模块契约时，先提依赖任务或 ADR，不得越界修改。

## 锁文件格式

JSON，字段如下：

```json
{
  "task": "W0-04",
  "branch": "feature/w0-04-write-channel",
  "agent": "mavis",
  "startedAt": "2026-12-24T14:00:00+08:00",
  "scope": ["flowengine-workai-infrastructure/**"],
  "note": "可选备注"
}
```

## 释放

任务完成或中止时删除对应 `.lock` 文件。空目录表示当前没有任务被锁定。

## 与并行会话的约定

本仓库存在并行会话同时改动 `spec/` 与 `evidence/`。新增锁文件前请先确认目标路径
没有其他会话正在写入；本目录只放锁文件本身，不要在此存放任务产出。
