-- 20261106-chenweihua-会话表新增「按用户清空」水印列
-- 背景：清空聊天记录原实现是对 im_message 软删（del_flag='2'）。一条消息只有一行、群聊行全群共用，
--       于是任何一个成员点「清空」就把所有人的历史一起抹掉了，属于数据破坏。
-- 现改为：共享行不动，在清空者自己的 im_session 行记录 clear_time（该时刻之前的消息对他不可见），
--       读取历史/未读/搜索时按「查看者 owner_id + 消息所属会话」用这个水印过滤。
-- 幂等：IF NOT EXISTS，重跑不改变结果。

ALTER TABLE im_session ADD COLUMN IF NOT EXISTS clear_time TIMESTAMP;

COMMENT ON COLUMN im_session.clear_time IS '按用户清空聊天记录的水印：该时刻之前的消息对本会话所有者不可见；NULL 表示从未清空过';
