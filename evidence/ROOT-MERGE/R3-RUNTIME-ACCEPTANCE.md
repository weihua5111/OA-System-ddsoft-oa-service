# R3 运行层验收记录（ROOT-MERGE）

- 生成时间：2026-12-28T13:21:22+08:00
- 被测后端：http://127.0.0.1:8083（Flyway 最新：20270216.03）
- 探针账号：role3 用户 r3probe_5946b6（userId=2137418512271904770，role 3 test1），无角色用户 r3nr_5946b6（userId=2137418513370812418）

## 1. 权限迁移（P1-2）
- Flyway `20270216.03` success=True，installed_on=2026-12-28T11:35:21.605721
- 新增 sys_menu 权限行：7/7；角色发放：[{"role_id": 1, "role_key": "superadmin", "cnt": 7}, {"role_id": 3, "role_key": "test1", "cnt": 7}, {"role_id": 4, "role_key": "test2", "cnt": 7}, {"role_id": 5, "role_key": "fde_team", "cnt": 7}]
- 非超管网关权限路径：8/8 通过
  - `role3_app_list_allowed` app.list success status=SUCCESS http=200 passed=True
  - `role3_settings_list_allowed` settings.config.list success status=SUCCESS http=200 passed=True
  - `role3_settings_get_allowed` settings.config.get success status=SUCCESS http=200 passed=True
  - `role3_org_user_search_allowed` org.user.search success status=SUCCESS http=200 passed=True
  - `role3_org_dept_list_allowed` org.dept.list success status=SUCCESS http=200 passed=True
  - `role3_settings_save_pending_then_reject` settings.config.save pending status=PENDING_CONFIRMATION http=200 passed=True rejectState=REJECTED
  - `roleless_app_list_denied` app.list denied status=None http=403 passed=True
  - `roleless_settings_list_denied` settings.config.list denied status=None http=403 passed=True

## 2. 多权限 any-of（P1-3 运行时）
- 临时角色授予 `system:menu:edit` + `system:action:invoke`（不含 add）调用 `menu.node.save`（权限 add+edit）：{"roleCreate": {"http": 200, "code": 200, "roleId": 2137418520098476033, "menuIds": {"system:menu:edit": 1015, "system:action:invoke": 1992000000000009001}}, "probeCreated": true, "menuNodeSaveAsSecondPermOnly": {"http": 200, "code": 200, "status": "PENDING_CONFIRMATION", "gatewayCode": null, "passed": true}, "rejectState": "REJECTED", "menuNodeSaveAsRolelessDenied": {"http": 403, "code": 403, "status": null, "gatewayCode": null, "passed": true}, "userCleanup": {"http": 200, "code": 200, "msg": "操作成功"}, "roleCleanup": {"http": 200, "code": 200, "msg": "操作成功"}}

## 3. 只读意图覆盖
- 21/21：通过 21/21

## 4. 写意图逐条确认单 + 拒绝（零业务写入）
- 通过 48/48；业务表计数前后一致：True

## 5. L4 双人复核跨账号
```json
{
  "invoke": {
    "action": "app.delete",
    "http": 200,
    "status": "PENDING_CONFIRMATION",
    "risk": "L4",
    "dualReviewRequired": true,
    "hitlId": "841",
    "state": "WAIT_CONFIRM"
  },
  "adminFirstApprove": {
    "http": 200,
    "code": 200,
    "state": "WAIT_DUAL_REVIEW"
  },
  "sameApproverSecondApprove": {
    "http": 200,
    "code": 500,
    "msg": "[ACTION_DUAL_REVIEW_REQUIRED] 双人复核不得由同一审批人完成",
    "rejectedAsExpected": true,
    "detail": "[ACTION_DUAL_REVIEW_REQUIRED] 双人复核不得由同一审批人完成"
  },
  "otherAccountSecondApprove": {
    "http": 200,
    "code": 200,
    "state": "APPROVED",
    "approverUserId": 2137418512271904770,
    "passed": true
  },
  "note": "未携带 confirmCode 二次 invoke，业务未执行（零业务写入）",
  "probeFirstApprove": {
    "http": 200,
    "code": 200,
    "state": "WAIT_DUAL_REVIEW"
  },
  "adminRejectAfterDual": {
    "http": 200,
    "code": 200,
    "state": "REJECTED"
  }
}
```

## 6. 观察项复核
```json
{
  "tenantAccountCount": {
    "apiAccountCount": "109",
    "dbCount": 109,
    "passed": true
  },
  "carouselImageCount": {
    "imageCount": "0",
    "imagesLen": 0,
    "dbActiveImages": 0,
    "passed": true,
    "note": "修复后 imageCount=images.size()；API 数字按项目全局约定序列化为字符串；DB 该轮播图当前 0 条有效图片（sys_carousel_image 7 行均 del_flag=1），API imageCount=0/images=0/DB=0 三者一致"
  },
  "appDetailNotFound": {
    "itemIsEmptyObject": true,
    "dataReady": false,
    "notice": "应用不存在",
    "passed": true
  },
  "quotaGet": {
    "persisted": true,
    "maxUsers": "-1",
    "maxStorageMb": "-1",
    "monthlyAiTokens": "-1",
    "rateLimitPerMinute": "600",
    "note": "-1 表示不限制（契约语义），DB sys_tenant_quota 有 tenant 000000 行因此 persisted=true；非缺陷，仅文档说明"
  },
  "menuNodeList": {
    "resultRowCount": 1778,
    "dbSysMenuCount": 1843,
    "note": "契约 input schema 无 limit（既有契约行为，本轮未收窄），运行层如实记录返回行数"
  }
}
```

## 7. Outbox 观测（只读）
```json
{
  "byStatus": [
    {
      "status": "PUBLISHED",
      "cnt": 870
    }
  ],
  "publishLatency": {
    "n": 870,
    "avg_sec": 1.048,
    "p95_sec": 1.402,
    "max_sec": 195.221
  },
  "byEventType": [
    {
      "event_type": "CollabTaskCreated",
      "cnt": 427
    },
    {
      "event_type": "CollabTaskCompleted",
      "cnt": 171
    },
    {
      "event_type": "CollabTaskAssigned",
      "cnt": 167
    },
    {
      "event_type": "UserCreated",
      "cnt": 89
    },
    {
      "event_type": "UserDeleted",
      "cnt": 10
    },
    {
      "event_type": "RoleDeleted",
      "cnt": 3
    },
    {
      "event_type": "RoleCreated",
      "cnt": 3
    }
  ],
  "pendingBacklog": 0,
  "note": "只读查询 ai_outbox_event；中继器 AiOutboxRelay @Scheduled(poll-ms=1000) 持续投递，PUBLISHED 行 published_at 非空；本轮零业务写入未产生新行"
}
```
