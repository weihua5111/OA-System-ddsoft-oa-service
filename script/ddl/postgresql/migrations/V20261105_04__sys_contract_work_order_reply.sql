-- ============================================================
-- 20261105-chenweihua 合同工单回复（处理进展时间轴）
--
-- 需求：合同工单任何人都可以一直回复，回复以时间轴展示。
-- 原先工单没有任何留痕资源：前端 api.ts 没有工单评论接口、库里也没有对应表，
-- 详情页的「处理进展」区块只能整块不渲染，动作记录全靠在描述里追加。
--
-- 设计约定（与 V20261104_08 的 sys_contract_task_comment 同型）：
-- 1. 主键 bigint + 雪花（IdType.ASSIGN_ID），不建序列也不自增：全局 ID 生成器已负责取值，
--    自增列反而会让「先插入再回读主键」与分库分表两套逻辑并存。
-- 2. 列名 = 前端 types.ts 里 WorkOrderReplyItem 的 camelCase 字段的 snake_case，
--    零映射：MyBatis-Plus 驼峰自动映射直接把实体当响应体返回，不写 VO、不写 Convert。
-- 3. 除 work_order_id 外冗余 contract_id：删合同时按 contract_id 一条 UPDATE 清干净，
--    不必先查工单ID再 IN 删除（工单多时会踩 IN 长度上限，且并发新增的行会漏）。
-- 4. user_name / user_avatar 是姓名与头像快照，由后端按登录态写入，不采信前端传值：
--    否则任何人都能以他人名义在工单下留痕。快照换来的是时间轴不必 join 用户表。
-- 5. 回复只追加、不编辑，因此 update_by / update_time 仅为与其它表同型而保留，
--    本模块没有任何更新单条回复的接口。
-- 6. 删除一律走逻辑删（del_flag varchar '0'/'1'，与存量表同型，勿改成 int）。
-- 7. 索引 (work_order_id, del_flag)：时间轴唯一的读口径就是「按工单取全部回复」；
--    带 del_flag 是因为 @TableLogic 会给每条查询自动追加 del_flag = '0'，
--    只建 work_order_id 单列索引还得回表过滤。
--
-- 注：文件名版本号取 _04，V20261105_01~03 已被 crm_top_flag / app_classify_status 占用，
--     Flyway 同版本号重复会直接启动失败（Found more than one migration with version）。
-- ============================================================

CREATE TABLE IF NOT EXISTS public.sys_contract_work_order_reply (
    id bigint NOT NULL,
    work_order_id bigint NOT NULL,
    contract_id bigint,
    content character varying(2000) NOT NULL,
    user_id bigint,
    user_name character varying(64),
    user_avatar character varying(500),
    tenant_id character varying(20) DEFAULT '000000'::character varying,
    del_flag character varying(2) DEFAULT '0'::character varying,
    create_by character varying(64),
    create_time timestamp without time zone,
    update_by character varying(64),
    update_time timestamp without time zone,
    CONSTRAINT pk_sys_contract_work_order_reply PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_sys_contract_wo_reply_order ON public.sys_contract_work_order_reply USING btree (work_order_id, del_flag);
CREATE INDEX IF NOT EXISTS idx_sys_contract_wo_reply_contract ON public.sys_contract_work_order_reply USING btree (contract_id, del_flag);

COMMENT ON TABLE public.sys_contract_work_order_reply IS '合同工单回复表（前端 WorkOrderReplyItem，详情页「处理进展」时间轴）';
COMMENT ON COLUMN public.sys_contract_work_order_reply.work_order_id IS '所属工单ID（sys_contract_work_order.id）';
COMMENT ON COLUMN public.sys_contract_work_order_reply.contract_id IS '冗余合同ID：删合同一条 UPDATE 清干净，不必先查工单ID再 IN';
COMMENT ON COLUMN public.sys_contract_work_order_reply.content IS '回复正文：服务端 trim 后非空才落库，时间轴按 create_time 正序展示';
COMMENT ON COLUMN public.sys_contract_work_order_reply.user_id IS '回复人ID：取登录态，不采信前端传值';
COMMENT ON COLUMN public.sys_contract_work_order_reply.user_name IS '回复人姓名快照';
COMMENT ON COLUMN public.sys_contract_work_order_reply.user_avatar IS '回复人头像快照';
COMMENT ON COLUMN public.sys_contract_work_order_reply.del_flag IS '删除标志：0-存在，1-删除（varchar，勿与整数比较）';
