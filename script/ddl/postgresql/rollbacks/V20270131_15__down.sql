-- rollback for V20270131_15 (D3 服务端 HITL 一次性确认凭据与回调防重放)
DROP TABLE IF EXISTS sys_d3_confirmation;
