-- 在线协作：操作日志与房间快照。页 id 用前端字符串，不依赖雪花页 id。
-- 20260920-chenweihua

CREATE TABLE IF NOT EXISTS studio_collab_op (
    id            bigserial PRIMARY KEY,
    project_id    character varying(64)  NOT NULL,
    seq           bigint                 NOT NULL,
    client_op_id  character varying(64)  NOT NULL,
    actor_id      character varying(64)  NOT NULL,
    page_id       character varying(64)  NOT NULL DEFAULT '',
    kind          character varying(32)  NOT NULL,
    payload       text                   NOT NULL,
    create_time   timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_collab_op_seq
    ON studio_collab_op (project_id, seq);
CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_collab_op_client
    ON studio_collab_op (project_id, client_op_id);

CREATE TABLE IF NOT EXISTS studio_collab_snapshot (
    project_id   character varying(64) PRIMARY KEY,
    seq          bigint                NOT NULL,
    pages        text                  NOT NULL,
    update_time  timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS studio_member (
    id            bigserial PRIMARY KEY,
    project_id    character varying(64) NOT NULL,
    user_id       character varying(64) NOT NULL,
    user_name     character varying(100),
    role          character varying(16) NOT NULL DEFAULT 'editor',
    create_time   timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag      integer NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_member_user
    ON studio_member (project_id, user_id);

CREATE TABLE IF NOT EXISTS studio_share (
    id           bigserial PRIMARY KEY,
    project_id   character varying(64) NOT NULL,
    token        character varying(64),
    token_hash   character varying(128) NOT NULL,
    permission   character varying(16) NOT NULL DEFAULT 'viewer',
    create_time  timestamp(6) without time zone DEFAULT CURRENT_TIMESTAMP,
    del_flag     integer NOT NULL DEFAULT 0
);

ALTER TABLE studio_share ADD COLUMN IF NOT EXISTS token character varying(64);

CREATE UNIQUE INDEX IF NOT EXISTS uk_studio_share_hash
    ON studio_share (token_hash);
